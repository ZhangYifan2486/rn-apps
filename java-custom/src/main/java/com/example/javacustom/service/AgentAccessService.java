package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.javacustom.entity.SysAdmin;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.SysAdminMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Agent 相关权限判断。工具直接调用业务 Service，不经过 JwtInterceptor，
 * 因此需要在工具层按与 HTTP 接口一致的规则校验操作人身份。
 */
@Service
@RequiredArgsConstructor
public class AgentAccessService {

    private final SysAdminMapper adminMapper;
    private final SysStaffMapper staffMapper;

    /**
     * 是否为系统管理员（sys_admin.role = 0）。
     */
    public boolean isSystemAdmin(String username) {
        if (!StringUtils.hasText(username)) {
            return false;
        }
        return adminMapper.selectCount(new LambdaQueryWrapper<SysAdmin>()
                .eq(SysAdmin::getUsername, username)
                .eq(SysAdmin::getRole, 0)) > 0;
    }

    public void requireSystemAdmin(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "未登录，请先登录");
        }
        if (!isSystemAdmin(username)) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "仅系统管理员可执行此操作");
        }
    }

    public SysStaff findStaff(String username) {
        if (!StringUtils.hasText(username)) {
            return null;
        }
        return staffMapper.selectOne(new LambdaQueryWrapper<SysStaff>()
                .eq(SysStaff::getUsername, username));
    }

    /**
     * 是否为 leader 职员（sys_staff.role = 1）。
     */
    public boolean isLeaderStaff(String username) {
        SysStaff staff = findStaff(username);
        return staff != null && "1".equals(staff.getRole());
    }

    /**
     * 机房管理域访问权限：与 JwtInterceptor 保持一致（管理员或 leader 职员）。
     */
    public void requireDatacenterAccess(String username, String userType) {
        if ("ADMIN".equals(userType) || isLeaderStaff(username)) {
            return;
        }
        throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "仅管理员或 leader 角色可访问机房数据");
    }
}
