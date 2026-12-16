package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 考勤记录 DTO（新增/更新用）。
 */
@Data
@Schema(description = "考勤记录信息")
public class AttendanceRecordDto {

    @Schema(description = "职员 ID（管理员补录时必填；职员提交时以登录人为准，忽略该字段）")
    private Long staffId;

    @Schema(description = "考勤日期", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "考勤日期不能为空")
    private LocalDate workDate;

    @Schema(description = "上班打卡时间")
    private LocalDateTime checkIn;

    @Schema(description = "下班打卡时间")
    private LocalDateTime checkOut;

    @Schema(description = "备注（补卡原因等）")
    private String remark;
}
