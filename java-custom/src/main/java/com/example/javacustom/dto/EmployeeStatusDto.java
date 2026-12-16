package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 员工状态 DTO（员工状态菜单展示行）。
 * <p>
 * 状态值见 {@link com.example.javacustom.support.EmployeeAttendanceStatus}。
 */
@Data
@Schema(description = "员工当日状态")
public class EmployeeStatusDto {

    @Schema(description = "职员 ID")
    private Long staffId;

    @Schema(description = "职员姓名")
    private String staffName;

    @Schema(description = "所属部门")
    private String dept;

    @Schema(description = "状态日期")
    private LocalDate date;

    @Schema(description = "状态：准点、迟到、请假、早退、下班、未退")
    private String status;

    @Schema(description = "上班打卡时间")
    private LocalDateTime checkIn;

    @Schema(description = "下班打卡时间")
    private LocalDateTime checkOut;

    @Schema(description = "状态说明（如请假类型、未打卡默认迟到等）")
    private String detail;
}
