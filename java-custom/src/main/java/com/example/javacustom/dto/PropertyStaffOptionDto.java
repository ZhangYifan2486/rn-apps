package com.example.javacustom.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 财产管理人和所属人选择项，不返回职员敏感字段。
 */
@Data
@AllArgsConstructor
public class PropertyStaffOptionDto {

    private Long id;

    private String name;

    private String department;
}
