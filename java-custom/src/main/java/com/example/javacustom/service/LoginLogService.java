package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.entity.LoginLog;

/**
 * 登录日志查询 Service。
 */
public interface LoginLogService {

    IPage<LoginLog> queryPage(long current, long size, String username);
}
