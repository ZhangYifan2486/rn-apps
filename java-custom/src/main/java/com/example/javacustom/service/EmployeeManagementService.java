package com.example.javacustom.service;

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

import java.time.LocalDate;

/**
 * 员工管理域 Service：考勤记录、员工状态、请假、加班、出差、外勤、报销。
 * <p>
 * 可见性规则：
 * <ul>
 *     <li>管理员（ADMIN）：可查看全部记录，支持按职员 ID 筛选；</li>
 *     <li>leader 角色（sys_role id=1）：可查看并审批本部门（sys_staff.dept 相同）职员的记录；</li>
 *     <li>其他职员：仅能查看自己名下的记录（服务端强制按登录人过滤）。</li>
 * </ul>
 */
public interface EmployeeManagementService {

    // ==================== 考勤记录 ====================

    /**
     * 分页查询考勤记录。
     *
     * @param username  当前登录用户名
     * @param userType  当前登录主体类型（ADMIN / STAFF）
     * @param current   页码
     * @param size      每页条数
     * @param staffId   职员 ID 筛选（职员本人请求时忽略该参数）
     * @param startDate 考勤日期起（含）
     * @param endDate   考勤日期止（含）
     * @return 分页结果
     */
    IPage<AttendanceRecord> attendancePage(String username, String userType, long current, long size,
                                           Long staffId, LocalDate startDate, LocalDate endDate);

    String attendanceAddress(String username, String userType, Long id, String punch);

    /**
     * 新增考勤记录（补录/补卡）：管理员补录直接生效（APPROVED），职员补录进入待审批（PENDING）。
     *
     * @param username 当前登录用户名
     * @param userType 当前登录主体类型
     * @param dto      考勤信息
     * @return 新记录
     */
    AttendanceRecord createAttendance(String username, String userType, AttendanceRecordDto dto);

    /**
     * 员工打卡：每天第一次打卡新建当日考勤记录（上班打卡，直接生效）；
     * 当日已有考勤记录时，再次打卡更新该记录的下班打卡时间。打卡位置经纬度非必填。
     *
     * @param username 当前登录用户名
     * @param userType 当前登录主体类型
     * @param dto      打卡位置信息
     * @return 新建或更新后的考勤记录
     */
    AttendanceRecord punchAttendance(String username, String userType, AttendancePunchDto dto);

    /**
     * 审批考勤补卡（仅管理员或 leader 角色可操作，leader 仅限本部门职员）。
     *
     * @param username 当前登录用户名
     * @param userType 当前登录主体类型
     * @param id       记录 ID
     * @param status   目标审批状态（APPROVED / REJECTED）
     * @return 更新后的记录
     */
    AttendanceRecord auditAttendance(String username, String userType, Long id, String status);

    /**
     * 更新考勤记录。
     *
     * @param id  记录 ID
     * @param dto 考勤信息
     * @return 更新后的记录
     */
    AttendanceRecord updateAttendance(Long id, AttendanceRecordDto dto);

    /**
     * 删除考勤记录。
     *
     * @param id 记录 ID
     */
    void deleteAttendance(Long id);

    // ==================== 员工状态 ====================

    /**
     * 分页查询员工状态（按日期逐人计算）。
     *
     * @param username 当前登录用户名
     * @param userType 当前登录主体类型
     * @param current  页码
     * @param size     每页条数
     * @param date     状态日期，默认今天
     * @param staffId  职员 ID 筛选（职员本人请求时忽略该参数）
     * @return 分页结果
     */
    IPage<EmployeeStatusDto> statusPage(String username, String userType, long current, long size,
                                       LocalDate date, Long staffId);

    // ==================== 请假 ====================

    /**
     * 分页查询请假记录。
     *
     * @param username  当前登录用户名
     * @param userType  当前登录主体类型
     * @param current   页码
     * @param size      每页条数
     * @param staffId   职员 ID 筛选
     * @param status    审批状态筛选
     * @param startDate 请假开始时间起（按开始时间过滤）
     * @param endDate   请假开始时间止
     * @return 分页结果
     */
    IPage<LeaveRecord> leavePage(String username, String userType, long current, long size,
                                 Long staffId, String status, LocalDate startDate, LocalDate endDate);

    /**
     * 新增请假记录（职员提交时归属自动为本人，状态为待审批）。
     *
     * @param username 当前登录用户名
     * @param userType 当前登录主体类型
     * @param dto      请假信息
     * @return 新记录
     */
    LeaveRecord createLeave(String username, String userType, LeaveRecordDto dto);

    /**
     * 更新请假记录。
     *
     * @param id  记录 ID
     * @param dto 请假信息
     * @return 更新后的记录
     */
    LeaveRecord updateLeave(Long id, LeaveRecordDto dto);

    /**
     * 审批请假记录。
     *
     * @param username 当前登录用户名
     * @param userType 当前登录主体类型
     * @param id       记录 ID
     * @param status   目标审批状态（APPROVED / REJECTED）
     * @return 更新后的记录
     */
    LeaveRecord auditLeave(String username, String userType, Long id, String status);

    /**
     * 删除请假记录。
     *
     * @param id 记录 ID
     */
    void deleteLeave(Long id);

    // ==================== 加班 ====================

    /**
     * 分页查询加班记录。
     *
     * @param username  当前登录用户名
     * @param userType  当前登录主体类型
     * @param current   页码
     * @param size      每页条数
     * @param staffId   职员 ID 筛选
     * @param startDate 加班日期起
     * @param endDate   加班日期止
     * @return 分页结果
     */
    IPage<OvertimeRecord> overtimePage(String username, String userType, long current, long size,
                                       Long staffId, LocalDate startDate, LocalDate endDate);

    /**
     * 新增加班记录（时长由服务端计算）。
     *
     * @param username 当前登录用户名
     * @param userType 当前登录主体类型
     * @param dto      加班信息
     * @return 新记录
     */
    OvertimeRecord createOvertime(String username, String userType, OvertimeRecordDto dto);

    /**
     * 更新加班记录（时长重新计算）。
     *
     * @param id  记录 ID
     * @param dto 加班信息
     * @return 更新后的记录
     */
    OvertimeRecord updateOvertime(Long id, OvertimeRecordDto dto);

    /**
     * 删除加班记录。
     *
     * @param id 记录 ID
     */
    void deleteOvertime(Long id);

    // ==================== 出差 ====================

    /**
     * 分页查询出差记录。
     *
     * @param username  当前登录用户名
     * @param userType  当前登录主体类型
     * @param current   页码
     * @param size      每页条数
     * @param staffId   职员 ID 筛选
     * @param startDate 出差开始日期起
     * @param endDate   出差开始日期止
     * @return 分页结果
     */
    IPage<BusinessTrip> tripPage(String username, String userType, long current, long size,
                                 Long staffId, LocalDate startDate, LocalDate endDate);

    /**
     * 新增出差记录。
     *
     * @param username 当前登录用户名
     * @param userType 当前登录主体类型
     * @param dto      出差信息
     * @return 新记录
     */
    BusinessTrip createTrip(String username, String userType, BusinessTripDto dto);

    /**
     * 更新出差记录。
     *
     * @param id  记录 ID
     * @param dto 出差信息
     * @return 更新后的记录
     */
    BusinessTrip updateTrip(Long id, BusinessTripDto dto);

    /**
     * 删除出差记录。
     *
     * @param id 记录 ID
     */
    void deleteTrip(Long id);

    // ==================== 外勤 ====================

    /**
     * 分页查询外勤记录。
     *
     * @param username  当前登录用户名
     * @param userType  当前登录主体类型
     * @param current   页码
     * @param size      每页条数
     * @param staffId   职员 ID 筛选
     * @param startDate 外勤日期起
     * @param endDate   外勤日期止
     * @return 分页结果
     */
    IPage<FieldWorkRecord> fieldworkPage(String username, String userType, long current, long size,
                                         Long staffId, LocalDate startDate, LocalDate endDate);

    /**
     * 新增外勤记录。
     *
     * @param username 当前登录用户名
     * @param userType 当前登录主体类型
     * @param dto      外勤信息
     * @return 新记录
     */
    FieldWorkRecord createFieldwork(String username, String userType, FieldWorkRecordDto dto);

    /**
     * 更新外勤记录。
     *
     * @param id  记录 ID
     * @param dto 外勤信息
     * @return 更新后的记录
     */
    FieldWorkRecord updateFieldwork(Long id, FieldWorkRecordDto dto);

    /**
     * 删除外勤记录。
     *
     * @param id 记录 ID
     */
    void deleteFieldwork(Long id);

    // ==================== 报销 ====================

    /**
     * 分页查询报销记录。
     *
     * @param username  当前登录用户名
     * @param userType  当前登录主体类型
     * @param current   页码
     * @param size      每页条数
     * @param staffId   职员 ID 筛选
     * @param status    审批状态筛选
     * @param startDate 费用发生日期起
     * @param endDate   费用发生日期止
     * @return 分页结果
     */
    IPage<ReimbursementRecord> reimbursementPage(String username, String userType, long current, long size,
                                                 Long staffId, String status, LocalDate startDate, LocalDate endDate);

    /**
     * 新增报销记录（职员提交时归属自动为本人，状态为待审批）。
     *
     * @param username 当前登录用户名
     * @param userType 当前登录主体类型
     * @param dto      报销信息
     * @return 新记录
     */
    ReimbursementRecord createReimbursement(String username, String userType, ReimbursementRecordDto dto);

    /**
     * 更新报销记录。
     *
     * @param id  记录 ID
     * @param dto 报销信息
     * @return 更新后的记录
     */
    ReimbursementRecord updateReimbursement(Long id, ReimbursementRecordDto dto);

    /**
     * 审批报销记录。
     *
     * @param username 当前登录用户名
     * @param userType 当前登录主体类型
     * @param id       记录 ID
     * @param status   目标审批状态（APPROVED / REJECTED）
     * @return 更新后的记录
     */
    ReimbursementRecord auditReimbursement(String username, String userType, Long id, String status);

    /**
     * 删除报销记录。
     *
     * @param id 记录 ID
     */
    void deleteReimbursement(Long id);
}
