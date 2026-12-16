package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台菜单实体，对应数据库表 sys_menu。
 */
@Data
@TableName("sys_menu")
public class SysMenu {

    /**
     * 主键 ID，数据库自增。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 父级菜单 ID，顶级菜单使用 0。
     */
    @TableField("parent_id")
    private Long parentId;

    /**
     * 菜单显示名称。
     */
    @TableField("name")
    private String name;

    /**
     * Vue Router 路由名称。
     */
    @TableField("route_name")
    private String routeName;

    /**
     * 前端路由路径。
     */
    @TableField("path")
    private String path;

    /**
     * 前端页面组件路径。
     */
    @TableField("component")
    private String component;

    /**
     * 菜单图标标识。
     */
    @TableField("icon")
    private String icon;

    /**
     * 菜单层级，取值为 1、2 或 3。
     */
    @TableField("menu_level")
    private Integer menuLevel;

    /**
     * 同级菜单的显示顺序，值越小越靠前。
     */
    @TableField("sort_order")
    private Integer sortOrder;

    /**
     * 菜单是否启用。
     */
    @TableField("status")
    private Boolean status;

    /**
     * 菜单是否在侧边栏显示。
     */
    @TableField("visible")
    private Boolean visible;

    /**
     * 页面是否使用 keep-alive 缓存。
     */
    @TableField("keep_alive")
    private Boolean keepAlive;

    /**
     * 菜单权限标识。
     */
    @TableField("permission")
    private String permission;

    /**
     * 创建时间。
     */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /**
     * 最后更新时间。
     */
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
