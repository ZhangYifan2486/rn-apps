package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.javacustom.dto.DepartmentDto;
import com.example.javacustom.entity.SysDepartment;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.SysDepartmentMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.support.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SysDepartmentServiceImplTest {

    @Mock
    private SysDepartmentMapper departmentMapper;

    @Mock
    private SysStaffMapper staffMapper;

    private SysDepartmentServiceImpl departmentService;

    @BeforeEach
    void setUp() {
        departmentService = new SysDepartmentServiceImpl(staffMapper);
        ReflectionTestUtils.setField(departmentService, "baseMapper", departmentMapper);
    }

    @Test
    void cannotDeleteDepartmentWithAssignedStaff() {
        SysDepartment department = new SysDepartment();
        department.setId(4L);
        department.setName("技术部");
        when(departmentMapper.selectById(4L)).thenReturn(department);
        when(staffMapper.selectCount(ArgumentMatchers.<Wrapper<SysStaff>>any())).thenReturn(2L);

        assertThrows(BusinessException.class, () -> departmentService.removeDepartment(4L));

        verify(departmentMapper, never()).deleteById(4L);
    }

    @Test
    void renamingDepartmentAlsoUpdatesStaffDepartmentNames() {
        SysDepartment existing = new SysDepartment();
        existing.setId(4L);
        existing.setName("技术部");
        SysDepartment updated = new SysDepartment();
        updated.setId(4L);
        updated.setName("研发部");

        when(departmentMapper.selectById(4L)).thenReturn(existing, updated);
        when(departmentMapper.selectCount(ArgumentMatchers.any())).thenReturn(0L);
        when(departmentMapper.update(
                ArgumentMatchers.isNull(),
                ArgumentMatchers.<Wrapper<SysDepartment>>any()
        )).thenReturn(1);
        when(staffMapper.update(
                ArgumentMatchers.isNull(),
                ArgumentMatchers.<Wrapper<SysStaff>>any()
        )).thenReturn(2);

        SysDepartment result = departmentService.updateDepartment(4L, departmentDto("研发部"));

        assertEquals("研发部", result.getName());
        verify(staffMapper).update(
                ArgumentMatchers.isNull(),
                ArgumentMatchers.<Wrapper<SysStaff>>any()
        );
    }

    private DepartmentDto departmentDto(String name) {
        DepartmentDto dto = new DepartmentDto();
        dto.setName(name);
        return dto;
    }
}
