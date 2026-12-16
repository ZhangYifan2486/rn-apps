package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 未读消息数返回 VO。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "未读消息数")
public class MessageUnreadVo {

    @Schema(description = "未读消息数量")
    private long unreadCount;
}
