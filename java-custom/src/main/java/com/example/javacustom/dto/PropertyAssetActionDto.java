package com.example.javacustom.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 资产消耗/归档操作请求。
 */
@Data
public class PropertyAssetActionDto {

    @Size(max = 500)
    private String remark;
}
