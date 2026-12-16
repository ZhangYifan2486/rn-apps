package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 请假记录 DTO（新增/更新用）。
 */
@Data
@Schema(description = "请假记录信息")
public class LeaveRecordDto {

    @Schema(description = "职员 ID（管理员录入时必填；职员提交时以登录人为准，忽略该字段）")
    private Long staffId;

    @Schema(description = "请假类型：事假、病假、年假、调休、婚假、产假、其他", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "请假类型不能为空")
    private String leaveType;

    @Schema(description = "请假开始时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "请假开始时间不能为空")
    private LocalDateTime startTime;

    @Schema(description = "请假结束时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "请假结束时间不能为空")
    private LocalDateTime endTime;

    @Schema(description = "请假事由")
    private String reason;
}
