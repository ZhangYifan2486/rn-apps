package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.dto.PropertyFundCategoryDto;
import com.example.javacustom.entity.PropertyFundCategory;
import com.example.javacustom.mapper.PropertyFundCategoryMapper;
import com.example.javacustom.service.PropertyFundCategoryService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 动态资金分类管理；停用分类不会影响既有流水。
 */
@Service
public class PropertyFundCategoryServiceImpl
        extends ServiceImpl<PropertyFundCategoryMapper, PropertyFundCategory>
        implements PropertyFundCategoryService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";

    @Override
    public List<PropertyFundCategory> listAll(String status) {
        return list(new LambdaQueryWrapper<PropertyFundCategory>()
                .eq(StringUtils.hasText(status), PropertyFundCategory::getStatus, normalizeStatus(status))
                .orderByAsc(PropertyFundCategory::getSortOrder)
                .orderByAsc(PropertyFundCategory::getId));
    }

    @Override
    public List<PropertyFundCategory> listActive() {
        return listAll(STATUS_ACTIVE);
    }

    @Override
    public PropertyFundCategory findById(Long id) {
        PropertyFundCategory category = getById(id);
        if (category == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "资金分类不存在");
        }
        return category;
    }

    @Override
    public PropertyFundCategory findActiveById(Long id) {
        PropertyFundCategory category = findById(id);
        if (!STATUS_ACTIVE.equals(category.getStatus())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "该资金分类已停用");
        }
        return category;
    }

    @Override
    public PropertyFundCategory findActiveByName(String name) {
        if (!StringUtils.hasText(name)) {
            return null;
        }
        return getOne(new LambdaQueryWrapper<PropertyFundCategory>()
                .eq(PropertyFundCategory::getName, name.trim())
                .eq(PropertyFundCategory::getStatus, STATUS_ACTIVE)
                .last("LIMIT 1"));
    }

    @Override
    @Transactional
    public PropertyFundCategory create(PropertyFundCategoryDto dto) {
        String name = requiredName(dto.getName());
        ensureNameAvailable(name, null);
        LocalDateTime now = LocalDateTime.now();
        PropertyFundCategory category = new PropertyFundCategory();
        category.setName(name);
        category.setDescription(trimToNull(dto.getDescription()));
        category.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        category.setStatus(normalizeStatus(dto.getStatus()));
        category.setCreatedAt(now);
        category.setUpdatedAt(now);
        try {
            if (!save(category)) {
                throw new BusinessException(ApiResponse.CODE_ERROR, "创建资金分类失败");
            }
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "资金分类名称已存在");
        }
        return findById(category.getId());
    }

    @Override
    @Transactional
    public PropertyFundCategory update(Long id, PropertyFundCategoryDto dto) {
        PropertyFundCategory category = findById(id);
        String name = requiredName(dto.getName());
        ensureNameAvailable(name, id);

        LambdaUpdateWrapper<PropertyFundCategory> update = new LambdaUpdateWrapper<PropertyFundCategory>()
                .eq(PropertyFundCategory::getId, id)
                .set(PropertyFundCategory::getName, name)
                .set(PropertyFundCategory::getDescription, trimToNull(dto.getDescription()))
                .set(PropertyFundCategory::getSortOrder, dto.getSortOrder() == null ? 0 : dto.getSortOrder())
                .set(PropertyFundCategory::getStatus, normalizeStatus(dto.getStatus()))
                .set(PropertyFundCategory::getUpdatedAt, LocalDateTime.now());
        try {
            baseMapper.update(null, update);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "资金分类名称已存在");
        }
        return findById(category.getId());
    }

    @Override
    @Transactional
    public void deactivate(Long id) {
        PropertyFundCategory category = findById(id);
        if (STATUS_INACTIVE.equals(category.getStatus())) {
            return;
        }
        baseMapper.update(null, new LambdaUpdateWrapper<PropertyFundCategory>()
                .eq(PropertyFundCategory::getId, id)
                .set(PropertyFundCategory::getStatus, STATUS_INACTIVE)
                .set(PropertyFundCategory::getUpdatedAt, LocalDateTime.now()));
    }

    private void ensureNameAvailable(String name, Long excludeId) {
        long count = count(new LambdaQueryWrapper<PropertyFundCategory>()
                .eq(PropertyFundCategory::getName, name)
                .ne(excludeId != null, PropertyFundCategory::getId, excludeId));
        if (count > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "资金分类名称已存在");
        }
    }

    private String requiredName(String value) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "分类名称不能为空");
        }
        return value.trim();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String normalizeStatus(String status) {
        if (!StringUtils.hasText(status)) {
            return STATUS_ACTIVE;
        }
        String normalized = status.trim().toUpperCase();
        if (!STATUS_ACTIVE.equals(normalized) && !STATUS_INACTIVE.equals(normalized)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "分类状态无效");
        }
        return normalized;
    }
}
