package com.example.javacustom.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 商品新增 / 编辑请求。
 */
@Data
public class ProductDto {

    @NotBlank(message = "SKU 不能为空")
    @Size(max = 120, message = "SKU 不能超过 120 个字符")
    private String sku;

    @NotBlank(message = "商品名不能为空")
    @Size(max = 200, message = "商品名不能超过 200 个字符")
    private String name;

    @Size(max = 500, message = "主图地址不能超过 500 个字符")
    private String mainImage;

    @Size(max = 500, message = "前台链接不能超过 500 个字符")
    private String frontUrl;

    @Size(max = 500, message = "后台链接不能超过 500 个字符")
    private String backUrl;

    /** 绑定的库存记录 ID，可为空 */
    private Long inventoryId;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;
}
