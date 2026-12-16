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

@Service
@RequiredArgsConstructor
public class ProjectTaskAuthorizationService {

    private final SysAdminMapper adminMapper;
    private final SysStaffMapper staffMapper;

    public boolean isAdmin(String username, String userType) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "未登录，请先登录");
        }
        if (userType != null && !"ADMIN".equals(userType) && !"STAFF".equals(userType)) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "登录身份无效");
        }
        long adminCount = adminMapper.selectCount(new LambdaQueryWrapper<SysAdmin>()
                .eq(SysAdmin::getUsername, username)
                .eq(SysAdmin::getRole, 0));
        long staffCount = staffMapper.selectCount(new LambdaQueryWrapper<SysStaff>()
                .eq(SysStaff::getUsername, username));
        if ("STAFF".equals(userType)) {
            if (staffCount == 0) {
                throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "职员账号不存在或已失效");
            }
            return false;
        }
        if ("ADMIN".equals(userType) && adminCount == 0) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "管理员账号无效或权限已变更");
        }
        if (userType == null && adminCount > 0 && staffCount > 0) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "登录身份不明确，请重新登录");
        }
        return adminCount > 0;
    }

    public SysStaff requireStaff(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "未登录，请先登录");
        }
        SysStaff staff = staffMapper.selectOne(new LambdaQueryWrapper<SysStaff>()
                .eq(SysStaff::getUsername, username));
        if (staff == null) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "职员账号不存在或已失效");
        }
        return staff;
    }

    public void requireProjectAdministrator(String username, String userType) {
        if (!isAdmin(username, userType)) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "仅管理员可以管理项目");
        }
    }
}
