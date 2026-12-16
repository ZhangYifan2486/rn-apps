package com.example.javacustom.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 资金账户新增/更新请求。
 */
@Data
public class PropertyFundDto {

    @NotBlank
    @Size(max = 128)
    private String name;

    @Size(max = 128)
    private String accountName;

    @Size(max = 128)
    private String accountNumber;

    @Size(max = 500)
    private String icon;

    private Long managerStaffId;

    private Long ownerStaffId;

    @Size(max = 500)
    private String remark;
}
