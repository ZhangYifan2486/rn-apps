package com.example.javacustom.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.PropertyAssetActionDto;
import com.example.javacustom.dto.PropertyAssetDto;
import com.example.javacustom.dto.PropertyFundCategoryDto;
import com.example.javacustom.dto.PropertyFundDto;
import com.example.javacustom.dto.PropertyFundOptionDto;
import com.example.javacustom.dto.PropertyFundTransactionDto;
import com.example.javacustom.dto.PropertyReservationDto;
import com.example.javacustom.dto.PropertyReservationStatusDto;
import com.example.javacustom.dto.PropertyStaffOptionDto;
import com.example.javacustom.dto.PropertySubscriptionDto;
import com.example.javacustom.dto.PropertySubscriptionSummaryDto;
import com.example.javacustom.entity.PropertyAsset;
import com.example.javacustom.entity.PropertyAssetLog;
import com.example.javacustom.entity.PropertyFund;
import com.example.javacustom.entity.PropertyFundCategory;
import com.example.javacustom.entity.PropertyFundLog;
import com.example.javacustom.entity.PropertyReservation;
import com.example.javacustom.entity.PropertyReservationLog;
import com.example.javacustom.entity.PropertySubscription;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.service.PropertyAssetService;
import com.example.javacustom.service.PropertyAuthorizationService;
import com.example.javacustom.service.PropertyFundCategoryService;
import com.example.javacustom.service.PropertyFundService;
import com.example.javacustom.service.PropertyIconService;
import com.example.javacustom.service.PropertyReservationImageService;
import com.example.javacustom.service.PropertyReservationService;
import com.example.javacustom.service.PropertySubscriptionService;
import com.example.javacustom.support.ApiResponse;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 后台资产与资金管理接口。
 */
@RestController
@RequestMapping("/api/property")
@RequiredArgsConstructor
@Tag(name = "财产管理", description = "资产、资金、预定、订阅、资金分类、操作流水及图标上传")
public class PropertyController {

    private final PropertyFundService fundService;
    private final PropertyFundCategoryService categoryService;
    private final PropertyAssetService assetService;
    private final PropertyReservationService reservationService;
    private final PropertyReservationImageService reservationImageService;
    private final PropertySubscriptionService subscriptionService;
    private final PropertyAuthorizationService authorizationService;
    private final PropertyIconService iconService;
    private final SysStaffMapper staffMapper;

    @GetMapping("/staff-options")
    public ApiResponse<List<PropertyStaffOptionDto>> staffOptions(HttpServletRequest request) {
        requireAdmin(request);
        List<PropertyStaffOptionDto> options = staffMapper.selectList(new LambdaQueryWrapper<SysStaff>()
                        .select(SysStaff::getId, SysStaff::getName, SysStaff::getDept)
                        .orderByAsc(SysStaff::getName)
                        .orderByAsc(SysStaff::getId))
                .stream()
                .map(staff -> new PropertyStaffOptionDto(staff.getId(), staff.getName(), staff.getDept()))
                .toList();
        return ApiResponse.success(options);
    }

    @GetMapping("/categories")
    public ApiResponse<List<PropertyFundCategory>> categories(
            HttpServletRequest request,
            @RequestParam(required = false) String status) {
        requireAdmin(request);
        return ApiResponse.success(categoryService.listAll(status));
    }

    @GetMapping("/categories/options")
    public ApiResponse<List<PropertyFundCategory>> categoryOptions(HttpServletRequest request) {
        requireAdmin(request);
        return ApiResponse.success(categoryService.listActive());
    }

    @GetMapping("/categories/{id}")
    public ApiResponse<PropertyFundCategory> categoryById(HttpServletRequest request, @PathVariable Long id) {
        requireAdmin(request);
        return ApiResponse.success(categoryService.findById(id));
    }

    @PostMapping("/categories")
    public ApiResponse<PropertyFundCategory> createCategory(
            HttpServletRequest request,
            @RequestBody @Valid PropertyFundCategoryDto dto) {
        requireAdmin(request);
        return ApiResponse.success("分类创建成功", categoryService.create(dto));
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<PropertyFundCategory> updateCategory(
            HttpServletRequest request,
            @PathVariable Long id,
            @RequestBody @Valid PropertyFundCategoryDto dto) {
        requireAdmin(request);
        return ApiResponse.success("分类更新成功", categoryService.update(id, dto));
    }

    @DeleteMapping("/categories/{id}")
    public ApiResponse<Void> deactivateCategory(HttpServletRequest request, @PathVariable Long id) {
        requireAdmin(request);
        categoryService.deactivate(id);
        return ApiResponse.success("分类已停用，历史流水保持不变", null);
    }

    @PostMapping("/icons")
    public ApiResponse<String> uploadIcon(HttpServletRequest request,
                                          @RequestPart("file") MultipartFile file) throws IOException {
        requireAdmin(request);
        return ApiResponse.success("上传成功", iconService.upload(file));
    }

    @GetMapping("/funds/page")
    public ApiResponse<IPage<PropertyFund>> fundPage(HttpServletRequest request,
                                                     @RequestParam(defaultValue = "1") long current,
                                                     @RequestParam(defaultValue = "10") long size,
                                                     @RequestParam(required = false) String keyword,
                                                     @RequestParam(required = false) String status) {
        requireAdmin(request);
        return ApiResponse.success(fundService.queryPage(current, size, keyword, status));
    }

    @GetMapping("/funds/options")
    public ApiResponse<List<PropertyFundOptionDto>> fundOptions(HttpServletRequest request) {
        requireAdmin(request);
        return ApiResponse.success(fundService.listOptions());
    }

    @GetMapping("/funds/{id}")
    public ApiResponse<PropertyFund> fundById(HttpServletRequest request, @PathVariable Long id) {
        requireAdmin(request);
        return ApiResponse.success(fundService.findById(id));
    }

    @PostMapping("/funds")
    public ApiResponse<PropertyFund> createFund(HttpServletRequest request,
                                                @RequestBody @Valid PropertyFundDto dto) {
        String operator = requireAdmin(request);
        return ApiResponse.success("创建成功", fundService.create(dto, operator));
    }

    @PutMapping("/funds/{id}")
    public ApiResponse<PropertyFund> updateFund(HttpServletRequest request, @PathVariable Long id,
                                                @RequestBody @Valid PropertyFundDto dto) {
        String operator = requireAdmin(request);
        return ApiResponse.success("更新成功", fundService.update(id, dto, operator));
    }

    @PostMapping("/funds/{id}/transactions")
    public ApiResponse<PropertyFund> transactFund(HttpServletRequest request, @PathVariable Long id,
                                                  @RequestBody @Valid PropertyFundTransactionDto dto) {
        // 增加 / 扣减资金流水：系统管理员与普通职员均可操作
        String operator = requireFundTransactionOperator(request);
        return ApiResponse.success("资金操作成功", fundService.transact(id, dto, operator));
    }

    @DeleteMapping("/funds/{id}")
    public ApiResponse<Void> archiveFund(HttpServletRequest request, @PathVariable Long id) {
        String operator = requireAdmin(request);
        fundService.archive(id, operator, "通过删除操作归档");
        return ApiResponse.success("账户已归档，历史流水已保留", null);
    }

    @GetMapping("/funds/{id}/logs")
    public ApiResponse<IPage<PropertyFundLog>> fundLogs(HttpServletRequest request, @PathVariable Long id,
                                                        @RequestParam(defaultValue = "1") long current,
                                                        @RequestParam(defaultValue = "20") long size) {
        requireAdmin(request);
        return ApiResponse.success(fundService.queryLogs(id, current, size));
    }

    @GetMapping("/logs/funds")
    public ApiResponse<IPage<PropertyFundLog>> fundLogPage(
            HttpServletRequest request,
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Long fundId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long responsibleStaffId,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String recipient,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startAt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endAt) {
        requireAdmin(request);
        return ApiResponse.success(fundService.queryLogPage(
                current, size, fundId, action, categoryId, category, responsibleStaffId,
                location, recipient, keyword, startAt, endAt));
    }

    @GetMapping("/assets/tree")
    public ApiResponse<List<PropertyAsset>> assetTree(HttpServletRequest request) {
        requireAdmin(request);
        return ApiResponse.success(assetService.listTree());
    }

    @GetMapping("/assets/{id}")
    public ApiResponse<PropertyAsset> assetById(HttpServletRequest request, @PathVariable Long id) {
        requireAdmin(request);
        return ApiResponse.success(assetService.findById(id));
    }

    @PostMapping("/assets")
    public ApiResponse<PropertyAsset> createAsset(HttpServletRequest request,
                                                  @RequestBody @Valid PropertyAssetDto dto) {
        String operator = requireAdmin(request);
        return ApiResponse.success("登记成功", assetService.create(dto, operator));
    }

    @PutMapping("/assets/{id}")
    public ApiResponse<PropertyAsset> updateAsset(HttpServletRequest request, @PathVariable Long id,
                                                  @RequestBody @Valid PropertyAssetDto dto) {
        String operator = requireAdmin(request);
        return ApiResponse.success("更新成功", assetService.update(id, dto, operator));
    }

    @PostMapping("/assets/{id}/consume")
    public ApiResponse<Void> consumeAsset(HttpServletRequest request, @PathVariable Long id,
                                          @RequestBody(required = false) @Valid PropertyAssetActionDto dto) {
        assetService.consume(id, requireAdmin(request), actionRemark(dto));
        return ApiResponse.success("资产已标记为消耗", null);
    }

    @PostMapping("/assets/{id}/archive")
    public ApiResponse<Void> archiveAsset(HttpServletRequest request, @PathVariable Long id,
                                          @RequestBody(required = false) @Valid PropertyAssetActionDto dto) {
        assetService.archive(id, requireAdmin(request), actionRemark(dto));
        return ApiResponse.success("资产已归档，历史记录已保留", null);
    }

    @DeleteMapping("/assets/{id}")
    public ApiResponse<Void> deleteAsset(HttpServletRequest request, @PathVariable Long id) {
        assetService.archive(id, requireAdmin(request), "通过删除操作归档");
        return ApiResponse.success("资产已归档，历史记录已保留", null);
    }

    @GetMapping("/assets/{id}/logs")
    public ApiResponse<IPage<PropertyAssetLog>> assetLogs(HttpServletRequest request, @PathVariable Long id,
                                                          @RequestParam(defaultValue = "1") long current,
                                                          @RequestParam(defaultValue = "20") long size) {
        requireAdmin(request);
        return ApiResponse.success(assetService.queryLogs(id, current, size));
    }

    @GetMapping("/logs/assets")
    public ApiResponse<IPage<PropertyAssetLog>> assetLogPage(
            HttpServletRequest request,
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Long assetId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startAt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endAt) {
        requireAdmin(request);
        return ApiResponse.success(assetService.queryLogPage(
                current, size, assetId, category, action, startAt, endAt));
    }

    @GetMapping("/reservations")
    public ApiResponse<List<PropertyReservation>> reservationList(HttpServletRequest request) {
        requireAdmin(request);
        return ApiResponse.success(reservationService.listAll());
    }

    @GetMapping("/reservations/{id}")
    public ApiResponse<PropertyReservation> reservationById(HttpServletRequest request, @PathVariable Long id) {
        requireAdmin(request);
        return ApiResponse.success(reservationService.findById(id));
    }

    @PostMapping("/reservations/images")
    public ApiResponse<String> uploadReservationImage(HttpServletRequest request,
                                                      @RequestPart("file") MultipartFile file) throws IOException {
        requireAdmin(request);
        return ApiResponse.success("图片上传成功", reservationImageService.upload(file));
    }

    @PostMapping("/reservations")
    public ApiResponse<PropertyReservation> createReservation(HttpServletRequest request,
                                                              @RequestBody @Valid PropertyReservationDto dto) {
        String operator = requireAdmin(request);
        return ApiResponse.success("预定项创建成功", reservationService.create(dto, operator));
    }

    @PutMapping("/reservations/{id}")
    public ApiResponse<PropertyReservation> updateReservation(HttpServletRequest request, @PathVariable Long id,
                                                              @RequestBody @Valid PropertyReservationDto dto) {
        String operator = requireAdmin(request);
        return ApiResponse.success("预定项更新成功", reservationService.update(id, dto, operator));
    }

    @PutMapping("/reservations/{id}/status")
    public ApiResponse<PropertyReservation> updateReservationStatus(
            HttpServletRequest request,
            @PathVariable Long id,
            @RequestBody @Valid PropertyReservationStatusDto dto) {
        String operator = requireAdmin(request);
        return ApiResponse.success("预定状态已更新", reservationService.updateStatus(id, dto, operator));
    }

    @DeleteMapping("/reservations/{id}")
    public ApiResponse<Void> deleteReservation(HttpServletRequest request, @PathVariable Long id) {
        requireAdmin(request);
        reservationService.delete(id);
        return ApiResponse.success("预定项已删除", null);
    }

    @GetMapping("/reservations/{id}/logs")
    public ApiResponse<IPage<PropertyReservationLog>> reservationLogs(
            HttpServletRequest request,
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size) {
        requireAdmin(request);
        return ApiResponse.success(reservationService.queryLogs(id, current, size));
    }

    @GetMapping("/subscriptions/page")
    public ApiResponse<IPage<PropertySubscription>> subscriptionPage(
            HttpServletRequest request,
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword) {
        requireAdmin(request);
        return ApiResponse.success(subscriptionService.queryPage(current, size, keyword));
    }

    @GetMapping("/subscriptions/summary")
    public ApiResponse<PropertySubscriptionSummaryDto> subscriptionSummary(HttpServletRequest request) {
        requireAdmin(request);
        return ApiResponse.success(subscriptionService.summary());
    }

    @GetMapping("/subscriptions/{id}")
    public ApiResponse<PropertySubscription> subscriptionById(HttpServletRequest request, @PathVariable Long id) {
        requireAdmin(request);
        return ApiResponse.success(subscriptionService.findById(id));
    }

    @PostMapping("/subscriptions")
    public ApiResponse<PropertySubscription> createSubscription(HttpServletRequest request,
                                                                @RequestBody @Valid PropertySubscriptionDto dto) {
        String operator = requireAdmin(request);
        return ApiResponse.success("订阅创建成功", subscriptionService.create(dto, operator));
    }

    @PutMapping("/subscriptions/{id}")
    public ApiResponse<PropertySubscription> updateSubscription(HttpServletRequest request, @PathVariable Long id,
                                                                @RequestBody @Valid PropertySubscriptionDto dto) {
        String operator = requireAdmin(request);
        return ApiResponse.success("订阅更新成功", subscriptionService.update(id, dto, operator));
    }

    @DeleteMapping("/subscriptions/{id}")
    public ApiResponse<Void> deleteSubscription(HttpServletRequest request, @PathVariable Long id) {
        requireAdmin(request);
        subscriptionService.delete(id);
        return ApiResponse.success("订阅已删除", null);
    }

    private String requireAdmin(HttpServletRequest request) {
        String username = JwtInterceptor.getLoginUsername(request);
        authorizationService.requireSystemAdmin(username);
        return username;
    }

    private String requireFundTransactionOperator(HttpServletRequest request) {
        String username = JwtInterceptor.getLoginUsername(request);
        authorizationService.requireFundTransactionOperator(username);
        return username;
    }

    private String actionRemark(PropertyAssetActionDto dto) {
        return dto == null ? null : dto.getRemark();
    }
}
