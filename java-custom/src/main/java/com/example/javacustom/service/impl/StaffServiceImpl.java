package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.config.SecurityProperties;
import com.example.javacustom.dto.ChangePasswordDto;
import com.example.javacustom.dto.StaffCarDto;
import com.example.javacustom.dto.StaffDto;
import com.example.javacustom.dto.StaffLoginDto;
import com.example.javacustom.dto.StaffLoginResponse;
import com.example.javacustom.dto.StaffPasswordDto;
import com.example.javacustom.dto.SysMenuTreeDto;
import com.example.javacustom.entity.LoginLog;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.LoginLogMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.service.StaffService;
import com.example.javacustom.service.SysMenuService;
import com.example.javacustom.service.SysRoleService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import com.example.javacustom.utils.CarPlateUtil;
import com.example.javacustom.utils.JwtUtil;
import com.example.javacustom.utils.LoginAttemptGuard;
import com.example.javacustom.utils.PasswordPolicy;
import com.example.javacustom.utils.PasswordUtil;
import com.example.javacustom.utils.TokenStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工账号 Service 实现。
 */
@Service
@RequiredArgsConstructor
public class StaffServiceImpl extends ServiceImpl<SysStaffMapper, SysStaff> implements StaffService {

    private final LoginLogMapper loginLogMapper;
    private final TokenStore tokenStore;
    private final JwtUtil jwtUtil;
    private final SecurityProperties securityProperties;
    private final LoginAttemptGuard loginAttemptGuard;
    private final SysRoleService sysRoleService;
    private final SysMenuService sysMenuService;

    @Override
    public IPage<SysStaff> queryPage(long current, long size, String name, String dept) {
        LambdaQueryWrapper<SysStaff> wrapper = new LambdaQueryWrapper<SysStaff>()
                .like(StringUtils.hasText(name), SysStaff::getName, name)
                .like(StringUtils.hasText(dept), SysStaff::getDept, dept)
                .orderByDesc(SysStaff::getId);
        IPage<SysStaff> result = page(new Page<>(current, size), wrapper);
        result.getRecords().forEach(this::sanitize);
        return result;
    }

    @Override
    public SysStaff findById(Long id) {
        SysStaff staff = getById(id);
        if (staff == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "员工不存在");
        }
        return sanitize(staff);
    }

    @Override
    public SysStaff addStaff(StaffDto dto) {
        SysStaff staff = new SysStaff();
        copyNonNull(dto, staff);
        staff.setPassword(null);

        // loginable=1 表示可登录：必须有用户名 + 符合策略的密码
        if (dto.getLoginable() != null && dto.getLoginable() == 1) {
            if (!StringUtils.hasText(dto.getUsername())) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "可登录员工必须设置用户名");
            }
            PasswordPolicy.validate(dto.getPassword(), securityProperties.getPassword());
            staff.setPassword(encrypt(dto.getPassword()));
        }
        staff.setLoginable(null);
        assertUsernameUnique(staff.getUsername(), null);
        save(staff);
        return sanitize(staff);
    }

    @Override
    public SysStaff updateStaff(Long id, StaffDto dto) {
        SysStaff staff = getById(id);
        if (staff == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "员工不存在");
        }
        String oldUsername = staff.getUsername();
        copyNonNull(dto, staff);
        // 若指定为不可登录，清空密码并让已登录的会话失效
        if (dto.getLoginable() != null && dto.getLoginable() == 0) {
            boolean hadPassword = StringUtils.hasText(staff.getPassword());
            staff.setPassword(null);
            if (hadPassword) {
                tokenStore.removeAllByUsername(oldUsername);
                tokenStore.removeAllByUsername(staff.getUsername());
            }
        }
        staff.setLoginable(null);
        assertUsernameUnique(staff.getUsername(), id);
        if (!updateById(staff)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "员工不存在");
        }
        return sanitize(staff);
    }

    @Override
    public void removeStaff(Long id) {
        SysStaff staff = getById(id);
        if (staff == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "员工不存在");
        }
        if (!removeById(id)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "员工不存在");
        }
        // 账号删除后，立即失效其所有登录会话
        tokenStore.removeAllByUsername(staff.getUsername());
    }

    @Override
    public SysStaff setPassword(Long id, StaffPasswordDto dto) {
        SysStaff staff = getById(id);
        if (staff == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "员工不存在");
        }
        if (!StringUtils.hasText(dto.getUsername())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "用户名不能为空");
        }
        PasswordPolicy.validate(dto.getPassword(), securityProperties.getPassword());
        assertUsernameUnique(dto.getUsername(), id);

        String oldUsername = staff.getUsername();
        staff.setUsername(dto.getUsername());
        staff.setPassword(encrypt(dto.getPassword()));
        if (!updateById(staff)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "员工不存在");
        }
        // 密码被重置，强制该员工重新登录（用户名变更时旧会话同样失效）
        tokenStore.removeAllByUsername(oldUsername);
        tokenStore.removeAllByUsername(dto.getUsername());
        return sanitize(staff);
    }

    @Override
    public StaffLoginResponse login(StaffLoginDto dto) {
        String username = dto.getUsername();
        // 1. 防爆破：先判断账号是否已被锁定
        loginAttemptGuard.checkNotLocked(username);

        SysStaff staff = lambdaQuery()
                .eq(SysStaff::getUsername, username)
                .one();
        // 2. 校验用户名与密码（不可登录的员工密码为空，一律视为失败）
        if (staff == null
                || !StringUtils.hasText(staff.getPassword())
                || !PasswordUtil.matches(dto.getPassword(), staff.getPassword())) {
            loginAttemptGuard.recordFailure(username);
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "用户名或密码错误");
        }

        // 3. 登录成功，清除失败计数
        loginAttemptGuard.clear(username);

        // 4. 旧算法（MD5）密码自动升级为 PBKDF2
        if (PasswordUtil.needsUpgrade(staff.getPassword())) {
            staff.setPassword(encrypt(dto.getPassword()));
            updateById(staff);
        }

        List<SysMenuTreeDto> menus = resolveNavigationMenus(staff);

        // 5. 生成职员身份 token 并写入 Redis
        String token = jwtUtil.generateToken(staff.getUsername(), "STAFF");
        tokenStore.save(token, staff.getUsername());

        // 6. 记录登录日志
        LoginLog loginLog = new LoginLog();
        loginLog.setUsername(staff.getUsername());
        loginLog.setLoginTime(LocalDateTime.now());
        loginLogMapper.insert(loginLog);

        return new StaffLoginResponse(staff.getId(), token, staff.getUsername(), staff.getName(), staff.getRole(), menus);
    }

    @Override
    public List<SysMenuTreeDto> getNavigationMenus(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "未登录，请先登录");
        }
        SysStaff staff = lambdaQuery()
                .eq(SysStaff::getUsername, username)
                .one();
        if (staff == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "员工不存在");
        }
        return resolveNavigationMenus(staff);
    }

    @Override
    public void logout(String token) {
        tokenStore.remove(token);
    }

    @Override
    public void changePassword(String username, ChangePasswordDto dto) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "未登录，请先登录");
        }
        SysStaff staff = lambdaQuery()
                .eq(SysStaff::getUsername, username)
                .one();
        if (staff == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "员工不存在");
        }
        if (!PasswordUtil.matches(dto.getOldPassword(), staff.getPassword())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "原密码不正确");
        }
        if (dto.getOldPassword().equals(dto.getNewPassword())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "新密码不能与原密码相同");
        }
        PasswordPolicy.validate(dto.getNewPassword(), securityProperties.getPassword());
        staff.setPassword(encrypt(dto.getNewPassword()));
        if (!updateById(staff)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "员工不存在");
        }
        // 密码已变更，强制所有会话重新登录
        tokenStore.removeAllByUsername(username);
    }

    /**
     * 使用配置的迭代次数加密密码。
     */
    private String encrypt(String rawPassword) {
        return PasswordUtil.encrypt(rawPassword, securityProperties.getPassword().getIterations());
    }

    List<SysMenuTreeDto> resolveNavigationMenus(SysStaff staff) {
        if (!StringUtils.hasText(staff.getRole())) {
            return List.of();
        }
        try {
            Integer roleId = Integer.valueOf(staff.getRole().trim());
            return sysMenuService.getNavigationTree(sysRoleService.getMenuIds(roleId));
        } catch (NumberFormatException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "职员未关联有效的系统角色，请在职员管理中重新选择角色");
        }
    }

    /**
     * 将 DTO 中非空字段复制到实体，password 单独处理。
     */
    private void copyNonNull(StaffDto dto, SysStaff staff) {
        if (StringUtils.hasText(dto.getName())) {
            staff.setName(dto.getName());
        }
        if (StringUtils.hasText(dto.getUsername())) {
            staff.setUsername(dto.getUsername());
        }
        if (StringUtils.hasText(dto.getPhone())) {
            staff.setPhone(dto.getPhone());
        }
        if (StringUtils.hasText(dto.getIdNumber())) {
            staff.setIdNumber(dto.getIdNumber());
        }
        if (StringUtils.hasText(dto.getRole())) {
            staff.setRole(dto.getRole());
        }
        if (StringUtils.hasText(dto.getSex())) {
            staff.setSex(dto.getSex());
        }
        if (StringUtils.hasText(dto.getDept())) {
            staff.setDept(dto.getDept());
        }
        if (StringUtils.hasText(dto.getCar())) {
            staff.setCar(dto.getCar());
        }
    }

    @Override
    public SysStaff findByUsername(String username) {
        return sanitize(requireStaff(username));
    }

    @Override
    public SysStaff updateMyCar(String username, StaffCarDto dto) {
        SysStaff staff = requireStaff(username);
        // 传空即删除车牌：这里必须用 lambdaUpdate 显式 set，
        // 因为 updateById 默认忽略 null 字段，写不进"清空车牌"这个动作
        String car = CarPlateUtil.normalize(dto == null ? null : dto.getCar());
        lambdaUpdate()
                .eq(SysStaff::getId, staff.getId())
                .set(SysStaff::getCar, car)
                .update();
        staff.setCar(car);
        return sanitize(staff);
    }

    /**
     * 按登录用户名取员工，取不到视为登录态失效。
     *
     * @param username 当前登录用户名
     * @return 员工实体（含密码，调用方需自行脱敏）
     */
    private SysStaff requireStaff(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "未登录，请先登录");
        }
        SysStaff staff = lambdaQuery()
                .eq(SysStaff::getUsername, username)
                .one();
        if (staff == null) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "员工不存在");
        }
        return staff;
    }

    /**
     * 用户名唯一性校验。
     */
    private void assertUsernameUnique(String username, Long excludeId) {
        if (!StringUtils.hasText(username)) {
            return;
        }
        long count = lambdaQuery()
                .eq(SysStaff::getUsername, username)
                .ne(excludeId != null, SysStaff::getId, excludeId)
                .count();
        if (count > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "用户名已存在");
        }
    }

    /**
     * 接口返回前的脱敏处理：填充 loginable 状态并清空密码，避免密文外泄。
     */
    private SysStaff sanitize(SysStaff staff) {
        if (staff != null) {
            staff.setLoginable(StringUtils.hasText(staff.getPassword()) ? 1 : 0);
            staff.setPassword(null);
        }
        return staff;
    }
}
