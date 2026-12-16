package com.example.javacustom.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 虚拟订阅物新增/更新请求。
 */
@Data
public class PropertySubscriptionDto {

    @NotBlank
    @Size(max = 150)
    private String name;

    @Size(max = 1000)
    private String url;

    @DecimalMin("0.00")
    @Digits(integer = 16, fraction = 2)
    private BigDecimal price;

    @DecimalMin("0.00")
    @Digits(integer = 16, fraction = 2)
    private BigDecimal usageAmount;

    @DecimalMin("0.00")
    @Digits(integer = 16, fraction = 2)
    private BigDecimal totalAmount;

    private LocalDate startDate;

    private LocalDate endDate;

    @Size(max = 500)
    private String remark;
}
