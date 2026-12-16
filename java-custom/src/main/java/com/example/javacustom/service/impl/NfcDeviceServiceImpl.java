package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.dto.NfcDeviceDto;
import com.example.javacustom.dto.NfcDeviceIssueToStaffDto;
import com.example.javacustom.dto.NfcDeviceIssueToVisitorDto;
import com.example.javacustom.dto.NfcVerifyDto;
import com.example.javacustom.dto.NfcVerifyResultDto;
import com.example.javacustom.entity.NfcDevice;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.entity.VisitForm;
import com.example.javacustom.entity.Visitor;
import com.example.javacustom.mapper.NfcDeviceMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.mapper.VisitFormMapper;
import com.example.javacustom.mapper.VisitorMapper;
import com.example.javacustom.service.NfcDeviceService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import com.example.javacustom.support.NfcDeviceStatus;
import com.example.javacustom.support.NfcVerifyCode;
import com.example.javacustom.support.VisitFormStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * NFC 设备 Service 实现。
 */
@Service
@RequiredArgsConstructor
public class NfcDeviceServiceImpl extends ServiceImpl<NfcDeviceMapper, NfcDevice> implements NfcDeviceService {

    /** 保安角色标识，需与 sys_staff.role 字段值保持一致 */
    private static final String SECURITY_ROLE = "3";

    private final SysStaffMapper staffMapper;
    private final VisitorMapper visitorMapper;
    private final VisitFormMapper visitFormMapper;

    @Override
    public IPage<NfcDevice> queryPage(long current, long size, String sn, String status,
                                      Long visitorId, Long fromEmployer) {
        LambdaQueryWrapper<NfcDevice> wrapper = new LambdaQueryWrapper<NfcDevice>()
                .like(StringUtils.hasText(sn), NfcDevice::getSn, sn)
                .eq(StringUtils.hasText(status), NfcDevice::getStatus, status)
                .eq(visitorId != null, NfcDevice::getVisitorId, visitorId)
                .eq(fromEmployer != null, NfcDevice::getFromEmployer, fromEmployer)
                .orderByDesc(NfcDevice::getId);
        return page(new Page<>(current, size), wrapper);
    }

    @Override
    public NfcDevice findById(Long id) {
        NfcDevice device = getById(id);
        if (device == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "NFC 设备不存在");
        }
        return device;
    }

    @Override
    public NfcDevice create(NfcDeviceDto dto) {
        assertSnUnique(dto.getSn(), null);
        assertValidStatus(dto.getStatus());
        NfcDevice device = new NfcDevice();
        copyDto(dto, device);
        device.setStatus(StringUtils.hasText(dto.getStatus()) ? dto.getStatus() : NfcDeviceStatus.UNISSUED);
        save(device);
        return device;
    }

    @Override
    public NfcDevice update(Long id, NfcDeviceDto dto) {
        NfcDevice device = findById(id);
        assertSnUnique(dto.getSn(), id);
        assertValidStatus(dto.getStatus());
        // 状态变更必须走状态机白名单，禁止把已回收/已禁用的设备直接改回已发放
        if (StringUtils.hasText(dto.getStatus()) && !dto.getStatus().equals(device.getStatus())) {
            assertCanTransit(device, dto.getStatus());
        }
        copyDto(dto, device);
        if (!updateById(device)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "NFC 设备不存在");
        }
        return device;
    }

    @Override
    public void delete(Long id) {
        if (!removeById(id)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "NFC 设备不存在");
        }
    }

    @Override
    public NfcDevice issueToStaff(String operatorUsername, NfcDeviceIssueToStaffDto dto) {
        SysStaff operator = currentStaff(operatorUsername);
        if (!SECURITY_ROLE.equals(operator.getRole())) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "仅保安角色可给员工发放 NFC 设备");
        }

        SysStaff target = staffMapper.selectById(dto.getStaffId());
        if (target == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "目标员工不存在");
        }

        NfcDevice device = findBySn(dto.getSn());
        if (device != null) {
            assertCanTransit(device, NfcDeviceStatus.ISSUED_TO_STAFF);
            assertTimeRange(dto.getStartTime(), dto.getEndTime());
            device.setFromEmployer(target.getId());
            device.setVisitorId(null);
            device.setStatus(NfcDeviceStatus.ISSUED_TO_STAFF);
            device.setStartTime(dto.getStartTime());
            device.setEndTime(dto.getEndTime());
            if (StringUtils.hasText(dto.getMac())) {
                device.setMac(dto.getMac());
            }
            updateById(device);
            return device;
        }

        device = new NfcDevice();
        device.setSn(dto.getSn());
        device.setMac(dto.getMac());
        device.setFromEmployer(target.getId());
        device.setVisitorId(null);
        device.setStatus(NfcDeviceStatus.ISSUED_TO_STAFF);
        assertTimeRange(dto.getStartTime(), dto.getEndTime());
        device.setStartTime(dto.getStartTime());
        device.setEndTime(dto.getEndTime());
        save(device);
        return device;
    }

    @Override
    public NfcDevice issueToVisitor(String operatorUsername, NfcDeviceIssueToVisitorDto dto) {
        SysStaff operator = currentStaff(operatorUsername);
        NfcDevice device = findById(dto.getDeviceId());

        if (device.getFromEmployer() == null || !device.getFromEmployer().equals(operator.getId())) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "只能发放自己名下的 NFC 设备");
        }
        assertCanTransit(device, NfcDeviceStatus.ISSUED_TO_VISITOR);

        Visitor visitor = visitorMapper.selectById(dto.getVisitorId());
        if (visitor == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "访客不存在");
        }

        device.setVisitorId(visitor.getId());
        device.setStatus(NfcDeviceStatus.ISSUED_TO_VISITOR);
        if (dto.getStartTime() != null) {
            device.setStartTime(dto.getStartTime());
        }
        if (dto.getEndTime() != null) {
            device.setEndTime(dto.getEndTime());
        }
        assertTimeRange(device.getStartTime(), device.getEndTime());
        updateById(device);
        return device;
    }

    @Override
    public NfcDevice recycle(String operatorUsername, Long id) {
        NfcDevice device = findById(id);
        assertOperable(operatorUsername, device, "回收");
        assertCanTransit(device, NfcDeviceStatus.RECYCLED);

        // 回收后解除人员绑定与有效期，卡片回到"已回收"待复用状态
        device.setStatus(NfcDeviceStatus.RECYCLED);
        device.setVisitorId(null);
        device.setStartTime(null);
        device.setEndTime(null);
        if (!updateById(device)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "NFC 设备不存在");
        }
        return device;
    }

    @Override
    public NfcDevice disable(String operatorUsername, Long id) {
        NfcDevice device = findById(id);
        assertOperable(operatorUsername, device, "禁用");
        assertCanTransit(device, NfcDeviceStatus.DISABLED);

        device.setStatus(NfcDeviceStatus.DISABLED);
        if (!updateById(device)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "NFC 设备不存在");
        }
        return device;
    }

    @Override
    public IPage<NfcDevice> queryMyDevices(String username, long current, long size) {
        SysStaff staff = currentStaff(username);
        LambdaQueryWrapper<NfcDevice> wrapper = new LambdaQueryWrapper<NfcDevice>()
                .eq(NfcDevice::getFromEmployer, staff.getId())
                .orderByDesc(NfcDevice::getId);
        return page(new Page<>(current, size), wrapper);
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
     * 根据 SN 查询设备。
     */
    private NfcDevice findBySn(String sn) {
        if (!StringUtils.hasText(sn)) {
            return null;
        }
        return lambdaQuery().eq(NfcDevice::getSn, sn).one();
    }

    /**
     * SN 唯一性校验。
     */
    private void assertSnUnique(String sn, Long excludeId) {
        if (!StringUtils.hasText(sn)) {
            return;
        }
        long count = lambdaQuery()
                .eq(NfcDevice::getSn, sn)
                .ne(excludeId != null, NfcDevice::getId, excludeId)
                .count();
        if (count > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "设备序列号已存在");
        }
    }

    /**
     * 将 DTO 中非空字段复制到实体。
     */
    private void copyDto(NfcDeviceDto dto, NfcDevice device) {
        if (StringUtils.hasText(dto.getSn())) {
            device.setSn(dto.getSn());
        }
        if (StringUtils.hasText(dto.getMac())) {
            device.setMac(dto.getMac());
        }
        if (dto.getVisitorId() != null) {
            device.setVisitorId(dto.getVisitorId());
        }
        if (dto.getFromEmployer() != null) {
            device.setFromEmployer(dto.getFromEmployer());
        }
        if (StringUtils.hasText(dto.getStatus())) {
            device.setStatus(dto.getStatus());
        }
        if (dto.getStartTime() != null) {
            device.setStartTime(dto.getStartTime());
        }
        if (dto.getEndTime() != null) {
            device.setEndTime(dto.getEndTime());
        }
        if (dto.getLastConnect() != null) {
            device.setLastConnect(dto.getLastConnect());
        }
        if (dto.getLastRead() != null) {
            device.setLastRead(dto.getLastRead());
        }
    }

    @Override
    public NfcVerifyResultDto verify(NfcVerifyDto dto) {
        LocalDateTime now = LocalDateTime.now();
        NfcDevice device = findBySn(dto.getSn());
        if (device == null) {
            return buildResult(false, NfcVerifyCode.DEVICE_NOT_FOUND, "设备不存在或 SN 未注册", null, now);
        }

        // 记录读取终端最后一次连接时间与本次读取时间（last_connect / last_read 为 varchar，存 ISO 字符串）
        device.setLastConnect(now.toString());
        device.setLastRead(StringUtils.hasText(dto.getReadTime()) ? dto.getReadTime() : now.toString());
        // 仅在设备尚未绑定 MAC 时用终端上报的 MAC 回填，避免覆盖已绑定的 MAC
        if (StringUtils.hasText(dto.getMac()) && !StringUtils.hasText(device.getMac())) {
            device.setMac(dto.getMac());
        }
        updateById(device);

        // 1. 状态校验
        String status = device.getStatus();
        if (NfcDeviceStatus.DISABLED.equals(status)) {
            return buildResult(false, NfcVerifyCode.DEVICE_DISABLED, "设备已禁用", device, now);
        }
        if (NfcDeviceStatus.RECYCLED.equals(status)) {
            return buildResult(false, NfcVerifyCode.DEVICE_RECYCLED, "设备已回收", device, now);
        }
        if (NfcDeviceStatus.UNISSUED.equals(status)) {
            return buildResult(false, NfcVerifyCode.DEVICE_NOT_ISSUED, "设备未发放", device, now);
        }
        if (!NfcDeviceStatus.ISSUED_TO_STAFF.equals(status) && !NfcDeviceStatus.ISSUED_TO_VISITOR.equals(status)) {
            return buildResult(false, NfcVerifyCode.STATUS_INVALID, "设备状态异常，禁止通行", device, now);
        }

        // 2. 时效校验
        if (device.getStartTime() != null && now.isBefore(device.getStartTime())) {
            return buildResult(false, NfcVerifyCode.NOT_STARTED, "设备未到生效时间", device, now);
        }
        if (device.getEndTime() != null && now.isAfter(device.getEndTime())) {
            return buildResult(false, NfcVerifyCode.EXPIRED, "设备已过有效期", device, now);
        }

        // 3. 卡片-人员关系二次校验：卡发给谁，就必须核对"谁"当前是否仍有资格，避免只认卡不认人
        return NfcDeviceStatus.ISSUED_TO_STAFF.equals(status)
                ? verifyStaffHolder(device, now)
                : verifyVisitorHolder(device, now);
    }

    /**
     * 校验"发给员工"的卡片：持卡员工必须仍然存在（员工离职会被删除记录）。
     *
     * @param device 设备
     * @param now    服务端当前时间
     * @return 校验结果
     */
    private NfcVerifyResultDto verifyStaffHolder(NfcDevice device, LocalDateTime now) {
        SysStaff holder = device.getFromEmployer() == null ? null : staffMapper.selectById(device.getFromEmployer());
        if (holder == null) {
            return buildResult(false, NfcVerifyCode.STAFF_NOT_FOUND, "持卡员工不存在或已离职", device, now);
        }
        NfcVerifyResultDto result = buildResult(true, NfcVerifyCode.PASS, "校验通过，允许通行", device, now);
        result.setHolderName(holder.getName());
        // 员工车辆进出：车牌以员工档案为准，员工可自行维护
        result.setCar(holder.getCar());
        return result;
    }

    /**
     * 校验"发给访客"的卡片：访客必须存在，且必须持有一张已通过、且覆盖当前时间的来访申请单。
     * <p>
     * 这是审批环节与门禁的联动点：申请单被拒绝、撤回或超出时段后，卡片立即失效。
     *
     * @param device 设备
     * @param now    服务端当前时间
     * @return 校验结果
     */
    private NfcVerifyResultDto verifyVisitorHolder(NfcDevice device, LocalDateTime now) {
        Visitor visitor = device.getVisitorId() == null ? null : visitorMapper.selectById(device.getVisitorId());
        if (visitor == null) {
            return buildResult(false, NfcVerifyCode.VISITOR_NOT_FOUND, "设备绑定的访客不存在", device, now);
        }

        List<VisitForm> approvedForms = approvedForms(visitor.getId());
        if (approvedForms.isEmpty()) {
            return buildResult(false, NfcVerifyCode.VISIT_NOT_APPROVED, "访客没有已通过的来访申请单", device, now);
        }
        VisitForm matched = approvedForms.stream()
                .filter(form -> coversNow(form, now))
                .findFirst()
                .orElse(null);
        if (matched == null) {
            return buildResult(false, NfcVerifyCode.VISIT_EXPIRED, "访客不在已审批的来访时段内", device, now);
        }
        NfcVerifyResultDto result = buildResult(true, NfcVerifyCode.PASS, "校验通过，允许通行", device, now);
        result.setVisitFormId(matched.getId());
        result.setHolderName(visitor.getName());
        // 访客车辆进出：车牌取当前命中的这张已通过申请单，一个申请单一个车牌号
        result.setCar(matched.getCar());
        return result;
    }

    /**
     * 查询访客所有"已通过"的申请单，按 ID 倒序（最新的优先）。
     *
     * @param visitorId 访客 ID
     * @return 已通过的申请单列表
     */
    private List<VisitForm> approvedForms(Long visitorId) {
        return visitFormMapper.selectList(new LambdaQueryWrapper<VisitForm>()
                .eq(VisitForm::getVisitorId, visitorId)
                .eq(VisitForm::getStatus, VisitFormStatus.APPROVED)
                .orderByDesc(VisitForm::getId));
    }

    /**
     * 判断申请单的来访时段是否覆盖当前时间；起止时间留空表示该侧不限制。
     *
     * @param form 申请单
     * @param now  服务端当前时间
     * @return true 表示在来访时段内
     */
    private boolean coversNow(VisitForm form, LocalDateTime now) {
        boolean afterStart = form.getStartTime() == null || !now.isBefore(form.getStartTime());
        boolean beforeEnd = form.getEndTime() == null || !now.isAfter(form.getEndTime());
        return afterStart && beforeEnd;
    }

    /**
     * 校验状态值是否为合法状态。
     *
     * @param status 状态值，可为空
     */
    private void assertValidStatus(String status) {
        if (StringUtils.hasText(status) && !NfcDeviceStatus.isValid(status)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "设备状态非法，只能是：" + NfcDeviceStatus.ALL);
        }
    }

    /**
     * 校验状态流转是否被允许。
     *
     * @param device 设备
     * @param target 目标状态
     */
    private void assertCanTransit(NfcDevice device, String target) {
        String current = device.getStatus();
        if (!NfcDeviceStatus.canTransit(current, target)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "设备当前状态[" + current + "]不允许变更为[" + target + "]");
        }
    }

    /**
     * 校验操作人对设备是否具备回收/禁用权限：保安可操作任意设备，其他员工仅可操作自己名下的设备。
     *
     * @param operatorUsername 当前登录员工用户名
     * @param device           设备
     * @param action           操作名称，用于提示文案
     */
    private void assertOperable(String operatorUsername, NfcDevice device, String action) {
        SysStaff operator = currentStaff(operatorUsername);
        if (SECURITY_ROLE.equals(operator.getRole())) {
            return;
        }
        if (device.getFromEmployer() == null || !device.getFromEmployer().equals(operator.getId())) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "只能" + action + "自己名下的 NFC 设备");
        }
    }

    /**
     * 校验有效期区间：结束时间不能早于开始时间。
     *
     * @param startTime 生效时间，可为空
     * @param endTime   失效时间，可为空
     */
    private void assertTimeRange(LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime != null && endTime != null && endTime.isBefore(startTime)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "有效期结束时间不能早于开始时间");
        }
    }

    /**
     * 构建校验结果。
     *
     * @param allowed    是否放行
     * @param resultCode 结果码
     * @param message    结果说明
     * @param device     设备信息，可为 null（SN 未注册时）
     * @param now        服务端当前时间
     * @return 校验结果
     */
    private NfcVerifyResultDto buildResult(boolean allowed, String resultCode, String message,
                                           NfcDevice device, LocalDateTime now) {
        NfcVerifyResultDto result = new NfcVerifyResultDto();
        result.setAllowed(allowed);
        result.setResultCode(resultCode);
        result.setMessage(message);
        result.setServerTime(now);
        if (device != null) {
            result.setDeviceId(device.getId());
            result.setSn(device.getSn());
            result.setStatus(device.getStatus());
            result.setFromEmployer(device.getFromEmployer());
            result.setVisitorId(device.getVisitorId());
            result.setStartTime(device.getStartTime());
            result.setEndTime(device.getEndTime());
            if (device.getEndTime() != null) {
                long remaining = Duration.between(now, device.getEndTime()).getSeconds();
                result.setRemainingSeconds(Math.max(0L, remaining));
            }
        }
        return result;
    }
}
