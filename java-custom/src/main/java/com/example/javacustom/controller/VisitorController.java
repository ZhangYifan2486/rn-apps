package com.example.javacustom.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.annotation.IgnoreToken;
import com.example.javacustom.dto.VisitorCodeLoginDto;
import com.example.javacustom.dto.VisitorDto;
import com.example.javacustom.dto.VisitorWxLoginDto;
import com.example.javacustom.entity.Visitor;
import com.example.javacustom.service.VisitorService;
import com.example.javacustom.support.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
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
 * 访客接口。
 */
@RestController
@RequestMapping("/api/visitor")
@RequiredArgsConstructor
@Tag(name = "访客管理", description = "微信小程序访客登录、信息完善、后台管理")
public class VisitorController {

    private final VisitorService visitorService;

    /**
     * 分页查询访客（后台管理）。
     */
    @Operation(summary = "分页查询访客", description = "后台管理使用，支持按姓名、手机号、openid 查询")
    @GetMapping("/page")
    public ApiResponse<IPage<Visitor>> page(@RequestParam(defaultValue = "1") long current,
                                            @RequestParam(defaultValue = "10") long size,
                                            @RequestParam(required = false) String name,
                                            @RequestParam(required = false) String phone,
                                            @RequestParam(required = false) String openid) {
        return ApiResponse.success(visitorService.queryPage(current, size, name, phone, openid));
    }

    /**
     * 根据 ID 查询访客。
     */
    @Operation(summary = "根据 ID 查询访客")
    @GetMapping("/{id}")
    public ApiResponse<Visitor> getById(@PathVariable Long id) {
        return ApiResponse.success(visitorService.findById(id));
    }

    /**
     * 根据 openid 查询访客（小程序使用）。
     */
    @Operation(summary = "根据 openid 查询访客", description = "小程序端使用，无需系统 token")
    @IgnoreToken
    @GetMapping("/openid/{openid}")
    public ApiResponse<Visitor> getByOpenid(@PathVariable String openid) {
        return ApiResponse.success(visitorService.findByOpenid(openid));
    }

    /**
     * 微信小程序登录后自动创建/更新访客（直接传 openid，仅供内部/联调使用）。
     */
    @Operation(summary = "微信小程序登录（直传 openid）",
            description = "直接使用 openid 创建或更新访客，仅供内部联调使用；正式环境请使用 /wx-login-code")
    @IgnoreToken
    @PostMapping("/wx-login")
    public ApiResponse<Visitor> wxLogin(@RequestBody @Valid VisitorWxLoginDto dto) {
        return ApiResponse.success("登录成功", visitorService.wxLogin(dto));
    }

    /**
     * 微信小程序 code 登录：后端用 code 换取真实 openid，用 phoneCode 换取真实手机号（推荐）。
     */
    @Operation(summary = "微信小程序 code 登录",
            description = "前端 wx.login 获取 code、getPhoneNumber 获取 phoneCode 后调用，"
                    + "后端向微信换取真实 openid 与手机号并自动创建/更新访客")
    @IgnoreToken
    @PostMapping("/wx-login-code")
    public ApiResponse<Visitor> wxLoginByCode(@RequestBody @Valid VisitorCodeLoginDto dto) {
        return ApiResponse.success("登录成功", visitorService.wxLoginByCode(dto));
    }

    /**
     * 小程序端完善访客信息（根据 openid）。
     */
    @Operation(summary = "完善访客信息", description = "小程序端根据 openid 完善访客资料，非空字段才会更新")
    @IgnoreToken
    @PostMapping("/complete")
    public ApiResponse<Visitor> completeInfo(@RequestBody @Valid VisitorDto dto) {
        return ApiResponse.success("保存成功", visitorService.completeInfo(dto));
    }

    /**
     * 后台更新访客信息（根据 ID）。
     */
    @Operation(summary = "后台更新访客信息")
    @PutMapping("/{id}")
    public ApiResponse<Visitor> update(@PathVariable Long id, @RequestBody @Valid VisitorDto dto) {
        return ApiResponse.success("更新成功", visitorService.updateById(id, dto));
    }

    /**
     * 后台删除访客。
     */
    @Operation(summary = "删除访客")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        visitorService.deleteById(id);
        return ApiResponse.success("删除成功", null);
    }

    /**
     * 小程序端删除自己的车牌号。
     */
    @Operation(summary = "删除我的车牌号",
            description = "访客车牌由审批通过的访客单自动覆盖写入，不能修改，但可以删除")
    @IgnoreToken
    @DeleteMapping("/car")
    public ApiResponse<Visitor> clearMyCar(@RequestParam String openid) {
        return ApiResponse.success("车牌号已删除", visitorService.clearMyCar(openid));
    }

    /**
     * 后台删除指定访客的车牌号。
     */
    @Operation(summary = "删除访客车牌号", description = "后台管理使用：清除指定访客当前生效的车牌号")
    @DeleteMapping("/{id}/car")
    public ApiResponse<Visitor> clearCar(@PathVariable Long id) {
        return ApiResponse.success("车牌号已删除", visitorService.clearCar(id));
    }
}
