package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.dto.PropertyReservationDto;
import com.example.javacustom.dto.PropertyReservationStatusDto;
import com.example.javacustom.entity.PropertyReservation;
import com.example.javacustom.entity.PropertyReservationLog;
import com.example.javacustom.mapper.PropertyReservationLogMapper;
import com.example.javacustom.mapper.PropertyReservationMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.service.PropertyReservationService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import com.example.javacustom.support.PropertyReservationStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 预定物品状态流转与操作记录。
 */
@Service
public class PropertyReservationServiceImpl extends ServiceImpl<PropertyReservationMapper, PropertyReservation>
        implements PropertyReservationService {

    private static final int MAX_MONEY_PRECISION = 18;

    private final PropertyReservationLogMapper logMapper;
    private final SysStaffMapper staffMapper;

    public PropertyReservationServiceImpl(PropertyReservationLogMapper logMapper, SysStaffMapper staffMapper) {
        this.logMapper = logMapper;
        this.staffMapper = staffMapper;
    }

    @Override
    public List<PropertyReservation> listAll() {
        return list(new LambdaQueryWrapper<PropertyReservation>()
                .orderByAsc(PropertyReservation::getSortOrder)
                .orderByAsc(PropertyReservation::getId));
    }

    @Override
    public PropertyReservation findById(Long id) {
        PropertyReservation reservation = getById(id);
        if (reservation == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "预定项不存在");
        }
        return reservation;
    }

    @Override
    @Transactional
    public PropertyReservation create(PropertyReservationDto dto, String operatorUsername) {
        validateStaff(dto.getOwnerStaffId());
        validateAmounts(dto);
        validateDates(dto.getStartDate(), dto.getExpectedDate());

        String status = normalizeStatus(dto.getStatus(), PropertyReservationStatus.UNPUBLISHED);
        LocalDateTime now = LocalDateTime.now();
        PropertyReservation reservation = new PropertyReservation();
        reservation.setName(requiredText(dto.getName(), "预定物品名称"));
        reservation.setImageUrl(trimToNull(dto.getImageUrl()));
        reservation.setCustomer(trimToNull(dto.getCustomer()));
        reservation.setContact(trimToNull(dto.getContact()));
        reservation.setStatus(status);
        reservation.setTotalAmount(defaultZeroMoney(dto.getTotalAmount()));
        reservation.setDepositAmount(dto.getDepositAmount() == null
                ? null : normalizedMoney(dto.getDepositAmount(), "定金"));
        reservation.setStartDate(dto.getStartDate());
        reservation.setExpectedDate(dto.getExpectedDate());
        reservation.setOwnerStaffId(dto.getOwnerStaffId());
        reservation.setDescription(trimToNull(dto.getDescription()));
        reservation.setRemark(trimToNull(dto.getRemark()));
        reservation.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        reservation.setCreatedBy(operatorUsername);
        reservation.setCreatedAt(now);
        reservation.setUpdatedAt(now);
        if (!save(reservation)) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "创建预定项失败");
        }

        appendLog(reservation, "CREATE", null, status, operatorUsername,
                defaultRemark(dto.getRemark(), "创建预定项"));
        return findById(reservation.getId());
    }

    @Override
    @Transactional
    public PropertyReservation update(Long id, PropertyReservationDto dto, String operatorUsername) {
        validateStaff(dto.getOwnerStaffId());
        PropertyReservation reservation = lockReservation(id);
        validateAmounts(dto);
        validateDates(dto.getStartDate(), dto.getExpectedDate());

        reservation.setName(requiredText(dto.getName(), "预定物品名称"));
        reservation.setImageUrl(trimToNull(dto.getImageUrl()));
        reservation.setCustomer(trimToNull(dto.getCustomer()));
        reservation.setContact(trimToNull(dto.getContact()));
        reservation.setTotalAmount(defaultZeroMoney(dto.getTotalAmount()));
        reservation.setDepositAmount(dto.getDepositAmount() == null
                ? null : normalizedMoney(dto.getDepositAmount(), "定金"));
        reservation.setStartDate(dto.getStartDate());
        reservation.setExpectedDate(dto.getExpectedDate());
        reservation.setOwnerStaffId(dto.getOwnerStaffId());
        reservation.setDescription(trimToNull(dto.getDescription()));
        reservation.setRemark(trimToNull(dto.getRemark()));
        reservation.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        reservation.setUpdatedAt(LocalDateTime.now());
        if (baseMapper.updateById(reservation) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "预定项不存在");
        }

        appendLog(reservation, "UPDATE", reservation.getStatus(), reservation.getStatus(),
                operatorUsername, defaultRemark(dto.getRemark(), "更新预定项信息"));
        return findById(id);
    }

    @Override
    @Transactional
    public PropertyReservation updateStatus(Long id, PropertyReservationStatusDto dto, String operatorUsername) {
        String nextStatus = normalizeStatus(dto.getStatus(), null);
        if (nextStatus == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "预定状态不能为空");
        }
        PropertyReservation reservation = lockReservation(id);
        String currentStatus = reservation.getStatus();
        if (PropertyReservationStatus.COMPLETED.equals(currentStatus)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "已完结的预定项不能再变更状态");
        }
        if (nextStatus.equals(currentStatus)) {
            return findById(id);
        }

        reservation.setStatus(nextStatus);
        reservation.setUpdatedAt(LocalDateTime.now());
        if (baseMapper.updateById(reservation) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "预定项不存在");
        }
        appendLog(reservation, "STATUS", currentStatus, nextStatus, operatorUsername,
                defaultRemark(dto.getRemark(), "状态变更为 " + statusLabel(nextStatus)));
        return findById(id);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        PropertyReservation reservation = lockReservation(id);
        logMapper.delete(new LambdaQueryWrapper<PropertyReservationLog>()
                .eq(PropertyReservationLog::getReservationId, reservation.getId()));
        if (baseMapper.deleteById(reservation.getId()) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "预定项不存在");
        }
    }

    @Override
    public IPage<PropertyReservationLog> queryLogs(Long id, long current, long size) {
        PropertyReservation reservation = findById(id);
        IPage<PropertyReservationLog> page = logMapper.selectPage(
                new Page<>(safeCurrent(current), safeSize(size)),
                new LambdaQueryWrapper<PropertyReservationLog>()
                        .eq(PropertyReservationLog::getReservationId, reservation.getId())
                        .orderByDesc(PropertyReservationLog::getCreatedAt)
                        .orderByDesc(PropertyReservationLog::getId));
        page.getRecords().forEach(log -> log.setReservationName(reservation.getName()));
        return page;
    }

    private PropertyReservation lockReservation(Long id) {
        PropertyReservation reservation = baseMapper.selectOne(new LambdaQueryWrapper<PropertyReservation>()
                .eq(PropertyReservation::getId, id)
                .last("FOR UPDATE"));
        if (reservation == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "预定项不存在");
        }
        return reservation;
    }

    private String normalizeStatus(String status, String fallback) {
        if (!StringUtils.hasText(status)) {
            return fallback;
        }
        String normalized = status.trim().toUpperCase();
        if (!PropertyReservationStatus.ALL.contains(normalized)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "预定状态无效");
        }
        return normalized;
    }

    private void validateAmounts(PropertyReservationDto dto) {
        BigDecimal total = defaultZeroMoney(dto.getTotalAmount());
        BigDecimal deposit = dto.getDepositAmount() == null
                ? null : normalizedMoney(dto.getDepositAmount(), "定金");
        if (deposit != null && total.signum() > 0 && deposit.compareTo(total) > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "定金不能大于总金额");
        }
    }

    private void validateDates(LocalDate startDate, LocalDate expectedDate) {
        if (startDate != null && expectedDate != null && expectedDate.isBefore(startDate)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "预计交付日期不能早于开始日期");
        }
    }

    private void validateStaff(Long staffId) {
        if (staffId != null && staffMapper.selectById(staffId) == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "负责人对应的职员不存在");
        }
    }

    private void appendLog(PropertyReservation reservation, String action, String statusBefore,
                           String statusAfter, String operatorUsername, String remark) {
        PropertyReservationLog log = new PropertyReservationLog();
        log.setReservationId(reservation.getId());
        log.setAction(action);
        log.setStatusBefore(statusBefore);
        log.setStatusAfter(statusAfter);
        log.setOperatorUsername(operatorUsername);
        log.setRemark(remark);
        log.setCreatedAt(LocalDateTime.now());
        if (logMapper.insert(log) == 0) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "预定操作记录保存失败");
        }
    }

    private BigDecimal defaultZeroMoney(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2) : normalizedMoney(value, "总金额");
    }

    private BigDecimal normalizedMoney(BigDecimal value, String label) {
        if (value == null || value.signum() < 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "无效");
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

    private String defaultRemark(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private String statusLabel(String status) {
        return switch (status) {
            case PropertyReservationStatus.UNPUBLISHED -> "未发布";
            case PropertyReservationStatus.RESERVING -> "预定中";
            case PropertyReservationStatus.PRODUCING -> "制作中";
            case PropertyReservationStatus.FINAL_PAYMENT -> "结尾款";
            case PropertyReservationStatus.COMPLETED -> "完结";
            default -> status;
        };
    }

    private long safeCurrent(long current) {
        return Math.max(current, 1);
    }

    private long safeSize(long size) {
        return Math.min(Math.max(size, 1), 100);
    }
}
