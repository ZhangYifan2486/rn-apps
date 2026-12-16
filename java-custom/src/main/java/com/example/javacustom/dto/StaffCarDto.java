package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 员工维护本人车牌号的请求 DTO。
 * <p>
 * 员工可自行新增、修改、删除本人车牌号，用于车辆进出厂区。
 */
@Data
@Schema(description = "员工本人车牌号")
public class StaffCarDto {

    /**
     * 车牌号：填写表示新增/修改，传空字符串或 null 表示删除当前车牌。
     */
    @Schema(description = "车牌号：填写=新增/修改，传空=删除当前车牌")
    private String car;
}
