package com.example.javacustom.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Agent 对话响应。
 */
@Data
public class AgentChatResponse {

    private String conversationId;

    private String reply;

    private String model;

    /** 本轮对话中生成的待确认变更预览 */
    private List<AgentPreviewVo> previews = new ArrayList<>();
}
