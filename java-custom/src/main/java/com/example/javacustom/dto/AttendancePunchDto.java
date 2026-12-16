package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 员工打卡 DTO（上下班打卡共用，打卡位置经纬度非必填）。
 * <p>
 * 每日第一次打卡视为上班打卡并新建当日考勤记录；
 * 当日已有记录时再次打卡视为下班打卡，更新下班时间。
 */
@Data
@Schema(description = "员工打卡信息")
public class AttendancePunchDto {

    @Schema(description = "打卡经度（WGS84），非必填")
    @DecimalMin(value = "-180", message = "经度取值范围为 -180 ~ 180")
    @DecimalMax(value = "180", message = "经度取值范围为 -180 ~ 180")
    private BigDecimal longitude;

    @Schema(description = "打卡纬度（WGS84），非必填")
    @DecimalMin(value = "-90", message = "纬度取值范围为 -90 ~ 90")
    @DecimalMax(value = "90", message = "纬度取值范围为 -90 ~ 90")
    private BigDecimal latitude;

    @Schema(description = "职员 ID（仅管理员代打卡时需指定；职员打卡时以登录人为准，忽略该字段）")
    private Long staffId;
}
