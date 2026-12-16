package com.example.javacustom.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Agent 配置保存请求。
 */
@Data
public class AgentConfigDto {

    @NotBlank(message = "Agent 名称不能为空")
    @Size(max = 100, message = "Agent 名称不能超过 100 个字符")
    private String name;

    @Size(max = 50, message = "提供商类型不能超过 50 个字符")
    private String provider;

    @NotBlank(message = "接口地址 Base URL 不能为空")
    @Size(max = 255, message = "接口地址不能超过 255 个字符")
    private String baseUrl;

    /**
     * 模型 API Key。
     * 编辑时留空表示保持原值不变，不会把脱敏后的掩码写回数据库。
     */
    @Size(max = 500, message = "API Key 不能超过 500 个字符")
    private String apiKey;

    @NotBlank(message = "模型名称不能为空")
    @Size(max = 120, message = "模型名称不能超过 120 个字符")
    private String model;

    @Size(max = 8000, message = "系统提示词不能超过 8000 个字符")
    private String systemPrompt;

    @DecimalMin(value = "0.0", message = "温度不能小于 0")
    @DecimalMax(value = "2.0", message = "温度不能大于 2")
    private Double temperature;

    @Min(value = 128, message = "最大 Token 不能小于 128")
    @Max(value = 32768, message = "最大 Token 不能大于 32768")
    private Integer maxTokens;

    @Min(value = 1, message = "工具调用轮数不能小于 1")
    @Max(value = 12, message = "工具调用轮数不能大于 12")
    private Integer maxToolRounds;

    private Boolean enabled;

    @Size(max = 1000, message = "欢迎语不能超过 1000 个字符")
    private String welcomeMessage;
}
