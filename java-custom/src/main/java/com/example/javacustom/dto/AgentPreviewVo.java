package com.example.javacustom.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 批量操作预览视图（提供给模型工具结果与前端确认卡片）。
 */
@Data
public class AgentPreviewVo {

    private Long id;
    private String conversationId;
    private String action;
    private String title;
    private String summary;
    /** 新增业务操作的完整参数，供用户核对。 */
    private String parameters;
    private String imageField;
    /** PENDING / PROCESSING / EXECUTED / CANCELLED / EXPIRED */
    private String status;
    private String operatorUsername;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private LocalDateTime executedAt;
    private List<PreviewItem> items = new ArrayList<>();
    /** 确认执行后的逐条结果 */
    private List<PreviewResult> results = new ArrayList<>();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PreviewItem {
        private Long id;
        private String label;
        private String before;
        private String after;
        private Boolean allowed;
        private String reason;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PreviewResult {
        private Long id;
        private String label;
        private Boolean success;
        private String message;
    }
}
