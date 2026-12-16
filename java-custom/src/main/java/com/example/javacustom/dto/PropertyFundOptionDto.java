package com.example.javacustom.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 财产流水筛选用的资金账户选项。
 */
@Data
@AllArgsConstructor
public class PropertyFundOptionDto {

    private Long id;

    private String name;
}
