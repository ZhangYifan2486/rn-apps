package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.javacustom.dto.MessagePullVo;
import com.example.javacustom.dto.MessageSendDto;
import com.example.javacustom.dto.MessageStaffOptionVo;
import com.example.javacustom.dto.MessageUnreadVo;
import com.example.javacustom.entity.BizMessage;
import com.example.javacustom.entity.BizMessageReceiver;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.BizMessageMapper;
import com.example.javacustom.mapper.BizMessageReceiverMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.service.MessageService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import com.example.javacustom.websocket.MessageWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 站内消息 Service 实现。
 * <p>
 * 第一阶段不引入 Kafka / WebSocket：
 * 消息与接收记录落库后，App 进入或回到前台时按 afterId 增量拉取；
 * 管理端聊天面板发送消息并查看已发送历史。
 * </p>
 */
@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final String USER_TYPE_ADMIN = "ADMIN";

    private final BizMessageMapper messageMapper;
    private final BizMessageReceiverMapper receiverMapper;
    private final SysStaffMapper staffMapper;
    private final MessageWebSocketHandler messageWebSocketHandler;

    @Override
    @Transactional
    public BizMessage send(String username, String userType, MessageSendDto dto) {
        String sender = requireAdmin(username, userType);
        if (dto == null || !StringUtils.hasText(dto.getContent())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "消息内容不能为空");
        }
        String content = dto.getContent().trim();
        if (content.length() > 2000) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "消息内容不能超过 2000 个字符");
        }
        String title = StringUtils.hasText(dto.getTitle()) ? dto.getTitle().trim() : DEFAULT_TITLE;
        if (title.length() > 200) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "消息标题不能超过 200 个字符");
        }
        String type = StringUtils.hasText(dto.getType())
                ? dto.getType().trim().toUpperCase()
                : TYPE_SYSTEM;
        if (type.length() > 32) {
            type = type.substring(0, 32);
        }
        List<String> recipients = resolveRecipients(dto.getTargetUsernames());
        if (recipients.isEmpty()) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "暂无可接收消息的职员");
        }

        LocalDateTime now = LocalDateTime.now();
        BizMessage message = new BizMessage();
        message.setTitle(title);
        message.setContent(content);
        message.setType(type);
        message.setSenderUsername(sender);
        message.setCreatedAt(now);
        messageMapper.insert(message);

        List<BizMessageReceiver> receiverRows = new ArrayList<>(recipients.size());
        for (String recipient : recipients) {
            BizMessageReceiver receiver = new BizMessageReceiver();
            receiver.setMessageId(message.getId());
            receiver.setReceiverUsername(recipient);
            receiver.setReceiverType(RECEIVER_TYPE_STAFF);
            receiver.setReadFlag(0);
            receiver.setCreatedAt(now);
            receiverMapper.insert(receiver);
            receiverRows.add(receiver);
        }
        // WebSocket 实时推送新系统通知（按接收人推送，payload 与 /api/messages/pull 返回结构一致）
        for (BizMessageReceiver receiver : receiverRows) {
            MessagePullVo vo = new MessagePullVo();
            vo.setReceiverId(receiver.getId());
            vo.setMessageId(message.getId());
            vo.setTitle(message.getTitle());
            vo.setContent(message.getContent());
            vo.setType(message.getType());
            vo.setBizType(message.getBizType());
            vo.setBizId(message.getBizId());
            vo.setSenderUsername(message.getSenderUsername());
            vo.setRead(false);
            vo.setCreatedAt(now);
            Map<String, Object> event = new HashMap<>();
            event.put("type", "system_message");
            event.put("message", vo);
            messageWebSocketHandler.sendToUser(receiver.getReceiverUsername(), event);
        }
        message.setReceiverCount((long) recipients.size());
        return message;
    }

    @Override
    public IPage<BizMessage> sentPage(String username, String userType, long current, long size) {
        requireAdmin(username, userType);
        long pageNo = normalizeCurrent(current);
        long pageSize = normalizeSize(size, DEFAULT_PAGE_SIZE);
        IPage<BizMessage> page = messageMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<BizMessage>()
                        .orderByDesc(BizMessage::getCreatedAt)
                        .orderByDesc(BizMessage::getId));
        List<BizMessage> records = page.getRecords();
        if (records.isEmpty()) {
            return page;
        }
        List<Long> messageIds = records.stream()
                .map(BizMessage::getId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toList());
        Map<Long, List<String>> receiverUsers = new HashMap<>();
        if (!messageIds.isEmpty()) {
            List<BizMessageReceiver> receivers = receiverMapper.selectList(
                    new LambdaQueryWrapper<BizMessageReceiver>()
                            .in(BizMessageReceiver::getMessageId, messageIds)
                            .orderByAsc(BizMessageReceiver::getId));
            for (BizMessageReceiver receiver : receivers) {
                receiverUsers.computeIfAbsent(receiver.getMessageId(), key -> new ArrayList<>())
                        .add(receiver.getReceiverUsername());
            }
        }
        List<SysStaff> allStaff = staffMapper.selectList(new LambdaQueryWrapper<SysStaff>()
                .isNotNull(SysStaff::getUsername)
                .ne(SysStaff::getUsername, ""));
        Map<String, String> staffNameMap = new HashMap<>();
        for (SysStaff staff : allStaff) {
            if (StringUtils.hasText(staff.getUsername())) {
                staffNameMap.put(staff.getUsername().trim(),
                        StringUtils.hasText(staff.getName()) ? staff.getName().trim() : staff.getUsername().trim());
            }
        }
        long totalStaff = staffNameMap.size();
        for (BizMessage message : records) {
            List<String> usernames = receiverUsers.getOrDefault(message.getId(), List.of());
            message.setReceiverCount((long) usernames.size());
            if (usernames.isEmpty()) {
                message.setReceiverSummary("");
            } else if (totalStaff > 0 && usernames.size() == totalStaff) {
                message.setReceiverSummary("全体职员（" + usernames.size() + "人）");
            } else {
                String summary = usernames.stream()
                        .limit(3)
                        .map(item -> staffNameMap.getOrDefault(item, item))
                        .collect(Collectors.joining("、"));
                if (usernames.size() > 3) {
                    summary = summary + " 等 " + usernames.size() + " 人";
                }
                message.setReceiverSummary(summary);
            }
        }
        return page;
    }

    @Override
    public List<MessageStaffOptionVo> staffOptions(String username, String userType) {
        requireAdmin(username, userType);
        return staffMapper.selectList(new LambdaQueryWrapper<SysStaff>()
                        .isNotNull(SysStaff::getUsername)
                        .ne(SysStaff::getUsername, "")
                        .orderByAsc(SysStaff::getDept)
                        .orderByAsc(SysStaff::getName)
                        .orderByAsc(SysStaff::getId))
                .stream()
                .filter(staff -> StringUtils.hasText(staff.getUsername()))
                .map(staff -> new MessageStaffOptionVo(
                        staff.getUsername().trim(),
                        StringUtils.hasText(staff.getName()) ? staff.getName().trim() : staff.getUsername().trim(),
                        staff.getDept()))
                .collect(Collectors.toList());
    }

    @Override
    public List<MessagePullVo> pull(String username, String userType, Long afterId, long size) {
        String receiverUsername = requireOperator(username);
        String receiverType = normalizeUserType(userType);
        long cursor = afterId == null || afterId < 0 ? 0L : afterId;
        long limit = normalizeSize(size, DEFAULT_PAGE_SIZE);
        IPage<BizMessageReceiver> receiverPage = receiverMapper.selectPage(
                new Page<>(1, limit, false),
                new LambdaQueryWrapper<BizMessageReceiver>()
                        .eq(BizMessageReceiver::getReceiverUsername, receiverUsername)
                        .eq(BizMessageReceiver::getReceiverType, receiverType)
                        .gt(BizMessageReceiver::getId, cursor)
                        .orderByAsc(BizMessageReceiver::getId));
        return toPullVos(receiverPage.getRecords());
    }

    @Override
    public IPage<MessagePullVo> page(String username, String userType, long current, long size) {
        String receiverUsername = requireOperator(username);
        String receiverType = normalizeUserType(userType);
        long pageNo = normalizeCurrent(current);
        long pageSize = normalizeSize(size, 10);
        IPage<BizMessageReceiver> receiverPage = receiverMapper.selectPage(
                new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<BizMessageReceiver>()
                        .eq(BizMessageReceiver::getReceiverUsername, receiverUsername)
                        .eq(BizMessageReceiver::getReceiverType, receiverType)
                        .orderByDesc(BizMessageReceiver::getId));
        Page<MessagePullVo> voPage = new Page<>(receiverPage.getCurrent(), receiverPage.getSize(),
                receiverPage.getTotal());
        voPage.setRecords(toPullVos(receiverPage.getRecords()));
        return voPage;
    }

    @Override
    public MessageUnreadVo unreadCount(String username, String userType) {
        String receiverUsername = requireOperator(username);
        String receiverType = normalizeUserType(userType);
        long count = receiverMapper.selectCount(new LambdaQueryWrapper<BizMessageReceiver>()
                .eq(BizMessageReceiver::getReceiverUsername, receiverUsername)
                .eq(BizMessageReceiver::getReceiverType, receiverType)
                .eq(BizMessageReceiver::getReadFlag, 0));
        return new MessageUnreadVo(count);
    }

    @Override
    public void markRead(Long receiverId, String username, String userType) {
        String receiverUsername = requireOperator(username);
        String receiverType = normalizeUserType(userType);
        BizMessageReceiver receiver = receiverId == null ? null : receiverMapper.selectById(receiverId);
        if (receiver == null
                || !receiverUsername.equals(receiver.getReceiverUsername())
                || !receiverType.equals(normalizeUserType(receiver.getReceiverType()))) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "消息不存在");
        }
        if (Integer.valueOf(1).equals(receiver.getReadFlag())) {
            return;
        }
        receiverMapper.update(null, new LambdaUpdateWrapper<BizMessageReceiver>()
                .eq(BizMessageReceiver::getId, receiverId)
                .eq(BizMessageReceiver::getReceiverUsername, receiverUsername)
                .eq(BizMessageReceiver::getReceiverType, receiverType)
                .eq(BizMessageReceiver::getReadFlag, 0)
                .set(BizMessageReceiver::getReadFlag, 1)
                .set(BizMessageReceiver::getReadAt, LocalDateTime.now()));
    }

    @Override
    public void markAllRead(String username, String userType) {
        String receiverUsername = requireOperator(username);
        String receiverType = normalizeUserType(userType);
        receiverMapper.update(null, new LambdaUpdateWrapper<BizMessageReceiver>()
                .eq(BizMessageReceiver::getReceiverUsername, receiverUsername)
                .eq(BizMessageReceiver::getReceiverType, receiverType)
                .eq(BizMessageReceiver::getReadFlag, 0)
                .set(BizMessageReceiver::getReadFlag, 1)
                .set(BizMessageReceiver::getReadAt, LocalDateTime.now()));
    }

    private List<MessagePullVo> toPullVos(List<BizMessageReceiver> receivers) {
        if (receivers == null || receivers.isEmpty()) {
            return List.of();
        }
        List<Long> messageIds = receivers.stream()
                .map(BizMessageReceiver::getMessageId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (messageIds.isEmpty()) {
            return List.of();
        }
        Map<Long, BizMessage> messageMap = new HashMap<>();
        for (BizMessage message : messageMapper.selectBatchIds(messageIds)) {
            messageMap.put(message.getId(), message);
        }
        List<MessagePullVo> result = new ArrayList<>(receivers.size());
        for (BizMessageReceiver receiver : receivers) {
            BizMessage message = messageMap.get(receiver.getMessageId());
            if (message == null) {
                continue;
            }
            MessagePullVo vo = new MessagePullVo();
            vo.setReceiverId(receiver.getId());
            vo.setMessageId(message.getId());
            vo.setTitle(message.getTitle());
            vo.setContent(message.getContent());
            vo.setType(message.getType());
            vo.setBizType(message.getBizType());
            vo.setBizId(message.getBizId());
            vo.setSenderUsername(message.getSenderUsername());
            vo.setRead(Integer.valueOf(1).equals(receiver.getReadFlag()));
            vo.setCreatedAt(message.getCreatedAt() != null ? message.getCreatedAt() : receiver.getCreatedAt());
            result.add(vo);
        }
        return result;
    }

    private List<String> resolveRecipients(List<String> targetUsernames) {
        List<String> requested = targetUsernames == null
                ? List.of()
                : targetUsernames.stream()
                        .filter(StringUtils::hasText)
                        .map(String::trim)
                        .distinct()
                        .collect(Collectors.toList());
        if (!requested.isEmpty()) {
            List<SysStaff> staffList = staffMapper.selectList(
                    new LambdaQueryWrapper<SysStaff>().in(SysStaff::getUsername, requested));
            Map<String, SysStaff> found = staffList.stream()
                    .filter(staff -> StringUtils.hasText(staff.getUsername()))
                    .collect(Collectors.toMap(SysStaff::getUsername, Function.identity(), (a, b) -> a));
            List<String> missing = requested.stream()
                    .filter(name -> !found.containsKey(name))
                    .collect(Collectors.toList());
            if (!missing.isEmpty()) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                        "接收职员不存在：" + String.join("、", missing));
            }
            return requested;
        }
        return staffMapper.selectList(new LambdaQueryWrapper<SysStaff>()
                        .isNotNull(SysStaff::getUsername)
                        .ne(SysStaff::getUsername, ""))
                .stream()
                .map(SysStaff::getUsername)
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .collect(Collectors.toList());
    }

    private String requireAdmin(String username, String userType) {
        String operator = requireOperator(username);
        if (!USER_TYPE_ADMIN.equals(normalizeUserType(userType))) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "仅管理员可以管理消息");
        }
        return operator;
    }

    private String requireOperator(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "登录状态已失效，请重新登录");
        }
        return username.trim();
    }

    private String normalizeUserType(String userType) {
        return StringUtils.hasText(userType) ? userType.trim().toUpperCase() : USER_TYPE_ADMIN;
    }

    private long normalizeCurrent(long current) {
        return current < 1 ? 1 : current;
    }

    private long normalizeSize(long size, long defaultSize) {
        if (size < 1) {
            return defaultSize;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
