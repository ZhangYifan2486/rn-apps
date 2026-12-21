package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.dto.PropertyFundOptionDto;
import com.example.javacustom.dto.PropertyFundDto;
import com.example.javacustom.dto.PropertyFundTransactionDto;
import com.example.javacustom.entity.PropertyFund;
import com.example.javacustom.entity.PropertyFundCategory;
import com.example.javacustom.entity.PropertyFundLog;
import com.example.javacustom.mapper.PropertyFundCategoryMapper;
import com.example.javacustom.mapper.PropertyFundLogMapper;
import com.example.javacustom.mapper.PropertyFundMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.service.PropertyFundService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import org.springframework.stereotype.Service;
import com.example.javacustom.service.PropertyDataScope;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 资金账户及不可变操作流水。
 */
@Service
public class PropertyFundServiceImpl extends ServiceImpl<PropertyFundMapper, PropertyFund>
        implements PropertyFundService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_ARCHIVED = "ARCHIVED";
    private static final int MAX_MONEY_PRECISION = 18;

    private final PropertyFundLogMapper logMapper;
    private final PropertyFundCategoryMapper categoryMapper;
    private final SysStaffMapper staffMapper;

    public PropertyFundServiceImpl(PropertyFundLogMapper logMapper, PropertyFundCategoryMapper categoryMapper,
                                   SysStaffMapper staffMapper) {
        this.logMapper = logMapper;
        this.categoryMapper = categoryMapper;
        this.staffMapper = staffMapper;
    }

    private LambdaQueryWrapper<PropertyFund> scoped() {
        return PropertyDataScope.filter(staffMapper, new LambdaQueryWrapper<PropertyFund>(), PropertyFund::getCreatorStaffId, PropertyFund::getCreatorType);
    }

    @Override
    public IPage<PropertyFund> queryPage(long current, long size, String keyword, String status) {
        LambdaQueryWrapper<PropertyFund> query = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            String search = keyword.trim();
            query.and(wrapper -> wrapper
                    .like(PropertyFund::getName, search)
                    .or()
                    .like(PropertyFund::getAccountName, search)
                    .or()
                    .like(PropertyFund::getAccountNumber, search));
        }
        if (StringUtils.hasText(status)) {
            query.eq(PropertyFund::getStatus, status.trim().toUpperCase());
        }
        query.orderByDesc(PropertyFund::getUpdatedAt)
                .orderByDesc(PropertyFund::getId);
        return baseMapper.selectPage(new Page<>(safeCurrent(current), safeSize(size)), query);
    }

    @Override
    public List<PropertyFundOptionDto> listOptions() {
        return list(scoped()
                        .select(PropertyFund::getId, PropertyFund::getName)
                        .orderByAsc(PropertyFund::getName)
                        .orderByAsc(PropertyFund::getId))
                .stream()
                .map(fund -> new PropertyFundOptionDto(fund.getId(), fund.getName()))
                .toList();
    }

    @Override
    public PropertyFund findById(Long id) {
        PropertyFund fund = getById(id);
        if (fund == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "资金账户不存在");
        }
        PropertyDataScope.checkRead(staffMapper, fund.getCreatorStaffId(), fund.getCreatorType());
        return fund;
    }

    @Override
    @Transactional
    public PropertyFund create(PropertyFundDto dto, String operatorUsername) {
        validateStaff(dto.getManagerStaffId(), "管理人");
        dto.setOwnerStaffId(PropertyDataScope.owner(staffMapper, dto.getOwnerStaffId()));
        validateStaff(dto.getOwnerStaffId(), "所属人");

        LocalDateTime now = LocalDateTime.now();
        PropertyFund fund = new PropertyFund();
        fund.setName(requiredText(dto.getName(), "资金名称"));
        fund.setAccountName(trimToNull(dto.getAccountName()));
        fund.setAccountNumber(trimToNull(dto.getAccountNumber()));
        fund.setIcon(trimToNull(dto.getIcon()));
        fund.setBalance(BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY));
        fund.setManagerStaffId(dto.getManagerStaffId());
        fund.setOwnerStaffId(dto.getOwnerStaffId());
        fund.setRemark(trimToNull(dto.getRemark()));
        fund.setStatus(STATUS_ACTIVE);
        fund.setCreatedBy(operatorUsername);
        Long creatorStaffId = PropertyDataScope.staffId(staffMapper);
        fund.setCreatorType(creatorStaffId == null ? "ADMIN" : "STAFF");
        fund.setCreatorStaffId(creatorStaffId);
        fund.setCreatedAt(now);
        fund.setUpdatedAt(now);
        if (!save(fund)) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "创建资金账户失败");
        }
        appendLog(fund, "CREATE", null, BigDecimal.ZERO, BigDecimal.ZERO, operatorUsername,
                defaultRemark(dto.getRemark(), "创建资金账户"));
        return findById(fund.getId());
    }

    @Override
    @Transactional
    public PropertyFund update(Long id, PropertyFundDto dto, String operatorUsername) {
        PropertyFund fund = lockFund(id);
        ensureActive(fund);
        validateStaff(dto.getManagerStaffId(), "管理人");
        dto.setOwnerStaffId(PropertyDataScope.owner(staffMapper, dto.getOwnerStaffId()));
        validateStaff(dto.getOwnerStaffId(), "所属人");

        BigDecimal balance = normalizedMoney(fund.getBalance(), "当前余额");
        fund.setName(requiredText(dto.getName(), "资金名称"));
        fund.setAccountName(trimToNull(dto.getAccountName()));
        fund.setAccountNumber(trimToNull(dto.getAccountNumber()));
        fund.setIcon(trimToNull(dto.getIcon()));
        fund.setManagerStaffId(dto.getManagerStaffId());
        fund.setOwnerStaffId(dto.getOwnerStaffId());
        fund.setRemark(trimToNull(dto.getRemark()));
        fund.setUpdatedAt(LocalDateTime.now());
        baseMapper.updateById(fund);

        appendLog(fund, "UPDATE", null, balance, balance, operatorUsername,
                defaultRemark(dto.getRemark(), "更新资金账户信息"));
        return findById(id);
    }

    @Override
    @Transactional
    public PropertyFund transact(Long id, PropertyFundTransactionDto dto, String operatorUsername) {
        PropertyFund fund = lockFund(id);
        ensureActive(fund);
        PropertyFundCategory category = resolveCategory(dto);

        BigDecimal amount = normalizedMoney(dto.getAmount(), "操作金额");
        if (amount.signum() <= 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "操作金额必须大于 0");
        }
        BigDecimal before = normalizedMoney(fund.getBalance(), "当前余额");
        BigDecimal after;
        if ("INCREASE".equals(dto.getAction())) {
            after = before.add(amount);
        } else if ("DECREASE".equals(dto.getAction())) {
            after = before.subtract(amount);
            if (after.signum() < 0) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "余额不足，不能扣减");
            }
        } else {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "资金操作类型无效");
        }
        ensureMoneyFits(after, "操作后余额");

        fund.setBalance(after);
        fund.setUpdatedAt(LocalDateTime.now());
        if (baseMapper.updateById(fund) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "资金账户不存在");
        }
        appendLog(fund, dto.getAction(), amount, before, after, operatorUsername,
                defaultRemark(dto.getRemark(), "INCREASE".equals(dto.getAction()) ? "资金增加" : "资金扣减"),
                dto, category);
        return findById(id);
    }

    @Override
    @Transactional
    public void archive(Long id, String operatorUsername, String remark) {
        PropertyFund fund = lockFund(id);
        ensureActive(fund);
        BigDecimal balance = normalizedMoney(fund.getBalance(), "当前余额");
        fund.setStatus(STATUS_ARCHIVED);
        fund.setUpdatedAt(LocalDateTime.now());
        if (baseMapper.updateById(fund) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "资金账户不存在");
        }
        appendLog(fund, "ARCHIVE", null, balance, balance, operatorUsername,
                defaultRemark(remark, "归档资金账户"));
    }

    @Override
    public IPage<PropertyFundLog> queryLogs(Long fundId, long current, long size) {
        findById(fundId);
        return queryLogPage(current, size, fundId, null, null, null, null,
                null, null, null, null, null);
    }

    @Override
    public IPage<PropertyFundLog> queryLogPage(long current, long size, Long fundId, String action,
                                               Long categoryId, String category, Long responsibleStaffId, String location,
                                               String recipient, String keyword, LocalDateTime startAt,
                                               LocalDateTime endAt) {
        LambdaQueryWrapper<PropertyFundLog> query = new LambdaQueryWrapper<PropertyFundLog>()
                .eq(fundId != null, PropertyFundLog::getFundId, fundId)
                .eq(StringUtils.hasText(action), PropertyFundLog::getAction, trimToNull(action))
                .eq(responsibleStaffId != null, PropertyFundLog::getResponsibleStaffId, responsibleStaffId)
                .like(StringUtils.hasText(location), PropertyFundLog::getLocation, trimToNull(location))
                .like(StringUtils.hasText(recipient), PropertyFundLog::getRecipient, trimToNull(recipient))
                .ge(startAt != null, PropertyFundLog::getOccurredAt, startAt)
                .le(endAt != null, PropertyFundLog::getOccurredAt, endAt);
        if (categoryId != null) {
            PropertyFundCategory selectedCategory = categoryMapper.selectById(categoryId);
            query.and(wrapper -> {
                wrapper.eq(PropertyFundLog::getCategoryId, categoryId);
                if (selectedCategory != null && StringUtils.hasText(selectedCategory.getName())) {
                    wrapper.or().eq(PropertyFundLog::getCategory, selectedCategory.getName());
                }
            });
        } else if (StringUtils.hasText(category)) {
            query.eq(PropertyFundLog::getCategory, category.trim());
        }
        if (StringUtils.hasText(keyword)) {
            String search = keyword.trim();
            query.and(wrapper -> wrapper
                    .like(PropertyFundLog::getRemark, search)
                    .or()
                    .like(PropertyFundLog::getRecipient, search)
                    .or()
                    .like(PropertyFundLog::getLocation, search));
        }
        Long currentStaffId = PropertyDataScope.staffId(staffMapper);
        if (currentStaffId != null) {
            query.inSql(PropertyFundLog::getFundId,
                    "SELECT id FROM property_fund WHERE creator_type = 'ADMIN' OR creator_staff_id = " + currentStaffId);
        }
        IPage<PropertyFundLog> page = logMapper.selectPage(
                new Page<>(safeCurrent(current), safeSize(size)),
                query.orderByDesc(PropertyFundLog::getOccurredAt).orderByDesc(PropertyFundLog::getId));
        List<Long> fundIds = page.getRecords().stream()
                .map(PropertyFundLog::getFundId)
                .distinct()
                .toList();
        if (!fundIds.isEmpty()) {
            Map<Long, String> fundNames = listByIds(fundIds).stream()
                    .collect(Collectors.toMap(PropertyFund::getId, PropertyFund::getName, (first, ignored) -> first));
            page.getRecords().forEach(log -> log.setFundName(fundNames.get(log.getFundId())));
        }
        return page;
    }

    private PropertyFund lockFund(Long id) {
        PropertyFund fund = baseMapper.selectOne(scoped()
                .eq(PropertyFund::getId, id)
                .last("FOR UPDATE"));
        if (fund == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "资金账户不存在");
        }
        PropertyDataScope.checkWrite(staffMapper, fund.getCreatorStaffId(), fund.getOwnerStaffId(), fund.getCreatorType());
        return fund;
    }

    private void appendLog(PropertyFund fund, String action, BigDecimal amount, BigDecimal before,
                           BigDecimal after, String operatorUsername, String remark) {
        appendLog(fund, action, amount, before, after, operatorUsername, remark, null);
    }

    private void appendLog(PropertyFund fund, String action, BigDecimal amount, BigDecimal before,
                           BigDecimal after, String operatorUsername, String remark,
                           PropertyFundTransactionDto transaction) {
        appendLog(fund, action, amount, before, after, operatorUsername, remark,
                transaction, transaction == null ? null : resolveCategory(transaction));
    }

    private void appendLog(PropertyFund fund, String action, BigDecimal amount, BigDecimal before,
                           BigDecimal after, String operatorUsername, String remark,
                           PropertyFundTransactionDto transaction, PropertyFundCategory category) {
        PropertyFundLog log = new PropertyFundLog();
        log.setFundId(fund.getId());
        log.setAction(action);
        log.setAmount(amount);
        if (transaction != null) {
            validateStaff(transaction.getResponsibleStaffId(), "负责人");
            if (category != null) {
                log.setCategoryId(category.getId());
                log.setCategory(category.getName());
            }
            log.setResponsibleStaffId(transaction.getResponsibleStaffId());
            log.setProofImageUrl(trimToNull(transaction.getProofImageUrl()));
            log.setLocation(trimToNull(transaction.getLocation()));
            log.setOccurredAt(transaction.getOccurredAt() == null
                    ? LocalDateTime.now() : transaction.getOccurredAt());
            log.setRecipient(trimToNull(transaction.getRecipient()));
        } else {
            log.setOccurredAt(LocalDateTime.now());
        }
        log.setBalanceBefore(before);
        log.setBalanceAfter(after);
        log.setOperatorUsername(operatorUsername);
        log.setRemark(remark);
        log.setCreatedAt(LocalDateTime.now());
        if (logMapper.insert(log) == 0) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "资金流水保存失败");
        }
    }

    private void validateStaff(Long staffId, String label) {
        if (staffId != null && staffMapper.selectById(staffId) == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "对应的职员不存在");
        }
    }

    private PropertyFundCategory resolveCategory(PropertyFundTransactionDto transaction) {
        PropertyFundCategory category = null;
        if (transaction.getCategoryId() != null) {
            category = categoryMapper.selectById(transaction.getCategoryId());
            if (category == null || !STATUS_ACTIVE.equals(category.getStatus())) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "请选择有效的资金分类");
            }
        } else if (StringUtils.hasText(transaction.getCategory())) {
            category = categoryMapper.selectOne(new LambdaQueryWrapper<PropertyFundCategory>()
                    .eq(PropertyFundCategory::getName, transaction.getCategory().trim())
                    .eq(PropertyFundCategory::getStatus, STATUS_ACTIVE)
                    .last("LIMIT 1"));
            if (category == null) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "请选择有效的资金分类");
            }
        }
        if (category != null && StringUtils.hasText(transaction.getCategory())
                && !category.getName().equals(transaction.getCategory().trim())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "资金分类信息不一致");
        }
        return category;
    }

    private void ensureActive(PropertyFund fund) {
        if (!STATUS_ACTIVE.equals(fund.getStatus())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "已归档的资金账户不能修改");
        }
    }

    private BigDecimal normalizedMoney(BigDecimal value, String label) {
        if (value == null || value.signum() < 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "无效");
        }
        try {
            BigDecimal normalized = value.setScale(2, RoundingMode.UNNECESSARY);
            ensureMoneyFits(normalized, label);
            return normalized;
        } catch (ArithmeticException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "最多保留两位小数");
        }
    }

    private void ensureMoneyFits(BigDecimal value, String label) {
        if (value.precision() > MAX_MONEY_PRECISION) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "超出可保存范围");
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

    private String defaultRemark(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private long safeCurrent(long current) {
        return Math.max(current, 1);
    }

    private long safeSize(long size) {
        return Math.min(Math.max(size, 1), 100);
    }
}
