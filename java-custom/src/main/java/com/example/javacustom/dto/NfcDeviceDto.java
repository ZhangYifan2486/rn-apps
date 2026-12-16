package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * NFC 设备信息 DTO（新增/更新/管理用）。
 */
@Data
@Schema(description = "NFC 设备信息")
public class NfcDeviceDto {

    @Schema(description = "设备序列号 SN")
    private String sn;

    @Schema(description = "设备 MAC 地址")
    private String mac;

    @Schema(description = "访客 ID")
    private Long visitorId;

    @Schema(description = "员工 ID（设备持有者/发放人）")
    private Long fromEmployer;

    @Schema(description = "设备状态")
    private String status;

    @Schema(description = "有效期开始时间")
    private LocalDateTime startTime;

    @Schema(description = "有效期结束时间")
    private LocalDateTime endTime;

    @Schema(description = "上次连接信息")
    private String lastConnect;

    @Schema(description = "上次读取信息")
    private String lastRead;
}
