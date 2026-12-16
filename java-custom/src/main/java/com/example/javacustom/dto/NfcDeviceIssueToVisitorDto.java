package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 员工给访客发放 NFC 设备的请求 DTO。
 */
@Data
@Schema(description = "员工给访客发放 NFC 设备")
public class NfcDeviceIssueToVisitorDto {

    @Schema(description = "设备 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "设备 ID 不能为空")
    private Long deviceId;

    @Schema(description = "目标访客 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "访客 ID 不能为空")
    private Long visitorId;

    @Schema(description = "有效期开始时间")
    private LocalDateTime startTime;

    @Schema(description = "有效期结束时间")
    private LocalDateTime endTime;
}
