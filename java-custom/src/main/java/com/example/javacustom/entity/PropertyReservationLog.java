package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 预定物品操作记录。
 */
@Data
@TableName("property_reservation_log")
public class PropertyReservationLog {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("reservation_id")
    private Long reservationId;

    @TableField("action")
    private String action;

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
    private String reservationName;
}
