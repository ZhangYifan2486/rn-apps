package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 访客申请单创建 DTO。
 */
@Data
@Schema(description = "访客申请单创建")
public class VisitFormCreateDto {

    @NotBlank(message = "请填写姓名")
    @jakarta.validation.constraints.Size(max = 50)
    private String name;

    @Schema(description = "来访事由/目的")
    private String doWhat;

    @Schema(description = "来访开始时间")
    private LocalDateTime startTime;

    @Schema(description = "来访结束时间")
    private LocalDateTime endTime;

    @Schema(description = "来访人单位/公司")
    private String fromCompany;

    @Schema(description = "是否携带电脑：0=否，1=是")
    private String haveComputer;

    @Schema(description = "车辆信息/车牌号")
    private String car;

    @Schema(description = "工作地点/办公区域")
    private String workLocation;

    @Schema(description = "被访员工id", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "被访员工不能为空")
    private String visitEmployer;

    @Schema(description = "访客手机号", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "手机号不能为空")
    @jakarta.validation.constraints.Pattern(regexp = "1[3-9][0-9]{9}", message = "手机号格式不正确")
    private String phone;

    @Schema(description = "访客身份证号", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "身份证号不能为空")
    private String idNumber;
}
