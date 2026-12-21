package com.example.javacustom.controller;

import com.example.javacustom.dto.TodoDto;
import com.example.javacustom.dto.TodoTaskOptionVo;
import com.example.javacustom.entity.BizTodo;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.service.TodoImageService;
import com.example.javacustom.service.TodoService;
import com.example.javacustom.support.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 待办管理接口。
 * <p>
 * 待办仅创建人本人可见与可管理：列表强制按当前登录用户过滤，
 * 单条待办的查看/编辑/状态变更/删除都会校验归属（非创建人返回「待办不存在」）。
 * 管理员与职员均可使用本模块（JwtInterceptor 已放行 /api/todos 前缀）。
 * </p>
 */
@RestController
@RequestMapping("/api/todos")
@RequiredArgsConstructor
@Tag(name = "待办管理", description = "个人待办的创建、状态流转、事务绑定、图片与分类")
public class TodoController {

    private final TodoService todoService;
    private final TodoImageService todoImageService;

    @GetMapping
    @Operation(summary = "待办列表（仅当前登录用户创建的待办）")
    public ApiResponse<List<BizTodo>> list(HttpServletRequest request,
                                           @RequestParam(required = false) String status,
                                           @RequestParam(required = false) String category,
                                           @RequestParam(required = false) String keyword) {
        return ApiResponse.success(todoService.list(
                status, category, keyword, username(request), userType(request)));
    }

    @GetMapping("/categories")
    @Operation(summary = "待办分类选项（读取字典 todo_category 的数组值）")
    public ApiResponse<List<String>> categories() {
        return ApiResponse.success(todoService.categories());
    }

    @GetMapping("/task-options")
    @Operation(summary = "可绑定的项目事务选项（当前用户可见且项目未归档）")
    public ApiResponse<List<TodoTaskOptionVo>> taskOptions(HttpServletRequest request) {
        return ApiResponse.success(todoService.taskOptions(username(request), userType(request)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "待办详情（仅创建人可见）")
    public ApiResponse<BizTodo> get(HttpServletRequest request, @PathVariable Long id) {
        return ApiResponse.success(todoService.findById(id, username(request), userType(request)));
    }

    @PostMapping
    @Operation(summary = "新建待办（创建人为当前登录用户，默认状态已创建）")
    public ApiResponse<BizTodo> create(HttpServletRequest request, @RequestBody @Valid TodoDto dto) {
        return ApiResponse.success("待办已创建",
                todoService.create(dto, username(request), userType(request)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新待办（标题、描述、状态、分类、图片、重复周期、日期范围、绑定事务）")
    public ApiResponse<BizTodo> update(HttpServletRequest request,
                                       @PathVariable Long id,
                                       @RequestBody @Valid TodoDto dto) {
        return ApiResponse.success("待办已更新",
                todoService.update(id, dto, username(request), userType(request)));
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "更新待办状态（CREATED 已创建 / PROCESSING 办理中 / COMPLETED 已完结）")
    public ApiResponse<BizTodo> updateStatus(HttpServletRequest request,
                                             @PathVariable Long id,
                                             @RequestBody TodoStatusRequest body) {
        return ApiResponse.success("待办状态已更新",
                todoService.updateStatus(id, body.status(), username(request), userType(request)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除待办（仅创建人可操作）")
    public ApiResponse<Void> delete(HttpServletRequest request, @PathVariable Long id) {
        todoService.delete(id, username(request), userType(request));
        return ApiResponse.success("待办已删除", null);
    }

    @PostMapping("/image")
    @Operation(summary = "上传待办图片（≤5MB，PNG/JPG/GIF），返回可用于 imageUrl 的地址")
    public ApiResponse<String> uploadImage(@RequestPart("file") MultipartFile file) throws IOException {
        return ApiResponse.success("图片上传成功", todoImageService.upload(file));
    }

    private String username(HttpServletRequest request) {
        return JwtInterceptor.getLoginUsername(request);
    }

    private String userType(HttpServletRequest request) {
        return JwtInterceptor.getLoginUserType(request);
    }

    public record TodoStatusRequest(String status) {
    }
}
