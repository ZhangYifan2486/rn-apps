package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 报销记录 DTO（新增/更新用）。
 */
@Data
@Schema(description = "报销记录信息")
public class ReimbursementRecordDto {

    @Schema(description = "职员 ID（管理员录入时必填；职员提交时以登录人为准，忽略该字段）")
    private Long staffId;

    @Schema(description = "报销分类：差旅、办公、招待、交通、其他")
    private String category;

    @Schema(description = "报销金额", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "报销金额不能为空")
    @DecimalMin(value = "0", message = "报销金额不能为负数")
    private BigDecimal amount;

    @Schema(description = "费用发生日期", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "费用发生日期不能为空")
    private LocalDate occurredDate;

    @Schema(description = "报销事由/费用说明")
    private String reason;
}
