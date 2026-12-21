package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.AttendanceRecordMapper;
import com.example.javacustom.mapper.BusinessTripMapper;
import com.example.javacustom.mapper.FieldWorkRecordMapper;
import com.example.javacustom.mapper.LeaveRecordMapper;
import com.example.javacustom.mapper.OvertimeRecordMapper;
import com.example.javacustom.mapper.ReimbursementRecordMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.service.AmapAddressService;
import com.example.javacustom.service.EmployeeManagementService;
import com.example.javacustom.service.SysDictService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import com.example.javacustom.support.EmployeeAttendanceStatus;
import com.example.javacustom.support.EmployeeAuditStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 员工管理域 Service 实现。
 * <p>
 * 可见性规则：
 * <ul>
 *     <li>ADMIN：可查看全部，支持按职员 ID 筛选；</li>
 *     <li>leader 角色（sys_role id=1）：可查看并审批本部门（sys_staff.dept 相同）职员的全部记录，其他部门不可见；</li>
 *     <li>其他职员：强制只看自己名下记录；提交记录时归属强制为本人。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class EmployeeManagementServiceImpl implements EmployeeManagementService {

    /** leader 角色标识，需与 sys_staff.role 字段值（sys_role id）保持一致 */
    private static final String LEADER_ROLE = "1";

    /** 日期时间展示格式（yyyy-MM-dd HH:mm） */
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AttendanceRecordMapper attendanceMapper;
    private final AmapAddressService amapAddressService;
    private final LeaveRecordMapper leaveMapper;
    private final OvertimeRecordMapper overtimeMapper;
    private final BusinessTripMapper tripMapper;
    private final FieldWorkRecordMapper fieldworkMapper;
    private final ReimbursementRecordMapper reimbursementMapper;
    private final SysStaffMapper staffMapper;
    private final SysDictService sysDictService;

    // ==================== 考勤记录 ====================

    @Override
    public IPage<AttendanceRecord> attendancePage(String username, String userType, long current, long size,
                                                  Long staffId, LocalDate startDate, LocalDate endDate) {
        List<Long> visible = resolveVisibleStaffIds(username, userType, staffId);
        if (visible != null && visible.isEmpty()) {
            return emptyPage(current, size);
        }
        LambdaQueryWrapper<AttendanceRecord> wrapper = new LambdaQueryWrapper<AttendanceRecord>()
                .in(visible != null, AttendanceRecord::getStaffId, visible)
                .ge(startDate != null, AttendanceRecord::getWorkDate, startDate)
                .le(endDate != null, AttendanceRecord::getWorkDate, endDate)
                .orderByDesc(AttendanceRecord::getWorkDate)
                .orderByAsc(AttendanceRecord::getStaffId);
        IPage<AttendanceRecord> page = attendanceMapper.selectPage(new Page<>(current, size), wrapper);
        fillStaffNames(page.getRecords(), AttendanceRecord::getStaffId, AttendanceRecord::setStaffName);
        return page;
    }

    @Override
    public String attendanceAddress(String username, String userType, Long id, String punch) {
        AttendanceRecord record = requireAttendance(id);
        List<Long> visible = resolveVisibleStaffIds(username, userType, null);
        if (visible != null && !visible.contains(record.getStaffId())) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "无权查看该打卡位置");
        }
        return switch (punch) {
            case "checkIn" -> amapAddressService.lookup(record.getCheckInLongitude(), record.getCheckInLatitude());
            case "checkOut" -> amapAddressService.lookup(record.getCheckOutLongitude(), record.getCheckOutLatitude());
            default -> throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "打卡类型无效");
        };
    }

    @Override
    public AttendanceRecord createAttendance(String username, String userType, AttendanceRecordDto dto) {
        Long staffId = resolveCreateStaffId(username, userType, dto.getStaffId());
        assertTimeRange(dto.getCheckIn(), dto.getCheckOut(), "下班打卡时间不能早于上班打卡时间");
        AttendanceRecord existing = attendanceMapper.selectOne(new LambdaQueryWrapper<AttendanceRecord>()
                .eq(AttendanceRecord::getStaffId, staffId)
                .eq(AttendanceRecord::getWorkDate, dto.getWorkDate()));
        if (existing != null) {
            // 被驳回的补卡允许重新提交；其余情况请直接编辑原记录（仅管理员可编辑）
            if (!"ADMIN".equals(userType) && EmployeeAuditStatus.REJECTED.equals(existing.getStatus())) {
                existing.setCheckIn(dto.getCheckIn());
                existing.setCheckOut(dto.getCheckOut());
                existing.setRemark(dto.getRemark());
                existing.setStatus(EmployeeAuditStatus.PENDING);
                attendanceMapper.updateById(existing);
                return existing;
            }
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "该员工当日已有考勤记录，请直接编辑原记录");
        }
        AttendanceRecord record = new AttendanceRecord();
        record.setStaffId(staffId);
        record.setWorkDate(dto.getWorkDate());
        record.setCheckIn(dto.getCheckIn());
        record.setCheckOut(dto.getCheckOut());
        record.setRemark(dto.getRemark());
        // 管理员补录直接生效；职员补录进入待审批
        record.setStatus("ADMIN".equals(userType) ? EmployeeAuditStatus.APPROVED : EmployeeAuditStatus.PENDING);
        attendanceMapper.insert(record);
        return record;
    }

    @Override
    public AttendanceRecord punchAttendance(String username, String userType, AttendancePunchDto dto) {
        Long staffId = resolveCreateStaffId(username, userType, dto == null ? null : dto.getStaffId());
        BigDecimal longitude = dto == null ? null : dto.getLongitude();
        BigDecimal latitude = dto == null ? null : dto.getLatitude();
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        AttendanceRecord existing = attendanceMapper.selectOne(new LambdaQueryWrapper<AttendanceRecord>()
                .eq(AttendanceRecord::getStaffId, staffId)
                .eq(AttendanceRecord::getWorkDate, today));
        if (existing == null) {
            // 当日首次打卡：新建考勤记录（上班卡），直接生效
            AttendanceRecord record = new AttendanceRecord();
            record.setStaffId(staffId);
            record.setWorkDate(today);
            record.setCheckIn(now);
            record.setCheckInLongitude(longitude);
            record.setCheckInLatitude(latitude);
            record.setStatus(EmployeeAuditStatus.APPROVED);
            attendanceMapper.insert(record);
            return record;
        }
        if (existing.getCheckOut() != null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "今日已完成上下班打卡，无需重复打卡");
        }
        if (existing.getCheckIn() == null) {
            // 当日记录缺少上班打卡时间（如后台补录未填）：本次打卡补作上班卡
            existing.setCheckIn(now);
            existing.setCheckInLongitude(longitude);
            existing.setCheckInLatitude(latitude);
        } else {
            // 当日已有上班打卡：本次打卡视为下班卡，更新下班时间与位置
            existing.setCheckOut(now);
            existing.setCheckOutLongitude(longitude);
            existing.setCheckOutLatitude(latitude);
        }
        existing.setStatus(EmployeeAuditStatus.APPROVED);
        attendanceMapper.updateById(existing);
        return existing;
    }

    @Override
    public AttendanceRecord auditAttendance(String username, String userType, Long id, String status) {
        AttendanceRecord record = requireAttendance(id);
        assertAuditor(username, userType, "考勤补卡", record.getStaffId());
        assertAuditStatus(status);
        record.setStatus(status);
        attendanceMapper.updateById(record);
        return record;
    }

    @Override
    public AttendanceRecord updateAttendance(Long id, AttendanceRecordDto dto) {
        AttendanceRecord record = requireAttendance(id);
        assertTimeRange(dto.getCheckIn(), dto.getCheckOut(), "下班打卡时间不能早于上班打卡时间");
        if (dto.getWorkDate() != null) {
            long duplicated = attendanceMapper.selectCount(new LambdaQueryWrapper<AttendanceRecord>()
                    .eq(AttendanceRecord::getStaffId, record.getStaffId())
                    .eq(AttendanceRecord::getWorkDate, dto.getWorkDate())
                    .ne(AttendanceRecord::getId, id));
            if (duplicated > 0) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "该员工当日已有考勤记录");
            }
            record.setWorkDate(dto.getWorkDate());
        }
        if (dto.getCheckIn() != null) {
            record.setCheckIn(dto.getCheckIn());
        }
        if (dto.getCheckOut() != null) {
            record.setCheckOut(dto.getCheckOut());
        }
        if (StringUtils.hasText(dto.getRemark())) {
            record.setRemark(dto.getRemark());
        }
        attendanceMapper.updateById(record);
        return record;
    }

    @Override
    public void deleteAttendance(Long id) {
        if (attendanceMapper.deleteById(id) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "考勤记录不存在");
        }
    }

    // ==================== 员工状态 ====================

    @Override
    public IPage<EmployeeStatusDto> statusPage(String username, String userType, long current, long size,
                                               LocalDate date, Long staffId) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        List<Long> visible = resolveVisibleStaffIds(username, userType, staffId);
        if (visible != null && visible.isEmpty()) {
            return emptyPage(current, size);
        }

        List<SysStaff> staffList = staffMapper.selectList(new LambdaQueryWrapper<SysStaff>()
                .in(visible != null, SysStaff::getId, visible)
                .orderByAsc(SysStaff::getId));

        // 上下班时间实时取字典配置（work_start_time / work_end_time），修改字典后立即生效
        LocalTime workStartTime = sysDictService.getWorkStartTime();
        LocalTime workEndTime = sysDictService.getWorkEndTime();

        // 当日考勤记录（staffId -> 记录）
        Map<Long, AttendanceRecord> attendanceMap = attendanceMapper.selectList(
                        new LambdaQueryWrapper<AttendanceRecord>().eq(AttendanceRecord::getWorkDate, targetDate))
                .stream().collect(Collectors.toMap(AttendanceRecord::getStaffId, Function.identity(), (a, b) -> a));

        // 覆盖当日的已批准请假，按最新提交优先（staffId -> 最新一条记录）
        Map<Long, LeaveRecord> leaveMap = leaveMapper.selectList(new LambdaQueryWrapper<LeaveRecord>()
                        .eq(LeaveRecord::getStatus, EmployeeAuditStatus.APPROVED)
                        .lt(LeaveRecord::getStartTime, targetDate.plusDays(1).atStartOfDay())
                        .ge(LeaveRecord::getEndTime, targetDate.atStartOfDay())
                        .orderByDesc(LeaveRecord::getId))
                .stream().collect(Collectors.toMap(LeaveRecord::getStaffId, Function.identity(), (a, b) -> a));

        List<EmployeeStatusDto> all = staffList.stream()
                .map(staff -> buildStatus(staff, targetDate,
                        attendanceMap.get(staff.getId()), leaveMap.get(staff.getId()),
                        workStartTime, workEndTime))
                .toList();
        return paginate(all, current, size);
    }

    // ==================== 请假 ====================

    @Override
    public IPage<LeaveRecord> leavePage(String username, String userType, long current, long size,
                                        Long staffId, String status, LocalDate startDate, LocalDate endDate) {
        List<Long> visible = resolveVisibleStaffIds(username, userType, staffId);
        if (visible != null && visible.isEmpty()) {
            return emptyPage(current, size);
        }
        LambdaQueryWrapper<LeaveRecord> wrapper = new LambdaQueryWrapper<LeaveRecord>()
                .in(visible != null, LeaveRecord::getStaffId, visible)
                .eq(StringUtils.hasText(status), LeaveRecord::getStatus, status)
                .orderByDesc(LeaveRecord::getId);
        // 注意：条件构造器参数会先求值，必须先判空再调用日期方法，避免 startDate/endDate 为 null 时 NPE
        if (startDate != null) {
            wrapper.ge(LeaveRecord::getStartTime, startDate.atStartOfDay());
        }
        if (endDate != null) {
            wrapper.lt(LeaveRecord::getStartTime, endDate.plusDays(1).atStartOfDay());
        }
        IPage<LeaveRecord> page = leaveMapper.selectPage(new Page<>(current, size), wrapper);
        fillStaffNames(page.getRecords(), LeaveRecord::getStaffId, LeaveRecord::setStaffName);
        return page;
    }

    @Override
    public LeaveRecord createLeave(String username, String userType, LeaveRecordDto dto) {
        Long staffId = resolveCreateStaffId(username, userType, dto.getStaffId());
        assertTimeRange(dto.getStartTime(), dto.getEndTime(), "请假结束时间不能早于开始时间");
        LeaveRecord record = new LeaveRecord();
        record.setStaffId(staffId);
        record.setLeaveType(dto.getLeaveType());
        record.setStartTime(dto.getStartTime());
        record.setEndTime(dto.getEndTime());
        record.setReason(dto.getReason());
        record.setStatus(EmployeeAuditStatus.PENDING);
        leaveMapper.insert(record);
        return record;
    }

    @Override
    public LeaveRecord updateLeave(Long id, LeaveRecordDto dto) {
        LeaveRecord record = requireLeave(id);
        assertTimeRange(dto.getStartTime(), dto.getEndTime(), "请假结束时间不能早于开始时间");
        if (StringUtils.hasText(dto.getLeaveType())) {
            record.setLeaveType(dto.getLeaveType());
        }
        if (dto.getStartTime() != null) {
            record.setStartTime(dto.getStartTime());
        }
        if (dto.getEndTime() != null) {
            record.setEndTime(dto.getEndTime());
        }
        if (StringUtils.hasText(dto.getReason())) {
            record.setReason(dto.getReason());
        }
        leaveMapper.updateById(record);
        return record;
    }

    @Override
    public LeaveRecord auditLeave(String username, String userType, Long id, String status) {
        LeaveRecord record = requireLeave(id);
        assertAuditor(username, userType, "请假", record.getStaffId());
        assertAuditStatus(status);
        record.setStatus(status);
        leaveMapper.updateById(record);
        return record;
    }

    @Override
    public void deleteLeave(Long id) {
        if (leaveMapper.deleteById(id) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "请假记录不存在");
        }
    }

    // ==================== 加班 ====================

    @Override
    public IPage<OvertimeRecord> overtimePage(String username, String userType, long current, long size,
                                              Long staffId, LocalDate startDate, LocalDate endDate) {
        List<Long> visible = resolveVisibleStaffIds(username, userType, staffId);
        if (visible != null && visible.isEmpty()) {
            return emptyPage(current, size);
        }
        LambdaQueryWrapper<OvertimeRecord> wrapper = new LambdaQueryWrapper<OvertimeRecord>()
                .in(visible != null, OvertimeRecord::getStaffId, visible)
                .ge(startDate != null, OvertimeRecord::getWorkDate, startDate)
                .le(endDate != null, OvertimeRecord::getWorkDate, endDate)
                .orderByDesc(OvertimeRecord::getId);
        IPage<OvertimeRecord> page = overtimeMapper.selectPage(new Page<>(current, size), wrapper);
        fillStaffNames(page.getRecords(), OvertimeRecord::getStaffId, OvertimeRecord::setStaffName);
        return page;
    }

    @Override
    public OvertimeRecord createOvertime(String username, String userType, OvertimeRecordDto dto) {
        Long staffId = resolveCreateStaffId(username, userType, dto.getStaffId());
        if (!dto.getEndTime().isAfter(dto.getStartTime())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "加班结束时间必须晚于开始时间");
        }
        OvertimeRecord record = new OvertimeRecord();
        record.setStaffId(staffId);
        record.setWorkDate(dto.getWorkDate());
        record.setStartTime(dto.getStartTime());
        record.setEndTime(dto.getEndTime());
        record.setHours(computeHours(dto.getStartTime(), dto.getEndTime()));
        record.setReason(dto.getReason());
        overtimeMapper.insert(record);
        return record;
    }

    @Override
    public OvertimeRecord updateOvertime(Long id, OvertimeRecordDto dto) {
        OvertimeRecord record = requireOvertime(id);
        if (dto.getStartTime() != null) {
            record.setStartTime(dto.getStartTime());
        }
        if (dto.getEndTime() != null) {
            record.setEndTime(dto.getEndTime());
        }
        if (dto.getWorkDate() != null) {
            record.setWorkDate(dto.getWorkDate());
        }
        if (StringUtils.hasText(dto.getReason())) {
            record.setReason(dto.getReason());
        }
        if (record.getStartTime() != null && record.getEndTime() != null
                && !record.getEndTime().isAfter(record.getStartTime())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "加班结束时间必须晚于开始时间");
        }
        if (record.getStartTime() != null && record.getEndTime() != null) {
            record.setHours(computeHours(record.getStartTime(), record.getEndTime()));
        }
        overtimeMapper.updateById(record);
        return record;
    }

    @Override
    public void deleteOvertime(Long id) {
        if (overtimeMapper.deleteById(id) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "加班记录不存在");
        }
    }

    // ==================== 出差 ====================

    @Override
    public IPage<BusinessTrip> tripPage(String username, String userType, long current, long size,
                                        Long staffId, LocalDate startDate, LocalDate endDate) {
        List<Long> visible = resolveVisibleStaffIds(username, userType, staffId);
        if (visible != null && visible.isEmpty()) {
            return emptyPage(current, size);
        }
        LambdaQueryWrapper<BusinessTrip> wrapper = new LambdaQueryWrapper<BusinessTrip>()
                .in(visible != null, BusinessTrip::getStaffId, visible)
                .ge(startDate != null, BusinessTrip::getStartDate, startDate)
                .le(endDate != null, BusinessTrip::getStartDate, endDate)
                .orderByDesc(BusinessTrip::getId);
        IPage<BusinessTrip> page = tripMapper.selectPage(new Page<>(current, size), wrapper);
        fillStaffNames(page.getRecords(), BusinessTrip::getStaffId, BusinessTrip::setStaffName);
        return page;
    }

    @Override
    public BusinessTrip createTrip(String username, String userType, BusinessTripDto dto) {
        Long staffId = resolveCreateStaffId(username, userType, dto.getStaffId());
        if (dto.getEndDate().isBefore(dto.getStartDate())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "出差结束日期不能早于开始日期");
        }
        BusinessTrip record = new BusinessTrip();
        record.setStaffId(staffId);
        record.setDestination(dto.getDestination());
        record.setStartDate(dto.getStartDate());
        record.setEndDate(dto.getEndDate());
        record.setReason(dto.getReason());
        tripMapper.insert(record);
        return record;
    }

    @Override
    public BusinessTrip updateTrip(Long id, BusinessTripDto dto) {
        BusinessTrip record = requireTrip(id);
        if (StringUtils.hasText(dto.getDestination())) {
            record.setDestination(dto.getDestination());
        }
        if (dto.getStartDate() != null) {
            record.setStartDate(dto.getStartDate());
        }
        if (dto.getEndDate() != null) {
            record.setEndDate(dto.getEndDate());
        }
        if (record.getStartDate() != null && record.getEndDate() != null
                && record.getEndDate().isBefore(record.getStartDate())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "出差结束日期不能早于开始日期");
        }
        if (StringUtils.hasText(dto.getReason())) {
            record.setReason(dto.getReason());
        }
        tripMapper.updateById(record);
        return record;
    }

    @Override
    public void deleteTrip(Long id) {
        if (tripMapper.deleteById(id) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "出差记录不存在");
        }
    }

    // ==================== 外勤 ====================

    @Override
    public IPage<FieldWorkRecord> fieldworkPage(String username, String userType, long current, long size,
                                                Long staffId, LocalDate startDate, LocalDate endDate) {
        List<Long> visible = resolveVisibleStaffIds(username, userType, staffId);
        if (visible != null && visible.isEmpty()) {
            return emptyPage(current, size);
        }
        LambdaQueryWrapper<FieldWorkRecord> wrapper = new LambdaQueryWrapper<FieldWorkRecord>()
                .in(visible != null, FieldWorkRecord::getStaffId, visible)
                .ge(startDate != null, FieldWorkRecord::getWorkDate, startDate)
                .le(endDate != null, FieldWorkRecord::getWorkDate, endDate)
                .orderByDesc(FieldWorkRecord::getId);
        IPage<FieldWorkRecord> page = fieldworkMapper.selectPage(new Page<>(current, size), wrapper);
        fillStaffNames(page.getRecords(), FieldWorkRecord::getStaffId, FieldWorkRecord::setStaffName);
        return page;
    }

    @Override
    public FieldWorkRecord createFieldwork(String username, String userType, FieldWorkRecordDto dto) {
        Long staffId = resolveCreateStaffId(username, userType, dto.getStaffId());
        assertTimeRange(dto.getStartTime(), dto.getEndTime(), "外勤结束时间不能早于开始时间");
        FieldWorkRecord record = new FieldWorkRecord();
        record.setStaffId(staffId);
        record.setWorkDate(dto.getWorkDate());
        record.setLocation(dto.getLocation());
        record.setStartTime(dto.getStartTime());
        record.setEndTime(dto.getEndTime());
        record.setReason(dto.getReason());
        fieldworkMapper.insert(record);
        return record;
    }

    @Override
    public FieldWorkRecord updateFieldwork(Long id, FieldWorkRecordDto dto) {
        FieldWorkRecord record = requireFieldwork(id);
        assertTimeRange(dto.getStartTime(), dto.getEndTime(), "外勤结束时间不能早于开始时间");
        if (dto.getWorkDate() != null) {
            record.setWorkDate(dto.getWorkDate());
        }
        if (StringUtils.hasText(dto.getLocation())) {
            record.setLocation(dto.getLocation());
        }
        if (dto.getStartTime() != null) {
            record.setStartTime(dto.getStartTime());
        }
        if (dto.getEndTime() != null) {
            record.setEndTime(dto.getEndTime());
        }
        if (StringUtils.hasText(dto.getReason())) {
            record.setReason(dto.getReason());
        }
        fieldworkMapper.updateById(record);
        return record;
    }

    @Override
    public void deleteFieldwork(Long id) {
        if (fieldworkMapper.deleteById(id) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "外勤记录不存在");
        }
    }

    // ==================== 报销 ====================

    @Override
    public IPage<ReimbursementRecord> reimbursementPage(String username, String userType, long current, long size,
                                                        Long staffId, String status,
                                                        LocalDate startDate, LocalDate endDate) {
        List<Long> visible = resolveVisibleStaffIds(username, userType, staffId);
        if (visible != null && visible.isEmpty()) {
            return emptyPage(current, size);
        }
        LambdaQueryWrapper<ReimbursementRecord> wrapper = new LambdaQueryWrapper<ReimbursementRecord>()
                .in(visible != null, ReimbursementRecord::getStaffId, visible)
                .eq(StringUtils.hasText(status), ReimbursementRecord::getStatus, status)
                .ge(startDate != null, ReimbursementRecord::getOccurredDate, startDate)
                .le(endDate != null, ReimbursementRecord::getOccurredDate, endDate)
                .orderByDesc(ReimbursementRecord::getId);
        IPage<ReimbursementRecord> page = reimbursementMapper.selectPage(new Page<>(current, size), wrapper);
        fillStaffNames(page.getRecords(), ReimbursementRecord::getStaffId, ReimbursementRecord::setStaffName);
        return page;
    }

    @Override
    public ReimbursementRecord createReimbursement(String username, String userType, ReimbursementRecordDto dto) {
        Long staffId = resolveCreateStaffId(username, userType, dto.getStaffId());
        ReimbursementRecord record = new ReimbursementRecord();
        record.setStaffId(staffId);
        record.setCategory(dto.getCategory());
        record.setAmount(dto.getAmount());
        record.setOccurredDate(dto.getOccurredDate());
        record.setReason(dto.getReason());
        record.setStatus(EmployeeAuditStatus.PENDING);
        reimbursementMapper.insert(record);
        return record;
    }

    @Override
    public ReimbursementRecord updateReimbursement(Long id, ReimbursementRecordDto dto) {
        ReimbursementRecord record = requireReimbursement(id);
        if (StringUtils.hasText(dto.getCategory())) {
            record.setCategory(dto.getCategory());
        }
        if (dto.getAmount() != null) {
            if (dto.getAmount().compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "报销金额不能为负数");
            }
            record.setAmount(dto.getAmount());
        }
        if (dto.getOccurredDate() != null) {
            record.setOccurredDate(dto.getOccurredDate());
        }
        if (StringUtils.hasText(dto.getReason())) {
            record.setReason(dto.getReason());
        }
        reimbursementMapper.updateById(record);
        return record;
    }

    @Override
    public ReimbursementRecord auditReimbursement(String username, String userType, Long id, String status) {
        ReimbursementRecord record = requireReimbursement(id);
        assertAuditor(username, userType, "报销", record.getStaffId());
        assertAuditStatus(status);
        record.setStatus(status);
        reimbursementMapper.updateById(record);
        return record;
    }

    @Override
    public void deleteReimbursement(Long id) {
        if (reimbursementMapper.deleteById(id) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "报销记录不存在");
        }
    }

    // ==================== 私有工具 ====================

    /**
     * 解析当前用户的可见职员范围，并叠加请求中的职员 ID 筛选：
     * <ul>
     *     <li>ADMIN：不限制（返回 null 表示全部）；携带 staffId 则只看该职员；</li>
     *     <li>leader（同部门）：本部门（sys_staff.dept 相同）全部职员；</li>
     *     <li>其他职员：仅本人。</li>
     * </ul>
     * 请求的 staffId 不在可见范围内时返回空集合（查询结果为空）。
     *
     * @param username     当前登录用户名
     * @param userType     当前登录主体类型
     * @param staffIdParam 请求携带的职员 ID 筛选
     * @return 可见职员 ID 集合；null 表示不限制
     */
    private List<Long> resolveVisibleStaffIds(String username, String userType, Long staffIdParam) {
        if ("ADMIN".equals(userType)) {
            return staffIdParam == null ? null : List.of(staffIdParam);
        }
        SysStaff staff = currentStaff(username);
        List<Long> scope;
        if (LEADER_ROLE.equals(staff.getRole()) && StringUtils.hasText(staff.getDept())) {
            // leader 可见并审批本部门全部职员的记录
            scope = staffMapper.selectList(new LambdaQueryWrapper<SysStaff>()
                            .eq(SysStaff::getDept, staff.getDept()))
                    .stream().map(SysStaff::getId).toList();
        } else {
            scope = List.of(staff.getId());
        }
        if (staffIdParam == null) {
            return scope;
        }
        return scope.contains(staffIdParam) ? List.of(staffIdParam) : List.of();
    }

    /**
     * 构造空分页结果（可见范围内无匹配职员时使用）。
     *
     * @param current 页码
     * @param size    每页条数
     * @return 空分页对象
     */
    private <T> IPage<T> emptyPage(long current, long size) {
        return new Page<>(Math.max(current, 1), Math.max(size, 1));
    }

    /**
     * 批量回填职员姓名：按记录中的职员 ID 一次性查出 sys_staff 姓名并写入记录的 staffName 字段。
     *
     * @param records       记录列表
     * @param staffIdGetter 取职员 ID 的函数
     * @param nameSetter    写姓名的函数
     * @param <T>           记录类型
     */
    private <T> void fillStaffNames(List<T> records, Function<T, Long> staffIdGetter, BiConsumer<T, String> nameSetter) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Set<Long> staffIds = records.stream()
                .map(staffIdGetter)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (staffIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameMap = staffMapper.selectBatchIds(staffIds).stream()
                .collect(Collectors.toMap(SysStaff::getId,
                        staff -> staff.getName() == null ? "" : staff.getName(), (a, b) -> a));
        for (T record : records) {
            Long staffId = staffIdGetter.apply(record);
            if (staffId != null) {
                nameSetter.accept(record, nameMap.get(staffId));
            }
        }
    }

    /**
     * 解析新建记录归属：ADMIN 必须显式指定职员 ID，职员提交时强制归属为本人。
     *
     * @param username 当前登录用户名
     * @param userType 当前登录主体类型
     * @param dtoStaffId 请求携带的职员 ID
     * @return 生效的职员 ID
     */
    private Long resolveCreateStaffId(String username, String userType, Long dtoStaffId) {
        if ("ADMIN".equals(userType)) {
            if (dtoStaffId == null) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "请指定记录所属职员 ID");
            }
            return dtoStaffId;
        }
        return currentStaff(username).getId();
    }

    /**
     * 校验审批人：管理员可审批全部；leader 仅可审批本部门（sys_staff.dept 相同）职员的记录。
     *
     * @param username    当前登录用户名
     * @param userType    当前登录主体类型
     * @param target      审批对象名称，用于提示文案
     * @param ownerStaffId 记录所属职员 ID
     */
    private void assertAuditor(String username, String userType, String target, Long ownerStaffId) {
        if ("ADMIN".equals(userType)) {
            return;
        }
        SysStaff staff = currentStaff(username);
        if (!LEADER_ROLE.equals(staff.getRole())) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN,
                    "仅管理员或 leader 角色可审批" + target + "记录");
        }
        SysStaff owner = ownerStaffId == null ? null : staffMapper.selectById(ownerStaffId);
        if (owner == null || !StringUtils.hasText(staff.getDept())
                || !staff.getDept().equals(owner.getDept())) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN,
                    "仅可审批本部门职员的" + target + "记录");
        }
    }

    /**
     * 根据用户名获取当前登录员工。
     */
    private SysStaff currentStaff(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "未登录，请先登录");
        }
        SysStaff staff = staffMapper.selectOne(
                new LambdaQueryWrapper<SysStaff>().eq(SysStaff::getUsername, username));
        if (staff == null) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "员工不存在");
        }
        return staff;
    }

    /**
     * 计算单个员工的当日状态（实时规则）。
     * <ol>
     *     <li>最新已批准请假：当前时间处于请假时段内（历史/未来日期按是否覆盖当日）-> 请假；</li>
     *     <li>否则根据当日最新考勤记录推算：无有效打卡 -> 迟到；</li>
     *     <li>上班打卡晚于上班时间 -> 迟到；</li>
     *     <li>已打下班卡：早于下班时间 -> 早退，否则 -> 下班；</li>
     *     <li>未打下班卡：已过下班时间 -> 未退，否则 -> 准点。</li>
     * </ol>
     *
     * @param staff          员工
     * @param date           状态日期
     * @param attendance     当日考勤记录，可为 null
     * @param leave          覆盖当日的已批准请假（最新一条），可为 null
     * @param workStartTime  上班时间（字典配置）
     * @param workEndTime    下班时间（字典配置）
     * @return 员工状态 DTO
     */
    private EmployeeStatusDto buildStatus(SysStaff staff, LocalDate date,
                                          AttendanceRecord attendance, LeaveRecord leave,
                                          LocalTime workStartTime, LocalTime workEndTime) {
        EmployeeStatusDto dto = new EmployeeStatusDto();
        dto.setStaffId(staff.getId());
        dto.setStaffName(staff.getName());
        dto.setDept(staff.getDept());
        dto.setDate(date);

        LocalDateTime now = LocalDateTime.now();

        // 1. 最新已批准请假：精确到时间点判定——仅当当前时间落在请假时段 [startTime, endTime] 内才是请假；
        //    其他日期按是否覆盖当日判定
        if (leave != null) {
            boolean inLeavePeriod = !date.equals(now.toLocalDate())
                    || (!now.isBefore(leave.getStartTime()) && !now.isAfter(leave.getEndTime()));
            if (inLeavePeriod) {
                dto.setStatus(EmployeeAttendanceStatus.LEAVE);
                dto.setDetail("已批准请假：" + leave.getLeaveType() + "（"
                        + leave.getStartTime().format(DATE_TIME_FORMATTER) + " ~ "
                        + leave.getEndTime().format(DATE_TIME_FORMATTER) + "）");
                return dto;
            }
        }

        if (attendance != null) {
            dto.setCheckIn(attendance.getCheckIn());
            dto.setCheckOut(attendance.getCheckOut());
            // 1.5 补卡未审批通过（待审批/已驳回）不参与状态计算，按无打卡处理
            if (!EmployeeAuditStatus.APPROVED.equals(attendance.getStatus())) {
                dto.setStatus(EmployeeAttendanceStatus.LATE);
                dto.setDetail(EmployeeAuditStatus.PENDING.equals(attendance.getStatus())
                        ? "补卡待审批，暂按无打卡默认迟到"
                        : "补卡已驳回，默认迟到");
                return dto;
            }
        }

        // 2. 无有效打卡数据 -> 迟到（NFC 终端尚未接入，统一视为迟到）
        if (attendance == null || attendance.getCheckIn() == null) {
            dto.setStatus(EmployeeAttendanceStatus.LATE);
            dto.setDetail("暂无打卡数据，默认迟到（NFC 终端尚未接入）");
            return dto;
        }

        LocalDateTime workStart = date.atTime(workStartTime);
        LocalDateTime workEnd = date.atTime(workEndTime);

        // 3. 上班打卡晚于上班时间 -> 迟到
        if (attendance.getCheckIn().isAfter(workStart)) {
            dto.setStatus(EmployeeAttendanceStatus.LATE);
            dto.setDetail("上班打卡晚于 " + workStartTime);
            return dto;
        }

        // 4. 已打下班卡：早于下班时间 -> 早退，否则 -> 下班
        if (attendance.getCheckOut() != null) {
            if (attendance.getCheckOut().isBefore(workEnd)) {
                dto.setStatus(EmployeeAttendanceStatus.EARLY_LEAVE);
                dto.setDetail("下班打卡早于 " + workEndTime);
            } else {
                dto.setStatus(EmployeeAttendanceStatus.OFF_WORK);
                dto.setDetail("已打下班卡");
            }
            return dto;
        }

        // 5. 已按时上班但未打下班卡：已过下班时间 -> 未退，否则 -> 准点
        if (now.isAfter(workEnd)) {
            dto.setStatus(EmployeeAttendanceStatus.NOT_LEFT);
            dto.setDetail("已过下班时间 " + workEndTime + " 仍未打下班卡");
        } else {
            dto.setStatus(EmployeeAttendanceStatus.ON_TIME);
            dto.setDetail("已按时打卡，在岗中");
        }
        return dto;
    }

    /**
     * 内存分页工具。
     *
     * @param list    全量数据
     * @param current 页码
     * @param size    每页条数
     * @return 分页结果
     */
    private <T> IPage<T> paginate(List<T> list, long current, long size) {
        long safeSize = Math.max(size, 1);
        Page<T> page = new Page<>(Math.max(current, 1), safeSize);
        page.setTotal(list.size());
        int from = (int) Math.min((Math.max(current, 1) - 1) * safeSize, list.size());
        int to = (int) Math.min(Math.max(current, 1) * safeSize, list.size());
        page.setRecords(list.subList(from, to));
        return page;
    }

    /**
     * 校验时间区间：结束时间不能早于开始时间（两者均非空时才校验）。
     *
     * @param start   开始时间，可为 null
     * @param end     结束时间，可为 null
     * @param message 错误提示
     */
    private void assertTimeRange(LocalDateTime start, LocalDateTime end, String message) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, message);
        }
    }

    /**
     * 校验审批状态值是否合法。
     *
     * @param status 审批状态
     */
    private void assertAuditStatus(String status) {
        if (!EmployeeAuditStatus.isValid(status)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "审批状态非法，只能是：" + EmployeeAuditStatus.ALL);
        }
    }

    /**
     * 计算加班时长（小时，两位小数）。
     *
     * @param start 开始时间
     * @param end   结束时间
     * @return 时长
     */
    private BigDecimal computeHours(LocalDateTime start, LocalDateTime end) {
        return BigDecimal.valueOf(Duration.between(start, end).getSeconds())
                .divide(BigDecimal.valueOf(3600), 2, RoundingMode.HALF_UP);
    }

    private AttendanceRecord requireAttendance(Long id) {
        AttendanceRecord record = attendanceMapper.selectById(id);
        if (record == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "考勤记录不存在");
        }
        return record;
    }

    private LeaveRecord requireLeave(Long id) {
        LeaveRecord record = leaveMapper.selectById(id);
        if (record == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "请假记录不存在");
        }
        return record;
    }

    private OvertimeRecord requireOvertime(Long id) {
        OvertimeRecord record = overtimeMapper.selectById(id);
        if (record == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "加班记录不存在");
        }
        return record;
    }

    private BusinessTrip requireTrip(Long id) {
        BusinessTrip record = tripMapper.selectById(id);
        if (record == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "出差记录不存在");
        }
        return record;
    }

    private FieldWorkRecord requireFieldwork(Long id) {
        FieldWorkRecord record = fieldworkMapper.selectById(id);
        if (record == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "外勤记录不存在");
        }
        return record;
    }

    private ReimbursementRecord requireReimbursement(Long id) {
        ReimbursementRecord record = reimbursementMapper.selectById(id);
        if (record == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "报销记录不存在");
        }
        return record;
    }
}
