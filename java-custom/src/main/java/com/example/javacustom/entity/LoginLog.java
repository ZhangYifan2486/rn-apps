package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 登录日志实体，对应数据库表 login_log。
 */
@Data
@TableName("login_log")
public class LoginLog {

    /**
     * 主键 ID，数据库自增。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /**
     * 登录时间。
     */
    @TableField("login_time")
    private LocalDateTime loginTime;

    /**
     * 登录用户名。
     */
    @TableField("username")
    private String username;
}
