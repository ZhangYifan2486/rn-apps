package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.dto.PropertySubscriptionDto;
import com.example.javacustom.dto.PropertySubscriptionSummaryDto;
import com.example.javacustom.entity.PropertySubscription;
import com.example.javacustom.mapper.PropertySubscriptionMapper;
import com.example.javacustom.service.PropertySubscriptionService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 虚拟订阅物管理与统计。
 */
@Service
public class PropertySubscriptionServiceImpl extends ServiceImpl<PropertySubscriptionMapper, PropertySubscription>
        implements PropertySubscriptionService {

    private static final int EXPIRING_SOON_DAYS = 7;
    private static final int MAX_MONEY_PRECISION = 18;

    @Override
    public IPage<PropertySubscription> queryPage(long current, long size, String keyword) {
        LambdaQueryWrapper<PropertySubscription> query = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            String search = keyword.trim();
            query.and(wrapper -> wrapper
                    .like(PropertySubscription::getName, search)
                    .or()
                    .like(PropertySubscription::getUrl, search)
                    .or()
                    .like(PropertySubscription::getRemark, search));
        }
        query.orderByDesc(PropertySubscription::getUpdatedAt)
                .orderByDesc(PropertySubscription::getId);
        return page(new Page<>(safeCurrent(current), safeSize(size)), query);
    }

    @Override
    public PropertySubscription findById(Long id) {
        PropertySubscription subscription = getById(id);
        if (subscription == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "订阅不存在");
        }
        return subscription;
    }

    @Override
    @Transactional
    public PropertySubscription create(PropertySubscriptionDto dto, String operatorUsername) {
        validateDates(dto.getStartDate(), dto.getEndDate());
        LocalDateTime now = LocalDateTime.now();
        PropertySubscription subscription = new PropertySubscription();
        applyFields(subscription, dto);
        subscription.setCreatedBy(operatorUsername);
        subscription.setCreatedAt(now);
        subscription.setUpdatedAt(now);
        if (!save(subscription)) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "创建订阅失败");
        }
        return findById(subscription.getId());
    }

    @Override
    @Transactional
    public PropertySubscription update(Long id, PropertySubscriptionDto dto, String operatorUsername) {
        validateDates(dto.getStartDate(), dto.getEndDate());
        PropertySubscription subscription = baseMapper.selectOne(new LambdaQueryWrapper<PropertySubscription>()
                .eq(PropertySubscription::getId, id)
                .last("FOR UPDATE"));
        if (subscription == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "订阅不存在");
        }
        applyFields(subscription, dto);
        subscription.setUpdatedAt(LocalDateTime.now());
        if (baseMapper.updateById(subscription) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "订阅不存在");
        }
        return findById(id);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        PropertySubscription subscription = findById(id);
        if (baseMapper.deleteById(subscription.getId()) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "订阅不存在");
        }
    }

    @Override
    public PropertySubscriptionSummaryDto summary() {
        LocalDate today = LocalDate.now();
        LocalDate expiringThreshold = today.plusDays(EXPIRING_SOON_DAYS);
        List<PropertySubscription> all = list();

        long activeCount = 0;
        long expiringSoonCount = 0;
        long expiredCount = 0;
        long notStartedCount = 0;
        BigDecimal totalPrice = BigDecimal.ZERO;
        BigDecimal totalUsage = BigDecimal.ZERO;
        BigDecimal totalQuota = BigDecimal.ZERO;

        for (PropertySubscription subscription : all) {
            boolean expired = subscription.getEndDate() != null && subscription.getEndDate().isBefore(today);
            boolean notStarted = !expired
                    && subscription.getStartDate() != null && subscription.getStartDate().isAfter(today);
            if (expired) {
                expiredCount++;
            } else if (notStarted) {
                notStartedCount++;
            } else {
                activeCount++;
                if (subscription.getEndDate() != null
                        && !subscription.getEndDate().isAfter(expiringThreshold)) {
                    expiringSoonCount++;
                }
            }
            totalPrice = totalPrice.add(zeroIfNull(subscription.getPrice()));
            totalUsage = totalUsage.add(zeroIfNull(subscription.getUsageAmount()));
            totalQuota = totalQuota.add(zeroIfNull(subscription.getTotalAmount()));
        }

        return new PropertySubscriptionSummaryDto(
                all.size(), activeCount, expiringSoonCount, expiredCount, notStartedCount,
                totalPrice, totalUsage, totalQuota);
    }

    private void applyFields(PropertySubscription subscription, PropertySubscriptionDto dto) {
        subscription.setName(requiredText(dto.getName(), "订阅名称"));
        subscription.setUrl(trimToNull(dto.getUrl()));
        subscription.setPrice(normalizedNumber(dto.getPrice(), "价格"));
        subscription.setUsageAmount(normalizedNumber(dto.getUsageAmount(), "用量"));
        subscription.setTotalAmount(normalizedNumber(dto.getTotalAmount(), "总量"));
        subscription.setStartDate(dto.getStartDate());
        subscription.setEndDate(dto.getEndDate());
        subscription.setRemark(trimToNull(dto.getRemark()));
    }

    private void validateDates(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "结束日期不能早于开始日期");
        }
    }

    private BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal normalizedNumber(BigDecimal value, String label) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        if (value.signum() < 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "不能为负数");
        }
        try {
            BigDecimal normalized = value.setScale(2, RoundingMode.UNNECESSARY);
            if (normalized.precision() > MAX_MONEY_PRECISION) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "超出可保存范围");
            }
            return normalized;
        } catch (ArithmeticException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "最多保留两位小数");
        }
    }

    private String requiredText(String value, String label) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "不能为空");
        }
        return value.trim();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private long safeCurrent(long current) {
        return Math.max(current, 1);
    }

    private long safeSize(long size) {
        return Math.min(Math.max(size, 1), 100);
    }
}
