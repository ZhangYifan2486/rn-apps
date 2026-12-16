package com.example.javacustom.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 资产新增/更新请求。
 */
@Data
public class PropertyAssetDto {

    private Long parentId;

    @NotBlank
    @Size(max = 128)
    private String name;

    @Size(max = 100)
    private String category;

    @Size(max = 500)
    private String icon;

    @NotNull
    @DecimalMin("0.00")
    @Digits(integer = 16, fraction = 2)
    private BigDecimal estimatedValue;

    @DecimalMin("0.00")
    @Digits(integer = 16, fraction = 2)
    private BigDecimal purchasePrice;

    private LocalDateTime purchaseDate;

    private Long managerStaffId;

    private Long ownerStaffId;

    @Size(max = 500)
    private String remark;
}
