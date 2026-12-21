package com.example.javacustom.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.AttendancePunchDto;
import com.example.javacustom.dto.AttendanceRecordDto;
import com.example.javacustom.dto.BusinessTripDto;
import com.example.javacustom.dto.EmployeeStatusDto;
import com.example.javacustom.dto.FieldWorkRecordDto;
import com.example.javacustom.dto.LeaveRecordDto;
import com.example.javacustom.dto.OvertimeRecordDto;
import com.example.javacustom.dto.ReimbursementRecordDto;
import com.example.javacustom.entity.AttendanceRecord;
import com.example.javacustom.entity.BusinessTrip;
import com.example.javacustom.entity.FieldWorkRecord;
import com.example.javacustom.entity.LeaveRecord;
import com.example.javacustom.entity.OvertimeRecord;
import com.example.javacustom.entity.ReimbursementRecord;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.service.EmployeeManagementService;
import com.example.javacustom.support.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

/**
 * 员工管理域接口：考勤记录、员工状态、请假、加班、出差、外勤、报销。
 * <p>
 * 可见性：职员请求仅能查看/提交自己名下的数据；leader 可查看并审批本部门职员的记录；管理员可查看全部。
 */
@RestController
@RequestMapping("/api/employee")
@RequiredArgsConstructor
@Tag(name = "员工管理", description = "考勤、状态、请假、加班、出差、外勤、报销")
public class EmployeeManagementController {

    private final EmployeeManagementService employeeManagementService;

    // ==================== 考勤记录 ====================

    @Operation(summary = "分页查询考勤记录", description = "职员仅可见自己；leader 可见本部门职员；管理员可见全部并可按职员 ID 筛选")
    @GetMapping("/attendance/page")
    public ApiResponse<IPage<AttendanceRecord>> attendancePage(HttpServletRequest request,
                                                               @RequestParam(defaultValue = "1") long current,
                                                               @RequestParam(defaultValue = "10") long size,
                                                               @RequestParam(required = false) Long staffId,
                                                               @RequestParam(required = false)
                                                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                                               @RequestParam(required = false)
                                                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ApiResponse.success(employeeManagementService.attendancePage(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request),
                current, size, staffId, startDate, endDate));
    }

    @Operation(summary = "按记录权限实时查询上下班打卡地址")
    @GetMapping("/attendance/{id}/address")
    public ApiResponse<String> attendanceAddress(HttpServletRequest request,
                                                  jakarta.servlet.http.HttpServletResponse response,
                                                  @PathVariable Long id, @RequestParam String punch) {
        response.setHeader("Cache-Control", "no-store");
        return ApiResponse.success(employeeManagementService.attendanceAddress(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request), id, punch));
    }

    @Operation(summary = "新增考勤记录（补录/补卡）",
            description = "管理员补录直接生效；职员补录进入待审批，需管理员或 leader 审批通过后才计入员工状态")
    @PostMapping("/attendance")
    public ApiResponse<AttendanceRecord> createAttendance(HttpServletRequest request,
                                                          @RequestBody @Valid AttendanceRecordDto dto) {
        boolean isStaff = "STAFF".equals(JwtInterceptor.getLoginUserType(request));
        AttendanceRecord record = employeeManagementService.createAttendance(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request), dto);
        return ApiResponse.success(isStaff ? "补卡已提交，等待审批" : "考勤补录成功，已生效", record);
    }

    @Operation(summary = "员工打卡",
            description = "每天第一次打卡新建当日考勤记录（上班打卡）；当日已有记录时再次打卡更新下班打卡时间。"
                    + "可附带打卡位置经纬度（非必填）")
    @PostMapping("/attendance/punch")
    public ApiResponse<AttendanceRecord> punchAttendance(HttpServletRequest request,
                                                         @RequestBody @Valid AttendancePunchDto dto) {
        AttendanceRecord record = employeeManagementService.punchAttendance(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request), dto);
        boolean checkedOut = record.getCheckIn() != null && record.getCheckOut() != null;
        return ApiResponse.success(checkedOut ? "下班打卡成功" : "上班打卡成功", record);
    }

    @Operation(summary = "审批考勤补卡", description = "仅管理员与 leader 角色可审批；status 传 APPROVED 或 REJECTED")
    @PostMapping("/attendance/{id}/audit")
    public ApiResponse<AttendanceRecord> auditAttendance(HttpServletRequest request,
                                                          @PathVariable Long id,
                                                          @RequestBody Map<String, String> body) {
        return ApiResponse.success("考勤补卡审批完成", employeeManagementService.auditAttendance(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request),
                id, body == null ? null : body.get("status")));
    }

    @Operation(summary = "更新考勤记录")
    @PutMapping("/attendance/{id}")
    public ApiResponse<AttendanceRecord> updateAttendance(@PathVariable Long id,
                                                           @RequestBody @Valid AttendanceRecordDto dto) {
        return ApiResponse.success("考勤记录已更新", employeeManagementService.updateAttendance(id, dto));
    }

    @Operation(summary = "删除考勤记录")
    @DeleteMapping("/attendance/{id}")
    public ApiResponse<Void> deleteAttendance(@PathVariable Long id) {
        employeeManagementService.deleteAttendance(id);
        return ApiResponse.success("考勤记录已删除", null);
    }

    // ==================== 员工状态 ====================

    @Operation(summary = "分页查询员工状态",
            description = "按日期逐人计算状态：准点、迟到、请假、早退、下班、未退；当前未接入 NFC，无打卡数据统一视为迟到")
    @GetMapping("/status/page")
    public ApiResponse<IPage<EmployeeStatusDto>> statusPage(HttpServletRequest request,
                                                             @RequestParam(defaultValue = "1") long current,
                                                             @RequestParam(defaultValue = "10") long size,
                                                             @RequestParam(required = false)
                                                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                                             @RequestParam(required = false) Long staffId) {
        return ApiResponse.success(employeeManagementService.statusPage(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request),
                current, size, date, staffId));
    }

    // ==================== 请假 ====================

    @Operation(summary = "分页查询请假记录")
    @GetMapping("/leaves/page")
    public ApiResponse<IPage<LeaveRecord>> leavePage(HttpServletRequest request,
                                                      @RequestParam(defaultValue = "1") long current,
                                                      @RequestParam(defaultValue = "10") long size,
                                                      @RequestParam(required = false) Long staffId,
                                                      @RequestParam(required = false) String status,
                                                      @RequestParam(required = false)
                                                      @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                                      @RequestParam(required = false)
                                                      @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ApiResponse.success(employeeManagementService.leavePage(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request),
                current, size, staffId, status, startDate, endDate));
    }

    @Operation(summary = "新增请假记录", description = "职员提交时归属自动为本人；初始状态为待审批")
    @PostMapping("/leaves")
    public ApiResponse<LeaveRecord> createLeave(HttpServletRequest request,
                                                 @RequestBody @Valid LeaveRecordDto dto) {
        return ApiResponse.success("请假记录已提交", employeeManagementService.createLeave(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request), dto));
    }

    @Operation(summary = "更新请假记录")
    @PutMapping("/leaves/{id}")
    public ApiResponse<LeaveRecord> updateLeave(@PathVariable Long id,
                                                  @RequestBody @Valid LeaveRecordDto dto) {
        return ApiResponse.success("请假记录已更新", employeeManagementService.updateLeave(id, dto));
    }

    @Operation(summary = "审批请假记录", description = "仅管理员与 leader 角色可审批；status 传 APPROVED 或 REJECTED")
    @PostMapping("/leaves/{id}/audit")
    public ApiResponse<LeaveRecord> auditLeave(HttpServletRequest request,
                                                @PathVariable Long id,
                                                @RequestBody Map<String, String> body) {
        return ApiResponse.success("请假记录审批完成", employeeManagementService.auditLeave(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request),
                id, body == null ? null : body.get("status")));
    }

    @Operation(summary = "删除请假记录")
    @DeleteMapping("/leaves/{id}")
    public ApiResponse<Void> deleteLeave(@PathVariable Long id) {
        employeeManagementService.deleteLeave(id);
        return ApiResponse.success("请假记录已删除", null);
    }

    // ==================== 加班 ====================

    @Operation(summary = "分页查询加班记录")
    @GetMapping("/overtimes/page")
    public ApiResponse<IPage<OvertimeRecord>> overtimePage(HttpServletRequest request,
                                                            @RequestParam(defaultValue = "1") long current,
                                                            @RequestParam(defaultValue = "10") long size,
                                                            @RequestParam(required = false) Long staffId,
                                                            @RequestParam(required = false)
                                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                                            @RequestParam(required = false)
                                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ApiResponse.success(employeeManagementService.overtimePage(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request),
                current, size, staffId, startDate, endDate));
    }

    @Operation(summary = "新增加班记录", description = "加班时长由服务端按起止时间计算")
    @PostMapping("/overtimes")
    public ApiResponse<OvertimeRecord> createOvertime(HttpServletRequest request,
                                                      @RequestBody @Valid OvertimeRecordDto dto) {
        return ApiResponse.success("加班记录已创建", employeeManagementService.createOvertime(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request), dto));
    }

    @Operation(summary = "更新加班记录")
    @PutMapping("/overtimes/{id}")
    public ApiResponse<OvertimeRecord> updateOvertime(@PathVariable Long id,
                                                       @RequestBody @Valid OvertimeRecordDto dto) {
        return ApiResponse.success("加班记录已更新", employeeManagementService.updateOvertime(id, dto));
    }

    @Operation(summary = "删除加班记录")
    @DeleteMapping("/overtimes/{id}")
    public ApiResponse<Void> deleteOvertime(@PathVariable Long id) {
        employeeManagementService.deleteOvertime(id);
        return ApiResponse.success("加班记录已删除", null);
    }

    // ==================== 出差 ====================

    @Operation(summary = "分页查询出差记录")
    @GetMapping("/trips/page")
    public ApiResponse<IPage<BusinessTrip>> tripPage(HttpServletRequest request,
                                                       @RequestParam(defaultValue = "1") long current,
                                                       @RequestParam(defaultValue = "10") long size,
                                                       @RequestParam(required = false) Long staffId,
                                                       @RequestParam(required = false)
                                                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                                       @RequestParam(required = false)
                                                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ApiResponse.success(employeeManagementService.tripPage(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request),
                current, size, staffId, startDate, endDate));
    }

    @Operation(summary = "新增出差记录")
    @PostMapping("/trips")
    public ApiResponse<BusinessTrip> createTrip(HttpServletRequest request,
                                                 @RequestBody @Valid BusinessTripDto dto) {
        return ApiResponse.success("出差记录已创建", employeeManagementService.createTrip(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request), dto));
    }

    @Operation(summary = "更新出差记录")
    @PutMapping("/trips/{id}")
    public ApiResponse<BusinessTrip> updateTrip(@PathVariable Long id,
                                                 @RequestBody @Valid BusinessTripDto dto) {
        return ApiResponse.success("出差记录已更新", employeeManagementService.updateTrip(id, dto));
    }

    @Operation(summary = "删除出差记录")
    @DeleteMapping("/trips/{id}")
    public ApiResponse<Void> deleteTrip(@PathVariable Long id) {
        employeeManagementService.deleteTrip(id);
        return ApiResponse.success("出差记录已删除", null);
    }

    // ==================== 外勤 ====================

    @Operation(summary = "分页查询外勤记录")
    @GetMapping("/fieldworks/page")
    public ApiResponse<IPage<FieldWorkRecord>> fieldworkPage(HttpServletRequest request,
                                                              @RequestParam(defaultValue = "1") long current,
                                                              @RequestParam(defaultValue = "10") long size,
                                                              @RequestParam(required = false) Long staffId,
                                                              @RequestParam(required = false)
                                                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                                              @RequestParam(required = false)
                                                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ApiResponse.success(employeeManagementService.fieldworkPage(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request),
                current, size, staffId, startDate, endDate));
    }

    @Operation(summary = "新增外勤记录")
    @PostMapping("/fieldworks")
    public ApiResponse<FieldWorkRecord> createFieldwork(HttpServletRequest request,
                                                         @RequestBody @Valid FieldWorkRecordDto dto) {
        return ApiResponse.success("外勤记录已创建", employeeManagementService.createFieldwork(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request), dto));
    }

    @Operation(summary = "更新外勤记录")
    @PutMapping("/fieldworks/{id}")
    public ApiResponse<FieldWorkRecord> updateFieldwork(@PathVariable Long id,
                                                         @RequestBody @Valid FieldWorkRecordDto dto) {
        return ApiResponse.success("外勤记录已更新", employeeManagementService.updateFieldwork(id, dto));
    }

    @Operation(summary = "删除外勤记录")
    @DeleteMapping("/fieldworks/{id}")
    public ApiResponse<Void> deleteFieldwork(@PathVariable Long id) {
        employeeManagementService.deleteFieldwork(id);
        return ApiResponse.success("外勤记录已删除", null);
    }

    // ==================== 报销 ====================

    @Operation(summary = "分页查询报销记录")
    @GetMapping("/reimbursements/page")
    public ApiResponse<IPage<ReimbursementRecord>> reimbursementPage(HttpServletRequest request,
                                                                      @RequestParam(defaultValue = "1") long current,
                                                                      @RequestParam(defaultValue = "10") long size,
                                                                      @RequestParam(required = false) Long staffId,
                                                                      @RequestParam(required = false) String status,
                                                                      @RequestParam(required = false)
                                                                      @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                                                      @RequestParam(required = false)
                                                                      @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ApiResponse.success(employeeManagementService.reimbursementPage(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request),
                current, size, staffId, status, startDate, endDate));
    }

    @Operation(summary = "新增报销记录", description = "职员提交时归属自动为本人；初始状态为待审批")
    @PostMapping("/reimbursements")
    public ApiResponse<ReimbursementRecord> createReimbursement(HttpServletRequest request,
                                                                 @RequestBody @Valid ReimbursementRecordDto dto) {
        return ApiResponse.success("报销记录已提交", employeeManagementService.createReimbursement(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request), dto));
    }

    @Operation(summary = "更新报销记录")
    @PutMapping("/reimbursements/{id}")
    public ApiResponse<ReimbursementRecord> updateReimbursement(@PathVariable Long id,
                                                                 @RequestBody @Valid ReimbursementRecordDto dto) {
        return ApiResponse.success("报销记录已更新", employeeManagementService.updateReimbursement(id, dto));
    }

    @Operation(summary = "审批报销记录", description = "仅管理员与 leader 角色可审批；status 传 APPROVED 或 REJECTED")
    @PostMapping("/reimbursements/{id}/audit")
    public ApiResponse<ReimbursementRecord> auditReimbursement(HttpServletRequest request,
                                                                @PathVariable Long id,
                                                                @RequestBody Map<String, String> body) {
        return ApiResponse.success("报销记录审批完成", employeeManagementService.auditReimbursement(
                JwtInterceptor.getLoginUsername(request), JwtInterceptor.getLoginUserType(request),
                id, body == null ? null : body.get("status")));
    }

    @Operation(summary = "删除报销记录")
    @DeleteMapping("/reimbursements/{id}")
    public ApiResponse<Void> deleteReimbursement(@PathVariable Long id) {
        employeeManagementService.deleteReimbursement(id);
        return ApiResponse.success("报销记录已删除", null);
    }
}
