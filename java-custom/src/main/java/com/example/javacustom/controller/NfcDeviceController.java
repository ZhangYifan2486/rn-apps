package com.example.javacustom.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.annotation.IgnoreToken;
import com.example.javacustom.dto.NfcDeviceDto;
import com.example.javacustom.dto.NfcDeviceIssueToStaffDto;
import com.example.javacustom.dto.NfcDeviceIssueToVisitorDto;
import com.example.javacustom.dto.NfcVerifyDto;
import com.example.javacustom.dto.NfcVerifyResultDto;
import com.example.javacustom.entity.NfcDevice;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.service.NfcDeviceService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.NfcVerifyCode;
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

import java.util.Set;

/**
 * NFC 设备接口。
 */
@RestController
@RequestMapping("/api/nfc-device")
@RequiredArgsConstructor
@Tag(name = "NFC 设备管理", description = "NFC 设备注册、发放、查询")
public class NfcDeviceController {

    private final NfcDeviceService nfcDeviceService;

    /**
     * 保安给员工发放 NFC 设备。
     * TODO 保安角色判断使用常量 "保安"，与你 sys_staff.role 字段值对应；如果实际角色值不同，改
     * NfcDeviceServiceImpl.SECURITY_ROLE 即可
     */
    @Operation(summary = "保安给员工发放 NFC 设备")
    @PostMapping("/issue-to-staff")
    public ApiResponse<NfcDevice> issueToStaff(HttpServletRequest request,
                                               @RequestBody @Valid NfcDeviceIssueToStaffDto dto) {
        return ApiResponse.success("发放成功",
                nfcDeviceService.issueToStaff(JwtInterceptor.getLoginUsername(request), dto));
    }

    /**
     * 员工给访客发放 NFC 设备。
     */
    @Operation(summary = "员工给访客发放 NFC 设备")
    @PostMapping("/issue-to-visitor")
    public ApiResponse<NfcDevice> issueToVisitor(HttpServletRequest request,
                                                 @RequestBody @Valid NfcDeviceIssueToVisitorDto dto) {
        return ApiResponse.success("发放成功",
                nfcDeviceService.issueToVisitor(JwtInterceptor.getLoginUsername(request), dto));
    }

    /**
     * 分页查询 NFC 设备（后台管理）。
     */
    @Operation(summary = "分页查询 NFC 设备", description = "支持按 SN、状态、访客 ID、员工 ID 查询")
    @GetMapping("/page")
    public ApiResponse<IPage<NfcDevice>> page(@RequestParam(defaultValue = "1") long current,
                                              @RequestParam(defaultValue = "10") long size,
                                              @RequestParam(required = false) String sn,
                                              @RequestParam(required = false) String status,
                                              @RequestParam(required = false) Long visitorId,
                                              @RequestParam(required = false) Long fromEmployer) {
        return ApiResponse.success(nfcDeviceService.queryPage(current, size, sn, status, visitorId, fromEmployer));
    }

    /**
     * 查询当前登录员工名下的 NFC 设备（员工端）。
     */
    @Operation(summary = "我名下的 NFC 设备", description = "员工端查看当前已发放给自己的设备")
    @GetMapping("/my")
    public ApiResponse<IPage<NfcDevice>> myDevices(HttpServletRequest request,
                                                   @RequestParam(defaultValue = "1") long current,
                                                   @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.success(nfcDeviceService.queryMyDevices(JwtInterceptor.getLoginUsername(request), current, size));
    }

    /**
     * 根据 ID 查询 NFC 设备。
     */
    @Operation(summary = "根据 ID 查询 NFC 设备")
    @GetMapping("/{id}")
    public ApiResponse<NfcDevice> getById(@PathVariable Long id) {
        return ApiResponse.success(nfcDeviceService.findById(id));
    }

    /**
     * 新增 NFC 设备。
     */
    @Operation(summary = "新增 NFC 设备")
    @PostMapping
    public ApiResponse<NfcDevice> create(@RequestBody @Valid NfcDeviceDto dto) {
        return ApiResponse.success("新增成功", nfcDeviceService.create(dto));
    }

    /**
     * 更新 NFC 设备。
     */
    @Operation(summary = "更新 NFC 设备")
    @PutMapping("/{id}")
    public ApiResponse<NfcDevice> update(@PathVariable Long id, @RequestBody @Valid NfcDeviceDto dto) {
        return ApiResponse.success("更新成功", nfcDeviceService.update(id, dto));
    }

    /**
     * 回收 NFC 设备（闭合卡片生命周期）：清空访客绑定与有效期，状态置为已回收。
     * <p>
     * 权限：保安可回收任意设备；其他员工仅可回收自己名下的设备。
     */
    @Operation(summary = "回收 NFC 设备", description = "清空访客绑定与有效期，状态置为已回收；保安可回收任意设备，其他员工仅可回收自己名下设备")
    @PostMapping("/{id}/recycle")
    public ApiResponse<NfcDevice> recycle(HttpServletRequest request, @PathVariable Long id) {
        return ApiResponse.success("回收成功",
                nfcDeviceService.recycle(JwtInterceptor.getLoginUsername(request), id));
    }

    /**
     * 禁用 NFC 设备（挂失/停用），读取终端将直接拒绝放行。
     * <p>
     * 权限：保安可禁用任意设备；其他员工仅可禁用自己的设备。
     */
    @Operation(summary = "禁用 NFC 设备", description = "挂失/停用，读取终端将返回 DEVICE_DISABLED 拒绝放行")
    @PostMapping("/{id}/disable")
    public ApiResponse<NfcDevice> disable(HttpServletRequest request, @PathVariable Long id) {
        return ApiResponse.success("禁用成功",
                nfcDeviceService.disable(JwtInterceptor.getLoginUsername(request), id));
    }

    /**
     * 删除 NFC 设备。
     */
    @Operation(summary = "删除 NFC 设备")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        nfcDeviceService.delete(id);
        return ApiResponse.success("删除成功", null);
    }

    /**
     * 读取终端校验接口：终端上报 SN，返回设备状态、时效与是否放行。
     * <p>
     * 读取终端是设备而非登录用户，因此本接口标注 {@link IgnoreToken} 免 token 校验。
     */
    @IgnoreToken
    @Operation(summary = "NFC 校验（读取终端调用）",
            description = "读取终端上报 SN 校验设备状态与有效期，返回是否允许通行；结果码见返回体 resultCode")
    @PostMapping("/verify")
    public ApiResponse<NfcVerifyResultDto> verify(@RequestBody @Valid NfcVerifyDto dto) {
        NfcVerifyResultDto result = nfcDeviceService.verify(dto);
        if (result.isAllowed()) {
            return ApiResponse.success("校验通过，允许通行", result);
        }
        // 校验不通过：顶层状态码供终端快速判断，data 中保留完整校验结果
        return ApiResponse.error(resolveVerifyCode(result.getResultCode()), result.getMessage(), result);
    }

    /** 表示"对象不存在"的校验结果码集合 */
    private static final Set<String> NOT_FOUND_CODES = Set.of(
            NfcVerifyCode.DEVICE_NOT_FOUND,
            NfcVerifyCode.STAFF_NOT_FOUND,
            NfcVerifyCode.VISITOR_NOT_FOUND);

    /**
     * 把校验结果码映射为顶层业务状态码。
     *
     * @param resultCode 校验结果码
     * @return 业务状态码
     */
    private int resolveVerifyCode(String resultCode) {
        return NOT_FOUND_CODES.contains(resultCode)
                ? ApiResponse.CODE_NOT_FOUND
                : ApiResponse.CODE_FORBIDDEN;
    }
}
