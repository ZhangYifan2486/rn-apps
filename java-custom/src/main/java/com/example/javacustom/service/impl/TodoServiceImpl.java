package com.example.javacustom.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.dto.TodoDto;
import com.example.javacustom.dto.TodoTaskOptionVo;
import com.example.javacustom.entity.BizTodo;
import com.example.javacustom.entity.Project;
import com.example.javacustom.entity.ProjectTask;
import com.example.javacustom.entity.SysDict;
import com.example.javacustom.mapper.BizTodoMapper;
import com.example.javacustom.mapper.ProjectMapper;
import com.example.javacustom.mapper.ProjectTaskMapper;
import com.example.javacustom.service.ProjectTaskService;
import com.example.javacustom.service.SysDictService;
import com.example.javacustom.service.TodoService;
import com.example.javacustom.service.TodoPeriod;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 待办管理 Service 实现。
 * <p>
 * 待办严格按创建人隔离：列表、详情、更新、状态流转、删除均校验 ownerUsername + ownerUserType；
 * 其他用户访问单条待办时统一返回「待办不存在」，不暴露创建人的待办信息。
 * </p>
 */
@Service
public class TodoServiceImpl extends ServiceImpl<BizTodoMapper, BizTodo> implements TodoService {

    private static final List<String> VALID_STATUSES = List.of(STATUS_CREATED, STATUS_PROCESSING, STATUS_COMPLETED);
    private static final String ARCHIVED_PROJECT_STATUS = "ARCHIVED";
    private static final String TASK_STATUS_COMPLETED = "COMPLETED";
    private static final String PUBLIC_URL_PREFIX = "/public/";
    private static final int MAX_DESCRIPTION_LENGTH = 5000;

    private final ProjectTaskService projectTaskService;
    private final ProjectMapper projectMapper;
    private final ProjectTaskMapper taskMapper;
    private final SysDictService sysDictService;
    /** 待办完结后同步绑定事务使用的独立事务模板（REQUIRES_NEW），避免事务同步失败影响待办本身的提交 */
    private final TransactionTemplate taskSyncTransaction;

    public TodoServiceImpl(ProjectTaskService projectTaskService,
                           ProjectMapper projectMapper,
                           ProjectTaskMapper taskMapper,
                           SysDictService sysDictService,
                           PlatformTransactionManager transactionManager) {
        this.projectTaskService = projectTaskService;
        this.projectMapper = projectMapper;
        this.taskMapper = taskMapper;
        this.sysDictService = sysDictService;
        this.taskSyncTransaction = new TransactionTemplate(transactionManager);
        this.taskSyncTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public List<BizTodo> list(String status, String category, String keyword, String username, String userType) {
        String ownerUsername = requireOperator(username);
        String ownerUserType = normalizeUserType(userType);
        LambdaQueryWrapper<BizTodo> wrapper = new LambdaQueryWrapper<BizTodo>()
                .eq(BizTodo::getOwnerUsername, ownerUsername)
                .eq(BizTodo::getOwnerUserType, ownerUserType);
        if (StringUtils.hasText(status)) {
            wrapper.eq(BizTodo::getStatus, normalizeStatus(status, null));
        }
        if (StringUtils.hasText(category)) {
            wrapper.eq(BizTodo::getCategory, category.trim());
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(BizTodo::getTitle, kw)
                    .or().like(BizTodo::getDescription, kw)
                    .or().like(BizTodo::getCategory, kw));
        }
        wrapper.orderByDesc(BizTodo::getUpdatedAt).orderByDesc(BizTodo::getId);
        List<BizTodo> todos = list(wrapper);
        enrich(todos);
        return todos;
    }

    @Override
    public BizTodo findById(Long id, String username, String userType) {
        BizTodo todo = requireOwned(id, username, userType);
        enrichOne(todo);
        return todo;
    }

    @Override
    @Transactional
    public BizTodo create(TodoDto dto, String username, String userType) {
        String ownerUsername = requireOperator(username);
        String ownerUserType = normalizeUserType(userType);
        BizTodo todo = new BizTodo();
        todo.setOwnerUsername(ownerUsername);
        todo.setOwnerUserType(ownerUserType);
        todo.setStatus(normalizeStatus(dto.getStatus(), STATUS_CREATED));
        applyDto(todo, dto, ownerUsername, ownerUserType);
        LocalDateTime now = LocalDateTime.now();
        todo.setCreatedAt(now);
        todo.setUpdatedAt(now);
        save(todo);
        if (STATUS_COMPLETED.equals(todo.getStatus()) && todo.getTaskId() != null) {
            syncBoundTaskCompleted(todo, ownerUsername, ownerUserType);
        }
        return enrichOne(todo);
    }

    @Override
    @Transactional
    public BizTodo update(Long id, TodoDto dto, String username, String userType) {
        BizTodo todo = requireOwned(id, username, userType);
        String previousStatus = todo.getStatus();
        String status = StringUtils.hasText(dto.getStatus())
                ? normalizeStatus(dto.getStatus(), null)
                : todo.getStatus();
        applyDto(todo, dto, normalizeOperator(username), normalizeUserType(userType));
        todo.setStatus(status);
        todo.setUpdatedAt(LocalDateTime.now());
        update(new LambdaUpdateWrapper<BizTodo>()
                .eq(BizTodo::getId, todo.getId())
                .set(BizTodo::getTitle, todo.getTitle())
                .set(BizTodo::getDescription, todo.getDescription())
                .set(BizTodo::getStatus, todo.getStatus())
                .set(BizTodo::getCategory, todo.getCategory())
                .set(BizTodo::getImageUrl, todo.getImageUrl())
                .set(BizTodo::getRepeatType, todo.getRepeatType())
                .set(BizTodo::getStartDate, todo.getStartDate())
                .set(BizTodo::getEndDate, todo.getEndDate())
                .set(BizTodo::getTaskId, todo.getTaskId())
                .set(BizTodo::getUpdatedAt, todo.getUpdatedAt()));
        if (STATUS_COMPLETED.equals(status) && !STATUS_COMPLETED.equals(previousStatus)
                && todo.getTaskId() != null) {
            syncBoundTaskCompleted(todo, normalizeOperator(username), normalizeUserType(userType));
        }
        return enrichOne(todo);
    }

    @Override
    @Transactional
    public BizTodo updateStatus(Long id, String status, String username, String userType) {
        BizTodo todo = requireOwned(id, username, userType);
        String nextStatus = normalizeStatus(status, null);
        boolean completedNow = STATUS_COMPLETED.equals(nextStatus)
                && !STATUS_COMPLETED.equals(todo.getStatus());
        LocalDateTime now = LocalDateTime.now();
        update(new LambdaUpdateWrapper<BizTodo>()
                .eq(BizTodo::getId, todo.getId())
                .set(BizTodo::getStatus, nextStatus)
                .set(BizTodo::getUpdatedAt, now));
        todo.setStatus(nextStatus);
        todo.setUpdatedAt(now);
        if (completedNow && todo.getTaskId() != null) {
            syncBoundTaskCompleted(todo, normalizeOperator(username), normalizeUserType(userType));
        }
        return enrichOne(todo);
    }

    @Override
    @Transactional
    public void delete(Long id, String username, String userType) {
        requireOwned(id, username, userType);
        removeById(id);
    }

    @Override
    public List<TodoTaskOptionVo> taskOptions(String username, String userType) {
        String operator = requireOperator(username);
        List<TodoTaskOptionVo> options = new ArrayList<>();
        List<Project> projects = projectTaskService.listProjects(operator, userType);
        for (Project project : projects) {
            if (ARCHIVED_PROJECT_STATUS.equals(project.getStatus())) {
                continue;
            }
            List<ProjectTask> forest = projectTaskService.listTasks(project.getId(), operator, userType);
            collectTaskOptions(forest, project, "", options);
        }
        return options;
    }

    @Override
    public List<String> categories() {
        SysDict dict = sysDictService.getOne(new LambdaQueryWrapper<SysDict>()
                .eq(SysDict::getDictKey, SysDictService.KEY_TODO_CATEGORY), false);
        if (dict == null || !StringUtils.hasText(dict.getDictValue())) {
            return List.of();
        }
        try {
            JSONArray array = JSON.parseArray(dict.getDictValue());
            if (array == null) {
                return List.of();
            }
            return array.stream()
                    .filter(Objects::nonNull)
                    .map(item -> String.valueOf(item).trim())
                    .filter(StringUtils::hasText)
                    .distinct()
                    .toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    /**
     * 将 DTO 字段写入待办实体（不含 owner、status、createdAt/updatedAt）。
     */
    private void applyDto(BizTodo todo, TodoDto dto, String username, String userType) {
        String title = dto.getTitle() == null ? "" : dto.getTitle().trim();
        if (!StringUtils.hasText(title)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "待办标题不能为空");
        }
        if (title.length() > 200) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "待办标题不能超过 200 个字符");
        }
        String description = trimToNull(dto.getDescription());
        if (description != null && description.length() > MAX_DESCRIPTION_LENGTH) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "待办描述不能超过 5000 个字符");
        }
        String category = trimToNull(dto.getCategory());
        if (category != null && category.length() > 100) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "待办分类不能超过 100 个字符");
        }
        TodoPeriod period = TodoPeriod.resolve(dto.getRepeatType(), todo.getRepeatType());
        TodoPeriod.Range range = period.range(LocalDate.now(), dto.getStartDate(), dto.getEndDate());
        Long taskId = dto.getTaskId();
        if (taskId != null) {
            validateBindableTask(taskId, username, userType);
        }
        todo.setTitle(title);
        todo.setDescription(description);
        todo.setCategory(category);
        todo.setImageUrl(normalizeImageUrl(dto.getImageUrl()));
        todo.setRepeatType(period.name());
        todo.setStartDate(range.start());
        todo.setEndDate(range.end());
        todo.setTaskId(taskId);
    }

    /**
     * 校验要绑定的项目事务：必须存在、当前用户可见、且所属项目未归档。
     */
    private void validateBindableTask(Long taskId, String username, String userType) {
        ProjectTask task = projectTaskService.getTaskTree(taskId, username, userType);
        if (task == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "绑定的事务不存在");
        }
        Project project = projectMapper.selectById(task.getProjectId());
        if (project == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "绑定的事务所属项目不存在");
        }
        if (ARCHIVED_PROJECT_STATUS.equals(project.getStatus())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "已归档项目的事务不能绑定到待办");
        }
    }

    /**
     * 待办变为已完结时，尝试把绑定事务同步为已完成。
     * <p>
     * 同步调用放在独立的 REQUIRES_NEW 事务中：事务侧的业务校验失败（无修改权限、存在未完成子事务、
     * 事务已删除等）只会回滚该独立事务，不会把待办的当前事务标记为 rollback-only，
     * 因此待办仍能正常完结，仅把同步失败原因通过 taskSyncMessage 返回给前端。
     * </p>
     */
    private void syncBoundTaskCompleted(BizTodo todo, String username, String userType) {
        if (todo.getTaskId() == null) {
            return;
        }
        try {
            ProjectTask synced = taskSyncTransaction.execute(status ->
                    projectTaskService.updateTaskStatus(
                            todo.getTaskId(), TASK_STATUS_COMPLETED, username, userType));
            if (synced != null) {
                todo.setTaskStatus(synced.getStatus());
            }
            todo.setTaskSyncMessage("绑定事务已同步完成");
        } catch (BusinessException e) {
            todo.setTaskSyncMessage("待办已完结，但绑定事务未同步完成：" + e.getMessage());
        } catch (Exception e) {
            todo.setTaskSyncMessage("待办已完结，但绑定事务同步失败，请稍后手动处理");
        }
    }

    private String normalizeImageUrl(String rawUrl) {
        if (!StringUtils.hasText(rawUrl)) {
            return null;
        }
        String url = rawUrl.trim();
        if (url.length() > 500) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "图片地址不能超过 500 个字符");
        }
        if (url.startsWith(PUBLIC_URL_PREFIX) && !url.contains("..")) {
            return url;
        }
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            if (("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    && StringUtils.hasText(uri.getHost())) {
                return url;
            }
        } catch (Exception ignored) {
            // 非法 URI 统一走下方错误提示
        }
        throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "图片地址需为 http(s) 外部链接或已上传的图片地址");
    }

    private void collectTaskOptions(List<ProjectTask> tasks, Project project, String parentPath,
                                    List<TodoTaskOptionVo> options) {
        if (tasks == null || tasks.isEmpty()) {
            return;
        }
        for (ProjectTask task : tasks) {
            String path = parentPath.isEmpty() ? task.getName() : parentPath + " / " + task.getName();
            options.add(new TodoTaskOptionVo(
                    task.getId(), task.getName(), project.getId(), project.getName(), task.getStatus(), path));
            collectTaskOptions(task.getChildren(), project, path, options);
        }
    }

    private BizTodo requireOwned(Long id, String username, String userType) {
        String ownerUsername = requireOperator(username);
        String ownerUserType = normalizeUserType(userType);
        BizTodo todo = id == null ? null : getById(id);
        if (todo == null
                || !ownerUsername.equals(todo.getOwnerUsername())
                || !ownerUserType.equals(normalizeUserType(todo.getOwnerUserType()))) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "待办不存在");
        }
        return todo;
    }

    private String requireOperator(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "登录状态已失效，请重新登录");
        }
        return username.trim();
    }

    private String normalizeOperator(String username) {
        return requireOperator(username);
    }

    private String normalizeUserType(String userType) {
        return StringUtils.hasText(userType) ? userType.trim().toUpperCase() : "ADMIN";
    }

    private String normalizeStatus(String rawStatus, String defaultStatus) {
        if (!StringUtils.hasText(rawStatus)) {
            if (defaultStatus != null) {
                return defaultStatus;
            }
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "待办状态不能为空");
        }
        String status = rawStatus.trim().toUpperCase();
        if (!VALID_STATUSES.contains(status)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "无效的待办状态：" + rawStatus + "，可选 CREATED / PROCESSING / COMPLETED");
        }
        return status;
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private BizTodo enrichOne(BizTodo todo) {
        if (todo != null) {
            enrich(List.of(todo));
        }
        return todo;
    }

    /**
     * 补充绑定事务的展示信息（事务名、状态、所属项目名）；绑定事务已删除时保持为空。
     */
    private void enrich(List<BizTodo> todos) {
        if (todos == null || todos.isEmpty()) {
            return;
        }
        Set<Long> taskIds = todos.stream()
                .map(BizTodo::getTaskId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (taskIds.isEmpty()) {
            return;
        }
        Map<Long, ProjectTask> taskMap = taskMapper.selectBatchIds(taskIds).stream()
                .collect(Collectors.toMap(ProjectTask::getId, Function.identity(), (a, b) -> a));
        Set<Long> projectIds = taskMap.values().stream()
                .map(ProjectTask::getProjectId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Project> projectMap = projectIds.isEmpty()
                ? Map.of()
                : projectMapper.selectBatchIds(projectIds).stream()
                .collect(Collectors.toMap(Project::getId, Function.identity(), (a, b) -> a));
        for (BizTodo todo : todos) {
            if (todo.getTaskId() == null) {
                continue;
            }
            ProjectTask task = taskMap.get(todo.getTaskId());
            if (task == null) {
                continue;
            }
            todo.setTaskName(task.getName());
            todo.setTaskStatus(task.getStatus());
            todo.setProjectId(task.getProjectId());
            Project project = projectMap.get(task.getProjectId());
            if (project != null) {
                todo.setProjectName(project.getName());
            }
        }
    }
}
