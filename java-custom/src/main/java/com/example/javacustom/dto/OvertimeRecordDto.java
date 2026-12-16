package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 加班记录 DTO（新增/更新用）。
 * <p>
 * 加班时长由服务端依据起止时间计算，无需提交。
 */
@Data
@Schema(description = "加班记录信息")
public class OvertimeRecordDto {

    @Schema(description = "职员 ID（管理员录入时必填；职员提交时以登录人为准，忽略该字段）")
    private Long staffId;

    @Schema(description = "加班日期", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "加班日期不能为空")
    private LocalDate workDate;

    @Schema(description = "加班开始时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "加班开始时间不能为空")
    private LocalDateTime startTime;

    @Schema(description = "加班结束时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "加班结束时间不能为空")
    private LocalDateTime endTime;

    @Schema(description = "加班事由")
    private String reason;
}
