package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import com.example.javacustom.dto.RoleDto;
import com.example.javacustom.dto.RoleMenuTreeDto;
import com.example.javacustom.entity.SysMenu;
import com.example.javacustom.entity.SysAdmin;
import com.example.javacustom.entity.SysRole;
import com.example.javacustom.mapper.SysAdminMapper;
import com.example.javacustom.mapper.SysRoleMapper;
import com.example.javacustom.service.SysMenuService;
import com.example.javacustom.service.SysRoleService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 角色 Service 实现。
 */
@Service
@RequiredArgsConstructor
public class SysRoleServiceImpl extends ServiceImpl<SysRoleMapper, SysRole> implements SysRoleService {

    private final SysMenuService sysMenuService;

    private final SysAdminMapper sysAdminMapper;

    @Override
    public IPage<SysRole> queryPage(long current, long size, String name) {
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<SysRole>()
                .like(StringUtils.hasText(name), SysRole::getName, name)
                .orderByDesc(SysRole::getId);
        return page(new Page<>(current, size), wrapper);
    }

    @Override
    public SysRole findById(Integer id) {
        SysRole role = getById(id);
        if (role == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "角色不存在");
        }
        return role;
    }

    @Override
    public SysRole addRole(RoleDto roleDto) {
        SysRole role = new SysRole();
        role.setName(roleDto.getName());
        role.setMenu(toMenuJson(roleDto));
        save(role);
        return role;
    }

    @Override
    public void updateRole(Integer id, RoleDto roleDto) {
        SysRole role = new SysRole();
        role.setId(id);
        role.setName(roleDto.getName());
        role.setMenu(toMenuJson(roleDto));
        if (!updateById(role)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "角色不存在");
        }
    }

    @Override
    public void removeRole(Integer id) {
        long assignedAdminCount = sysAdminMapper.selectCount(new LambdaQueryWrapper<SysAdmin>()
                .eq(SysAdmin::getRole, id));
        if (assignedAdminCount > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "仍有管理员使用该角色，不能删除");
        }
        if (!removeById(id)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "角色不存在");
        }
    }

    @Override
    public RoleMenuTreeDto getMenuTree(Integer id) {
        SysRole role = findById(id);
        List<Long> checkedMenuIds = filterExistingMenuIds(parseMenuIds(role.getMenu()));
        return new RoleMenuTreeDto(sysMenuService.getTree(), checkedMenuIds);
    }

    @Override
    public void updateMenuIds(Integer id, List<Long> menuIds) {
        SysRole role = findById(id);
        role.setMenu(JSON.toJSONString(validateMenuIds(menuIds)));
        if (!updateById(role)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "角色不存在");
        }
    }

    @Override
    public List<Long> getMenuIds(Integer id) {
        if (id == null) {
            return List.of();
        }
        return filterExistingMenuIds(parseMenuIds(findById(id).getMenu()));
    }

    private String toMenuJson(RoleDto roleDto) {
        if (roleDto.getMenuIds() != null) {
            return JSON.toJSONString(validateMenuIds(roleDto.getMenuIds()));
        }
        if (!StringUtils.hasText(roleDto.getMenu())) {
            return roleDto.getMenu();
        }
        try {
            return JSON.toJSONString(validateMenuIds(JSON.parseArray(roleDto.getMenu(), Long.class)));
        } catch (JSONException | BusinessException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "menu 必须是有效的菜单 ID JSON 数组");
        }
    }

    private List<Long> parseMenuIds(String menuJson) {
        if (!StringUtils.hasText(menuJson)) {
            return List.of();
        }
        try {
            List<Long> menuIds = JSON.parseArray(menuJson, Long.class);
            if (menuIds == null) {
                return List.of();
            }
            Set<Long> uniqueIds = new LinkedHashSet<>();
            for (Long menuId : menuIds) {
                if (menuId == null || menuId <= 0) {
                    throw new BusinessException(ApiResponse.CODE_ERROR, "角色菜单配置包含无效菜单 ID");
                }
                uniqueIds.add(menuId);
            }
            return new ArrayList<>(uniqueIds);
        } catch (JSONException e) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "角色菜单配置格式无效，请重新保存菜单权限");
        }
    }

    private List<Long> filterExistingMenuIds(List<Long> menuIds) {
        if (menuIds.isEmpty()) {
            return List.of();
        }
        Set<Long> existingIds = new LinkedHashSet<>();
        for (SysMenu menu : sysMenuService.listByIds(menuIds)) {
            existingIds.add(menu.getId());
        }
        return menuIds.stream().filter(existingIds::contains).toList();
    }

    private List<Long> validateMenuIds(List<Long> menuIds) {
        if (menuIds == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "菜单 ID 列表不能为空");
        }
        Set<Long> uniqueIds = new LinkedHashSet<>();
        for (Long menuId : menuIds) {
            if (menuId == null || menuId <= 0) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "菜单 ID 必须为正整数");
            }
            uniqueIds.add(menuId);
        }
        if (uniqueIds.isEmpty()) {
            return List.of();
        }

        List<SysMenu> existingMenus = sysMenuService.listByIds(uniqueIds);
        if (existingMenus.size() != uniqueIds.size()) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "菜单 ID 列表包含不存在的菜单");
        }
        return new ArrayList<>(uniqueIds);
    }
}
