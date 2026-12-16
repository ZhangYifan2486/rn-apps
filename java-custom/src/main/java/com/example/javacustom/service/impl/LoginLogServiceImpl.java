package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.entity.LoginLog;
import com.example.javacustom.mapper.LoginLogMapper;
import com.example.javacustom.service.LoginLogService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 登录日志查询 Service 实现。
 */
@Service
public class LoginLogServiceImpl extends ServiceImpl<LoginLogMapper, LoginLog> implements LoginLogService {

    @Override
    public IPage<LoginLog> queryPage(long current, long size, String username) {
        String normalizedUsername = StringUtils.hasText(username) ? username.trim() : null;
        LambdaQueryWrapper<LoginLog> wrapper = new LambdaQueryWrapper<LoginLog>()
                .like(StringUtils.hasText(normalizedUsername), LoginLog::getUsername, normalizedUsername)
                .orderByDesc(LoginLog::getLoginTime)
                .orderByDesc(LoginLog::getId);
        return page(new Page<>(current, size), wrapper);
    }
}
