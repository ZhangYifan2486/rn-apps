package com.example.javacustom.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 预定物品新增/更新请求。
 */
@Data
public class PropertyReservationDto {

    @NotBlank
    @Size(max = 150)
    private String name;

    /** 图片链接：本地上传的 /public/images/... 或外部 http(s) 图片地址 */
    @Size(max = 1000)
    @Pattern(regexp = "(?i)^(https?://\\S+|/public/images/\\S*)?$",
            message = "图片地址请填写 http(s) 链接或上传图片")
    private String imageUrl;

    @Size(max = 100)
    private String customer;

    @Size(max = 64)
    private String contact;

    /** 仅新增时生效，默认 UNPUBLISHED */
    @Size(max = 32)
    private String status;

    @DecimalMin("0.00")
    @Digits(integer = 16, fraction = 2)
    private BigDecimal totalAmount;

    @DecimalMin("0.00")
    @Digits(integer = 16, fraction = 2)
    private BigDecimal depositAmount;

    private LocalDate startDate;

    private LocalDate expectedDate;

    private Long ownerStaffId;

    @Size(max = 1000)
    private String description;

    @Size(max = 1000)
    private String remark;

    private Integer sortOrder;
}
