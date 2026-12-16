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
 * 加班记录实体，对应数据库表 overtime_record。
 * <p>
 * 加班时长（hours）由服务端根据起止时间计算，保留两位小数。
 */
@Data
@TableName("overtime_record")
public class OvertimeRecord {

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
     * 加班日期。
     */
    @TableField("work_date")
    private LocalDate workDate;

    /**
     * 加班开始时间。
     */
    @TableField("start_time")
    private LocalDateTime startTime;

    /**
     * 加班结束时间。
     */
    @TableField("end_time")
    private LocalDateTime endTime;

    /**
     * 加班时长（小时，两位小数），服务端计算。
     */
    @TableField("hours")
    private BigDecimal hours;

    /**
     * 加班事由。
     */
    @TableField("reason")
    private String reason;

    /**
     * 职员姓名（非数据库字段，分页查询时回填）。
     */
    @TableField(exist = false)
    private String staffName;
}
