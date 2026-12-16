package com.example.javacustom.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.annotation.IgnoreToken;
import com.example.javacustom.dto.ChangePasswordDto;
import com.example.javacustom.dto.StaffCarDto;
import com.example.javacustom.dto.StaffDto;
import com.example.javacustom.dto.StaffLoginDto;
import com.example.javacustom.dto.StaffLoginResponse;
import com.example.javacustom.dto.StaffPasswordDto;
import com.example.javacustom.dto.SysMenuTreeDto;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.service.StaffService;
import com.example.javacustom.support.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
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

import java.util.List;

/**
 * 员工账号接口。
 */
@RestController
@RequestMapping("/api/staff")
@RequiredArgsConstructor
@Tag(name = "员工账号管理", description = "员工账号增删改查、登录密码、APP 登录")
public class StaffController {

    private final StaffService staffService;

    /**
     * 分页查询员工账号。
     */
    @GetMapping("/page")
    public ApiResponse<IPage<SysStaff>> page(@RequestParam(defaultValue = "1") long current,
                                             @RequestParam(defaultValue = "10") long size,
                                             @RequestParam(required = false) String name,
                                             @RequestParam(required = false) String dept) {
        return ApiResponse.success(staffService.queryPage(current, size, name, dept));
    }

    /**
     * 根据 ID 查询员工。
     */
    @GetMapping("/{id}")
    public ApiResponse<SysStaff> getById(@PathVariable Long id) {
        return ApiResponse.success(staffService.findById(id));
    }

    /**
     * 新增员工。
     * <p>
     * 通过 {@code loginable} 控制是否可登录：
     * 1 表示可登录（username + password 必填）；0 表示不可登录（password 会被清空）。
     */
    @PostMapping
    public ApiResponse<SysStaff> create(@RequestBody StaffDto dto) {
        return ApiResponse.success("新增成功", staffService.addStaff(dto));
    }

    /**
     * 更新员工信息。
     */
    @PutMapping("/{id}")
    public ApiResponse<SysStaff> update(@PathVariable Long id, @RequestBody StaffDto dto) {
        return ApiResponse.success("更新成功", staffService.updateStaff(id, dto));
    }

    /**
     * 删除员工。
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        staffService.removeStaff(id);
        return ApiResponse.success("删除成功", null);
    }

    /**
     * 已有员工设置/修改登录密码，设置成功后变为可登录。
     */
    @Operation(summary = "设置/重置登录密码", description = "已有员工可通过此接口设置用户名和密码，变为可登录状态")
    @PostMapping("/{id}/password")
    public ApiResponse<SysStaff> setPassword(@PathVariable Long id, @RequestBody @Valid StaffPasswordDto dto) {
        return ApiResponse.success("密码设置成功", staffService.setPassword(id, dto));
    }

    /**
     * 员工 APP 登录。
     */
    @Operation(summary = "员工 APP 登录", description = "使用用户名+密码登录，返回 JWT token")
    @IgnoreToken
    @PostMapping("/login")
    public ApiResponse<StaffLoginResponse> login(@RequestBody @Valid StaffLoginDto dto) {
        return ApiResponse.success("登录成功", staffService.login(dto));
    }

    @Operation(summary = "查询职员导航菜单", description = "根据职员角色 menu 字段返回启用且可见的菜单")
    @GetMapping("/navigation")
    public ApiResponse<List<SysMenuTreeDto>> navigation(HttpServletRequest request) {
        return ApiResponse.success(staffService.getNavigationMenus(
                JwtInterceptor.getLoginUsername(request)));
    }

    /**
     * 员工退出登录（当前 token 立即失效）。
     */
    @Operation(summary = "员工退出登录", description = "使当前 token 立即失效")
    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        staffService.logout(JwtInterceptor.getLoginToken(request));
        return ApiResponse.success("退出成功", null);
    }

    /**
     * 员工修改本人密码（修改成功后所有会话下线，需重新登录）。
     */
    @Operation(summary = "员工修改本人密码", description = "校验原密码后修改，成功后强制所有已登录会话下线")
    @PostMapping("/password")
    public ApiResponse<Void> changePassword(HttpServletRequest request, @RequestBody @Valid ChangePasswordDto dto) {
        staffService.changePassword(JwtInterceptor.getLoginUsername(request), dto);
        return ApiResponse.success("密码修改成功，请重新登录", null);
    }

    /**
     * 查询本人信息（含车牌号）。
     */
    @Operation(summary = "查询本人信息", description = "员工 APP 查询本人资料，含当前车牌号")
    @GetMapping("/me")
    public ApiResponse<SysStaff> me(HttpServletRequest request) {
        return ApiResponse.success(staffService.findByUsername(JwtInterceptor.getLoginUsername(request)));
    }

    /**
     * 维护本人车牌号：新增、修改、删除都走这一个接口，传空即删除。
     */
    @Operation(summary = "维护本人车牌号",
            description = "员工可自行新增/修改/删除本人车牌号，用于车辆进出；car 传空字符串表示删除车牌")
    @PutMapping("/me/car")
    public ApiResponse<SysStaff> updateMyCar(HttpServletRequest request, @RequestBody StaffCarDto dto) {
        return ApiResponse.success("车牌号已更新",
                staffService.updateMyCar(JwtInterceptor.getLoginUsername(request), dto));
    }
}
