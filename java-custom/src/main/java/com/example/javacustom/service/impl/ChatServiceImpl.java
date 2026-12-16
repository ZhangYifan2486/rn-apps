package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.javacustom.dto.ChatContactVo;
import com.example.javacustom.dto.ChatConversationVo;
import com.example.javacustom.dto.ChatMessageSendDto;
import com.example.javacustom.dto.ChatMessageVo;
import com.example.javacustom.dto.ChatStartDto;
import com.example.javacustom.entity.BizChatConversation;
import com.example.javacustom.entity.BizChatMessage;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.BizChatConversationMapper;
import com.example.javacustom.mapper.BizChatMessageMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.service.ChatService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import com.example.javacustom.websocket.MessageWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 员工一对一聊天 Service 实现。
 */
@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_MESSAGE_SIZE = 50;
    private static final int MAX_CONTENT_LENGTH = 2000;
    private static final int MAX_PREVIEW_LENGTH = 500;

    private final BizChatConversationMapper conversationMapper;
    private final BizChatMessageMapper messageMapper;
    private final SysStaffMapper staffMapper;
    private final MessageWebSocketHandler messageWebSocketHandler;

    @Override
    public List<ChatContactVo> contacts(String username, String userType) {
        String me = requireOperator(username);
        List<SysStaff> staffList = staffMapper.selectList(new LambdaQueryWrapper<SysStaff>()
                .isNotNull(SysStaff::getUsername)
                .ne(SysStaff::getUsername, "")
                .orderByAsc(SysStaff::getDept)
                .orderByAsc(SysStaff::getName)
                .orderByAsc(SysStaff::getId));
        List<ChatContactVo> result = new ArrayList<>();
        for (SysStaff staff : staffList) {
            if (!StringUtils.hasText(staff.getUsername())) {
                continue;
            }
            String item = staff.getUsername().trim();
            if (item.equals(me)) {
                continue;
            }
            result.add(new ChatContactVo(
                    item,
                    StringUtils.hasText(staff.getName()) ? staff.getName().trim() : item,
                    staff.getDept()));
        }
        return result;
    }

    @Override
    public List<ChatConversationVo> conversations(String username, String userType) {
        String me = requireOperator(username);
        List<BizChatConversation> rows = conversationMapper.selectList(
                new LambdaQueryWrapper<BizChatConversation>()
                        .and(wrapper -> wrapper.eq(BizChatConversation::getUserOne, me)
                                .or()
                                .eq(BizChatConversation::getUserTwo, me))
                        .orderByDesc(BizChatConversation::getLastMessageAt)
                        .orderByDesc(BizChatConversation::getUpdatedAt)
                        .orderByDesc(BizChatConversation::getId));
        if (rows.isEmpty()) {
            return List.of();
        }
        List<String> peerUsernames = rows.stream()
                .map(row -> peerOf(row, me))
                .filter(StringUtils::hasText)
                .distinct()
                .collect(Collectors.toList());
        Map<String, SysStaff> staffMap = loadStaffMap(peerUsernames);
        return rows.stream()
                .map(row -> buildConversationVo(row, me, staffMap))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ChatConversationVo startConversation(String username, String userType, ChatStartDto dto) {
        String me = requireOperator(username);
        String peer = dto == null || dto.getPeerUsername() == null
                ? "" : dto.getPeerUsername().trim();
        if (!StringUtils.hasText(peer)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "请选择聊天对象");
        }
        if (peer.equals(me)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "不能和自己发起聊天");
        }
        SysStaff peerStaff = findStaff(peer);
        if (peerStaff == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "聊天对象不存在");
        }
        String userOne = me.compareTo(peer) <= 0 ? me : peer;
        String userTwo = me.compareTo(peer) <= 0 ? peer : me;
        BizChatConversation conversation = conversationMapper.selectOne(
                new LambdaQueryWrapper<BizChatConversation>()
                        .eq(BizChatConversation::getUserOne, userOne)
                        .eq(BizChatConversation::getUserTwo, userTwo));
        if (conversation == null) {
            LocalDateTime now = LocalDateTime.now();
            conversation = new BizChatConversation();
            conversation.setUserOne(userOne);
            conversation.setUserTwo(userTwo);
            conversation.setCreatedAt(now);
            conversation.setUpdatedAt(now);
            try {
                conversationMapper.insert(conversation);
            } catch (DuplicateKeyException e) {
                conversation = conversationMapper.selectOne(
                        new LambdaQueryWrapper<BizChatConversation>()
                                .eq(BizChatConversation::getUserOne, userOne)
                                .eq(BizChatConversation::getUserTwo, userTwo));
            }
        }
        Map<String, SysStaff> staffMap = new HashMap<>();
        staffMap.put(peer, peerStaff);
        return buildConversationVo(conversation, me, staffMap);
    }

    @Override
    public List<ChatMessageVo> messages(Long conversationId, String username, String userType,
                                        Long afterId, long size) {
        String me = requireOperator(username);
        BizChatConversation conversation = requireConversation(conversationId, me);
        // 拉取消息即视为阅读对方发来的消息
        messageMapper.update(null, new LambdaUpdateWrapper<BizChatMessage>()
                .eq(BizChatMessage::getConversationId, conversation.getId())
                .ne(BizChatMessage::getSenderUsername, me)
                .eq(BizChatMessage::getReadFlag, 0)
                .set(BizChatMessage::getReadFlag, 1));
        int limit = normalizeSize(size, DEFAULT_MESSAGE_SIZE);
        List<BizChatMessage> rows;
        if (afterId != null) {
            IPage<BizChatMessage> page = messageMapper.selectPage(new Page<>(1, limit, false),
                    new LambdaQueryWrapper<BizChatMessage>()
                            .eq(BizChatMessage::getConversationId, conversation.getId())
                            .gt(BizChatMessage::getId, afterId)
                            .orderByAsc(BizChatMessage::getId));
            rows = page.getRecords();
        } else {
            IPage<BizChatMessage> page = messageMapper.selectPage(new Page<>(1, limit, false),
                    new LambdaQueryWrapper<BizChatMessage>()
                            .eq(BizChatMessage::getConversationId, conversation.getId())
                            .orderByDesc(BizChatMessage::getId));
            rows = new ArrayList<>(page.getRecords());
            Collections.reverse(rows);
        }
        if (rows.isEmpty()) {
            return List.of();
        }
        List<String> senderNames = rows.stream()
                .map(BizChatMessage::getSenderUsername)
                .filter(StringUtils::hasText)
                .distinct()
                .collect(Collectors.toList());
        Map<String, SysStaff> staffMap = loadStaffMap(senderNames);
        return rows.stream()
                .map(row -> toMessageVo(row, me, staffMap))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ChatMessageVo sendMessage(Long conversationId, String username, String userType,
                                     ChatMessageSendDto dto) {
        String me = requireOperator(username);
        String content = dto == null || dto.getContent() == null ? "" : dto.getContent().trim();
        if (!StringUtils.hasText(content)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "消息内容不能为空");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "消息内容不能超过 2000 个字符");
        }
        BizChatConversation conversation = requireConversation(conversationId, me);
        LocalDateTime now = LocalDateTime.now();
        BizChatMessage message = new BizChatMessage();
        message.setConversationId(conversation.getId());
        message.setSenderUsername(me);
        message.setContent(content);
        message.setReadFlag(0);
        message.setCreatedAt(now);
        messageMapper.insert(message);

        conversation.setLastMessage(content.length() > MAX_PREVIEW_LENGTH
                ? content.substring(0, MAX_PREVIEW_LENGTH) : content);
        conversation.setLastSenderUsername(me);
        conversation.setLastMessageAt(now);
        conversation.setUpdatedAt(now);
        conversationMapper.updateById(conversation);

        // WebSocket 实时推送：接收方看到 mine=false，发送方其他在线设备看到 mine=true
        String senderName = me;
        Map<String, SysStaff> senderMap = loadStaffMap(List.of(senderName));
        String peer = peerOf(conversation, me);
        ChatMessageVo senderVo = toMessageVo(message, me, senderMap);
        ChatMessageVo receiverVo = toMessageVo(message, peer, senderMap);
        pushChatMessage(peer, conversation.getId(), receiverVo);
        if (!me.equals(peer)) {
            pushChatMessage(me, conversation.getId(), senderVo);
        }
        return senderVo;
    }

    private void pushChatMessage(String targetUsername, Long conversationId, ChatMessageVo message) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "chat_message");
        event.put("conversationId", conversationId);
        event.put("message", message);
        messageWebSocketHandler.sendToUser(targetUsername, event);
    }

    private ChatConversationVo buildConversationVo(BizChatConversation conversation, String me,
                                                   Map<String, SysStaff> staffMap) {
        String peer = peerOf(conversation, me);
        SysStaff peerStaff = staffMap.get(peer);
        ChatConversationVo vo = new ChatConversationVo();
        vo.setId(conversation.getId());
        vo.setPeerUsername(peer);
        vo.setPeerName(peerStaff != null && StringUtils.hasText(peerStaff.getName())
                ? peerStaff.getName().trim() : peer);
        vo.setPeerDept(peerStaff != null ? peerStaff.getDept() : null);
        vo.setLastMessage(conversation.getLastMessage());
        vo.setLastSenderUsername(conversation.getLastSenderUsername());
        vo.setLastMessageAt(conversation.getLastMessageAt() != null
                ? conversation.getLastMessageAt() : conversation.getUpdatedAt());
        vo.setUnreadCount(messageMapper.selectCount(new LambdaQueryWrapper<BizChatMessage>()
                .eq(BizChatMessage::getConversationId, conversation.getId())
                .ne(BizChatMessage::getSenderUsername, me)
                .eq(BizChatMessage::getReadFlag, 0)));
        return vo;
    }

    private ChatMessageVo toMessageVo(BizChatMessage message, String me,
                                      Map<String, SysStaff> staffMap) {
        SysStaff sender = staffMap.get(message.getSenderUsername());
        ChatMessageVo vo = new ChatMessageVo();
        vo.setId(message.getId());
        vo.setConversationId(message.getConversationId());
        vo.setSenderUsername(message.getSenderUsername());
        vo.setSenderName(sender != null && StringUtils.hasText(sender.getName())
                ? sender.getName().trim() : message.getSenderUsername());
        vo.setContent(message.getContent());
        vo.setMine(me.equals(message.getSenderUsername()));
        vo.setRead(Integer.valueOf(1).equals(message.getReadFlag()));
        vo.setCreatedAt(message.getCreatedAt());
        return vo;
    }

    private BizChatConversation requireConversation(Long conversationId, String me) {
        BizChatConversation conversation = conversationId == null
                ? null : conversationMapper.selectById(conversationId);
        if (conversation == null
                || (!me.equals(conversation.getUserOne()) && !me.equals(conversation.getUserTwo()))) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "会话不存在");
        }
        return conversation;
    }

    private String peerOf(BizChatConversation conversation, String me) {
        return me.equals(conversation.getUserOne())
                ? conversation.getUserTwo() : conversation.getUserOne();
    }

    private Map<String, SysStaff> loadStaffMap(Collection<String> usernames) {
        if (usernames == null || usernames.isEmpty()) {
            return new HashMap<>();
        }
        List<String> names = usernames.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .collect(Collectors.toList());
        if (names.isEmpty()) {
            return new HashMap<>();
        }
        Map<String, SysStaff> map = new HashMap<>();
        for (SysStaff staff : staffMapper.selectList(
                new LambdaQueryWrapper<SysStaff>().in(SysStaff::getUsername, names))) {
            if (StringUtils.hasText(staff.getUsername())) {
                map.put(staff.getUsername().trim(), staff);
            }
        }
        return map;
    }

    private SysStaff findStaff(String username) {
        if (!StringUtils.hasText(username)) {
            return null;
        }
        return staffMapper.selectOne(new LambdaQueryWrapper<SysStaff>()
                .eq(SysStaff::getUsername, username.trim())
                .last("LIMIT 1"));
    }

    private String requireOperator(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "登录状态已失效，请重新登录");
        }
        return username.trim();
    }

    private int normalizeSize(long size, int defaultSize) {
        if (size < 1) {
            return defaultSize;
        }
        return (int) Math.min(size, MAX_PAGE_SIZE);
    }
}
