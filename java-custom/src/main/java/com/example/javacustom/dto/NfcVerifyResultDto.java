package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * NFC 设备校验结果 DTO。
 * <p>
 * 读取终端应根据 {@code allowed} 或 {@code resultCode} 决定是否执行门禁。
 */
@Data
@Schema(description = "NFC 设备校验结果")
public class NfcVerifyResultDto {

    @Schema(description = "是否放行：true=允许开门禁")
    private boolean allowed;

    @Schema(description = "校验结果码，见 NfcVerifyCode")
    private String resultCode;

    @Schema(description = "结果说明")
    private String message;

    @Schema(description = "设备 ID")
    private Long deviceId;

    @Schema(description = "设备序列号")
    private String sn;

    @Schema(description = "设备状态")
    private String status;

    @Schema(description = "员工 ID")
    private Long fromEmployer;

    @Schema(description = "访客 ID")
    private Long visitorId;

    @Schema(description = "命中的已通过来访申请单 ID；未命中时为 null")
    private Long visitFormId;

    @Schema(description = "持卡员工姓名 / 访客姓名，便于门岗核对")
    private String holderName;

    @Schema(description = "车牌号：持卡员工取员工档案车牌，访客取命中的来访申请单车牌；无车牌时为 null")
    private String car;

    @Schema(description = "有效期开始时间")
    private LocalDateTime startTime;

    @Schema(description = "有效期结束时间")
    private LocalDateTime endTime;

    @Schema(description = "剩余有效秒数；无有效期或已过期时为 0")
    private Long remainingSeconds;

    @Schema(description = "服务端当前时间")
    private LocalDateTime serverTime;
}
