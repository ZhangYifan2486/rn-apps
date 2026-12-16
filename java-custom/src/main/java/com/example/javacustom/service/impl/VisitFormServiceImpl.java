package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.entity.SysAdmin;
import com.example.javacustom.dto.VisitFormAuditDto;
import com.example.javacustom.dto.VisitFormCreateDto;
import com.example.javacustom.dto.VisitFormUpdateDto;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.entity.VisitForm;
import com.example.javacustom.entity.Visitor;
import com.example.javacustom.mapper.SysAdminMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.mapper.VisitFormMapper;
import com.example.javacustom.mapper.VisitorMapper;
import com.example.javacustom.service.VisitFormService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import com.example.javacustom.support.VisitFormStatus;
import com.example.javacustom.utils.CarPlateUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 访客申请单 Service 实现。
 */
@Service
@RequiredArgsConstructor
public class VisitFormServiceImpl extends ServiceImpl<VisitFormMapper, VisitForm> implements VisitFormService {

    /** 管理员角色标识，需与 sys_staff.role 字段值保持一致；管理员可审批任意申请单 */
    private static final String ADMIN_ROLE = "0";

    private final VisitorMapper visitorMapper;
    private final SysStaffMapper staffMapper;
    private final SysAdminMapper adminMapper;

    @Override
    public VisitForm create(VisitFormCreateDto dto) {
        Visitor visitor = findVisitorByOpenid(dto.getOpenid());
        if (visitor == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "访客不存在，请先登录");
        }

        VisitForm form = new VisitForm();
        form.setVisitorId(visitor.getId());
        form.setPhone(dto.getPhone());
        form.setIdNumber(dto.getIdNumber());
        form.setDoWhat(dto.getDoWhat());
        form.setStartTime(dto.getStartTime());
        form.setEndTime(dto.getEndTime());
        form.setFromCompany(dto.getFromCompany());
        form.setHaveComputer(dto.getHaveComputer());
        form.setCar(CarPlateUtil.normalize(dto.getCar()));
        form.setWorkLocation(dto.getWorkLocation());
        // visit_employer 存的是被访员工 id（sys_staff.id），前端直接传 id
        form.setVisitEmployer(requireEmployer(dto.getVisitEmployer()));
        form.setStatus(VisitFormStatus.PENDING);
        assertTimeRange(form.getStartTime(), form.getEndTime());
        save(form);
        return form;
    }

    @Override
    public VisitForm update(Long id, VisitFormUpdateDto dto) {
        VisitForm form = findById(id);
        Visitor visitor = findVisitorByOpenid(dto.getOpenid());
        if (visitor == null || !visitor.getId().equals(form.getVisitorId())) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "无权修改该申请单");
        }
        if (!VisitFormStatus.PENDING.equals(form.getStatus())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "仅待审批状态的申请单可修改");
        }

        form.setPhone(dto.getPhone());
        form.setIdNumber(dto.getIdNumber());
        form.setDoWhat(dto.getDoWhat());
        form.setStartTime(dto.getStartTime());
        form.setEndTime(dto.getEndTime());
        form.setFromCompany(dto.getFromCompany());
        form.setHaveComputer(dto.getHaveComputer());
        form.setCar(CarPlateUtil.normalize(dto.getCar()));
        form.setWorkLocation(dto.getWorkLocation());
        // 不传被访员工时保持原值（updateById 会跳过 null），传了则校验其真实存在
        if (StringUtils.hasText(dto.getVisitEmployer())) {
            form.setVisitEmployer(requireEmployer(dto.getVisitEmployer()));
        }
        assertTimeRange(form.getStartTime(), form.getEndTime());
        if (!updateById(form)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "申请单不存在");
        }
        // 车牌要支持"清空"（临时决定不开车来访）：updateById 会跳过 null 字段，
        // 所以这里再显式 set 一次，让空值也能落库
        lambdaUpdate()
                .eq(VisitForm::getId, form.getId())
                .set(VisitForm::getCar, form.getCar())
                .update();
        return form;
    }

    @Override
    public VisitForm audit(String operatorUsername, Long id, VisitFormAuditDto dto) {
        VisitForm form = findById(id);
        String status = dto.getStatus();
        // 1. 审批结果只能是"已通过 / 已拒绝"，不允许改回"待审批"
        if (!VisitFormStatus.AUDITABLE.contains(status)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "审批结果只能是：" + VisitFormStatus.AUDITABLE);
        }
        // 2. 只有待审批的单子可以审批，防止对已通过/已拒绝的单子反复翻转
        if (!VisitFormStatus.PENDING.equals(form.getStatus())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "该申请单当前状态为[" + form.getStatus() + "]，不能重复审批");
        }
        // 3. 只有被访员工本人或管理员可以审批，避免越权审批他人来访
        if (!isSystemAdmin(operatorUsername)) {
            SysStaff operator = currentStaff(operatorUsername);
            if (!isApprover(operator, form)) {
                throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "只能审批自己被访的申请单");
            }
        }

        form.setStatus(status);
        if (!updateById(form)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "申请单不存在");
        }
        // 审批通过后，把本次来访的车牌同步到访客档案，这是访客车牌唯一的生效路径
        if (VisitFormStatus.APPROVED.equals(status)) {
            syncVisitorCar(form);
        }
        return form;
    }

    /**
     * 审批通过后，把申请单上的车牌同步到访客档案（visitor_apply.car）。
     * <p>
     * 访客不能自行维护车牌，车牌只能通过"提交申请单 → 员工审批通过"产生，
     * 一个申请单对应一个车牌号。申请单未填车牌时保持访客原有车牌不变，
     * 避免把此前审批通过的车牌误清空。
     *
     * @param form 已审批通过的申请单
     */
    private void syncVisitorCar(VisitForm form) {
        if (!StringUtils.hasText(form.getCar())) {
            return;
        }
        Visitor visitor = visitorMapper.selectById(form.getVisitorId());
        if (visitor == null) {
            return;
        }
        visitor.setCar(form.getCar());
        visitorMapper.updateById(visitor);
    }

    /**
     * 根据用户名获取当前登录员工。
     *
     * @param username 当前登录用户名
     * @return 员工信息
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
     * 判断当前员工是否有权审批该申请单：管理员放行，否则必须是被访员工本人。
     * <p>
     * visit_employer 存的是被访员工 id，这里与登录员工的 id 比对；
     * 末尾再比对一次姓名，兼容历史数据里存姓名的老单。
     *
     * @param operator 当前登录员工
     * @param form     申请单
     * @return true 表示有权审批
     */
    private boolean isApprover(SysStaff operator, VisitForm form) {
        if (ADMIN_ROLE.equals(operator.getRole())) {
            return true;
        }
        String employer = normalizeEmployer(form.getVisitEmployer());
        if (employer == null) {
            return false;
        }
        return employer.equals(String.valueOf(operator.getId()))
                || employer.equals(operator.getName());
    }

    private boolean isSystemAdmin(String username) {
        return StringUtils.hasText(username)
                && adminMapper.selectCount(new LambdaQueryWrapper<SysAdmin>()
                .eq(SysAdmin::getUsername, username)
                .eq(SysAdmin::getRole, 0)) > 0;
    }

    /**
     * 规范化被访员工 id：去掉首尾空白，空串统一为 null。
     *
     * @param visitEmployer 前端传入的被访员工 id
     * @return 规范化后的员工 id，未填写时返回 null
     */
    private String normalizeEmployer(String visitEmployer) {
        return StringUtils.hasText(visitEmployer) ? visitEmployer.trim() : null;
    }

    /**
     * 校验被访员工 id：必填，且必须是 sys_staff 中真实存在的员工。
     * <p>
     * 被访员工决定了谁能审批这张单子，空值或不存在的 id 会让单子只有管理员能审，
     * 所以在这里直接拦截。
     *
     * @param visitEmployer 前端传入的被访员工 id
     * @return 规范化后的被访员工 id
     */
    private String requireEmployer(String visitEmployer) {
        String employer = normalizeEmployer(visitEmployer);
        if (employer == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "被访员工不能为空");
        }
        long employerId;
        try {
            employerId = Long.parseLong(employer);
        } catch (NumberFormatException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "被访员工id格式不正确：" + employer);
        }
        if (staffMapper.selectById(employerId) == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "被访员工不存在：" + employer);
        }
        return employer;
    }

    /**
     * 校验来访时间区间：结束时间不能早于开始时间。
     *
     * @param startTime 来访开始时间，可为空
     * @param endTime   来访结束时间，可为空
     */
    private void assertTimeRange(java.time.LocalDateTime startTime, java.time.LocalDateTime endTime) {
        if (startTime != null && endTime != null && endTime.isBefore(startTime)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "来访结束时间不能早于开始时间");
        }
    }

    @Override
    public IPage<VisitForm> queryPage(long current, long size, String status, Long visitorId, String visitEmployer) {
        // visit_employer 存的是员工 id，用精确匹配，避免查 1 时把 10、11 也查出来
        String employer = normalizeEmployer(visitEmployer);
        LambdaQueryWrapper<VisitForm> wrapper = new LambdaQueryWrapper<VisitForm>()
                .eq(StringUtils.hasText(status), VisitForm::getStatus, status)
                .eq(visitorId != null, VisitForm::getVisitorId, visitorId)
                .eq(employer != null, VisitForm::getVisitEmployer, employer)
                .orderByDesc(VisitForm::getId);
        return page(new Page<>(current, size), wrapper);
    }

    @Override
    public IPage<VisitForm> myList(long current, long size, String openid) {
        Visitor visitor = findVisitorByOpenid(openid);
        if (visitor == null) {
            return new Page<>(current, size);
        }
        LambdaQueryWrapper<VisitForm> wrapper = new LambdaQueryWrapper<VisitForm>()
                .eq(VisitForm::getVisitorId, visitor.getId())
                .orderByDesc(VisitForm::getId);
        return page(new Page<>(current, size), wrapper);
    }

    @Override
    public VisitForm findById(Long id) {
        VisitForm form = getById(id);
        if (form == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "申请单不存在");
        }
        return form;
    }

    /**
     * 根据 openid 查询访客，供申请单归属校验使用。
     */
    private Visitor findVisitorByOpenid(String openid) {
        if (!StringUtils.hasText(openid)) {
            return null;
        }
        return visitorMapper.selectOne(
                new LambdaQueryWrapper<Visitor>().eq(Visitor::getOpenid, openid)
        );
    }
}
