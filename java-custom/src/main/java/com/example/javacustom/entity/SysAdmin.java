package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员账户实体，对应数据库表 sys_admin。
 */
@Data
@TableName("sys_admin")
public class SysAdmin {

    /**
     * 主键 ID，数据库自增。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 登录用户名。
     */
    @TableField("username")
    private String username;

    /**
     * 登录密码（建议入库前加密）。
     */
    @TableField("password")
    private String password;

    /**
     * 角色标识，如 admin、operator 等。
     */
    @TableField("role")
    private Integer role;

    /**
     * 最后更新时间。
     */
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
