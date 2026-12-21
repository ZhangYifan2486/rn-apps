package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 资产实体，支持树形父子关系。
 */
@Data
@TableName("property_asset")
public class PropertyAsset {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("parent_id")
    private Long parentId;

    @TableField("name")
    private String name;

    @TableField("category")
    private String category;

    @TableField("icon")
    private String icon;

    @TableField("estimated_value")
    private BigDecimal estimatedValue;

    @TableField("purchase_price")
    private BigDecimal purchasePrice;

    @TableField("purchase_date")
    private LocalDateTime purchaseDate;

    @TableField("manager_staff_id")
    private Long managerStaffId;

    @TableField("owner_staff_id")
    private Long ownerStaffId;

    @TableField("remark")
    private String remark;

    @TableField("status")
    private String status;

    @TableField("created_by")
    private String createdBy;

    @TableField("creator_type")
    private String creatorType;

    @TableField("creator_staff_id")
    private Long creatorStaffId;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @TableField(exist = false)
    private List<PropertyAsset> children = new ArrayList<>();
}
