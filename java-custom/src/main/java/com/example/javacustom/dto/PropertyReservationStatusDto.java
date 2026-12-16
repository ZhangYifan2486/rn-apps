package com.example.javacustom.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 预定物品状态流转请求。
 */
@Data
public class PropertyReservationStatusDto {

    @NotBlank
    @Size(max = 32)
    private String status;

    @Size(max = 500)
    private String remark;
}
