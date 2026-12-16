package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * NFC 设备校验请求 DTO（读取终端调用）。
 */
@Data
@Schema(description = "NFC 设备校验请求（读取终端调用）")
public class NfcVerifyDto {

    @Schema(description = "设备序列号 SN，必填", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "设备序列号不能为空")
    private String sn;

    @Schema(description = "读取终端 MAC（可选，用于记录最后连接）")
    private String mac;

    @Schema(description = "终端读取时间（可选，原样记录到 last_read）")
    private String readTime;
}
