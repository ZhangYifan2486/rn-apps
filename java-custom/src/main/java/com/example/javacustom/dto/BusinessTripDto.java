package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/**
 * 出差记录 DTO（新增/更新用）。
 */
@Data
@Schema(description = "出差记录信息")
public class BusinessTripDto {

    @Schema(description = "职员 ID（管理员录入时必填；职员提交时以登录人为准，忽略该字段）")
    private Long staffId;

    @Schema(description = "出差目的地", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "出差目的地不能为空")
    private String destination;

    @Schema(description = "出差开始日期", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "出差开始日期不能为空")
    private LocalDate startDate;

    @Schema(description = "出差结束日期", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "出差结束日期不能为空")
    private LocalDate endDate;

    @Schema(description = "出差事由")
    private String reason;
}
