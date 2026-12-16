package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.dto.ProjectDto;
import com.example.javacustom.dto.ProjectTaskDto;
import com.example.javacustom.entity.Project;
import com.example.javacustom.entity.ProjectTask;
import com.example.javacustom.entity.ProjectTaskMember;
import com.example.javacustom.entity.SysDict;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.ProjectMapper;
import com.example.javacustom.mapper.ProjectTaskMapper;
import com.example.javacustom.mapper.ProjectTaskMemberMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.service.ProjectTaskAuthorizationService;
import com.example.javacustom.service.ProjectTaskService;
import com.example.javacustom.service.SysDictService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ProjectTaskServiceImpl extends ServiceImpl<ProjectMapper, Project> implements ProjectTaskService {

    private static final Set<String> PROJECT_STATUSES = Set.of("ACTIVE", "ARCHIVED", "DISCARDED");
    private static final Set<String> TASK_STATUSES = Set.of("TODO", "IN_PROGRESS", "COMPLETED", "CANCELLED");
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final ProjectTaskMapper taskMapper;
    private final ProjectTaskMemberMapper memberMapper;
    private final SysStaffMapper staffMapper;
    private final ProjectTaskAuthorizationService authorizationService;
    private final SysDictService sysDictService;

    public ProjectTaskServiceImpl(ProjectTaskMapper taskMapper,
                                  ProjectTaskMemberMapper memberMapper,
                                  SysStaffMapper staffMapper,
                                  ProjectTaskAuthorizationService authorizationService,
                                  SysDictService sysDictService) {
        this.taskMapper = taskMapper;
        this.memberMapper = memberMapper;
        this.staffMapper = staffMapper;
        this.authorizationService = authorizationService;
        this.sysDictService = sysDictService;
    }

    @Override
    public List<Project> listProjects(String username, String userType) {
        authorizationService.isAdmin(username, userType);
        return list(new LambdaQueryWrapper<Project>()
                .orderByDesc(Project::getUpdatedAt)
                .orderByDesc(Project::getId));
    }

    @Override
    public Project getCurrentProject(String username, String userType) {
        authorizationService.isAdmin(username, userType);
        SysDict dict = findCurrentProjectDict();
        if (dict == null || !StringUtils.hasText(dict.getDictValue())) {
            return null;
        }
        Long projectId;
        try {
            projectId = Long.valueOf(dict.getDictValue().trim());
        } catch (NumberFormatException e) {
            return null;
        }
        Project project = getById(projectId);
        if (project == null || "ARCHIVED".equals(project.getStatus())) {
            return null;
        }
        return project;
    }

    @Override
    @Transactional
    public Project updateCurrentProject(Long projectId, String username, String userType) {
        authorizationService.isAdmin(username, userType);
        if (projectId == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "项目 ID 不能为空");
        }
        Project project = findProject(projectId);
        if ("ARCHIVED".equals(project.getStatus())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "已归档的项目不能设为当前项目");
        }
        String value = String.valueOf(project.getId());
        SysDict dict = findCurrentProjectDict();
        if (dict == null) {
            dict = new SysDict();
            dict.setDictKey(SysDictService.KEY_TASK_CURRENT_PROJECT);
            dict.setDictValue(value);
            dict.setLabel("事务管理当前项目");
            dict.setRemark("事务管理页面当前选中的项目 ID，切换项目时自动更新");
            try {
                sysDictService.save(dict);
            } catch (DuplicateKeyException e) {
                // 并发首次写入时字典项已被创建，改为更新已有值
                SysDict existing = findCurrentProjectDict();
                if (existing != null) {
                    existing.setDictValue(value);
                    sysDictService.updateById(existing);
                }
            }
        } else {
            dict.setDictValue(value);
            sysDictService.updateById(dict);
        }
        return project;
    }

    private SysDict findCurrentProjectDict() {
        return sysDictService.getOne(new LambdaQueryWrapper<SysDict>()
                .eq(SysDict::getDictKey, SysDictService.KEY_TASK_CURRENT_PROJECT), false);
    }

    @Override
    @Transactional
    public Project createProject(ProjectDto dto, String username, String userType) {
        authorizationService.requireProjectAdministrator(username, userType);
        Project project = new Project();
        project.setName(requiredText(dto.getName(), "项目名称"));
        project.setDescription(trimToNull(dto.getDescription()));
        project.setStatus(STATUS_ACTIVE);
        project.setCreatedBy(username);
        project.setCreatedAt(LocalDateTime.now());
        project.setUpdatedAt(project.getCreatedAt());
        if (!save(project)) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "创建项目失败");
        }
        return project;
    }

    @Override
    @Transactional
    public Project updateProjectStatus(Long id, String status, String username, String userType) {
        authorizationService.requireProjectAdministrator(username, userType);
        Project project = findProject(id);
        if (!PROJECT_STATUSES.contains(status)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "无效的项目状态");
        }
        project.setStatus(status);
        project.setUpdatedAt(LocalDateTime.now());
        updateById(project);
        return project;
    }

    @Override
    @Transactional
    public void deleteProject(Long id, String username, String userType) {
        authorizationService.requireProjectAdministrator(username, userType);
        findProject(id);
        List<ProjectTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<ProjectTask>()
                .eq(ProjectTask::getProjectId, id));
        if (!tasks.isEmpty()) {
            List<Long> taskIds = tasks.stream().map(ProjectTask::getId).toList();
            memberMapper.delete(new LambdaQueryWrapper<ProjectTaskMember>()
                    .in(ProjectTaskMember::getTaskId, taskIds));
            taskMapper.deleteBatchIds(taskIds);
        }
        removeById(id);
    }

    @Override
    public List<ProjectTask> listTasks(Long projectId, String username, String userType) {
        findProject(projectId);
        boolean admin = authorizationService.isAdmin(username, userType);
        List<ProjectTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<ProjectTask>()
                .eq(ProjectTask::getProjectId, projectId)
                .orderByAsc(ProjectTask::getStartDate)
                .orderByAsc(ProjectTask::getId));
        if (!admin) {
            SysStaff staff = authorizationService.requireStaff(username);
            Set<Long> visibleIds = visibleTaskIds(tasks, staff.getId());
            tasks = tasks.stream().filter(task -> visibleIds.contains(task.getId())).toList();
        }
        return buildForest(tasks);
    }

    @Override
    public ProjectTask getTaskTree(Long id, String username, String userType) {
        ProjectTask task = findTask(id);
        List<ProjectTask> projectTasks = taskMapper.selectList(new LambdaQueryWrapper<ProjectTask>()
                .eq(ProjectTask::getProjectId, task.getProjectId()));
        boolean admin = authorizationService.isAdmin(username, userType);
        if (!admin) {
            SysStaff staff = authorizationService.requireStaff(username);
            Set<Long> visibleIds = visibleTaskIds(projectTasks, staff.getId());
            if (!visibleIds.contains(id)) {
                throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "无权查看此事务");
            }
            projectTasks = projectTasks.stream()
                    .filter(projectTask -> visibleIds.contains(projectTask.getId()))
                    .toList();
        }
        List<ProjectTask> tree = buildForest(projectTasks);
        return findInTree(tree, id);
    }

    @Override
    @Transactional
    public ProjectTask createTask(ProjectTaskDto dto, String username, String userType) {
        Project project = findProject(dto.getProjectId());
        if (!STATUS_ACTIVE.equals(project.getStatus())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "已归档或废弃的项目不能新增事务");
        }
        boolean admin = authorizationService.isAdmin(username, userType);
        SysStaff actor = admin ? null : authorizationService.requireStaff(username);

        ProjectTask parent = null;
        if (dto.getParentId() != null) {
            parent = findTask(dto.getParentId());
            if (!dto.getProjectId().equals(parent.getProjectId())) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "父事务必须属于同一项目");
            }
            if (!admin && !isInvolved(parent.getId(), actor.getId())) {
                throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "只有事务负责人或参与人可以派生事务");
            }
        }

        Long ownerId = dto.getOwnerStaffId() == null && actor != null
                ? actor.getId() : dto.getOwnerStaffId();
        if (ownerId == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "请选择事务负责人");
        }
        List<Long> participants = normalizedParticipants(dto.getParticipantStaffIds(), ownerId);
        validateStaffIds(participants);
        validateDates(dto.getStartDate(), dto.getEndDate());
        ProjectTask task = new ProjectTask();
        task.setProjectId(dto.getProjectId());
        task.setParentId(dto.getParentId());
        task.setRelationType(parent == null ? "TOP_LEVEL" : normalizeRelation(dto.getRelationType()));
        task.setName(requiredText(dto.getName(), "事务名称"));
        task.setDetail(trimToNull(dto.getDetail()));
        task.setDescription(trimToNull(dto.getDescription()));
        task.setOwnerStaffId(ownerId);
        task.setStartDate(dto.getStartDate());
        task.setEndDate(dto.getEndDate());
        task.setStatus(normalizeTaskStatus(dto.getStatus(), "TODO"));
        task.setCreatedBy(username);
        task.setCreatedAt(LocalDateTime.now());
        task.setUpdatedAt(task.getCreatedAt());
        if (taskMapper.insert(task) != 1) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "创建事务失败");
        }
        saveMembers(task.getId(), participants);
        task.setParticipantStaffIds(participants);
        return task;
    }

    @Override
    @Transactional
    public ProjectTask updateTask(Long id, ProjectTaskDto dto, String username, String userType) {
        ProjectTask task = findTask(id);
        ensureTaskControl(task, username, userType);
        if (dto.getProjectId() != null && !task.getProjectId().equals(dto.getProjectId())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "事务不能移动到其他项目");
        }
        validateDates(dto.getStartDate(), dto.getEndDate());
        task.setName(requiredText(dto.getName(), "事务名称"));
        task.setDetail(trimToNull(dto.getDetail()));
        task.setDescription(trimToNull(dto.getDescription()));
        task.setStartDate(dto.getStartDate());
        task.setEndDate(dto.getEndDate());
        if (dto.getOwnerStaffId() != null) {
            validateStaffIds(List.of(dto.getOwnerStaffId()));
            task.setOwnerStaffId(dto.getOwnerStaffId());
        }
        if (dto.getStatus() != null) {
            task.setStatus(normalizeTaskStatus(dto.getStatus(), task.getStatus()));
            ensureParentCanComplete(task, task.getStatus());
        }
        task.setUpdatedAt(LocalDateTime.now());
        taskMapper.updateById(task);
        if (dto.getParticipantStaffIds() != null) {
            List<Long> participants = normalizedParticipants(dto.getParticipantStaffIds(), task.getOwnerStaffId());
            validateStaffIds(participants);
            memberMapper.delete(new LambdaQueryWrapper<ProjectTaskMember>()
                    .eq(ProjectTaskMember::getTaskId, id));
            saveMembers(id, participants);
        }
        task.setParticipantStaffIds(getParticipantIds(id));
        return task;
    }

    @Override
    @Transactional
    public ProjectTask updateTaskStatus(Long id, String status, String username, String userType) {
        ProjectTask task = findTask(id);
        ensureTaskControl(task, username, userType);
        task.setStatus(normalizeTaskStatus(status, null));
        ensureParentCanComplete(task, task.getStatus());
        task.setUpdatedAt(LocalDateTime.now());
        taskMapper.updateById(task);
        task.setParticipantStaffIds(getParticipantIds(id));
        return task;
    }

    private void ensureTaskControl(ProjectTask task, String username, String userType) {
        if (authorizationService.isAdmin(username, userType)) {
            return;
        }
        SysStaff staff = authorizationService.requireStaff(username);
        if (!isInvolved(task.getId(), staff.getId())) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "只有事务负责人或参与人可以管理此事务");
        }
    }

    private void ensureParentCanComplete(ProjectTask task, String targetStatus) {
        if (!"COMPLETED".equals(targetStatus)) {
            return;
        }
        long unfinished = taskMapper.selectCount(new LambdaQueryWrapper<ProjectTask>()
                .eq(ProjectTask::getParentId, task.getId())
                .ne(ProjectTask::getStatus, "COMPLETED"));
        if (unfinished > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "请先完成所有子事务后再完结当前事务");
        }
    }

    private Set<Long> visibleTaskIds(List<ProjectTask> tasks, Long staffId) {
        Map<Long, ProjectTask> byId = new LinkedHashMap<>();
        Map<Long, List<Long>> children = new LinkedHashMap<>();
        Set<Long> visible = new HashSet<>();
        Set<Long> directlyInvolved = new HashSet<>();
        for (ProjectTask task : tasks) {
            byId.put(task.getId(), task);
            if (task.getOwnerStaffId().equals(staffId)) {
                directlyInvolved.add(task.getId());
            }
            if (task.getParentId() != null) {
                children.computeIfAbsent(task.getParentId(), ignored -> new ArrayList<>()).add(task.getId());
            }
        }
        List<ProjectTaskMember> memberships = memberMapper.selectList(new LambdaQueryWrapper<ProjectTaskMember>()
                .eq(ProjectTaskMember::getStaffId, staffId));
        for (ProjectTaskMember membership : memberships) {
            if (byId.containsKey(membership.getTaskId())) {
                directlyInvolved.add(membership.getTaskId());
            }
        }
        for (Long taskId : directlyInvolved) {
            Long current = taskId;
            while (current != null && byId.containsKey(current) && visible.add(current)) {
                current = byId.get(current).getParentId();
            }
            addDescendants(taskId, children, visible);
        }
        return visible;
    }

    private void addDescendants(Long id, Map<Long, List<Long>> children, Set<Long> visible) {
        for (Long childId : children.getOrDefault(id, List.of())) {
            if (visible.add(childId)) {
                addDescendants(childId, children, visible);
            }
        }
    }

    private boolean isInvolved(Long taskId, Long staffId) {
        ProjectTask task = findTask(taskId);
        if (staffId.equals(task.getOwnerStaffId())) {
            return true;
        }
        return memberMapper.selectCount(new LambdaQueryWrapper<ProjectTaskMember>()
                .eq(ProjectTaskMember::getTaskId, taskId)
                .eq(ProjectTaskMember::getStaffId, staffId)) > 0;
    }

    private List<Long> getParticipantIds(Long taskId) {
        return memberMapper.selectList(new LambdaQueryWrapper<ProjectTaskMember>()
                        .eq(ProjectTaskMember::getTaskId, taskId)
                        .orderByAsc(ProjectTaskMember::getStaffId))
                .stream().map(ProjectTaskMember::getStaffId).toList();
    }

    private void saveMembers(Long taskId, List<Long> participantIds) {
        for (Long staffId : participantIds) {
            ProjectTaskMember member = new ProjectTaskMember();
            member.setTaskId(taskId);
            member.setStaffId(staffId);
            memberMapper.insert(member);
        }
    }

    private void validateStaffIds(List<Long> staffIds) {
        if (staffIds.isEmpty()) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "至少需要一名事务负责人");
        }
        long count = staffMapper.selectCount(new LambdaQueryWrapper<SysStaff>()
                .in(SysStaff::getId, staffIds));
        if (count != new HashSet<>(staffIds).size()) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "所选职员不存在");
        }
    }

    private List<Long> normalizedParticipants(List<Long> participantIds, Long ownerId) {
        List<Long> normalized = new ArrayList<>();
        if (participantIds != null) {
            for (Long staffId : participantIds) {
                if (staffId != null && !normalized.contains(staffId)) {
                    normalized.add(staffId);
                }
            }
        }
        if (ownerId != null && !normalized.contains(ownerId)) {
            normalized.add(ownerId);
        }
        return normalized;
    }

    private List<ProjectTask> buildForest(List<ProjectTask> tasks) {
        Map<Long, ProjectTask> byId = new LinkedHashMap<>();
        for (ProjectTask task : tasks) {
            task.setChildren(new ArrayList<>());
            task.setParticipantStaffIds(getParticipantIds(task.getId()));
            byId.put(task.getId(), task);
        }
        List<ProjectTask> roots = new ArrayList<>();
        for (ProjectTask task : tasks) {
            ProjectTask parent = task.getParentId() == null ? null : byId.get(task.getParentId());
            if (parent == null) {
                roots.add(task);
            } else {
                parent.getChildren().add(task);
            }
        }
        return roots;
    }

    private ProjectTask findInTree(List<ProjectTask> tasks, Long id) {
        for (ProjectTask task : tasks) {
            if (task.getId().equals(id)) {
                return task;
            }
            ProjectTask found = findInTree(task.getChildren(), id);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private Project findProject(Long id) {
        Project project = getById(id);
        if (project == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "项目不存在");
        }
        return project;
    }

    private ProjectTask findTask(Long id) {
        ProjectTask task = taskMapper.selectById(id);
        if (task == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "事务不存在");
        }
        return task;
    }

    private String normalizeRelation(String relationType) {
        if (!"CHILD".equals(relationType) && !"BRANCH".equals(relationType)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "子事务关系类型必须为 CHILD 或 BRANCH");
        }
        return relationType;
    }

    private String normalizeTaskStatus(String status, String fallback) {
        String normalized = StringUtils.hasText(status) ? status.trim().toUpperCase() : fallback;
        if (!TASK_STATUSES.contains(normalized)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "无效的事务状态");
        }
        return normalized;
    }

    private void validateDates(java.time.LocalDate startDate, java.time.LocalDate endDate) {
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "结束日期不能早于开始日期");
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
}
