package com.example.javacustom.service;

import com.example.javacustom.dto.ChatContactVo;
import com.example.javacustom.dto.ChatConversationVo;
import com.example.javacustom.dto.ChatMessageSendDto;
import com.example.javacustom.dto.ChatMessageVo;
import com.example.javacustom.dto.ChatStartDto;

import java.util.List;

/**
 * 员工一对一聊天 Service 接口。
 * <p>
 * App 聊天页：会话列表、发起与某个职员的会话、拉取/发送聊天消息；
 * 数据按会话参与者隔离，非参与者无法查看或发送消息。
 * </p>
 */
public interface ChatService {

    /**
     * 聊天联系人列表：全部职员（排除当前登录用户）。
     */
    List<ChatContactVo> contacts(String username, String userType);

    /**
     * 当前登录用户的会话列表：按最后消息时间倒序，带对方信息、最后消息与未读数。
     */
    List<ChatConversationVo> conversations(String username, String userType);

    /**
     * 发起（或获取已存在的）与指定职员的一对一会话。
     */
    ChatConversationVo startConversation(String username, String userType, ChatStartDto dto);

    /**
     * 拉取会话消息（按时间正序），同时将该会话中对方发来的未读消息标记为已读。
     *
     * @param conversationId 会话 ID
     * @param afterId        可选：只拉取 ID 大于 afterId 的新消息；不传时返回最新 size 条
     * @param size           拉取数量（1~100，默认 50）
     */
    List<ChatMessageVo> messages(Long conversationId, String username, String userType,
                                 Long afterId, long size);

    /**
     * 发送聊天消息并更新会话最后消息。
     */
    ChatMessageVo sendMessage(Long conversationId, String username, String userType,
                              ChatMessageSendDto dto);
}
