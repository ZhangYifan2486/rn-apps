package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.config.SecurityProperties;
import com.example.javacustom.dto.AdminDto;
import com.example.javacustom.dto.ChangePasswordDto;
import com.example.javacustom.dto.LoginDto;
import com.example.javacustom.dto.LoginResponse;
import com.example.javacustom.dto.SysMenuTreeDto;
import com.example.javacustom.entity.LoginLog;
import com.example.javacustom.entity.SysAdmin;
import com.example.javacustom.mapper.LoginLogMapper;
import com.example.javacustom.mapper.SysAdminMapper;
import com.example.javacustom.service.SysAdminService;
import com.example.javacustom.service.SysMenuService;
import com.example.javacustom.service.SysRoleService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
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
 * 管理员账户 Service 实现。
 */
@Service
@RequiredArgsConstructor
public class SysAdminServiceImpl extends ServiceImpl<SysAdminMapper, SysAdmin> implements SysAdminService {

    private final LoginLogMapper loginLogMapper;

    private final TokenStore tokenStore;

    private final JwtUtil jwtUtil;

    private final SecurityProperties securityProperties;

    private final LoginAttemptGuard loginAttemptGuard;

    private final SysMenuService sysMenuService;

    private final SysRoleService sysRoleService;

    @Override
    public IPage<SysAdmin> queryPage(long current, long size, String username, String role) {
        LambdaQueryWrapper<SysAdmin> wrapper = new LambdaQueryWrapper<SysAdmin>()
                .like(StringUtils.hasText(username), SysAdmin::getUsername, username)
                .eq(StringUtils.hasText(role), SysAdmin::getRole, role)
                .orderByDesc(SysAdmin::getId);
        IPage<SysAdmin> result = page(new Page<>(current, size), wrapper);
        result.getRecords().forEach(this::maskPassword);
        return result;
    }

    @Override
    public SysAdmin findById(Long id) {
        SysAdmin admin = getById(id);
        if (admin == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "管理员不存在");
        }
        return maskPassword(admin);
    }

    @Override
    public SysAdmin addAdmin(AdminDto adminDto) {
        if (!StringUtils.hasText(adminDto.getUsername())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "用户名不能为空");
        }
        sysRoleService.findById(adminDto.getRole());
        assertUsernameUnique(adminDto.getUsername(), null);
        PasswordPolicy.validate(adminDto.getPassword(), securityProperties.getPassword());

        SysAdmin admin = new SysAdmin();
        admin.setUsername(adminDto.getUsername());
        admin.setPassword(encrypt(adminDto.getPassword()));
        admin.setRole(adminDto.getRole());
        save(admin);
        return maskPassword(admin);
    }

    @Override
    public void updateAdmin(Long id, SysAdmin admin) {
        SysAdmin exist = getById(id);
        if (exist == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "管理员不存在");
        }
        if (admin.getRole() != null) {
            sysRoleService.findById(admin.getRole());
        }
        admin.setId(id);
        boolean passwordChanged = StringUtils.hasText(admin.getPassword())
                && !PasswordUtil.isEncrypted(admin.getPassword());
        if (passwordChanged) {
            PasswordPolicy.validate(admin.getPassword(), securityProperties.getPassword());
            admin.setPassword(encrypt(admin.getPassword()));
        } else {
            // 未修改密码时不要把密文（或回显值）写回数据库
            admin.setPassword(null);
        }
        if (StringUtils.hasText(admin.getUsername())) {
            assertUsernameUnique(admin.getUsername(), id);
        }
        if (!updateById(admin)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "管理员不存在");
        }
        if (passwordChanged) {
            // 密码被修改，强制重新登录
            tokenStore.removeAllByUsername(exist.getUsername());
        }
    }

    @Override
    public void removeAdmin(Long id) {
        SysAdmin exist = getById(id);
        if (exist == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "管理员不存在");
        }
        if (!removeById(id)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "管理员不存在");
        }
        // 账号删除后立即失效其所有登录会话
        tokenStore.removeAllByUsername(exist.getUsername());
    }

    // 登录逻辑：先校验是否被锁定 -> 校验用户名密码 -> 生成 token 写入 Redis -> 记录登录日志
    // key: java-custom:login:token:{token} -> value: {username}
    @Override
    public LoginResponse login(LoginDto loginDto) {
        String username = loginDto.getUsername();
        // 1. 防暴力破解：账号是否已锁定
        loginAttemptGuard.checkNotLocked(username);

        LambdaQueryWrapper<SysAdmin> wrapper = new LambdaQueryWrapper<SysAdmin>()
                .eq(SysAdmin::getUsername, username);
        SysAdmin admin = getOne(wrapper);

        // 2. 密码校验失败统一提示，避免账号枚举；同时累计失败次数
        if (admin == null || !PasswordUtil.matches(loginDto.getPassword(), admin.getPassword())) {
            loginAttemptGuard.recordFailure(username);
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "用户名或密码错误");
        }

        // 3. 登录成功，清除失败计数
        loginAttemptGuard.clear(username);

        // 4. 生成当前角色有权展示的导航菜单
        List<SysMenuTreeDto> menus = sysMenuService.getNavigationTree(
                sysRoleService.getMenuIds(admin.getRole()));

        // 5. 历史 MD5 密码自动升级为 PBKDF2
        if (PasswordUtil.needsUpgrade(admin.getPassword())) {
            admin.setPassword(encrypt(loginDto.getPassword()));
            updateById(admin);
        }

        // 6. 生成 token（只含用户名，不含密码）并写入 Redis
        String token = jwtUtil.generateToken(admin.getUsername(), "ADMIN");
        tokenStore.save(token, admin.getUsername());

        // 7. 记录登录日志
        LoginLog loginLog = new LoginLog();
        loginLog.setUsername(admin.getUsername());
        loginLog.setLoginTime(LocalDateTime.now());
        loginLogMapper.insert(loginLog);

        return new LoginResponse(token, admin.getUsername(), menus);
    }

    @Override
    public List<SysMenuTreeDto> getNavigationMenus(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "未登录，请先登录");
        }
        SysAdmin admin = lambdaQuery()
                .eq(SysAdmin::getUsername, username)
                .one();
        if (admin == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "管理员不存在");
        }
        return sysMenuService.getNavigationTree(sysRoleService.getMenuIds(admin.getRole()));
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
        LambdaQueryWrapper<SysAdmin> wrapper = new LambdaQueryWrapper<SysAdmin>()
                .eq(SysAdmin::getUsername, username);
        SysAdmin admin = getOne(wrapper);
        if (admin == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "管理员不存在");
        }
        if (!PasswordUtil.matches(dto.getOldPassword(), admin.getPassword())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "原密码不正确");
        }
        if (dto.getOldPassword().equals(dto.getNewPassword())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "新密码不能与原密码相同");
        }
        PasswordPolicy.validate(dto.getNewPassword(), securityProperties.getPassword());
        admin.setPassword(encrypt(dto.getNewPassword()));
        if (!updateById(admin)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "管理员不存在");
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

    /**
     * 用户名唯一性校验。
     */
    private void assertUsernameUnique(String username, Long excludeId) {
        long count = lambdaQuery()
                .eq(SysAdmin::getUsername, username)
                .ne(excludeId != null, SysAdmin::getId, excludeId)
                .count();
        if (count > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "用户名已存在");
        }
    }

    /**
     * 接口返回前清空密码，避免密文外泄。
     */
    private SysAdmin maskPassword(SysAdmin admin) {
        if (admin != null) {
            admin.setPassword(null);
        }
        return admin;
    }
}
