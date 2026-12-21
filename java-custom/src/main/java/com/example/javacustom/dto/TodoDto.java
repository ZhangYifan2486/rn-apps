package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 待办新增/更新 DTO。
 */
@Data
@Schema(description = "待办信息")
public class TodoDto {

    @Schema(description = "待办标题", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "待办标题不能为空")
    @Size(max = 200, message = "待办标题不能超过 200 个字符")
    private String title;

    @Schema(description = "待办详情/描述")
    @Size(max = 5000, message = "待办描述不能超过 5000 个字符")
    private String description;

    @Schema(description = "状态：CREATED 已创建（新增时默认）/ PROCESSING 办理中 / COMPLETED 已完结")
    private String status;

    @Schema(description = "重复周期：ONCE 一次性（新增默认），WEEKLY 每周，MONTHLY 每月。更新省略时保留原周期，周期日期由服务器生成")
    private String repeatType;

    @Schema(description = "分类（取自字典 todo_category 数组项）")
    @Size(max = 100, message = "待办分类不能超过 100 个字符")
    private String category;

    @Schema(description = "图片地址：上传返回的 /public/todo-images/... 或外部 http(s) 链接")
    @Size(max = 500, message = "图片地址不能超过 500 个字符")
    private String imageUrl;

    @Schema(description = "开始日期（yyyy-MM-dd）")
    private LocalDate startDate;

    @Schema(description = "结束日期（yyyy-MM-dd）")
    private LocalDate endDate;

    @Schema(description = "可选绑定的项目事务 ID，不绑定传 null")
    private Long taskId;
}
