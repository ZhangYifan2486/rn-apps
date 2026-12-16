package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商品记录：SKU、主图、商品名、前后台链接以及绑定的库存记录。
 */
@Data
@TableName("biz_product")
public class BizProduct {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String sku;

    private String name;

    /** 商品主图地址或 /public/product-images/... 路径 */
    private String mainImage;

    private String frontUrl;

    private String backUrl;

    /** 绑定的库存记录 ID */
    private Long inventoryId;

    private String remark;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    // ==================== 关联库存展示字段 ====================

    @TableField(exist = false)
    private String inventorySku;

    @TableField(exist = false)
    private String inventoryProductName;

    @TableField(exist = false)
    private String inventorySpec;

    @TableField(exist = false)
    private String inventoryColor;

    @TableField(exist = false)
    private String inventorySize;

    @TableField(exist = false)
    private String inventoryWarehouse;

    @TableField(exist = false)
    private String inventoryWarehouseLocation;

    @TableField(exist = false)
    private Integer inventoryQuantity;
}
