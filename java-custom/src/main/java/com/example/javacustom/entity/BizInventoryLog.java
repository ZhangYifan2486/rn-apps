package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 库存出入库流水（库存增减操作记录）。
 */
@Data
@TableName("biz_inventory_log")
public class BizInventoryLog {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long inventoryId;

    private String sku;

    private String productName;

    private String spec;

    private String color;

    private String size;

    private String warehouse;

    private String warehouseLocation;

    /** INCREASE 入库 / DECREASE 出库 */
    private String changeType;

    /** 本次变动数量（正数绝对值） */
    private Integer quantity;

    private Integer beforeQuantity;

    private Integer afterQuantity;

    private String operator;

    private String remark;

    private LocalDateTime createdAt;
}
