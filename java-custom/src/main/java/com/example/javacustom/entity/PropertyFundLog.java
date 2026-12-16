package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 资金账户操作流水。
 */
@Data
@TableName("property_fund_log")
public class PropertyFundLog {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("fund_id")
    private Long fundId;

    @TableField("action")
    private String action;

    @TableField("amount")
    private BigDecimal amount;

    @TableField("category")
    private String category;

    @TableField("category_id")
    private Long categoryId;

    @TableField("responsible_staff_id")
    private Long responsibleStaffId;

    @TableField("proof_image_url")
    private String proofImageUrl;

    @TableField("location")
    private String location;

    @TableField("occurred_at")
    private LocalDateTime occurredAt;

    @TableField("recipient")
    private String recipient;

    @TableField("balance_before")
    private BigDecimal balanceBefore;

    @TableField("balance_after")
    private BigDecimal balanceAfter;

    @TableField("operator_username")
    private String operatorUsername;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField(exist = false)
    private String fundName;
}
