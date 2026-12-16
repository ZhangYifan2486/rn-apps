package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI Agent 批量操作预览记录，对应数据库表 sys_agent_preview。
 * <p>
 * 模型调用 preview_* 工具时只写入预览记录，用户在前端点击“确认执行”后才会真正修改业务数据。
 */
@Data
@TableName("sys_agent_preview")
public class AgentPreview {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String conversationId;

    private String ownerUsername;

    private String ownerUserType;

    /** 操作类型：VISIT_FORM_AUDIT / EMPLOYEE_LEAVE_AUDIT 等 */
    private String action;

    private String title;

    private String summary;

    /** 执行参数 JSON */
    private String payload;

    /** 变更条目快照 JSON */
    private String items;

    /** 执行结果 JSON */
    private String result;

    /** PENDING / EXECUTED / CANCELLED / EXPIRED */
    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime expiresAt;

    private LocalDateTime executedAt;
}
