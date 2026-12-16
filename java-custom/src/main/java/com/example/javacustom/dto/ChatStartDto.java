package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 发起一对一会话请求 DTO。
 */
@Data
@Schema(description = "发起聊天请求")
public class ChatStartDto {

    @Schema(description = "聊天对象职员用户名", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "请选择聊天对象")
    @Size(max = 128, message = "聊天对象用户名过长")
    private String peerUsername;
}
