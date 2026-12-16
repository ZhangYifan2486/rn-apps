package com.example.javacustom.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 管理员登录响应。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {

    /** JWT token */
    private String token;

    /** 登录用户名 */
    private String username;

    /** 当前角色可展示的后台导航菜单 */
    private List<SysMenuTreeDto> menus;
}
