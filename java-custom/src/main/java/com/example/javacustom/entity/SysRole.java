package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 角色实体，对应数据库表 sys_role。
 */
@Data
@TableName("sys_role")
public class SysRole {

    /**
     * 主键 ID，数据库自增。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /**
     * 角色名称。
     */
    @TableField("name")
    private String name;

    /**
     * 菜单权限 ID 的 JSON 数组，例如 [1, 2, 3]。
     */
    @TableField("menu")
    private String menu;
}
