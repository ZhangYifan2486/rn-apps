package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.javacustom.dto.PropertyFundTransactionDto;
import com.example.javacustom.entity.PropertyFund;
import com.example.javacustom.entity.PropertyFundCategory;
import com.example.javacustom.entity.PropertyFundLog;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.PropertyFundCategoryMapper;
import com.example.javacustom.mapper.PropertyFundLogMapper;
import com.example.javacustom.mapper.PropertyFundMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.support.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PropertyFundServiceImplTest {

    @Mock
    private PropertyFundMapper fundMapper;

    @Mock
    private PropertyFundLogMapper logMapper;

    @Mock
    private PropertyFundCategoryMapper categoryMapper;

    @Mock
    private SysStaffMapper staffMapper;

    private PropertyFundServiceImpl fundService;

    @org.junit.jupiter.api.AfterEach
    void clearScope() {
        org.springframework.web.context.request.RequestContextHolder.resetRequestAttributes();
    }

    @BeforeEach
    void setUp() {
        var request = new org.springframework.mock.web.MockHttpServletRequest();
        request.setAttribute("loginUserType", "ADMIN");
        org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
            new org.springframework.web.context.request.ServletRequestAttributes(request));
        fundService = new PropertyFundServiceImpl(logMapper, categoryMapper, staffMapper);
        ReflectionTestUtils.setField(fundService, "baseMapper", fundMapper);
    }

    @Test
    void rejectsDecrementThatWouldMakeBalanceNegative() {
        PropertyFund fund = fund(12L, "10.00");
        when(fundMapper.selectOne(ArgumentMatchers.<Wrapper<PropertyFund>>any())).thenReturn(fund);

        assertThrows(BusinessException.class,
                () -> fundService.transact(12L, transaction("DECREASE", "10.01"), "admin"));

        verify(fundMapper, never()).updateById(ArgumentMatchers.any(PropertyFund.class));
        verify(logMapper, never()).insert(ArgumentMatchers.any(PropertyFundLog.class));
    }

    @Test
    void rejectsTransactionsUsingInactiveCategoriesBeforeChangingBalance() {
        PropertyFund fund = fund(12L, "10.00");
        PropertyFundCategory category = new PropertyFundCategory();
        category.setId(5L);
        category.setName("办公");
        category.setStatus("INACTIVE");
        when(fundMapper.selectOne(ArgumentMatchers.<Wrapper<PropertyFund>>any())).thenReturn(fund);
        when(categoryMapper.selectById(5L)).thenReturn(category);

        PropertyFundTransactionDto dto = transaction("INCREASE", "2.50");
        dto.setCategoryId(5L);

        assertThrows(BusinessException.class, () -> fundService.transact(12L, dto, "admin"));

        verify(fundMapper, never()).updateById(ArgumentMatchers.any(PropertyFund.class));
        verify(logMapper, never()).insert(ArgumentMatchers.any(PropertyFundLog.class));
    }

    @Test
    void appliesDecrementAndWritesMatchingLedgerEntry() {
        PropertyFund fund = fund(12L, "10.00");
        SysStaff responsible = new SysStaff();
        responsible.setId(3L);
        when(fundMapper.selectOne(ArgumentMatchers.<Wrapper<PropertyFund>>any())).thenReturn(fund);
        when(fundMapper.updateById(ArgumentMatchers.any(PropertyFund.class))).thenReturn(1);
        when(fundMapper.selectById(12L)).thenAnswer(invocation -> fund);
        when(staffMapper.selectById(3L)).thenReturn(responsible);
        PropertyFundCategory category = new PropertyFundCategory();
        category.setId(5L);
        category.setName("办公");
        category.setStatus("ACTIVE");
        when(categoryMapper.selectById(5L)).thenReturn(category);
        when(logMapper.insert(ArgumentMatchers.any(PropertyFundLog.class))).thenReturn(1);

        PropertyFundTransactionDto dto = transaction("DECREASE", "2.50");
        dto.setCategoryId(5L);
        dto.setResponsibleStaffId(3L);
        dto.setProofImageUrl("https://example.test/receipt.png");
        dto.setLocation("总部");
        dto.setOccurredAt(LocalDateTime.of(2026, 12, 14, 12, 30));
        dto.setRecipient("供应商");
        PropertyFund updated = fundService.transact(12L, dto, "admin");

        assertEquals(new BigDecimal("7.50"), updated.getBalance());
        ArgumentCaptor<PropertyFundLog> logCaptor = ArgumentCaptor.forClass(PropertyFundLog.class);
        verify(logMapper).insert(logCaptor.capture());
        assertEquals("DECREASE", logCaptor.getValue().getAction());
        assertEquals(new BigDecimal("10.00"), logCaptor.getValue().getBalanceBefore());
        assertEquals(new BigDecimal("7.50"), logCaptor.getValue().getBalanceAfter());
        assertEquals("办公", logCaptor.getValue().getCategory());
        assertEquals(5L, logCaptor.getValue().getCategoryId());
        assertEquals(3L, logCaptor.getValue().getResponsibleStaffId());
        assertEquals("https://example.test/receipt.png", logCaptor.getValue().getProofImageUrl());
        assertEquals("总部", logCaptor.getValue().getLocation());
        assertEquals(LocalDateTime.of(2026, 12, 14, 12, 30), logCaptor.getValue().getOccurredAt());
        assertEquals("供应商", logCaptor.getValue().getRecipient());
    }

    private PropertyFund fund(Long id, String balance) {
        PropertyFund fund = new PropertyFund();
        fund.setId(id);
        fund.setName("备用金");
        fund.setBalance(new BigDecimal(balance));
        fund.setStatus("ACTIVE");
        return fund;
    }

    private PropertyFundTransactionDto transaction(String action, String amount) {
        PropertyFundTransactionDto dto = new PropertyFundTransactionDto();
        dto.setAction(action);
        dto.setAmount(new BigDecimal(amount));
        return dto;
    }
}
