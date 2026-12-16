package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.javacustom.dto.PropertySubscriptionDto;
import com.example.javacustom.dto.PropertySubscriptionSummaryDto;
import com.example.javacustom.entity.PropertySubscription;
import com.example.javacustom.mapper.PropertySubscriptionMapper;
import com.example.javacustom.support.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PropertySubscriptionServiceImplTest {

    @Mock
    private PropertySubscriptionMapper subscriptionMapper;

    private PropertySubscriptionServiceImpl subscriptionService;

    @BeforeEach
    void setUp() {
        subscriptionService = new PropertySubscriptionServiceImpl();
        ReflectionTestUtils.setField(subscriptionService, "baseMapper", subscriptionMapper);
    }

    @Test
    void rejectsEndDateBeforeStartDate() {
        PropertySubscriptionDto dto = new PropertySubscriptionDto();
        dto.setName("云服务订阅");
        dto.setStartDate(LocalDate.of(2026, 2, 1));
        dto.setEndDate(LocalDate.of(2026, 1, 1));

        assertThrows(BusinessException.class, () -> subscriptionService.create(dto, "admin"));

        verify(subscriptionMapper, never()).insert(ArgumentMatchers.any(PropertySubscription.class));
    }

    @Test
    void createDefaultsMissingNumbersToZero() {
        PropertySubscription[] stored = new PropertySubscription[1];
        when(subscriptionMapper.insert(ArgumentMatchers.any(PropertySubscription.class))).thenAnswer(invocation -> {
            stored[0] = invocation.getArgument(0);
            stored[0].setId(5L);
            return 1;
        });
        when(subscriptionMapper.selectById(5L)).thenAnswer(invocation -> stored[0]);

        PropertySubscriptionDto dto = new PropertySubscriptionDto();
        dto.setName("域名订阅");

        subscriptionService.create(dto, "admin");

        assertEquals(new BigDecimal("0.00"), stored[0].getPrice());
        assertEquals(new BigDecimal("0.00"), stored[0].getUsageAmount());
        assertEquals(new BigDecimal("0.00"), stored[0].getTotalAmount());
        assertEquals("admin", stored[0].getCreatedBy());
    }

    @Test
    void summaryCountsStatesAndSumsValues() {
        LocalDate today = LocalDate.now();
        PropertySubscription expired = subscription(1L, new BigDecimal("10.00"),
                new BigDecimal("1.00"), new BigDecimal("5.00"), today.minusDays(20), today.minusDays(1));
        PropertySubscription active = subscription(2L, new BigDecimal("20.00"),
                new BigDecimal("3.00"), new BigDecimal("10.00"), today.minusDays(2), today.plusDays(30));
        PropertySubscription expiringSoon = subscription(3L, new BigDecimal("30.00"),
                new BigDecimal("4.00"), new BigDecimal("8.00"), today.minusDays(2), today.plusDays(3));
        PropertySubscription notStarted = subscription(4L, new BigDecimal("40.00"),
                new BigDecimal("0.00"), new BigDecimal("12.00"), today.plusDays(1), today.plusDays(20));
        when(subscriptionMapper.selectList(ArgumentMatchers.<Wrapper<PropertySubscription>>any()))
                .thenReturn(List.of(expired, active, expiringSoon, notStarted));

        PropertySubscriptionSummaryDto summary = subscriptionService.summary();

        assertEquals(4, summary.getTotalCount());
        assertEquals(2, summary.getActiveCount());
        assertEquals(1, summary.getExpiringSoonCount());
        assertEquals(1, summary.getExpiredCount());
        assertEquals(1, summary.getNotStartedCount());
        assertEquals(new BigDecimal("100.00"), summary.getTotalPrice());
        assertEquals(new BigDecimal("8.00"), summary.getTotalUsage());
        assertEquals(new BigDecimal("35.00"), summary.getTotalQuota());
    }

    private PropertySubscription subscription(Long id, BigDecimal price, BigDecimal usage, BigDecimal total,
                                              LocalDate startDate, LocalDate endDate) {
        PropertySubscription subscription = new PropertySubscription();
        subscription.setId(id);
        subscription.setName("订阅" + id);
        subscription.setPrice(price);
        subscription.setUsageAmount(usage);
        subscription.setTotalAmount(total);
        subscription.setStartDate(startDate);
        subscription.setEndDate(endDate);
        return subscription;
    }
}
