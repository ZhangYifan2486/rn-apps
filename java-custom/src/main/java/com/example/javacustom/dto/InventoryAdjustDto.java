package com.example.javacustom.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 库存增减请求：delta 为正表示增加库存，为负表示扣减库存。
 */
@Data
public class InventoryAdjustDto {

    @NotNull(message = "调整数量不能为空")
    @Min(value = -1_000_000, message = "单次扣减数量不能超过 1000000")
    @Max(value = 1_000_000, message = "单次增加数量不能超过 1000000")
    private Integer delta;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;
}
