package com.example.javacustom.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * Agent 配置返回视图（API Key 仅返回脱敏信息）。
 */
@Data
public class AgentConfigVo {

    private Long id;
    private String name;
    private String provider;
    private String baseUrl;
    private String apiKeyMasked;
    private Boolean hasApiKey;
    private String model;
    private String systemPrompt;
    private Double temperature;
    private Integer maxTokens;
    private Integer maxToolRounds;
    private Boolean enabled;
    private String welcomeMessage;
    private LocalDateTime updatedAt;
}
