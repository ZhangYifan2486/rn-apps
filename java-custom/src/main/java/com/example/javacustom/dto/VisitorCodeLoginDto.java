package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 微信小程序 code 登录 DTO。
 * <p>
 * 前端调用 wx.login 获取 code 后调用此接口，后端使用 code 向微信换取真实 openid。
 */
@Data
@Schema(description = "微信小程序 code 登录入参")
public class VisitorCodeLoginDto {

    @Schema(description = "wx.login 返回的临时 code，必填", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "code 不能为空")
    private String code;

    @Schema(description = "手机号授权 code（open-type=getPhoneNumber 的 e.detail.code，可选）")
    private String phoneCode;

    @Schema(description = "昵称/姓名（如通过微信授权获取，可选）")
    private String name;
}
