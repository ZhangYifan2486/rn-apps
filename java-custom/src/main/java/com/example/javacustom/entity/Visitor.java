package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 访客实体，对应数据库表 visitor_apply。
 * <p>
 * openid 由微信小程序登录后获取并写入，后续访客可在小程序端完善其余信息。
 */
@Data
@TableName("visitor_apply")
public class Visitor {

    /**
     * 主键 ID，数据库自增。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 访客姓名。
     */
    @TableField("name")
    private String name;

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
     * 所属单位/公司。
     */
    @TableField("company")
    private String company;

    /**
     * 车辆信息/车牌号。
     */
    @TableField("car")
    private String car;

    /**
     * 门岗/事由/被访部门，对应数据库列 do。
     * <p>
     * 因 Java 中 do 是关键字，故字段取名 door，仅用于映射，不改数据库列名。
     */
    @TableField("do")
    private String door;

    /**
     * 来访开始时间。
     */
    @TableField("start_time")
    private LocalDateTime startTime;

    /**
     * 来访结束时间。
     */
    @TableField("end_time")
    private LocalDateTime endTime;

    /**
     * 备注。
     */
    @TableField("remark")
    private String remark;

    /**
     * 微信小程序 openid，全局唯一。
     */
    @TableField("openid")
    private String openid;
}
