package com.example.javacustom.controller;

import com.example.javacustom.dto.ProjectDto;
import com.example.javacustom.dto.ProjectTaskDto;
import com.example.javacustom.entity.Project;
import com.example.javacustom.entity.ProjectTask;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.service.ProjectTaskAuthorizationService;
import com.example.javacustom.service.ProjectTaskService;
import com.example.javacustom.support.ApiResponse;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ProjectTaskController {

    private final ProjectTaskService projectTaskService;
    private final ProjectTaskAuthorizationService authorizationService;
    private final SysStaffMapper staffMapper;

    @GetMapping("/projects")
    public ApiResponse<List<Project>> projects(HttpServletRequest request) {
        return ApiResponse.success(projectTaskService.listProjects(username(request), userType(request)));
    }

    @PostMapping("/projects")
    public ApiResponse<Project> createProject(HttpServletRequest request, @RequestBody @Valid ProjectDto dto) {
        return ApiResponse.success("项目创建成功",
                projectTaskService.createProject(dto, username(request), userType(request)));
    }

    @PutMapping("/projects/{id}/status")
    public ApiResponse<Project> updateProjectStatus(HttpServletRequest request,
                                                     @PathVariable Long id,
                                                     @RequestBody ProjectStatusRequest body) {
        return ApiResponse.success("项目状态已更新",
                projectTaskService.updateProjectStatus(id, body.status(), username(request), userType(request)));
    }

    @DeleteMapping("/projects/{id}")
    public ApiResponse<Void> deleteProject(HttpServletRequest request, @PathVariable Long id) {
        projectTaskService.deleteProject(id, username(request), userType(request));
        return ApiResponse.success("项目及其事务已永久删除", null);
    }

    @GetMapping("/projects/current")
    public ApiResponse<Project> currentProject(HttpServletRequest request) {
        return ApiResponse.success(projectTaskService.getCurrentProject(username(request), userType(request)));
    }

    @PutMapping("/projects/current")
    public ApiResponse<Project> updateCurrentProject(HttpServletRequest request,
                                                     @RequestBody CurrentProjectRequest body) {
        return ApiResponse.success("当前项目已保存",
                projectTaskService.updateCurrentProject(body.projectId(), username(request), userType(request)));
    }

    @GetMapping("/projects/staff-options")
    public ApiResponse<List<StaffOption>> staffOptions(HttpServletRequest request) {
        if (!authorizationService.isAdmin(username(request), userType(request))) {
            authorizationService.requireStaff(username(request));
        }
        List<StaffOption> options = staffMapper.selectList(null)
                .stream()
                .map(staff -> new StaffOption(staff.getId(), staff.getName(), staff.getDept()))
                .toList();
        return ApiResponse.success(options);
    }

    @GetMapping("/projects/{projectId}/tasks")
    public ApiResponse<List<ProjectTask>> tasks(HttpServletRequest request, @PathVariable Long projectId) {
        return ApiResponse.success(projectTaskService.listTasks(projectId, username(request), userType(request)));
    }

    @GetMapping("/tasks/{id}/tree")
    public ApiResponse<ProjectTask> taskTree(HttpServletRequest request, @PathVariable Long id) {
        return ApiResponse.success(projectTaskService.getTaskTree(id, username(request), userType(request)));
    }

    @PostMapping("/tasks")
    public ApiResponse<ProjectTask> createTask(HttpServletRequest request,
                                                @RequestBody @Valid ProjectTaskDto dto) {
        return ApiResponse.success("事务创建成功",
                projectTaskService.createTask(dto, username(request), userType(request)));
    }

    @PutMapping("/tasks/{id}")
    public ApiResponse<ProjectTask> updateTask(HttpServletRequest request,
                                                @PathVariable Long id,
                                                @RequestBody @Valid ProjectTaskDto dto) {
        return ApiResponse.success("事务已更新",
                projectTaskService.updateTask(id, dto, username(request), userType(request)));
    }

    @PutMapping("/tasks/{id}/status")
    public ApiResponse<ProjectTask> updateTaskStatus(HttpServletRequest request,
                                                     @PathVariable Long id,
                                                     @RequestBody TaskStatusRequest body) {
        return ApiResponse.success("事务状态已更新",
                projectTaskService.updateTaskStatus(id, body.status(), username(request), userType(request)));
    }

    private String username(HttpServletRequest request) {
        return JwtInterceptor.getLoginUsername(request);
    }

    private String userType(HttpServletRequest request) {
        return JwtInterceptor.getLoginUserType(request);
    }

    public record ProjectStatusRequest(String status) {
    }

    public record CurrentProjectRequest(Long projectId) {
    }

    public record TaskStatusRequest(String status) {
    }
    public record StaffOption(Long id, String name, String department) {
    }
}
