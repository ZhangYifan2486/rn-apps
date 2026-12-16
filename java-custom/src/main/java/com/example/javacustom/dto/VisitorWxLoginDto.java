package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 微信小程序登录 DTO。
 * <p>
 * 前端调用微信登录拿到 openid 后调用此接口，后端根据 openid 自动创建或更新访客记录。
 */
@Data
@Schema(description = "微信小程序登录入参")
public class VisitorWxLoginDto {

    @Schema(description = "微信小程序 openid，必填", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "openid 不能为空")
    private String openid;

    @Schema(description = "手机号（如通过微信授权获取，可选）")
    private String phone;

    @Schema(description = "昵称/姓名（如通过微信授权获取，可选）")
    private String name;
}
