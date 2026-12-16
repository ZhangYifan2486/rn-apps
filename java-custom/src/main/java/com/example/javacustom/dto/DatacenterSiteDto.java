package com.example.javacustom.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class DatacenterSiteDto {

    @NotBlank
    @Size(max = 120)
    private String name;

    @Size(max = 255)
    private String address;

    @DecimalMin(value = "-180.00", message = "经度必须在 -180 到 180 之间")
    @DecimalMax(value = "180.00", message = "经度必须在 -180 到 180 之间")
    @Digits(integer = 3, fraction = 6, message = "经度最多保留六位小数")
    private BigDecimal longitude;

    @DecimalMin(value = "-90.00", message = "纬度必须在 -90 到 90 之间")
    @DecimalMax(value = "90.00", message = "纬度必须在 -90 到 90 之间")
    @Digits(integer = 2, fraction = 6, message = "纬度最多保留六位小数")
    private BigDecimal latitude;

    @Size(max = 500)
    private String description;
}
