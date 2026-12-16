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

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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
                    `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/EXECUTED/CANCELLED/EXPIRED',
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

    public AgentPreviewVo getPreview(Long id, String username) {
        AgentPreview preview = requireOwnedPreview(id, username);
        if (STATUS_PENDING.equals(preview.getStatus()) && isExpired(preview)) {
            preview.setStatus(STATUS_EXPIRED);
            agentPreviewMapper.updateById(preview);
        }
        return toVo(preview);
    }

    public AgentPreviewVo cancel(Long id, String username) {
        AgentPreview preview = requireOwnedPreview(id, username);
        if (!STATUS_PENDING.equals(preview.getStatus())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "该预览当前状态为[" + preview.getStatus() + "]，不能取消");
        }
        if (isExpired(preview)) {
            preview.setStatus(STATUS_EXPIRED);
            agentPreviewMapper.updateById(preview);
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "预览已过期，请重新发起操作");
        }
        preview.setStatus(STATUS_CANCELLED);
        agentPreviewMapper.updateById(preview);
        return toVo(preview);
    }

    /**
     * 逐条执行预览中的变更，单项失败不影响其他条目，因此不开启整体事务。
     */
    public AgentPreviewVo confirm(Long id, String username, String userType) {
        AgentPreview preview = requireOwnedPreview(id, username);
        if (StringUtils.hasText(preview.getOwnerUserType()) && StringUtils.hasText(userType)
                && !preview.getOwnerUserType().equals(userType)) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "预览创建人与当前登录身份不一致，请重新发起操作");
        }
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
            preview.setStatus(STATUS_EXPIRED);
            agentPreviewMapper.updateById(preview);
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

        List<AgentPreviewVo.PreviewResult> results = new ArrayList<>();
        for (AgentPreviewVo.PreviewItem item : items) {
            if (!Boolean.TRUE.equals(item.getAllowed())) {
                results.add(new AgentPreviewVo.PreviewResult(item.getId(), item.getLabel(), false,
                        StringUtils.hasText(item.getReason()) ? item.getReason() : "预览时已标记为不可执行"));
                continue;
            }
            try {
                String message = executeItem(action, item.getId(), type, targetStatus, remark, username, userType,
                        preview.getConversationId());
                results.add(new AgentPreviewVo.PreviewResult(item.getId(), item.getLabel(), true, message));
            } catch (BusinessException e) {
                results.add(new AgentPreviewVo.PreviewResult(item.getId(), item.getLabel(), false, e.getMessage()));
            } catch (Exception e) {
                log.error("Agent 预览确认执行失败 | previewId={} action={} targetId={}", id, action, item.getId(), e);
                results.add(new AgentPreviewVo.PreviewResult(item.getId(), item.getLabel(), false,
                        "执行失败：" + (StringUtils.hasText(e.getMessage()) ? e.getMessage() : "系统异常")));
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

    private AgentPreview requireOwnedPreview(Long id, String username) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "未登录，请先登录");
        }
        AgentPreview preview = id == null ? null : agentPreviewMapper.selectById(id);
        if (preview == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "预览不存在");
        }
        if (!username.equals(preview.getOwnerUsername())) {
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
    }
}
