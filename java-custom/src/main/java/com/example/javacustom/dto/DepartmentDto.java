package com.example.javacustom.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 部门新增/更新请求。
 */
@Data
public class DepartmentDto {

    @NotBlank
    @Size(max = 100)
    private String name;

    @Size(max = 100)
    private String leader;

    @Size(max = 32)
    private String phone;

    @Size(max = 500)
    private String description;

    private Boolean status = true;

    @PositiveOrZero
    private Integer sortOrder = 0;
}
