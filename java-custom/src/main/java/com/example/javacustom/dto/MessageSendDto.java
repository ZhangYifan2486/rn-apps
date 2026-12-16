package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 发送站内消息请求 DTO（管理端聊天面板 / 通知接口）。
 */
@Data
@Schema(description = "发送站内消息请求")
public class MessageSendDto {

    @Schema(description = "消息标题，不传默认「系统消息」", example = "系统消息")
    @Size(max = 200, message = "消息标题不能超过 200 个字符")
    private String title;

    @Schema(description = "消息内容（必填）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "消息内容不能为空")
    @Size(max = 2000, message = "消息内容不能超过 2000 个字符")
    private String content;

    @Schema(description = "消息类型，默认 SYSTEM", example = "SYSTEM")
    @Size(max = 32, message = "消息类型不能超过 32 个字符")
    private String type;

    @Schema(description = "接收职员用户名列表；为空时发送给全部职员")
    private List<String> targetUsernames;
}
