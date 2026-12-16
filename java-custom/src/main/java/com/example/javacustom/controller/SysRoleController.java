package com.example.javacustom.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.RoleDto;
import com.example.javacustom.dto.RoleMenuTreeDto;
import com.example.javacustom.dto.RoleMenuUpdateDto;
import com.example.javacustom.entity.SysRole;
import com.example.javacustom.service.SysRoleService;
import com.example.javacustom.support.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 角色接口。
 */
@RestController
@RequestMapping("/api/role")
@RequiredArgsConstructor
@Tag(name = "角色管理", description = "角色增删改查与菜单授权")
public class SysRoleController {

    private final SysRoleService sysRoleService;

    /**
     * 分页查询角色。
     */
    @GetMapping("/page")
    public ApiResponse<IPage<SysRole>> page(@RequestParam(defaultValue = "1") long current,
                                            @RequestParam(defaultValue = "10") long size,
                                            @RequestParam(required = false) String name) {
        return ApiResponse.success(sysRoleService.queryPage(current, size, name));
    }

    /**
     * 根据 ID 查询角色。
     */
    @GetMapping("/{id}")
    public ApiResponse<SysRole> getById(@PathVariable Integer id) {
        return ApiResponse.success(sysRoleService.findById(id));
    }

    /**
     * 查询角色菜单树及已选权限，供树形菜单编辑器使用。
     */
    @GetMapping("/{id}/menu-tree")
    public ApiResponse<RoleMenuTreeDto> menuTree(@PathVariable Integer id) {
        return ApiResponse.success(sysRoleService.getMenuTree(id));
    }

    /**
     * 新增角色。
     */
    @PostMapping
    public ApiResponse<SysRole> create(@RequestBody @Valid RoleDto roleDto) {
        return ApiResponse.success("新增成功", sysRoleService.addRole(roleDto));
    }

    /**
     * 更新角色。
     */
    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable Integer id, @RequestBody @Valid RoleDto roleDto) {
        sysRoleService.updateRole(id, roleDto);
        return ApiResponse.success("更新成功", null);
    }

    /**
     * 保存角色菜单勾选结果。
     */
    @PutMapping("/{id}/menus")
    public ApiResponse<Void> updateMenus(@PathVariable Integer id,
                                         @RequestBody @Valid RoleMenuUpdateDto menuUpdateDto) {
        sysRoleService.updateMenuIds(id, menuUpdateDto.getMenuIds());
        return ApiResponse.success("菜单权限更新成功", null);
    }

    /**
     * 删除角色。
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Integer id) {
        sysRoleService.removeRole(id);
        return ApiResponse.success("删除成功", null);
    }
}
