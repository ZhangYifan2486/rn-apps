package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 报销记录实体，对应数据库表 reimbursement_record。
 */
@Data
@TableName("reimbursement_record")
public class ReimbursementRecord {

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
     * 报销分类：差旅、办公、招待、交通、其他。
     */
    @TableField("category")
    private String category;

    /**
     * 报销金额。
     */
    @TableField("amount")
    private BigDecimal amount;

    /**
     * 费用发生日期。
     */
    @TableField("occurred_date")
    private LocalDate occurredDate;

    /**
     * 报销事由/费用说明。
     */
    @TableField("reason")
    private String reason;

    /**
     * 审批状态：PENDING 待审批、APPROVED 已通过、REJECTED 已驳回。
     */
    @TableField("status")
    private String status;

    /**
     * 职员姓名（非数据库字段，分页查询时回填）。
     */
    @TableField(exist = false)
    private String staffName;
}
