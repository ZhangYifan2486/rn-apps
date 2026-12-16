package com.example.javacustom.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 修改本人密码请求 DTO。
 */
@Data
public class ChangePasswordDto {

    @NotBlank(message = "原密码不能为空")
    private String oldPassword;

    @NotBlank(message = "新密码不能为空")
    private String newPassword;
}
