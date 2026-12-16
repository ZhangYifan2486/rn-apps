package com.example.javacustom.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 为员工设置/重置登录密码的请求 DTO。
 */
@Data
public class StaffPasswordDto {

    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;
}
