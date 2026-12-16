package com.example.javacustom.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.util.List;

/**
 * 角色请求 DTO。
 */
@Data
public class RoleDto {

    /**
     * 角色名称。
     */
    private String name;

    /**
     * 兼容旧请求的菜单权限 JSON 字符串；新请求建议使用 menuIds。
     */
    private String menu;

    /**
     * 菜单权限 ID 列表，设置时优先于旧的 menu JSON 字段。
     */
    private List<@NotNull @Positive Long> menuIds;
}
