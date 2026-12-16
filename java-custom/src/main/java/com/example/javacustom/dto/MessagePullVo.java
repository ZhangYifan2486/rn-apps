package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 消息拉取/列表返回 VO。
 * <p>
 * receiverId 为 biz_message_receiver.id，App 端按此 ID 记录增量游标（next afterId）。
 * </p>
 */
@Data
@Schema(description = "消息记录")
public class MessagePullVo {

    @Schema(description = "接收记录 ID（App 增量拉取游标）")
    private Long receiverId;

    @Schema(description = "消息 ID")
    private Long messageId;

    @Schema(description = "消息标题")
    private String title;

    @Schema(description = "消息内容")
    private String content;

    @Schema(description = "消息类型")
    private String type;

    @Schema(description = "关联业务类型")
    private String bizType;

    @Schema(description = "关联业务 ID")
    private Long bizId;

    @Schema(description = "发送人用户名")
    private String senderUsername;

    @Schema(description = "是否已读")
    private Boolean read;

    @Schema(description = "接收时间")
    private LocalDateTime createdAt;
}
