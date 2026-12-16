package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 访客信息 DTO，用于小程序端完善信息或后台更新。
 * <p>
 * 注意：车牌号刻意不在这里。访客不能自行维护车牌，车牌只能通过访客单（VisitForm）
 * 提交、经员工审批通过后写入访客档案，避免访客通过本接口直接给自己开通车辆进出权限。
 */
@Data
@Schema(description = "访客信息")
public class VisitorDto {

    @Schema(description = "微信小程序 openid，必填", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "openid 不能为空")
    private String openid;

    @Schema(description = "访客姓名")
    private String name;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "身份证号")
    private String idNumber;

    @Schema(description = "所属单位/公司")
    private String company;

    @Schema(description = "门岗/事由/被访部门")
    private String door;

    @Schema(description = "来访开始时间")
    private LocalDateTime startTime;

    @Schema(description = "来访结束时间")
    private LocalDateTime endTime;

    @Schema(description = "备注")
    private String remark;
}
