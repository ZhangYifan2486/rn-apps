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
 * 财产管理权限校验：允许系统管理员及职员（含 employee 角色）访问。
 */
@Service
@RequiredArgsConstructor
public class PropertyAuthorizationService {

    private final SysAdminMapper adminMapper;
    private final SysStaffMapper staffMapper;

    public void requireSystemAdmin(String username) {
        requireSystemAdminOrStaff(username, "无权访问财产管理接口");
    }

    /**
     * 资金增加 / 扣减流水操作权限：系统管理员及普通职员（含 employee 角色）均可执行。
     */
    public void requireFundTransactionOperator(String username) {
        requireSystemAdminOrStaff(username, "仅系统管理员或职员可增加/扣减资金流水");
    }

    private void requireSystemAdminOrStaff(String username, String forbiddenMessage) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "未登录，请先登录");
        }
        long adminCount = adminMapper.selectCount(new LambdaQueryWrapper<SysAdmin>()
                .eq(SysAdmin::getUsername, username)
                .eq(SysAdmin::getRole, 0));
        if (adminCount > 0) {
            return;
        }
        long staffCount = staffMapper.selectCount(new LambdaQueryWrapper<SysStaff>()
                .eq(SysStaff::getUsername, username));
        if (staffCount == 0) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, forbiddenMessage);
        }
    }
}
