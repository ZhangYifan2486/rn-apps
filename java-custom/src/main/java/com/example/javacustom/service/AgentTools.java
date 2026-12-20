package com.example.javacustom.service;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.AgentPreviewVo;
import com.example.javacustom.entity.AttendanceRecord;
import com.example.javacustom.entity.DatacenterSite;
import com.example.javacustom.entity.LeaveRecord;
import com.example.javacustom.entity.Project;
import com.example.javacustom.entity.ProjectTask;
import com.example.javacustom.entity.ProjectTaskMember;
import com.example.javacustom.entity.PropertyAsset;
import com.example.javacustom.entity.ReimbursementRecord;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.entity.VisitForm;
import com.example.javacustom.mapper.AttendanceRecordMapper;
import com.example.javacustom.mapper.LeaveRecordMapper;
import com.example.javacustom.mapper.ProjectTaskMapper;
import com.example.javacustom.mapper.ProjectTaskMemberMapper;
import com.example.javacustom.mapper.ReimbursementRecordMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import com.example.javacustom.support.EmployeeAuditStatus;
import com.example.javacustom.support.VisitFormStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import static com.example.javacustom.service.AgentPermissions.Action.*;

/**
 * 暴露给模型的内部业务工具集合。
 * <p>
 * 每个请求都会创建一个新的实例，绑定当前登录用户身份与会话 ID；
 * 查询工具直接返回真实数据，preview_* 工具只生成待确认的变更预览，不直接修改业务数据。
 */
@Slf4j
@RequiredArgsConstructor
public class AgentTools {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int MAX_BATCH_SIZE = 100;

    private final AgentPermissions.Scope scope;
    private final AgentBusinessService business;
    private final String username;
    private final String userType;
    private final String conversationId;

    private final AgentAccessService accessService;
    private final AgentPreviewService previewService;
    private final DatacenterService datacenterService;
    private final VisitFormService visitFormService;
    private final EmployeeManagementService employeeManagementService;
    private final ProjectTaskService projectTaskService;
    private final PropertyAssetService propertyAssetService;
    private final PropertyAuthorizationService propertyAuthorizationService;
    private final ProjectTaskMapper projectTaskMapper;
    private final ProjectTaskMemberMapper projectTaskMemberMapper;
    private final AttendanceRecordMapper attendanceRecordMapper;
    private final LeaveRecordMapper leaveRecordMapper;
    private final ReimbursementRecordMapper reimbursementRecordMapper;
    private final SysStaffMapper staffMapper;

    private final List<AgentPreviewVo> createdPreviews = new ArrayList<>();

    public List<AgentPreviewVo> getCreatedPreviews() {
        return new ArrayList<>(createdPreviews);
    }

    // ==================== 查询工具 ====================

    @Tool(name = "business_catalog", description = "按中文子菜单名、操作名或路由查询 AI 可用业务操作与参数。无筛选时返回全部可用操作摘要。")
    public String businessCatalog(@ToolParam(description = "例如 库存、资金、待办、商品、订阅、外勤、服务器、访客、tasks", required = false) String filter) {
        return run(() -> business.describe(scope, filter));
    }

    @Tool(name = "query_business", description = "查询 business_catalog 列出的 READ 操作，支持分页，hasMore 表示还有下一页。")
    public String queryBusiness(@ToolParam(description = "目录返回的完整操作名，如 inventory.list") String operation,
                                @ToolParam(description = "扁平 JSON 对象字符串，如 {\"current\":1,\"size\":20}", required = false) String parameters) {
        return run(() -> business.query(scope, operation, parameters));
    }

    @Tool(name = "preview_business", description = "根据 business_catalog 创建一条新增、修改、删除、记账等变更预览。仅用户在界面确认后执行。")
    public String previewBusiness(@ToolParam(description = "目录返回的非 READ 操作名，如 inventory.adjust") String operation,
                                  @ToolParam(description = "全部参数放在同一个 JSON 对象字符串内，含目标 id，禁止虚构字段值") String parameters) {
        return run(() -> {
            AgentBusinessService.Change change = business.prepare(scope, operation, parameters);
            AgentPreviewVo preview = previewService.createBusinessPreview(scope, conversationId, change);
            createdPreviews.add(preview);
            return JSON.toJSONString(Map.of("previewId", preview.getId(), "title", preview.getTitle(),
                    "summary", preview.getSummary(), "status", preview.getStatus(), "note", "等待用户点击确认执行"));
        });
    }

    @Tool(name = "list_sites", description = "查询所有机房场地信息（id、名称、地址、描述、经纬度）。仅管理员或 leader 职员可用。")
    public String listSites() {
        return run(() -> {
            scope.require("datacenter-sites", READ);
            accessService.requireDatacenterAccess(username, userType);
            List<DatacenterSite> sites = datacenterService.listSites();
            List<Map<String, Object>> items = sites.stream().map(site -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", site.getId());
                item.put("name", site.getName());
                item.put("address", site.getAddress());
                item.put("description", site.getDescription());
                item.put("longitude", site.getLongitude());
                item.put("latitude", site.getLatitude());
                return item;
            }).toList();
            return ok(sites.size(), items);
        });
    }

    @Tool(name = "list_servers", description = "查询服务器列表，可按场地 ID 或关键字（名称/IP/网络类型/描述）筛选。仅管理员或 leader 职员可用。")
    public String listServers(
            @ToolParam(description = "场地 ID，可选", required = false) Long siteId,
            @ToolParam(description = "关键字，可选，匹配服务器名称、IP、网络类型或描述", required = false) String keyword,
            @ToolParam(description = "最多返回条数，默认 50，最大 100", required = false) Integer limit) {
        return run(() -> {
            scope.require("datacenter-servers", READ);
            accessService.requireDatacenterAccess(username, userType);
            int size = normalizeLimit(limit, 50, 100);
            String kw = StringUtils.hasText(keyword) ? keyword.trim().toLowerCase() : null;
            List<Map<String, Object>> items = datacenterService.listServers().stream()
                    .filter(server -> siteId == null || siteId.equals(server.getSiteId()))
                    .filter(server -> {
                        if (kw == null) {
                            return true;
                        }
                        return containsIgnoreCase(server.getName(), kw)
                                || containsIgnoreCase(server.getIpAddress(), kw)
                                || containsIgnoreCase(server.getNetworkType(), kw)
                                || containsIgnoreCase(server.getDescription(), kw);
                    })
                    .limit(size)
                    .map(server -> {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("id", server.getId());
                        item.put("name", server.getName());
                        item.put("ipAddress", server.getIpAddress());
                        item.put("networkType", server.getNetworkType());
                        item.put("siteId", server.getSiteId());
                        item.put("siteName", server.getSiteName());
                        item.put("description", server.getDescription());
                        item.put("pingStatus", server.getPingStatus());
                        return item;
                    })
                    .toList();
            return ok(items.size(), items);
        });
    }

    @Tool(name = "list_visit_forms", description = "查询访客申请单列表。管理员可查看全部；职员仅能查看被访人为本人的申请单。可按状态筛选：待审批、已通过、已拒绝。")
    public String listVisitForms(
            @ToolParam(description = "状态筛选：待审批 / 已通过 / 已拒绝，可选", required = false) String status,
            @ToolParam(description = "最多返回条数，默认 20，最大 50", required = false) Integer limit,
            @ToolParam(description = "页码，默认 1", required = false) Integer current,
            @ToolParam(description = "按访客 ID 筛选", required = false) Long visitorId,
            @ToolParam(description = "按被访员工 ID 筛选，仅系统管理员可指定", required = false) Long employerId,
            @ToolParam(description = "按申请单 ID 查单条详情", required = false) Long formId) {
        return run(() -> {
            scope.require("visit-forms", READ);
            String normalizedStatus = StringUtils.hasText(status) ? normalizeVisitFormStatus(status, true) : null;
            int size = normalizeLimit(limit, 20, 50);
            int pageNo = normalizeLimit(current, 1, 1_000_000);
            String employer = employerId == null ? null : employerId.toString();
            if (!scope.systemAdmin()) {
                if (!scope.staff()) throw AgentPermissions.denied();
                SysStaff staff = accessService.findStaff(username);
                if (staff == null || (employerId != null && !employerId.equals(staff.getId()))) {
                    throw AgentPermissions.denied();
                }
                employer = String.valueOf(staff.getId());
            }
            if (formId != null) {
                VisitForm form = visitFormService.findById(formId);
                if (employer != null && !employer.equals(form.getVisitEmployer())) throw AgentPermissions.denied();
                return ok(1, List.of(visitFormMap(form)));
            }
            IPage<VisitForm> page = visitFormService.queryPage(pageNo, size, normalizedStatus, visitorId, employer);
            List<Map<String, Object>> items = page.getRecords().stream().map(this::visitFormMap).toList();
            return ok(page.getTotal(), items);
        });
    }

    @Tool(name = "list_employee_pending_approvals",
            description = "查询员工审批记录（考勤补卡 attendance、请假 leave、报销 reimbursement）。可见范围遵循员工管理权限：管理员全部、leader 本部门、普通职员本人。")
    public String listEmployeePendingApprovals(
            @ToolParam(description = "记录类型：attendance / leave / reimbursement / all，默认 all", required = false) String type,
            @ToolParam(description = "审批状态筛选：PENDING / APPROVED / REJECTED，默认 PENDING", required = false) String status,
            @ToolParam(description = "最多返回条数，默认 20，最大 50", required = false) Integer limit) {
        return run(() -> {
            String normalizedType = normalizeEmployeeTypeFilter(type);
            String normalizedStatus = StringUtils.hasText(status)
                    ? normalizeAuditStatus(status) : EmployeeAuditStatus.PENDING;
            int size = normalizeLimit(limit, 20, 50);
            List<Map<String, Object>> items = new ArrayList<>();
            if (normalizedType != null) scope.require(normalizedType + "-records", READ);
            if (normalizedType == null && !scope.allows("attendance-records", READ)
                    && !scope.allows("leave-records", READ) && !scope.allows("reimbursement-records", READ)) {
                throw AgentPermissions.denied();
            }
            if (scope.allows("attendance-records", READ) && (normalizedType == null || "attendance".equals(normalizedType))) {
                IPage<AttendanceRecord> page = employeeManagementService.attendancePage(
                        username, userType, 1, 50, null, null, null);
                page.getRecords().stream()
                        .filter(record -> normalizedStatus.equals(record.getStatus()))
                        .map(this::attendanceMap)
                        .forEach(items::add);
            }
            if (scope.allows("leave-records", READ) && (normalizedType == null || "leave".equals(normalizedType))) {
                IPage<LeaveRecord> page = employeeManagementService.leavePage(
                        username, userType, 1, size, null, normalizedStatus, null, null);
                page.getRecords().stream().map(this::leaveMap).forEach(items::add);
            }
            if (scope.allows("reimbursement-records", READ) && (normalizedType == null || "reimbursement".equals(normalizedType))) {
                IPage<ReimbursementRecord> page = employeeManagementService.reimbursementPage(
                        username, userType, 1, size, null, normalizedStatus, null, null);
                page.getRecords().stream().map(this::reimbursementMap).forEach(items::add);
            }
            List<Map<String, Object>> limited = items.size() > size ? items.subList(0, size) : items;
            return ok(limited.size(), limited);
        });
    }

    @Tool(name = "list_projects", description = "查询项目列表（id、名称、描述、状态、更新时间）。状态值：ACTIVE 进行中、ARCHIVED 已归档、DISCARDED 已废弃。")
    public String listProjects() {
        return run(() -> {
            scope.require("projects", READ);
            List<Project> projects = projectTaskService.listProjects(username, userType);
            List<Map<String, Object>> items = projects.stream().limit(100).map(project -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", project.getId());
                item.put("name", project.getName());
                item.put("description", project.getDescription());
                item.put("status", project.getStatus());
                item.put("createdBy", project.getCreatedBy());
                item.put("updatedAt", fmt(project.getUpdatedAt()));
                return item;
            }).toList();
            return ok(projects.size(), items);
        });
    }

    @Tool(name = "list_project_tasks",
            description = "查询项目事务（任务）列表，可按项目 ID 和状态筛选；不传项目 ID 时返回当前用户可见项目下的事务。状态：TODO 待办、IN_PROGRESS 进行中、COMPLETED 已完成、CANCELLED 已取消。")
    public String listProjectTasks(
            @ToolParam(description = "项目 ID，可选", required = false) Long projectId,
            @ToolParam(description = "事务状态筛选，可选", required = false) String status,
            @ToolParam(description = "最多返回条数，默认 50，最大 100", required = false) Integer limit) {
        return run(() -> {
            scope.require("tasks", READ);
            String normalizedStatus = StringUtils.hasText(status) ? normalizeTaskStatus(status) : null;
            int size = normalizeLimit(limit, 50, 100);
            List<ProjectTask> tasks = new ArrayList<>();
            if (projectId != null) {
                flattenTasks(projectTaskService.listTasks(projectId, username, userType), tasks);
            } else {
                List<Project> projects = projectTaskService.listProjects(username, userType);
                for (Project project : projects) {
                    List<ProjectTask> projectTasks = new ArrayList<>();
                    flattenTasks(projectTaskService.listTasks(project.getId(), username, userType), projectTasks);
                    tasks.addAll(projectTasks);
                    if (tasks.size() >= size * 2) {
                        break;
                    }
                }
            }
            List<Map<String, Object>> items = tasks.stream()
                    .filter(task -> normalizedStatus == null || normalizedStatus.equals(task.getStatus()))
                    .limit(size)
                    .map(task -> {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("id", task.getId());
                        item.put("projectId", task.getProjectId());
                        item.put("parentId", task.getParentId());
                        item.put("name", task.getName());
                        item.put("detail", task.getDetail());
                        item.put("description", task.getDescription());
                        item.put("ownerStaffId", task.getOwnerStaffId());
                        item.put("participantStaffIds", task.getParticipantStaffIds());
                        item.put("startDate", fmt(task.getStartDate()));
                        item.put("endDate", fmt(task.getEndDate()));
                        item.put("status", task.getStatus());
                        item.put("relationType", task.getRelationType());
                        return item;
                    })
                    .toList();
            return ok(items.size(), items);
        });
    }

    @Tool(name = "list_assets",
            description = "查询资产列表（树形资产平铺展示），可按关键字或状态筛选。按角色权限查询。状态：ACTIVE 启用、CONSUMED 已消耗、ARCHIVED 已归档。")
    public String listAssets(
            @ToolParam(description = "关键字，匹配资产名称、分类、备注，可选", required = false) String keyword,
            @ToolParam(description = "状态筛选：ACTIVE / CONSUMED / ARCHIVED，可选", required = false) String status,
            @ToolParam(description = "最多返回条数，默认 50，最大 100", required = false) Integer limit) {
        return run(() -> {
            scope.require("property-assets", READ);
            if (!scope.staff() && !scope.systemAdmin()) throw AgentPermissions.denied();
            propertyAuthorizationService.requireSystemAdmin(username);
            int size = normalizeLimit(limit, 50, 100);
            String kw = StringUtils.hasText(keyword) ? keyword.trim().toLowerCase() : null;
            String normalizedStatus = StringUtils.hasText(status) ? normalizeAssetStatus(status) : null;
            List<PropertyAsset> all = new ArrayList<>();
            flattenAssets(propertyAssetService.listTree(), all);
            List<Map<String, Object>> items = all.stream()
                    .filter(asset -> normalizedStatus == null || normalizedStatus.equals(asset.getStatus()))
                    .filter(asset -> kw == null
                            || containsIgnoreCase(asset.getName(), kw)
                            || containsIgnoreCase(asset.getCategory(), kw)
                            || containsIgnoreCase(asset.getRemark(), kw))
                    .limit(size)
                    .map(asset -> {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("id", asset.getId());
                        item.put("parentId", asset.getParentId());
                        item.put("name", asset.getName());
                        item.put("category", asset.getCategory());
                        item.put("status", asset.getStatus());
                        item.put("estimatedValue", asset.getEstimatedValue());
                        item.put("purchasePrice", asset.getPurchasePrice());
                        item.put("managerStaffId", asset.getManagerStaffId());
                        item.put("ownerStaffId", asset.getOwnerStaffId());
                        item.put("remark", asset.getRemark());
                        return item;
                    })
                    .toList();
            return ok(all.size(), items);
        });
    }

    // ==================== 批量操作预览工具 ====================

    @Tool(name = "preview_visit_form_audit",
            description = "创建访客申请单批量审批预览（不会立即修改数据）。ids 为申请单 ID 列表；status 为目标审批结果：已通过 或 已拒绝。调用后请把预览内容告诉用户，并等待用户在界面上点击“确认执行”。")
    public String previewVisitFormAudit(
            @ToolParam(description = "申请单 ID 列表，例如 [1,2,3]") List<Long> ids,
            @ToolParam(description = "审批结果：已通过 或 已拒绝") String status) {
        return run(() -> {
            scope.require("visit-forms", AUDIT);
            List<Long> idList = normalizeIds(ids);
            String target = normalizeVisitFormStatus(status, false);
            List<AgentPreviewVo.PreviewItem> items = new ArrayList<>();
            for (Long id : idList) {
                try {
                    VisitForm form = visitFormService.findById(id);
                    if (!canApproveVisitForm(form)) throw AgentPermissions.denied();
                    String label = "申请单 #" + id + (StringUtils.hasText(form.getPhone()) ? "（访客 " + form.getPhone() + "）" : "");
                    String reason = null;
                    if (!VisitFormStatus.PENDING.equals(form.getStatus())) {
                        reason = "当前状态为[" + form.getStatus() + "]，仅待审批申请单可审批";
                    }
                    items.add(new AgentPreviewVo.PreviewItem(id, label, form.getStatus(), target, reason == null, reason));
                } catch (BusinessException e) {
                    items.add(new AgentPreviewVo.PreviewItem(id, "申请单 #" + id, null, target, false, e.getMessage()));
                }
            }
            return createPreviewResult(AgentPreviewService.ACTION_VISIT_FORM_AUDIT,
                    "审批访客申请单（" + target + "）", idList, target, null, null, items);
        });
    }

    @Tool(name = "preview_employee_audit",
            description = "创建员工记录批量审批预览（不会立即修改数据）。type 为 attendance（考勤补卡）、leave（请假）或 reimbursement（报销）；ids 为记录 ID 列表；status 为 APPROVED（通过）或 REJECTED（驳回）。仅待审批（PENDING）记录可审批；管理员可审批全部，leader 仅可审批本部门。")
    public String previewEmployeeAudit(
            @ToolParam(description = "记录类型：attendance / leave / reimbursement") String type,
            @ToolParam(description = "记录 ID 列表，例如 [1,2]") List<Long> ids,
            @ToolParam(description = "审批结果：APPROVED 或 REJECTED") String status) {
        return run(() -> {
            String normalizedType = normalizeEmployeeType(type);
            scope.require(normalizedType + "-records", AUDIT);
            String target = normalizeAuditStatus(status);
            if (!EmployeeAuditStatus.APPROVED.equals(target) && !EmployeeAuditStatus.REJECTED.equals(target)) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "审批结果只能是 APPROVED 或 REJECTED");
            }
            List<Long> idList = normalizeIds(ids);
            List<AgentPreviewVo.PreviewItem> items = new ArrayList<>();
            String action;
            String typeLabel;
            switch (normalizedType) {
                case "attendance" -> {
                    action = AgentPreviewService.ACTION_ATTENDANCE_AUDIT;
                    typeLabel = "考勤补卡";
                    for (Long id : idList) {
                        AttendanceRecord record = attendanceRecordMapper.selectById(id);
                        if (record == null) {
                            items.add(new AgentPreviewVo.PreviewItem(id, "考勤补卡 #" + id, null, target, false, "考勤记录不存在"));
                            continue;
                        }
                        String reason = employeeAuditPermissionReason(record.getStaffId());
                        if (reason != null) {
                            items.add(new AgentPreviewVo.PreviewItem(id, "考勤补卡 #" + id, null, target, false, reason));
                            continue;
                        }
                        reason = pendingReason(record.getStatus(), "考勤补卡");
                        items.add(new AgentPreviewVo.PreviewItem(id,
                                "考勤补卡 #" + id + "（" + staffLabel(record.getStaffId(), record.getStaffName()) + "）",
                                record.getStatus(), target, reason == null, reason));
                    }
                }
                case "leave" -> {
                    action = AgentPreviewService.ACTION_LEAVE_AUDIT;
                    typeLabel = "请假";
                    for (Long id : idList) {
                        LeaveRecord record = leaveRecordMapper.selectById(id);
                        if (record == null) {
                            items.add(new AgentPreviewVo.PreviewItem(id, "请假 #" + id, null, target, false, "请假记录不存在"));
                            continue;
                        }
                        String reason = employeeAuditPermissionReason(record.getStaffId());
                        if (reason != null) {
                            items.add(new AgentPreviewVo.PreviewItem(id, "请假 #" + id, null, target, false, reason));
                            continue;
                        }
                        reason = pendingReason(record.getStatus(), "请假");
                        items.add(new AgentPreviewVo.PreviewItem(id,
                                "请假 #" + id + "（" + staffLabel(record.getStaffId(), record.getStaffName()) + "）",
                                record.getStatus(), target, reason == null, reason));
                    }
                }
                default -> {
                    action = AgentPreviewService.ACTION_REIMBURSEMENT_AUDIT;
                    typeLabel = "报销";
                    for (Long id : idList) {
                        ReimbursementRecord record = reimbursementRecordMapper.selectById(id);
                        if (record == null) {
                            items.add(new AgentPreviewVo.PreviewItem(id, "报销 #" + id, null, target, false, "报销记录不存在"));
                            continue;
                        }
                        String reason = employeeAuditPermissionReason(record.getStaffId());
                        if (reason != null) {
                            items.add(new AgentPreviewVo.PreviewItem(id, "报销 #" + id, null, target, false, reason));
                            continue;
                        }
                        reason = pendingReason(record.getStatus(), "报销");
                        items.add(new AgentPreviewVo.PreviewItem(id,
                                "报销 #" + id + "（" + staffLabel(record.getStaffId(), record.getStaffName()) + "）",
                                record.getStatus(), target, reason == null, reason));
                    }
                }
            }
            String targetLabel = EmployeeAuditStatus.APPROVED.equals(target) ? "通过" : "驳回";
            return createPreviewResult(action, "审批" + typeLabel + "记录（" + targetLabel + "）",
                    idList, target, normalizedType, null, items);
        });
    }

    @Tool(name = "preview_task_status_update",
            description = "创建项目事务批量状态变更预览（不会立即修改数据）。ids 为事务 ID 列表；status 为目标状态：TODO、IN_PROGRESS、COMPLETED、CANCELLED。仅管理员或事务负责人/参与人可修改；事务有未完成子事务时不能完结。")
    public String previewTaskStatusUpdate(
            @ToolParam(description = "事务 ID 列表，例如 [1,2]") List<Long> ids,
            @ToolParam(description = "目标状态：TODO / IN_PROGRESS / COMPLETED / CANCELLED") String status) {
        return run(() -> {
            scope.require("tasks", STATUS);
            List<Long> idList = normalizeIds(ids);
            String target = normalizeTaskStatus(status);
            boolean admin = scope.systemAdmin();
            if (!admin && !scope.staff()) throw AgentPermissions.denied();
            SysStaff actor = admin ? null : accessService.findStaff(username);
            List<AgentPreviewVo.PreviewItem> items = new ArrayList<>();
            for (Long id : idList) {
                ProjectTask task = projectTaskMapper.selectById(id);
                if (task == null) {
                    items.add(new AgentPreviewVo.PreviewItem(id, "事务 #" + id, null, target, false, "事务不存在"));
                    continue;
                }
                String label = "事务 #" + id + (StringUtils.hasText(task.getName()) ? " " + task.getName() : "");
                String reason = null;
                if (!admin) {
                    if (actor == null) {
                        reason = "职员账号不存在或已失效";
                    } else if (!isTaskInvolved(task, actor.getId())) {
                        reason = "只有事务负责人或参与人可以修改此事务";
                    }
                }
                if (reason != null) {
                    items.add(new AgentPreviewVo.PreviewItem(id, "事务 #" + id, null, target, false, reason));
                    continue;
                }
                if ("COMPLETED".equals(target)) {
                    long unfinished = projectTaskMapper.selectCount(new LambdaQueryWrapper<ProjectTask>()
                            .eq(ProjectTask::getParentId, id)
                            .ne(ProjectTask::getStatus, "COMPLETED"));
                    if (unfinished > 0) {
                        reason = "请先完成所有子事务后再完结当前事务";
                    }
                }
                if (reason == null && target.equals(task.getStatus())) {
                    reason = "当前状态已是 " + target + "，无需重复修改";
                }
                items.add(new AgentPreviewVo.PreviewItem(id, label, task.getStatus(), target, reason == null, reason));
            }
            return createPreviewResult(AgentPreviewService.ACTION_TASK_STATUS,
                    "变更项目事务状态为 " + target, idList, target, null, null, items);
        });
    }

    @Tool(name = "preview_project_status_update",
            description = "创建项目批量状态变更预览（不会立即修改数据）。ids 为项目 ID 列表；status 为目标状态：ACTIVE、ARCHIVED、DISCARDED。仅管理员可执行。")
    public String previewProjectStatusUpdate(
            @ToolParam(description = "项目 ID 列表，例如 [1,2]") List<Long> ids,
            @ToolParam(description = "目标状态：ACTIVE / ARCHIVED / DISCARDED") String status) {
        return run(() -> {
            scope.require("projects", STATUS);
            List<Long> idList = normalizeIds(ids);
            String target = normalizeProjectStatus(status);
            boolean admin = scope.systemAdmin();
            Map<Long, Project> projectMap = new LinkedHashMap<>();
            if (admin) {
                for (Project project : projectTaskService.listProjects(username, userType)) {
                    projectMap.put(project.getId(), project);
                }
            }
            List<AgentPreviewVo.PreviewItem> items = new ArrayList<>();
            for (Long id : idList) {
                String label = "项目 #" + id;
                String reason = null;
                String before = null;
                if (!admin) {
                    reason = "仅管理员可以管理项目";
                } else {
                    Project project = projectMap.get(id);
                    if (project == null) {
                        reason = "项目不存在";
                    } else {
                        before = project.getStatus();
                        label = "项目 #" + id + " " + project.getName();
                        if (target.equals(before)) {
                            reason = "当前状态已是 " + target + "，无需重复修改";
                        }
                    }
                }
                items.add(new AgentPreviewVo.PreviewItem(id, label, before, target, reason == null, reason));
            }
            return createPreviewResult(AgentPreviewService.ACTION_PROJECT_STATUS,
                    "变更项目状态为 " + target, idList, target, null, null, items);
        });
    }

    @Tool(name = "preview_asset_archive",
            description = "创建资产批量归档预览（不会立即修改数据）。ids 为资产 ID 列表；remark 为归档备注，可选。仅系统管理员可执行；资产需为启用状态（ACTIVE）且没有启用中的子资产。")
    public String previewAssetArchive(
            @ToolParam(description = "资产 ID 列表，例如 [1,2]") List<Long> ids,
            @ToolParam(description = "归档备注，可选", required = false) String remark) {
        return run(() -> {
            scope.require("property-assets", ARCHIVE);
            List<Long> idList = normalizeIds(ids);
            boolean admin = scope.systemAdmin();
            Map<Long, PropertyAsset> assetMap = new LinkedHashMap<>();
            if (admin) {
                List<PropertyAsset> all = new ArrayList<>();
                flattenAssets(propertyAssetService.listTree(), all);
                all.forEach(asset -> assetMap.put(asset.getId(), asset));
            }
            List<AgentPreviewVo.PreviewItem> items = new ArrayList<>();
            for (Long id : idList) {
                if (!admin) {
                    items.add(new AgentPreviewVo.PreviewItem(id, "资产 #" + id, null, "ARCHIVED", false, "仅系统管理员可归档资产"));
                    continue;
                }
                PropertyAsset asset = assetMap.get(id);
                if (asset == null) {
                    items.add(new AgentPreviewVo.PreviewItem(id, "资产 #" + id, null, "ARCHIVED", false, "资产不存在"));
                    continue;
                }
                String reason = null;
                if (!"ACTIVE".equals(asset.getStatus())) {
                    reason = "当前状态为[" + asset.getStatus() + "]，仅启用状态的资产可归档";
                } else {
                    long activeChildren = assetMap.values().stream()
                            .filter(child -> id.equals(child.getParentId()) && "ACTIVE".equals(child.getStatus()))
                            .count();
                    if (activeChildren > 0) {
                        reason = "请先消耗或归档该资产下的启用子资产";
                    }
                }
                String label = "资产 #" + id + (StringUtils.hasText(asset.getName()) ? " " + asset.getName() : "");
                items.add(new AgentPreviewVo.PreviewItem(id, label, asset.getStatus(), "ARCHIVED", reason == null, reason));
            }
            String normalizedRemark = StringUtils.hasText(remark) ? remark.trim() : null;
            return createPreviewResult(AgentPreviewService.ACTION_ASSET_ARCHIVE,
                    "归档资产", idList, null, null, normalizedRemark, items);
        });
    }

    // ==================== 内部辅助方法 ====================

    private String createPreviewResult(String action,
                                       String title,
                                       List<Long> ids,
                                       String status,
                                       String type,
                                       String remark,
                                       List<AgentPreviewVo.PreviewItem> items) {
        long allowedCount = items.stream().filter(item -> Boolean.TRUE.equals(item.getAllowed())).count();
        long blockedCount = items.size() - allowedCount;
        String summary = "共 " + items.size() + " 条，可执行 " + allowedCount + " 条"
                + (blockedCount > 0 ? "，不可执行 " + blockedCount + " 条" : "");
        Map<String, Object> result = new LinkedHashMap<>();
        if (allowedCount == 0) {
            result.put("success", false);
            result.put("error", "没有可执行的记录");
            result.put("summary", summary);
            result.put("items", items);
            return JSON.toJSONString(result);
        }
        AgentPreviewVo preview = previewService.createPreview(conversationId, username, userType,
                action, title, summary, ids, status, type, remark, items);
        createdPreviews.add(preview);
        result.put("success", true);
        result.put("previewId", preview.getId());
        result.put("action", preview.getAction());
        result.put("title", preview.getTitle());
        result.put("summary", preview.getSummary());
        result.put("status", preview.getStatus());
        result.put("expiresAt", fmt(preview.getExpiresAt()));
        result.put("items", preview.getItems());
        result.put("note", "预览已生成，尚未修改数据。请把预览内容与不可执行原因告诉用户，等待用户在界面点击“确认执行”。");
        return JSON.toJSONString(result);
    }

    private boolean canApproveVisitForm(VisitForm form) {
        if (scope.systemAdmin()) {
            return true;
        }
        if (!scope.staff()) return false;
        SysStaff staff = accessService.findStaff(username);
        if (staff == null) {
            return false;
        }
        if ("0".equals(staff.getRole())) {
            return true;
        }
        if (!StringUtils.hasText(form.getVisitEmployer())) {
            return false;
        }
        String employer = form.getVisitEmployer().trim();
        return employer.equals(String.valueOf(staff.getId())) || employer.equals(staff.getName());
    }

    private String employeeAuditPermissionReason(Long ownerStaffId) {
        if ("ADMIN".equals(userType)) {
            return null;
        }
        SysStaff actor = accessService.findStaff(username);
        if (actor == null) {
            return "职员账号不存在或已失效";
        }
        if (!"1".equals(actor.getRole())) {
            return "仅管理员或 leader 角色可审批该记录";
        }
        SysStaff owner = ownerStaffId == null ? null : staffMapper.selectById(ownerStaffId);
        if (owner == null || !StringUtils.hasText(actor.getDept()) || !actor.getDept().equals(owner.getDept())) {
            return "仅可审批本部门职员的记录";
        }
        return null;
    }

    private String pendingReason(String currentStatus, String label) {
        if (EmployeeAuditStatus.PENDING.equals(currentStatus)) {
            return null;
        }
        return "当前状态为[" + currentStatus + "]，仅待审批（PENDING）的" + label + "记录可审批";
    }

    private boolean isTaskInvolved(ProjectTask task, Long staffId) {
        if (staffId.equals(task.getOwnerStaffId())) {
            return true;
        }
        return projectTaskMemberMapper.selectCount(new LambdaQueryWrapper<ProjectTaskMember>()
                .eq(ProjectTaskMember::getTaskId, task.getId())
                .eq(ProjectTaskMember::getStaffId, staffId)) > 0;
    }

    private void flattenTasks(List<ProjectTask> tasks, List<ProjectTask> out) {
        if (tasks == null) {
            return;
        }
        for (ProjectTask task : tasks) {
            out.add(task);
            flattenTasks(task.getChildren(), out);
        }
    }

    private void flattenAssets(List<PropertyAsset> assets, List<PropertyAsset> out) {
        if (assets == null) {
            return;
        }
        for (PropertyAsset asset : assets) {
            out.add(asset);
            flattenAssets(asset.getChildren(), out);
        }
    }

    private Map<String, Object> visitFormMap(VisitForm form) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", form.getId());
        item.put("visitorId", form.getVisitorId());
        item.put("phone", form.getPhone());
        item.put("doWhat", form.getDoWhat());
        item.put("status", form.getStatus());
        item.put("startTime", fmt(form.getStartTime()));
        item.put("endTime", fmt(form.getEndTime()));
        item.put("fromCompany", form.getFromCompany());
        item.put("haveComputer", form.getHaveComputer());
        item.put("car", form.getCar());
        item.put("workLocation", form.getWorkLocation());
        item.put("visitEmployer", form.getVisitEmployer());
        return item;
    }

    private Map<String, Object> attendanceMap(AttendanceRecord record) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("type", "attendance");
        item.put("id", record.getId());
        item.put("staffId", record.getStaffId());
        item.put("staffName", record.getStaffName());
        item.put("status", record.getStatus());
        item.put("workDate", fmt(record.getWorkDate()));
        item.put("checkIn", fmt(record.getCheckIn()));
        item.put("checkOut", fmt(record.getCheckOut()));
        item.put("remark", record.getRemark());
        return item;
    }

    private Map<String, Object> leaveMap(LeaveRecord record) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("type", "leave");
        item.put("id", record.getId());
        item.put("staffId", record.getStaffId());
        item.put("staffName", record.getStaffName());
        item.put("status", record.getStatus());
        item.put("leaveType", record.getLeaveType());
        item.put("startTime", fmt(record.getStartTime()));
        item.put("endTime", fmt(record.getEndTime()));
        item.put("reason", record.getReason());
        return item;
    }

    private Map<String, Object> reimbursementMap(ReimbursementRecord record) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("type", "reimbursement");
        item.put("id", record.getId());
        item.put("staffId", record.getStaffId());
        item.put("staffName", record.getStaffName());
        item.put("status", record.getStatus());
        item.put("category", record.getCategory());
        item.put("amount", record.getAmount());
        item.put("occurredDate", fmt(record.getOccurredDate()));
        item.put("reason", record.getReason());
        return item;
    }

    private String staffLabel(Long staffId, String fallbackName) {
        if (StringUtils.hasText(fallbackName)) {
            return fallbackName;
        }
        if (staffId == null) {
            return "未知职员";
        }
        SysStaff staff = staffMapper.selectById(staffId);
        return staff == null || !StringUtils.hasText(staff.getName()) ? "职员#" + staffId : staff.getName();
    }

    private String normalizeVisitFormStatus(String raw, boolean allowPending) {
        if (!StringUtils.hasText(raw)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "审批结果不能为空");
        }
        String value = raw.trim();
        if (VisitFormStatus.APPROVED.equals(value) || "APPROVED".equalsIgnoreCase(value) || "通过".equals(value)) {
            return VisitFormStatus.APPROVED;
        }
        if (VisitFormStatus.REJECTED.equals(value) || "REJECTED".equalsIgnoreCase(value) || "拒绝".equals(value)) {
            return VisitFormStatus.REJECTED;
        }
        if (allowPending && (VisitFormStatus.PENDING.equals(value) || "PENDING".equalsIgnoreCase(value))) {
            return VisitFormStatus.PENDING;
        }
        throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                "无效的申请单状态：" + raw + "，可选值：" + (allowPending ? "待审批 / 已通过 / 已拒绝" : "已通过 / 已拒绝"));
    }

    private String normalizeEmployeeTypeFilter(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String value = raw.trim().toLowerCase();
        if ("all".equals(value) || "全部".equals(value)) {
            return null;
        }
        return normalizeEmployeeType(value);
    }

    private String normalizeEmployeeType(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "记录类型不能为空");
        }
        String value = raw.trim().toLowerCase();
        return switch (value) {
            case "attendance", "考勤", "考勤补卡", "补卡" -> "attendance";
            case "leave", "leaves", "请假", "请假记录" -> "leave";
            case "reimbursement", "reimbursements", "报销", "报销记录" -> "reimbursement";
            default -> throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "不支持的员工记录类型：" + raw + "，可选 attendance / leave / reimbursement");
        };
    }

    private String normalizeAuditStatus(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "审批状态不能为空");
        }
        String value = raw.trim().toUpperCase();
        if ("APPROVED".equals(value) || "通过".equals(raw.trim()) || "同意".equals(raw.trim())) {
            return EmployeeAuditStatus.APPROVED;
        }
        if ("REJECTED".equals(value) || "驳回".equals(raw.trim()) || "拒绝".equals(raw.trim())) {
            return EmployeeAuditStatus.REJECTED;
        }
        if ("PENDING".equals(value) || "待审批".equals(raw.trim())) {
            return EmployeeAuditStatus.PENDING;
        }
        throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                "无效的审批状态：" + raw + "，可选 APPROVED / REJECTED");
    }

    private String normalizeTaskStatus(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "事务状态不能为空");
        }
        String trimmed = raw.trim();
        String value = switch (trimmed) {
            case "待办" -> "TODO";
            case "进行中" -> "IN_PROGRESS";
            case "已完成", "完成" -> "COMPLETED";
            case "已取消", "取消" -> "CANCELLED";
            default -> trimmed.toUpperCase();
        };
        if (!List.of("TODO", "IN_PROGRESS", "COMPLETED", "CANCELLED").contains(value)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "无效的事务状态：" + raw + "，可选 TODO / IN_PROGRESS / COMPLETED / CANCELLED");
        }
        return value;
    }

    private String normalizeProjectStatus(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "项目状态不能为空");
        }
        String trimmed = raw.trim();
        String value = switch (trimmed) {
            case "进行中", "启用" -> "ACTIVE";
            case "已归档", "归档" -> "ARCHIVED";
            case "已废弃", "废弃" -> "DISCARDED";
            default -> trimmed.toUpperCase();
        };
        if (!List.of("ACTIVE", "ARCHIVED", "DISCARDED").contains(value)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "无效的项目状态：" + raw + "，可选 ACTIVE / ARCHIVED / DISCARDED");
        }
        return value;
    }

    private String normalizeAssetStatus(String raw) {
        String trimmed = raw.trim();
        String value = switch (trimmed) {
            case "启用", "正常" -> "ACTIVE";
            case "已消耗", "消耗" -> "CONSUMED";
            case "已归档", "归档" -> "ARCHIVED";
            default -> trimmed.toUpperCase();
        };
        if (!List.of("ACTIVE", "CONSUMED", "ARCHIVED").contains(value)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "无效的资产状态：" + raw + "，可选 ACTIVE / CONSUMED / ARCHIVED");
        }
        return value;
    }

    private List<Long> normalizeIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "记录 ID 列表不能为空");
        }
        LinkedHashSet<Long> distinct = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null) {
                distinct.add(id);
            }
        }
        if (distinct.isEmpty()) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "记录 ID 列表不能为空");
        }
        if (distinct.size() > MAX_BATCH_SIZE) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "单次批量操作最多支持 " + MAX_BATCH_SIZE + " 条记录");
        }
        return new ArrayList<>(distinct);
    }

    private int normalizeLimit(Integer limit, int defaultValue, int max) {
        if (limit == null) {
            return defaultValue;
        }
        return Math.max(1, Math.min(max, limit));
    }

    private boolean containsIgnoreCase(String text, String lowerKeyword) {
        return StringUtils.hasText(text) && text.toLowerCase().contains(lowerKeyword);
    }

    private String fmt(LocalDateTime time) {
        return time == null ? null : time.format(DATE_TIME_FORMATTER);
    }

    private String fmt(LocalDate date) {
        return date == null ? null : date.toString();
    }

    private String ok(long total, Object items) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("items", items);
        return JSON.toJSONString(result);
    }

    private String error(String message) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", false);
        result.put("error", message);
        return JSON.toJSONString(result);
    }

    private String run(Supplier<String> action) {
        try {
            return action.get();
        } catch (BusinessException e) {
            return error(e.getMessage());
        } catch (Exception e) {
            log.error("Agent 工具执行失败 | tool user={}", username, e);
            return error("工具执行失败，请检查参数或联系管理员");
        }
    }
}
