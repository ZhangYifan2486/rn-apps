package com.example.javacustom.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 员工登录成功响应。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StaffLoginResponse {

    private Long id;

    /**
     * JWT token。
     */
    private String token;

    /**
     * 登录用户名。
     */
    private String username;

    /**
     * 员工姓名。
     */
    private String name;

    /**
     * 角色标识（sys_role id 字符串，如 1=leader、2=employee、3=guard）。
     */
    private String role;

    private List<SysMenuTreeDto> menus;
}
