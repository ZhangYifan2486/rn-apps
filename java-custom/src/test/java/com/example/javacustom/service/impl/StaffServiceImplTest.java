package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.dto.SysMenuTreeDto;
import com.example.javacustom.service.SysMenuService;
import com.example.javacustom.service.SysRoleService;
import com.example.javacustom.support.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffServiceImplTest {

    @Mock
    private SysStaffMapper staffMapper;

    @Mock
    private SysRoleService sysRoleService;

    @Mock
    private SysMenuService sysMenuService;

    private StaffServiceImpl staffService;

    @BeforeEach
    void setUp() {
        staffService = new StaffServiceImpl(null, null, null, null, null, sysRoleService, sysMenuService);
        ReflectionTestUtils.setField(staffService, "baseMapper", staffMapper);
    }

    @Test
    void queryPageUsesARegularLambdaQueryWrapper() {
        when(staffMapper.selectPage(
                ArgumentMatchers.<Page<SysStaff>>any(),
                ArgumentMatchers.<Wrapper<SysStaff>>argThat(wrapper -> wrapper instanceof LambdaQueryWrapper<?>)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        IPage<SysStaff> result = staffService.queryPage(1, 10, null, null);

        assertEquals(1, result.getCurrent());
    }

    @Test
    void staffNavigationUsesTheAssignedRolesMenuIds() {
        SysStaff staff = new SysStaff();
        staff.setRole("3");
        List<SysMenuTreeDto> expectedMenus = List.of(new SysMenuTreeDto());
        when(sysRoleService.getMenuIds(3)).thenReturn(List.of(12L, 15L));
        when(sysMenuService.getNavigationTree(List.of(12L, 15L))).thenReturn(expectedMenus);

        assertSame(expectedMenus, staffService.resolveNavigationMenus(staff));

        verify(sysRoleService).getMenuIds(3);
        verify(sysMenuService).getNavigationTree(List.of(12L, 15L));
    }

    @Test
    void staffWithNonNumericRoleGetsAnExplicitConfigurationError() {
        SysStaff staff = new SysStaff();
        staff.setRole("保安");
        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> staffService.resolveNavigationMenus(staff)
        );
        assertEquals("职员未关联有效的系统角色，请在职员管理中重新选择角色", exception.getMessage());
    }
}
