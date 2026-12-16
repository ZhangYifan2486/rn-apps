package com.example.javacustom.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台菜单新增/更新请求。
 */
@Data
public class SysMenuDto {

    /**
     * 父级菜单 ID，顶级菜单使用 0。
     */
    @NotNull
    @PositiveOrZero
    private Long parentId;

    /**
     * 菜单显示名称。
     */
    @NotBlank
    @Size(max = 100)
    private String name;

    /**
     * Vue Router 路由名称。
     */
    @Size(max = 100)
    private String routeName;

    /**
     * 前端路由路径。
     */
    @NotBlank
    @Size(max = 255)
    private String path;

    /**
     * 前端页面组件路径。
     */
    @Size(max = 255)
    private String component;

    /**
     * 菜单图标标识。
     */
    @Size(max = 100)
    private String icon;

    /**
     * 菜单层级，取值为 1、2 或 3。
     */
    @NotNull
    @Min(1)
    @Max(3)
    private Integer menuLevel;

    /**
     * 同级菜单的显示顺序，值越小越靠前。
     */
    @PositiveOrZero
    private Integer sortOrder = 0;

    /**
     * 菜单是否启用。
     */
    private Boolean status = true;

    /**
     * 菜单是否在侧边栏显示。
     */
    private Boolean visible = true;

    /**
     * 页面是否使用 keep-alive 缓存。
     */
    private Boolean keepAlive = false;

    /**
     * 菜单权限标识。
     */
    @Size(max = 100)
    private String permission;
}
