package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 资产购入、编辑及生命周期操作记录。
 */
@Data
@TableName("property_asset_log")
public class PropertyAssetLog {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("asset_id")
    private Long assetId;

    @TableField("action")
    private String action;

    @TableField("amount")
    private BigDecimal amount;

    @TableField("value_before")
    private BigDecimal valueBefore;

    @TableField("value_after")
    private BigDecimal valueAfter;

    @TableField("status_before")
    private String statusBefore;

    @TableField("status_after")
    private String statusAfter;

    @TableField("operator_username")
    private String operatorUsername;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField(exist = false)
    private String assetName;

    @TableField(exist = false)
    private String category;
}
