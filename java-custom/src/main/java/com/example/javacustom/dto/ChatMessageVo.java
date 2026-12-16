package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 聊天消息 VO。
 */
@Data
@Schema(description = "聊天消息")
public class ChatMessageVo {

    @Schema(description = "消息 ID")
    private Long id;

    @Schema(description = "会话 ID")
    private Long conversationId;

    @Schema(description = "发送人用户名")
    private String senderUsername;

    @Schema(description = "发送人姓名")
    private String senderName;

    @Schema(description = "消息内容")
    private String content;

    @Schema(description = "是否当前登录用户发送")
    private Boolean mine;

    @Schema(description = "接收人是否已读")
    private Boolean read;

    @Schema(description = "发送时间")
    private LocalDateTime createdAt;
}
