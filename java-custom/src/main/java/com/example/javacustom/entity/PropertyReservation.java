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
 * 预定物品跟踪实体。
 */
@Data
@TableName("property_reservation")
public class PropertyReservation {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("name")
    private String name;

    @TableField("image_url")
    private String imageUrl;

    @TableField("customer")
    private String customer;

    @TableField("contact")
    private String contact;

    @TableField("status")
    private String status;

    @TableField("total_amount")
    private BigDecimal totalAmount;

    @TableField("deposit_amount")
    private BigDecimal depositAmount;

    @TableField("start_date")
    private LocalDate startDate;

    @TableField("expected_date")
    private LocalDate expectedDate;

    @TableField("owner_staff_id")
    private Long ownerStaffId;

    @TableField("description")
    private String description;

    @TableField("remark")
    private String remark;

    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("created_by")
    private String createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
