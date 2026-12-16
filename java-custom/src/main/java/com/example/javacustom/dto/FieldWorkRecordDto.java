package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 外勤记录 DTO（新增/更新用）。
 */
@Data
@Schema(description = "外勤记录信息")
public class FieldWorkRecordDto {

    @Schema(description = "职员 ID（管理员录入时必填；职员提交时以登录人为准，忽略该字段）")
    private Long staffId;

    @Schema(description = "外勤日期", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "外勤日期不能为空")
    private LocalDate workDate;

    @Schema(description = "外勤地点", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "外勤地点不能为空")
    private String location;

    @Schema(description = "外勤开始时间")
    private LocalDateTime startTime;

    @Schema(description = "外勤结束时间")
    private LocalDateTime endTime;

    @Schema(description = "外勤事由")
    private String reason;
}
