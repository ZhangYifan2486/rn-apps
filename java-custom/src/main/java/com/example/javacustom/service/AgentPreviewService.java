package com.example.javacustom.service;

import com.alibaba.fastjson2.JSON;
import com.example.javacustom.dto.AgentPreviewVo;
import com.example.javacustom.dto.VisitFormAuditDto;
import com.example.javacustom.entity.AgentPreview;
import com.example.javacustom.entity.Project;
import com.example.javacustom.entity.ProjectTask;
import com.example.javacustom.mapper.AgentPreviewMapper;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static com.example.javacustom.service.AgentPermissions.Action.*;

/**
 * Agent 批量操作预览与确认执行服务。
 * <p>
 * 模型只能通过 preview_* 工具生成预览（写 sys_agent_preview 表），
 * 用户在前端点击“确认执行”后，这里按预览中的参数逐条调用业务 Service，返回每条执行结果。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentPreviewService {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_EXECUTED = "EXECUTED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final String STATUS_EXPIRED = "EXPIRED";

    public static final String ACTION_VISIT_FORM_AUDIT = "VISIT_FORM_AUDIT";
    public static final String ACTION_ATTENDANCE_AUDIT = "EMPLOYEE_ATTENDANCE_AUDIT";
    public static final String ACTION_LEAVE_AUDIT = "EMPLOYEE_LEAVE_AUDIT";
    public static final String ACTION_REIMBURSEMENT_AUDIT = "EMPLOYEE_REIMBURSEMENT_AUDIT";
    public static final String ACTION_TASK_STATUS = "PROJECT_TASK_STATUS";
    public static final String ACTION_PROJECT_STATUS = "PROJECT_STATUS";
    public static final String ACTION_ASSET_ARCHIVE = "ASSET_ARCHIVE";

    private static final String BUSINESS = "BUSINESS";
    private static final String PROCESSING = "PROCESSING";
    private final AgentBusinessService business;
    private final AgentConfigService configService;
    private static final int EXPIRE_MINUTES = 15;

    private final AgentPreviewMapper agentPreviewMapper;
    private final JdbcTemplate jdbcTemplate;
    private final AgentAccessService accessService;
    private final VisitFormService visitFormService;
    private final EmployeeManagementService employeeManagementService;
    private final ProjectTaskService projectTaskService;
    private final PropertyAssetService propertyAssetService;

    @PostConstruct
    public void initSchema() {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS `sys_agent_preview` (
                    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
                    `conversation_id` VARCHAR(64) DEFAULT NULL COMMENT '会话 ID',
                    `owner_username` VARCHAR(100) NOT NULL COMMENT '预览创建人用户名',
                    `owner_user_type` VARCHAR(20) NOT NULL COMMENT '预览创建人类型（ADMIN / STAFF）',
                    `action` VARCHAR(50) NOT NULL COMMENT '操作类型',
                    `title` VARCHAR(200) NOT NULL COMMENT '预览标题',
                    `summary` VARCHAR(1000) DEFAULT NULL COMMENT '预览摘要',
                    `payload` TEXT COMMENT '执行参数 JSON',
                    `items` LONGTEXT COMMENT '变更条目快照 JSON',
                    `result` LONGTEXT COMMENT '执行结果 JSON',
                    `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/PROCESSING/EXECUTED/CANCELLED/EXPIRED',
                    `created_at` DATETIME NOT NULL COMMENT '创建时间',
                    `expires_at` DATETIME NOT NULL COMMENT '过期时间',
                    `executed_at` DATETIME DEFAULT NULL COMMENT '执行时间',
                    PRIMARY KEY (`id`),
                    KEY `idx_agent_preview_owner` (`owner_username`),
                    KEY `idx_agent_preview_conversation` (`conversation_id`)
                ) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI Agent 批量操作预览表'
                """);
    }

    public AgentPreviewVo createPreview(String conversationId,
                                        String ownerUsername,
                                        String ownerUserType,
                                        String action,
                                        String title,
                                        String summary,
                                        List<Long> ids,
                                        String status,
                                        String type,
                                        String remark,
                                        List<AgentPreviewVo.PreviewItem> items) {
        PreviewPayload payload = new PreviewPayload();
        payload.setIds(ids);
        payload.setStatus(status);
        payload.setType(type);
        payload.setRemark(remark);

        return store(conversationId, ownerUsername, ownerUserType, action, title, summary, payload, items);
    }

    AgentPreviewVo createBusinessPreview(AgentPermissions.Scope scope, String conversationId, AgentBusinessService.Change change) {
        PreviewPayload payload = new PreviewPayload();
        payload.setOperation(change.operation());
        payload.setParameters(change.parameters());
        var item = new AgentPreviewVo.PreviewItem(1L, change.title(), null, null, true, null);
        return store(conversationId, scope.username(), scope.userType(), BUSINESS, change.title(), change.summary(),
                payload, List.of(item));
    }

    private AgentPreviewVo store(String conversationId, String ownerUsername, String ownerUserType,
                                 String action, String title, String summary, PreviewPayload payload,
                                 List<AgentPreviewVo.PreviewItem> items) {
        LocalDateTime now = LocalDateTime.now();
        AgentPreview preview = new AgentPreview();
        preview.setConversationId(conversationId);
        preview.setOwnerUsername(ownerUsername);
        preview.setOwnerUserType(ownerUserType == null ? "ADMIN" : ownerUserType);
        preview.setAction(action);
        preview.setTitle(title);
        preview.setSummary(summary);
        preview.setPayload(JSON.toJSONString(payload));
        preview.setItems(JSON.toJSONString(items));
        preview.setStatus(STATUS_PENDING);
        preview.setCreatedAt(now);
        preview.setExpiresAt(now.plusMinutes(EXPIRE_MINUTES));
        agentPreviewMapper.insert(preview);
        return toVo(preview);
    }

    public AgentPreviewVo getPreview(Long id, AgentPermissions.Scope scope) {
        AgentPreview preview = requireOwnedPreview(id, scope);
        if (STATUS_PENDING.equals(preview.getStatus()) && isExpired(preview)) {
            transition(preview, STATUS_EXPIRED);
        }
        return toVo(preview);
    }

    public AgentPreviewVo cancel(Long id, AgentPermissions.Scope scope) {
        AgentPreview preview = requireOwnedPreview(id, scope);
        if (!STATUS_PENDING.equals(preview.getStatus())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "该预览当前状态为[" + preview.getStatus() + "]，不能取消");
        }
        if (isExpired(preview)) {
            transition(preview, STATUS_EXPIRED);
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "预览已过期，请重新发起操作");
        }
        transition(preview, STATUS_CANCELLED);
        return toVo(preview);
    }

    /**
     * 逐条执行预览中的变更，单项失败不影响其他条目，因此不开启整体事务。
     */
    public AgentPreviewVo confirm(Long id, AgentPermissions.Scope scope, MultipartFile image) {
        String username = scope.username();
        String userType = scope.userType();
        if (!Boolean.TRUE.equals(configService.getConfig().getEnabled())) throw AgentPermissions.denied();
        AgentPreview preview = requireOwnedPreview(id, scope);
        if (STATUS_EXPIRED.equals(preview.getStatus())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "预览已过期，请重新发起操作");
        }
        if (STATUS_CANCELLED.equals(preview.getStatus())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "该预览已取消，不能执行");
        }
        if (STATUS_EXECUTED.equals(preview.getStatus())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "该预览已执行，不能重复执行");
        }
        if (isExpired(preview)) {
            transition(preview, STATUS_EXPIRED);
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "预览已过期，请重新发起操作");
        }

        PreviewPayload payload = JSON.parseObject(preview.getPayload(), PreviewPayload.class);
        List<AgentPreviewVo.PreviewItem> items = JSON.parseArray(preview.getItems(), AgentPreviewVo.PreviewItem.class);
        if (items == null) {
            items = new ArrayList<>();
        }
        String action = preview.getAction();
        String targetStatus = payload.getStatus();
        String type = payload.getType();
        String remark = payload.getRemark();

        if (image != null && (!BUSINESS.equals(action) || AgentBusinessService.imageField(payload.getOperation()) == null)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "该预览不能上传图片");
        }
        switch (action) {
            case ACTION_VISIT_FORM_AUDIT -> scope.require("visit-forms", AUDIT);
            case ACTION_ATTENDANCE_AUDIT -> scope.require("attendance-records", AUDIT);
            case ACTION_LEAVE_AUDIT -> scope.require("leave-records", AUDIT);
            case ACTION_REIMBURSEMENT_AUDIT -> scope.require("reimbursement-records", AUDIT);
            case ACTION_TASK_STATUS -> scope.require("tasks", STATUS);
            case ACTION_PROJECT_STATUS -> scope.require("projects", STATUS);
            case ACTION_ASSET_ARCHIVE -> {
                scope.require("property-assets", ARCHIVE);
                if (!scope.systemAdmin()) throw AgentPermissions.denied();
            }
            case BUSINESS -> business.prepare(scope, payload.getOperation(), payload.getParameters());
            default -> throw AgentPermissions.denied();
        }
        transition(preview, PROCESSING);
        List<AgentPreviewVo.PreviewResult> results = new ArrayList<>();
        for (AgentPreviewVo.PreviewItem item : items) {
            if (!Boolean.TRUE.equals(item.getAllowed())) {
                results.add(new AgentPreviewVo.PreviewResult(item.getId(), item.getLabel(), false,
                        StringUtils.hasText(item.getReason()) ? item.getReason() : "预览时已标记为不可执行"));
                continue;
            }
            try {
                String message = BUSINESS.equals(action)
                        ? business.execute(scope, payload.getOperation(), payload.getParameters(), image)
                        : executeItem(action, item.getId(), type, targetStatus, remark, username, userType,
                        preview.getConversationId());
                results.add(new AgentPreviewVo.PreviewResult(item.getId(), item.getLabel(), true, message));
            } catch (BusinessException e) {
                results.add(new AgentPreviewVo.PreviewResult(item.getId(), item.getLabel(), false, e.getMessage()));
            } catch (Exception e) {
                log.error("Agent 预览确认执行失败 | previewId={} action={} targetId={}", id, action, item.getId(), e);
                results.add(new AgentPreviewVo.PreviewResult(item.getId(), item.getLabel(), false,
                        "执行失败，请核对业务记录或联系管理员"));
            }
        }

        preview.setResult(JSON.toJSONString(results));
        preview.setStatus(STATUS_EXECUTED);
        preview.setExecutedAt(LocalDateTime.now());
        agentPreviewMapper.updateById(preview);
        return toVo(preview);
    }

    private String executeItem(String action,
                               Long id,
                               String type,
                               String targetStatus,
                               String remark,
                               String username,
                               String userType,
                               String conversationId) {
        if (ACTION_VISIT_FORM_AUDIT.equals(action)) {
            VisitFormAuditDto dto = new VisitFormAuditDto();
            dto.setStatus(targetStatus);
            var updated = visitFormService.audit(username, id, dto);
            return "审批完成，当前状态：" + updated.getStatus();
        }
        if (ACTION_ATTENDANCE_AUDIT.equals(action)) {
            var updated = employeeManagementService.auditAttendance(username, userType, id, targetStatus);
            return "考勤补卡审批完成，当前状态：" + updated.getStatus();
        }
        if (ACTION_LEAVE_AUDIT.equals(action)) {
            var updated = employeeManagementService.auditLeave(username, userType, id, targetStatus);
            return "请假审批完成，当前状态：" + updated.getStatus();
        }
        if (ACTION_REIMBURSEMENT_AUDIT.equals(action)) {
            var updated = employeeManagementService.auditReimbursement(username, userType, id, targetStatus);
            return "报销审批完成，当前状态：" + updated.getStatus();
        }
        if (ACTION_TASK_STATUS.equals(action)) {
            ProjectTask updated = projectTaskService.updateTaskStatus(id, targetStatus, username, userType);
            return "事务状态已更新为 " + updated.getStatus();
        }
        if (ACTION_PROJECT_STATUS.equals(action)) {
            Project updated = projectTaskService.updateProjectStatus(id, targetStatus, username, userType);
            return "项目状态已更新为 " + updated.getStatus();
        }
        if (ACTION_ASSET_ARCHIVE.equals(action)) {
            // 资产 Service 内部不做权限校验，确认执行时再次确认系统管理员身份
            accessService.requireSystemAdmin(username);
            propertyAssetService.archive(id, username, remark);
            return "资产已归档";
        }
        throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "不支持的批量操作类型：" + action);
    }

    // 只允许一个确认或取消请求拿到预览，避免双击导致重复记账。
    private void transition(AgentPreview preview, String state) {
        int changed = jdbcTemplate.update("UPDATE sys_agent_preview SET status=? WHERE id=? AND status=?",
                state, preview.getId(), STATUS_PENDING);
        if (changed != 1) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "预览已处理或正在执行，不能重复提交");
        }
        preview.setStatus(state);
    }

    private AgentPreview requireOwnedPreview(Long id, AgentPermissions.Scope scope) {
        String username = scope.username();
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "未登录，请先登录");
        }
        AgentPreview preview = id == null ? null : agentPreviewMapper.selectById(id);
        if (preview == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "预览不存在");
        }
        if (!username.equals(preview.getOwnerUsername()) || !scope.userType().equals(preview.getOwnerUserType())) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "无权查看或执行他人的操作预览");
        }
        return preview;
    }

    private boolean isExpired(AgentPreview preview) {
        return preview.getExpiresAt() != null && preview.getExpiresAt().isBefore(LocalDateTime.now());
    }

    private AgentPreviewVo toVo(AgentPreview preview) {
        AgentPreviewVo vo = new AgentPreviewVo();
        vo.setId(preview.getId());
        vo.setConversationId(preview.getConversationId());
        vo.setAction(preview.getAction());
        vo.setTitle(preview.getTitle());
        vo.setSummary(preview.getSummary());
        if (BUSINESS.equals(preview.getAction())) {
            PreviewPayload payload = JSON.parseObject(preview.getPayload(), PreviewPayload.class);
            vo.setParameters(payload.getParameters());
            vo.setImageField(AgentBusinessService.imageField(payload.getOperation()));
        }
        vo.setStatus(preview.getStatus());
        vo.setOperatorUsername(preview.getOwnerUsername());
        vo.setCreatedAt(preview.getCreatedAt());
        vo.setExpiresAt(preview.getExpiresAt());
        vo.setExecutedAt(preview.getExecutedAt());
        if (StringUtils.hasText(preview.getItems())) {
            List<AgentPreviewVo.PreviewItem> items = JSON.parseArray(preview.getItems(), AgentPreviewVo.PreviewItem.class);
            vo.setItems(items == null ? new ArrayList<>() : items);
        }
        if (StringUtils.hasText(preview.getResult())) {
            List<AgentPreviewVo.PreviewResult> results =
                    JSON.parseArray(preview.getResult(), AgentPreviewVo.PreviewResult.class);
            vo.setResults(results == null ? new ArrayList<>() : results);
        }
        return vo;
    }

    @Data
    public static class PreviewPayload {
        private List<Long> ids;
        private String status;
        private String type;
        private String remark;
        private String operation;
        private String parameters;
    }
}
