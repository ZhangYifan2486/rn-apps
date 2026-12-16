package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话列表项 VO。
 */
@Data
@Schema(description = "会话列表项")
public class ChatConversationVo {

    @Schema(description = "会话 ID")
    private Long id;

    @Schema(description = "对方用户名")
    private String peerUsername;

    @Schema(description = "对方姓名")
    private String peerName;

    @Schema(description = "对方部门")
    private String peerDept;

    @Schema(description = "最后一条消息内容")
    private String lastMessage;

    @Schema(description = "最后一条消息发送人用户名")
    private String lastSenderUsername;

    @Schema(description = "最后一条消息时间")
    private LocalDateTime lastMessageAt;

    @Schema(description = "未读消息数")
    private Long unreadCount;
}
