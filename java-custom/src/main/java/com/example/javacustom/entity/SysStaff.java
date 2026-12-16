package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 员工账号实体，对应数据库表 sys_staff。
 */
@Data
@TableName("sys_staff")
public class SysStaff {

    /**
     * 主键 ID，数据库自增。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 员工姓名。
     */
    @TableField("name")
    private String name;

    /**
     * 登录用户名（唯一）。
     */
    @TableField("username")
    private String username;

    /**
     * 登录密码（密文存储）。
     */
    @TableField("password")
    private String password;

    /**
     * 手机号。
     */
    @TableField("phone")
    private String phone;

    /**
     * 身份证号。
     */
    @TableField("id_number")
    private String idNumber;

    /**
     * 角色/岗位标识。
     */
    @TableField("role")
    private String role;

    /**
     * 性别。
     */
    @TableField("sex")
    private String sex;

    /**
     * 所属部门。
     */
    @TableField("dept")
    private String dept;

    /**
     * 车辆信息/车牌号。
     */
    @TableField("car")
    private String car;

    /**
     * 是否允许登录：0=不可登录，1=可登录。
     * <p>
     * 非数据库字段，真实状态由 {@code password} 是否为空决定：
     * password 非空则可登录，空则不可登录。
     */
    @TableField(exist = false)
    private Integer loginable;
}
