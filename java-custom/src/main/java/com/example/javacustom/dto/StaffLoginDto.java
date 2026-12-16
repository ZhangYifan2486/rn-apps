package com.example.javacustom.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 员工 APP 登录请求 DTO。
 */
@Data
public class StaffLoginDto {

    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;
}
