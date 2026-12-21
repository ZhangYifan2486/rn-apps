package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 资金账户实体。
 */
@Data
@TableName("property_fund")
public class PropertyFund {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("name")
    private String name;

    @TableField("account_name")
    private String accountName;

    @TableField("account_number")
    private String accountNumber;

    @TableField("icon")
    private String icon;

    @TableField("balance")
    private BigDecimal balance;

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
}
