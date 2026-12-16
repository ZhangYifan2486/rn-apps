package com.example.javacustom.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.util.List;

/**
 * 更新角色菜单权限请求。
 */
@Data
public class RoleMenuUpdateDto {

    @NotNull
    private List<@NotNull @Positive Long> menuIds;
}
