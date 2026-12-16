package com.example.javacustom.service;

import com.example.javacustom.dto.ProjectDto;
import com.example.javacustom.dto.ProjectTaskDto;
import com.example.javacustom.entity.Project;
import com.example.javacustom.entity.ProjectTask;

import java.util.List;

public interface ProjectTaskService {

    List<Project> listProjects(String username, String userType);

    /**
     * 获取事务管理当前选中的项目（保存在系统字典 task_current_project_id 中）。
     * 项目不存在或已归档时返回 null。
     */
    Project getCurrentProject(String username, String userType);

    /**
     * 保存事务管理当前选中的项目到系统字典，已归档的项目不允许设置为当前项目。
     */
    Project updateCurrentProject(Long projectId, String username, String userType);

    Project createProject(ProjectDto dto, String username, String userType);

    Project updateProjectStatus(Long id, String status, String username, String userType);

    void deleteProject(Long id, String username, String userType);

    List<ProjectTask> listTasks(Long projectId, String username, String userType);

    ProjectTask getTaskTree(Long id, String username, String userType);

    ProjectTask createTask(ProjectTaskDto dto, String username, String userType);

    ProjectTask updateTask(Long id, ProjectTaskDto dto, String username, String userType);

    ProjectTask updateTaskStatus(Long id, String status, String username, String userType);
}
