package com.example.javacustom.controller;

import com.example.javacustom.dto.DepartmentDto;
import com.example.javacustom.entity.SysDepartment;
import com.example.javacustom.service.SysDepartmentService;
import com.example.javacustom.support.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 部门管理接口。
 */
@RestController
@RequestMapping("/api/department")
@RequiredArgsConstructor
@Tag(name = "部门管理", description = "部门信息增删改查")
public class SysDepartmentController {

    private final SysDepartmentService departmentService;

    @GetMapping
    public ApiResponse<List<SysDepartment>> list() {
        return ApiResponse.success(departmentService.listAll());
    }

    @GetMapping("/{id}")
    public ApiResponse<SysDepartment> getById(@PathVariable Long id) {
        return ApiResponse.success(departmentService.findById(id));
    }

    @PostMapping
    public ApiResponse<SysDepartment> create(@RequestBody @Valid DepartmentDto dto) {
        return ApiResponse.success("新增成功", departmentService.addDepartment(dto));
    }

    @PutMapping("/{id}")
    public ApiResponse<SysDepartment> update(@PathVariable Long id, @RequestBody @Valid DepartmentDto dto) {
        return ApiResponse.success("更新成功", departmentService.updateDepartment(id, dto));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        departmentService.removeDepartment(id);
        return ApiResponse.success("删除成功", null);
    }
}
