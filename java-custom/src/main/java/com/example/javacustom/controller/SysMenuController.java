package com.example.javacustom.controller;

import com.example.javacustom.dto.SysMenuDto;
import com.example.javacustom.dto.SysMenuTreeDto;
import com.example.javacustom.entity.SysMenu;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.service.SysAdminService;
import com.example.javacustom.service.SysMenuService;
import com.example.javacustom.support.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 后台菜单接口。
 */
@RestController
@RequestMapping("/api/menu")
@RequiredArgsConstructor
@Tag(name = "菜单管理", description = "后台菜单树查询及增删改查")
public class SysMenuController {

    private final SysMenuService sysMenuService;

    private final SysAdminService sysAdminService;

    @Operation(summary = "查询菜单管理树", description = "返回全部菜单，包含禁用和隐藏节点")
    @GetMapping("/tree")
    public ApiResponse<List<SysMenuTreeDto>> tree() {
        return ApiResponse.success(sysMenuService.getTree());
    }

    @Operation(summary = "查询当前角色导航菜单", description = "只返回当前角色已授权、启用且可见的菜单树")
    @GetMapping("/navigation")
    public ApiResponse<List<SysMenuTreeDto>> navigationTree(HttpServletRequest request) {
        return ApiResponse.success(sysAdminService.getNavigationMenus(
                JwtInterceptor.getLoginUsername(request)));
    }

    @Operation(summary = "查询菜单详情")
    @GetMapping("/{id}")
    public ApiResponse<SysMenu> getById(@PathVariable Long id) {
        return ApiResponse.success(sysMenuService.findById(id));
    }

    @Operation(summary = "新增菜单")
    @PostMapping
    public ApiResponse<SysMenu> create(@RequestBody @Valid SysMenuDto menuDto) {
        return ApiResponse.success("新增成功", sysMenuService.addMenu(menuDto));
    }

    @Operation(summary = "更新菜单")
    @PutMapping("/{id}")
    public ApiResponse<SysMenu> update(@PathVariable Long id, @RequestBody @Valid SysMenuDto menuDto) {
        return ApiResponse.success("更新成功", sysMenuService.updateMenu(id, menuDto));
    }

    @Operation(summary = "删除菜单", description = "有子菜单时需先删除子菜单")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        sysMenuService.removeMenu(id);
        return ApiResponse.success("删除成功", null);
    }
}
