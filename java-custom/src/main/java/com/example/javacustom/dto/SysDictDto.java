package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 系统字典 DTO（新增/更新用）。
 */
@Data
@Schema(description = "系统字典信息")
public class SysDictDto {

    @Schema(description = "字典键（唯一，如 work_start_time）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "字典键不能为空")
    private String dictKey;

    @Schema(description = "字典值（文本，或 OBJECT/ARRAY 的 JSON 字符串，如 08:00、[\"A\",\"B\"]）",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "字典值不能为空")
    private String dictValue;

    @Schema(description = "字典值类型：TEXT 文本（默认）、OBJECT 对象（可嵌套一层对象）、ARRAY 数组")
    private String valueType;

    @Schema(description = "显示名称（如 上班时间）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "显示名称不能为空")
    private String label;

    @Schema(description = "备注说明")
    private String remark;
}
