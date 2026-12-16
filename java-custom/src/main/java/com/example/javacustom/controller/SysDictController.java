package com.example.javacustom.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.SysDictDto;
import com.example.javacustom.entity.SysDict;
import com.example.javacustom.service.SysDictService;
import com.example.javacustom.support.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统字典接口：管理员与 leader 角色可查看与编辑。
 */
@RestController
@RequestMapping("/api/dict")
@RequiredArgsConstructor
@Tag(name = "系统字典", description = "字典配置（上下班时间等），管理员与 leader 可编辑")
public class SysDictController {

    private final SysDictService sysDictService;

    @Operation(summary = "分页查询字典项")
    @GetMapping("/page")
    public ApiResponse<IPage<SysDict>> page(@RequestParam(defaultValue = "1") long current,
                                            @RequestParam(defaultValue = "10") long size,
                                            @RequestParam(required = false) String keyword) {
        return ApiResponse.success(sysDictService.queryPage(current, size, keyword));
    }

    @Operation(summary = "根据 ID 查询字典项")
    @GetMapping("/{id}")
    public ApiResponse<SysDict> getById(@PathVariable Long id) {
        return ApiResponse.success(sysDictService.findById(id));
    }

    @Operation(summary = "新增字典项")
    @PostMapping
    public ApiResponse<SysDict> create(@RequestBody @Valid SysDictDto dto) {
        return ApiResponse.success("字典项已新增", sysDictService.create(dto));
    }

    @Operation(summary = "更新字典项")
    @PutMapping("/{id}")
    public ApiResponse<SysDict> update(@PathVariable Long id, @RequestBody @Valid SysDictDto dto) {
        return ApiResponse.success("字典项已更新", sysDictService.update(id, dto));
    }

    @Operation(summary = "删除字典项")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        sysDictService.delete(id);
        return ApiResponse.success("字典项已删除", null);
    }
}
