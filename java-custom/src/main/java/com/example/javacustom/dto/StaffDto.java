package com.example.javacustom.dto;

import lombok.Data;

/**
 * 新增/更新员工账号的请求 DTO。
 */
@Data
public class StaffDto {

    /**
     * 员工姓名。
     */
    private String name;

    /**
     * 登录用户名（可登录时必填，全局唯一）。
     */
    private String username;

    /**
     * 登录密码。
     * <p>
     * 可登录（loginable=1）时必填；
     * 不可登录（loginable=0）时可为空，落库时会被清空。
     */
    private String password;

    /**
     * 手机号。
     */
    private String phone;

    /**
     * 身份证号。
     */
    private String idNumber;

    /**
     * 角色/岗位标识。
     */
    private String role;

    /**
     * 性别。
     */
    private String sex;

    /**
     * 所属部门。
     */
    private String dept;

    /**
     * 车辆信息/车牌号。
     */
    private String car;

    /**
     * 是否允许登录：0=不可登录，1=可登录。
     */
    private Integer loginable;
}
