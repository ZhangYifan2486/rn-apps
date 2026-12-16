package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 考勤记录实体，对应数据库表 attendance_record。
 * <p>
 * 记录员工每日上下班打卡时间；当前打卡数据尚未接入 NFC 终端，
 * 可通过后台补录或后续由 NFC 校验接口回填。
 */
@Data
@TableName("attendance_record")
public class AttendanceRecord {

    /**
     * 主键 ID，数据库自增。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 职员 ID，关联 sys_staff 表。
     */
    @TableField("staff_id")
    private Long staffId;

    /**
     * 考勤日期。
     */
    @TableField("work_date")
    private LocalDate workDate;

    /**
     * 上班打卡时间，可为空（未接入 NFC 时可先不填）。
     */
    @TableField("check_in")
    private LocalDateTime checkIn;

    /**
     * 上班打卡位置经度（WGS84），非必填。
     */
    @TableField("check_in_longitude")
    private BigDecimal checkInLongitude;

    /**
     * 上班打卡位置纬度（WGS84），非必填。
     */
    @TableField("check_in_latitude")
    private BigDecimal checkInLatitude;

    /**
     * 下班打卡时间，可为空（尚未下班打卡）。
     */
    @TableField("check_out")
    private LocalDateTime checkOut;

    /**
     * 下班打卡位置经度（WGS84），非必填。
     */
    @TableField("check_out_longitude")
    private BigDecimal checkOutLongitude;

    /**
     * 下班打卡位置纬度（WGS84），非必填。
     */
    @TableField("check_out_latitude")
    private BigDecimal checkOutLatitude;

    /**
     * 备注（补卡原因、异常说明等）。
     */
    @TableField("remark")
    private String remark;

    /**
     * 审批状态：PENDING 待审批、APPROVED 已通过、REJECTED 已驳回。
     * <p>
     * 管理员补录直接为 APPROVED；职员补录为 PENDING，需 leader/管理员审批；
     * 仅 APPROVED 的考勤记录参与员工状态计算。
     */
    @TableField("status")
    private String status;

    /**
     * 职员姓名（非数据库字段，分页查询时回填）。
     */
    @TableField(exist = false)
    private String staffName;
}
