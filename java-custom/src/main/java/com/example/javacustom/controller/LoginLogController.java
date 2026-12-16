package com.example.javacustom.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.entity.LoginLog;
import com.example.javacustom.service.LoginLogService;
import com.example.javacustom.support.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台登录日志查询接口。
 */
@RestController
@RequestMapping("/api/login-log")
@RequiredArgsConstructor
@Tag(name = "登录日志", description = "后台管理员查询管理员与员工登录记录")
public class LoginLogController {

    private final LoginLogService loginLogService;

    @Operation(summary = "分页查询登录日志", description = "按用户名模糊筛选，按登录时间倒序")
    @GetMapping("/page")
    public ApiResponse<IPage<LoginLog>> page(@RequestParam(defaultValue = "1") long current,
                                             @RequestParam(defaultValue = "10") long size,
                                             @RequestParam(required = false) String username) {
        return ApiResponse.success(loginLogService.queryPage(current, size, username));
    }
}
