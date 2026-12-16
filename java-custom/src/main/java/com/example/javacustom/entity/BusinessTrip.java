package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;

/**
 * 出差记录实体，对应数据库表 business_trip。
 */
@Data
@TableName("business_trip")
public class BusinessTrip {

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
     * 出差目的地。
     */
    @TableField("destination")
    private String destination;

    /**
     * 出差开始日期。
     */
    @TableField("start_date")
    private LocalDate startDate;

    /**
     * 出差结束日期。
     */
    @TableField("end_date")
    private LocalDate endDate;

    /**
     * 出差事由。
     */
    @TableField("reason")
    private String reason;

    /**
     * 职员姓名（非数据库字段，分页查询时回填）。
     */
    @TableField(exist = false)
    private String staffName;
}
