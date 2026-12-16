package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI Agent 配置实体，对应数据库表 sys_agent_config。
 */
@Data
@TableName("sys_agent_config")
public class AgentConfig {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** Agent 显示名称 */
    private String name;

    /** 模型提供商类型，当前统一使用 openai-compatible */
    private String provider;

    /** OpenAI 兼容接口地址，例如 https://api.deepseek.com/v1 */
    private String baseUrl;

    /** 模型 API Key */
    private String apiKey;

    /** 模型名称 */
    private String model;

    /** 系统提示词 */
    private String systemPrompt;

    /** 采样温度 */
    private Double temperature;

    /** 单次回复最大 Token */
    private Integer maxTokens;

    /** 最大工具调用轮数 */
    private Integer maxToolRounds;

    /** 是否启用 */
    private Boolean enabled;

    /** 欢迎语 */
    private String welcomeMessage;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
