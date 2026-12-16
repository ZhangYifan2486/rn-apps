package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 保安给员工发放 NFC 设备的请求 DTO。
 */
@Data
@Schema(description = "保安给员工发放 NFC 设备")
public class NfcDeviceIssueToStaffDto {

    @Schema(description = "目标员工 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "员工 ID 不能为空")
    private Long staffId;

    @Schema(description = "设备序列号 SN，必填", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "设备序列号不能为空")
    private String sn;

    @Schema(description = "设备 MAC 地址")
    private String mac;

    @Schema(description = "有效期开始时间")
    private LocalDateTime startTime;

    @Schema(description = "有效期结束时间")
    private LocalDateTime endTime;
}
