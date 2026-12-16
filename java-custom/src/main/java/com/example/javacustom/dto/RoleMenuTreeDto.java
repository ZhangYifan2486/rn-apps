package com.example.javacustom.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 角色菜单树及当前角色已选菜单 ID。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoleMenuTreeDto {

    private List<SysMenuTreeDto> menuTree;
    private List<Long> checkedMenuIds;
}
