package com.example.javacustom.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 库存新增 / 编辑请求。
 */
@Data
public class InventoryDto {

    @NotBlank(message = "SKU 不能为空")
    @Size(max = 120, message = "SKU 不能超过 120 个字符")
    private String sku;

    @NotBlank(message = "商品名不能为空")
    @Size(max = 200, message = "商品名不能超过 200 个字符")
    private String productName;

    @Size(max = 100, message = "规格不能超过 100 个字符")
    private String spec;

    @Size(max = 60, message = "颜色不能超过 60 个字符")
    private String color;

    @Size(max = 60, message = "大小不能超过 60 个字符")
    private String size;

    @NotBlank(message = "仓库名称不能为空")
    @Size(max = 120, message = "仓库名称不能超过 120 个字符")
    private String warehouse;

    @Size(max = 120, message = "库位不能超过 120 个字符")
    private String warehouseLocation;

    @Size(max = 100, message = "仓管员不能超过 100 个字符")
    private String warehouseKeeper;

    @NotNull(message = "库存数量不能为空")
    @Min(value = 0, message = "库存数量不能小于 0")
    @Max(value = 100_000_000, message = "库存数量过大")
    private Integer quantity;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;
}
