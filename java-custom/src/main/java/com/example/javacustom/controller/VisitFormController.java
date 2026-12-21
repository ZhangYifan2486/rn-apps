package com.example.javacustom.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.annotation.VisitorOnly;
import com.example.javacustom.dto.VisitFormAuditDto;
import com.example.javacustom.dto.VisitFormCreateDto;
import com.example.javacustom.dto.VisitFormUpdateDto;
import com.example.javacustom.entity.VisitForm;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.service.VisitFormService;
import com.example.javacustom.support.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 访客申请单接口。
 */
@RestController
@RequestMapping("/api/visit-form")
@RequiredArgsConstructor
@Tag(name = "访客申请单", description = "访客发起申请、员工审批、查询")
public class VisitFormController {

    private final VisitFormService visitFormService;

    /**
     * 访客提交申请单（小程序端）。
     */
    @Operation(summary = "提交访客申请单", description = "访客在小程序端填写并提交申请，状态默认待审批")
    @VisitorOnly
    @PostMapping
    public ApiResponse<VisitForm> create(HttpServletRequest request, @RequestBody @Valid VisitFormCreateDto dto) {
        return ApiResponse.success("提交成功", visitFormService.create(JwtInterceptor.getVisitorId(request), dto));
    }

    /**
     * 访客修改自己的申请单（小程序端，仅限待审批）。
     */
    @Operation(summary = "修改访客申请单", description = "仅可修改待审批状态的自己的申请单")
    @VisitorOnly
    @PutMapping("/{id}")
    public ApiResponse<VisitForm> update(HttpServletRequest request, @PathVariable Long id,
                                         @RequestBody @Valid VisitFormUpdateDto dto) {
        return ApiResponse.success("修改成功", visitFormService.update(JwtInterceptor.getVisitorId(request), id, dto));
    }

    /**
     * 员工/管理员审批申请单。
     * <p>
     * 权限：只有被访员工本人或管理员可审批；仅"待审批"状态的申请单可审批。
     */
    @Operation(summary = "审批访客申请单",
            description = "审批结果：已通过 / 已拒绝；仅被访员工本人或管理员可审批，且仅待审批状态可审")
    @PostMapping("/{id}/audit")
    public ApiResponse<VisitForm> audit(HttpServletRequest request,
                                        @PathVariable Long id,
                                        @RequestBody @Valid VisitFormAuditDto dto) {
        return ApiResponse.success("审批完成", visitFormService.audit(JwtInterceptor.getLoginUsername(request), id, dto));
    }

    /**
     * 分页查询申请单（后台管理）。
     */
    @Operation(summary = "分页查询申请单", description = "后台管理使用，支持按状态、访客 ID、被访员工ID 查询")
    @GetMapping("/page")
    public ApiResponse<IPage<VisitForm>> page(@RequestParam(defaultValue = "1") long current,
                                              @RequestParam(defaultValue = "10") long size,
                                              @RequestParam(required = false) String status,
                                              @RequestParam(required = false) Long visitorId,
                                              @RequestParam(required = false) String visitEmployer) {
        return ApiResponse.success(visitFormService.queryPage(current, size, status, visitorId, visitEmployer));
    }

    /**
     * 查询当前访客的申请单列表（小程序端）。
     */
    @VisitorOnly
    @GetMapping("/contacts")
    public ApiResponse<java.util.List<VisitFormService.Contact>> contacts(@RequestParam String name) {
        return ApiResponse.success(visitFormService.contacts(name));
    }

    @VisitorOnly
    @GetMapping("/my")
    public ApiResponse<IPage<VisitForm>> myList(HttpServletRequest request,
                                                @RequestParam(defaultValue = "1") long current,
                                                @RequestParam(defaultValue = "10") long size,
                                                @RequestParam(required = false) String status) {
        return ApiResponse.success(visitFormService.myList(Math.max(1, current), Math.clamp(size, 1, 50),
                JwtInterceptor.getVisitorId(request), status));
    }

    @VisitorOnly
    @GetMapping("/my/{id}")
    public ApiResponse<VisitForm> myDetail(HttpServletRequest request, @PathVariable Long id) {
        return ApiResponse.success(visitFormService.myDetail(JwtInterceptor.getVisitorId(request), id));
    }

    @Operation(summary = "根据 ID 查询申请单")
    @GetMapping("/{id}")
    public ApiResponse<VisitForm> getById(@PathVariable Long id) {
        return ApiResponse.success(visitFormService.findById(id));
    }
}
