package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.dto.DepartmentDto;
import com.example.javacustom.entity.SysDepartment;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.SysDepartmentMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.service.SysDepartmentService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 部门管理 Service 实现。
 */
@Service
public class SysDepartmentServiceImpl extends ServiceImpl<SysDepartmentMapper, SysDepartment>
        implements SysDepartmentService {

    private final SysStaffMapper staffMapper;

    public SysDepartmentServiceImpl(SysStaffMapper staffMapper) {
        this.staffMapper = staffMapper;
    }

    @Override
    public List<SysDepartment> listAll() {
        return list(new LambdaQueryWrapper<SysDepartment>()
                .orderByAsc(SysDepartment::getSortOrder)
                .orderByAsc(SysDepartment::getId));
    }

    @Override
    public SysDepartment findById(Long id) {
        SysDepartment department = getById(id);
        if (department == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "部门不存在");
        }
        return department;
    }

    @Override
    @Transactional
    public SysDepartment addDepartment(DepartmentDto dto) {
        String name = normalizeRequired(dto.getName());
        ensureNameAvailable(name, null);

        SysDepartment department = toEntity(dto, null, name);
        try {
            save(department);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "部门名称已存在");
        }
        return findById(department.getId());
    }

    @Override
    @Transactional
    public SysDepartment updateDepartment(Long id, DepartmentDto dto) {
        SysDepartment existing = findById(id);
        String name = normalizeRequired(dto.getName());
        ensureNameAvailable(name, id);

        SysDepartment updated = toEntity(dto, id, name);
        LambdaUpdateWrapper<SysDepartment> update = new LambdaUpdateWrapper<SysDepartment>()
                .eq(SysDepartment::getId, id)
                .set(SysDepartment::getName, updated.getName())
                .set(SysDepartment::getLeader, updated.getLeader())
                .set(SysDepartment::getPhone, updated.getPhone())
                .set(SysDepartment::getDescription, updated.getDescription())
                .set(SysDepartment::getStatus, updated.getStatus())
                .set(SysDepartment::getSortOrder, updated.getSortOrder());
        try {
            if (baseMapper.update(null, update) == 0) {
                throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "部门不存在");
            }
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "部门名称已存在");
        }

        if (!existing.getName().equals(name)) {
            staffMapper.update(null, new LambdaUpdateWrapper<SysStaff>()
                    .eq(SysStaff::getDept, existing.getName())
                    .set(SysStaff::getDept, name));
        }
        return findById(id);
    }

    @Override
    @Transactional
    public void removeDepartment(Long id) {
        SysDepartment department = findById(id);
        long assignedStaff = staffMapper.selectCount(new LambdaQueryWrapper<SysStaff>()
                .eq(SysStaff::getDept, department.getName()));
        if (assignedStaff > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "该部门仍有 " + assignedStaff + " 名职员，请先调整职员所属部门");
        }
        if (!removeById(id)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "部门不存在");
        }
    }

    private SysDepartment toEntity(DepartmentDto dto, Long id, String name) {
        SysDepartment department = new SysDepartment();
        department.setId(id);
        department.setName(name);
        department.setLeader(trimToNull(dto.getLeader()));
        department.setPhone(trimToNull(dto.getPhone()));
        department.setDescription(trimToNull(dto.getDescription()));
        department.setStatus(dto.getStatus() == null || dto.getStatus());
        department.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        return department;
    }

    private void ensureNameAvailable(String name, Long excludeId) {
        long count = count(new LambdaQueryWrapper<SysDepartment>()
                .eq(SysDepartment::getName, name)
                .ne(excludeId != null, SysDepartment::getId, excludeId));
        if (count > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "部门名称已存在");
        }
    }

    private String normalizeRequired(String value) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "部门名称不能为空");
        }
        return value.trim();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
