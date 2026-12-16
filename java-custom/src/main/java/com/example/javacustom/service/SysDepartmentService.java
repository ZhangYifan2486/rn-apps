package com.example.javacustom.service;

import com.example.javacustom.dto.DepartmentDto;
import com.example.javacustom.entity.SysDepartment;

import java.util.List;

/**
 * 部门管理 Service。
 */
public interface SysDepartmentService {

    List<SysDepartment> listAll();

    SysDepartment findById(Long id);

    SysDepartment addDepartment(DepartmentDto dto);

    SysDepartment updateDepartment(Long id, DepartmentDto dto);

    void removeDepartment(Long id);
}
