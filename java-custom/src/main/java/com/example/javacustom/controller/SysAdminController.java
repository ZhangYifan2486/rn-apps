package com.example.javacustom.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.annotation.IgnoreToken;
import com.example.javacustom.dto.AdminDto;
import com.example.javacustom.dto.ChangePasswordDto;
import com.example.javacustom.dto.LoginDto;
import com.example.javacustom.dto.LoginResponse;
import com.example.javacustom.entity.SysAdmin;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.service.SysAdminService;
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

/**
 * 管理员账户接口。
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "管理员管理", description = "管理员登录与增删改查")
public class SysAdminController {

    private final SysAdminService sysAdminService;

    /**
     * 分页查询管理员。
     */
    @GetMapping("/page")
    public ApiResponse<IPage<SysAdmin>> page(@RequestParam(defaultValue = "1") long current,
                                             @RequestParam(defaultValue = "10") long size,
                                             @RequestParam(required = false) String username,
                                             @RequestParam(required = false) String role) {
        return ApiResponse.success(sysAdminService.queryPage(current, size, username, role));
    }

    /**
     * 根据 ID 查询管理员。
     */
    @GetMapping("/{id}")
    public ApiResponse<SysAdmin> getById(@PathVariable Long id) {
        return ApiResponse.success(sysAdminService.findById(id));
    }

    /**
     * 管理员登录。
     */
    @Operation(summary = "管理员登录", description = "校验用户名密码，返回 JWT token 并写入 Redis，同时记录登录日志")
    @IgnoreToken
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@RequestBody @Valid LoginDto loginDto) {
        return ApiResponse.success("登录成功", sysAdminService.login(loginDto));
    }

    /**
     * 新增管理员。
     */
    @Operation(summary = "新增管理员", description = "密码会经过强度校验并使用 PBKDF2 加密后入库")
    @PostMapping
    public ApiResponse<SysAdmin> create(@RequestBody @Valid AdminDto adminDto) {
        return ApiResponse.success("新增成功", sysAdminService.addAdmin(adminDto));
    }

    /**
     * 更新管理员。
     */
    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable Long id, @RequestBody SysAdmin admin) {
        sysAdminService.updateAdmin(id, admin);
        return ApiResponse.success("更新成功", null);
    }

    /**
     * 删除管理员。
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        sysAdminService.removeAdmin(id);
        return ApiResponse.success("删除成功", null);
    }

    /**
     * 管理员退出登录（当前 token 立即失效）。
     */
    @Operation(summary = "管理员退出登录", description = "使当前 token 立即失效")
    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        sysAdminService.logout(JwtInterceptor.getLoginToken(request));
        return ApiResponse.success("退出成功", null);
    }

    /**
     * 管理员修改本人密码（修改成功后所有会话下线，需重新登录）。
     */
    @Operation(summary = "修改本人密码", description = "校验原密码后修改，成功后强制所有已登录会话下线")
    @PostMapping("/password")
    public ApiResponse<Void> changePassword(HttpServletRequest request,
                                            @RequestBody @Valid ChangePasswordDto dto) {
        sysAdminService.changePassword(JwtInterceptor.getLoginUsername(request), dto);
        return ApiResponse.success("密码修改成功，请重新登录", null);
    }
}
