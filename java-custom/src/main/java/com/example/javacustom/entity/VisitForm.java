package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 访客申请单实体，对应数据库表 visit_form。
 * <p>
 * 由访客在小程序端填写发起，正式员工审批后更新 status。
 */
@Data
@TableName("visit_form")
public class VisitForm {
    @TableField(exist = false)
    private String staffName;


    /**
     * 主键 ID，数据库自增。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 访客 ID，关联 visitor 表。
     */
    @TableField("visitor_id")
    private Long visitorId;

    /**
     * 访客手机号。
     */
    @TableField("phone")
    private String phone;

    /**
     * 访客身份证号。
     */
    @TableField("id_number")
    private String idNumber;

    /**
     * 来访事由/目的。
     */
    @TableField("do_what")
    private String doWhat;

    /**
     * 审批状态：待审批、已通过、已拒绝。
     */
    @TableField("status")
    private String status;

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
     * 来访人单位/公司。
     */
    @TableField("from_company")
    private String fromCompany;

    /**
     * 是否携带电脑：0=否，1=是。
     * <p>
     * 注意：数据库列名是 have_compouter（表设计里的拼写），此处按数据库实际列名映射。
     */
    @TableField("have_compouter")
    private String haveComputer;

    /**
     * 车辆信息/车牌号。
     */
    @TableField("car")
    private String car;

    /**
     * 工作地点/办公区域。
     */
    @TableField("work_location")
    private String workLocation;

    /**
     * 被访员工 id，关联 sys_staff.id（字符串形式存储，不是姓名）。
     */
    @TableField("visit_employer")
    private String visitEmployer;

}
