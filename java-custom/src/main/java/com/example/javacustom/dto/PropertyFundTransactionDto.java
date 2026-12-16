package com.example.javacustom.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 资金增加或扣减请求。
 */
@Data
public class PropertyFundTransactionDto {

    @NotBlank
    @Pattern(regexp = "INCREASE|DECREASE")
    private String action;

    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 16, fraction = 2)
    private BigDecimal amount;

    private Long categoryId;

    @Size(max = 100)
    private String category;

    private Long responsibleStaffId;

    @Size(max = 2000)
    @Pattern(regexp = "(?i)^(https?://\\S+|/public/\\S*)?$",
            message = "凭证图片请填写 http(s) 或 /public/ 开头的图片链接")
    private String proofImageUrl;

    @Size(max = 255)
    private String location;

    private LocalDateTime occurredAt;

    @Size(max = 255)
    private String recipient;

    @Size(max = 500)
    private String remark;
}
