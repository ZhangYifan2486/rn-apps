package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 库存记录：包含 SKU、商品名、规格、颜色、大小、仓库信息与库存数量。
 */
@Data
@TableName("biz_inventory")
public class BizInventory {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String sku;

    private String productName;

    private String spec;

    private String color;

    private String size;

    /** 仓库名称 */
    private String warehouse;

    /** 库位 / 货架位置 */
    private String warehouseLocation;

    /** 仓管员 */
    private String warehouseKeeper;

    private Integer quantity;

    private String remark;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
