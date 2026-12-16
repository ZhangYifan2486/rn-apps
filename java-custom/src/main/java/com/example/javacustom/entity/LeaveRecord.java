package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 请假记录实体，对应数据库表 leave_record。
 */
@Data
@TableName("leave_record")
public class LeaveRecord {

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
     * 请假类型：事假、病假、年假、调休、婚假、产假、其他。
     */
    @TableField("leave_type")
    private String leaveType;

    /**
     * 请假开始时间。
     */
    @TableField("start_time")
    private LocalDateTime startTime;

    /**
     * 请假结束时间。
     */
    @TableField("end_time")
    private LocalDateTime endTime;

    /**
     * 请假事由。
     */
    @TableField("reason")
    private String reason;

    /**
     * 审批状态：PENDING 待审批、APPROVED 已通过、REJECTED 已驳回。
     * <p>
     * 仅 APPROVED 的请假会影响员工状态（显示"请假"）。
     */
    @TableField("status")
    private String status;

    /**
     * 职员姓名（非数据库字段，分页查询时回填）。
     */
    @TableField(exist = false)
    private String staffName;
}
