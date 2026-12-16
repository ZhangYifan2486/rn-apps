package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.javacustom.dto.VisitFormAuditDto;
import com.example.javacustom.entity.SysAdmin;
import com.example.javacustom.entity.VisitForm;
import com.example.javacustom.mapper.SysAdminMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.mapper.VisitFormMapper;
import com.example.javacustom.mapper.VisitorMapper;
import com.example.javacustom.support.VisitFormStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VisitFormServiceImplTest {

    @Mock
    private VisitFormMapper visitFormMapper;

    @Mock
    private VisitorMapper visitorMapper;

    @Mock
    private SysStaffMapper staffMapper;

    @Mock
    private SysAdminMapper adminMapper;

    private VisitFormServiceImpl visitFormService;

    @BeforeEach
    void setUp() {
        visitFormService = new VisitFormServiceImpl(visitorMapper, staffMapper, adminMapper);
        ReflectionTestUtils.setField(visitFormService, "baseMapper", visitFormMapper);
    }

    @Test
    void systemAdminAccountCanAuditVisitForm() {
        VisitForm form = new VisitForm();
        form.setId(12L);
        form.setStatus(VisitFormStatus.PENDING);

        VisitFormAuditDto dto = new VisitFormAuditDto();
        dto.setStatus(VisitFormStatus.REJECTED);

        when(visitFormMapper.selectById(12L)).thenReturn(form);
        when(adminMapper.selectCount(ArgumentMatchers.<Wrapper<SysAdmin>>any())).thenReturn(1L);
        when(visitFormMapper.updateById(ArgumentMatchers.any(VisitForm.class))).thenReturn(1);

        VisitForm result = visitFormService.audit("zyf", 12L, dto);

        assertEquals(VisitFormStatus.REJECTED, result.getStatus());
        verify(visitFormMapper).updateById(form);
        verifyNoInteractions(staffMapper);
    }

    @Test
    void queryPageUsesARegularLambdaQueryWrapper() {
        when(visitFormMapper.selectPage(
                ArgumentMatchers.<Page<VisitForm>>any(),
                ArgumentMatchers.<Wrapper<VisitForm>>argThat(wrapper -> wrapper instanceof LambdaQueryWrapper<?>)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        IPage<VisitForm> result = visitFormService.queryPage(1, 10, null, null, null);

        assertEquals(1, result.getCurrent());
    }
}
