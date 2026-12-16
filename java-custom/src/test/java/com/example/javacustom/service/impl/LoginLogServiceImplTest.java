package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.javacustom.entity.LoginLog;
import com.example.javacustom.mapper.LoginLogMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginLogServiceImplTest {

    @Mock
    private LoginLogMapper loginLogMapper;

    private LoginLogServiceImpl loginLogService;

    @BeforeEach
    void setUp() {
        loginLogService = new LoginLogServiceImpl();
        ReflectionTestUtils.setField(loginLogService, "baseMapper", loginLogMapper);
    }

    @Test
    void queryPageUsesARegularLambdaQueryWrapper() {
        when(loginLogMapper.selectPage(
                ArgumentMatchers.<Page<LoginLog>>any(),
                ArgumentMatchers.<Wrapper<LoginLog>>argThat(wrapper -> wrapper instanceof LambdaQueryWrapper<?>)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals(1, loginLogService.queryPage(1, 10, null).getCurrent());
        assertEquals(2, loginLogService.queryPage(2, 10, "zyf").getCurrent());
    }
}
