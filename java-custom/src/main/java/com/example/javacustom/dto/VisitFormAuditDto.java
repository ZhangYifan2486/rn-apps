package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 访客申请单审批 DTO。
 */
@Data
@Schema(description = "访客申请单审批")
public class VisitFormAuditDto {

    @Schema(description = "审批状态：已通过/已拒绝，必填", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "审批状态不能为空")
    private String status;
}
