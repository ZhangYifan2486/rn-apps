package com.example.javacustom.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 资金分类新增/更新请求。
 */
@Data
public class PropertyFundCategoryDto {

    @NotBlank
    @Size(max = 100)
    private String name;

    @Size(max = 255)
    private String description;

    @Min(0)
    private Integer sortOrder = 0;

    @Pattern(regexp = "ACTIVE|INACTIVE")
    private String status = "ACTIVE";
}
