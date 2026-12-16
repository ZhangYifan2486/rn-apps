package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.javacustom.dto.AgentConfigDto;
import com.example.javacustom.dto.AgentConfigVo;
import com.example.javacustom.entity.AgentConfig;
import com.example.javacustom.mapper.AgentConfigMapper;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * Agent 配置读写服务。配置仅有一行（id=1），首次启动时自动建表并初始化默认配置。
 */
@Service
@RequiredArgsConstructor
public class AgentConfigService {

    public static final long CONFIG_ID = 1L;

    public static final String DEFAULT_SYSTEM_PROMPT = """
            你是 Yifan Console 内置的 AI 数据助手，负责通过已提供的工具查询和批量处理内部业务数据。
            工作规则：
            1. 需要查询或修改真实数据时必须调用工具，不允许编造数据、ID 或执行结果。
            2. 批量修改类操作（审批、状态变更、归档等）必须先调用对应的 preview 工具生成变更预览，再把预览结果告诉用户，等待用户在界面上点击“确认执行”；不要声称已经执行。
            3. 只处理当前操作人有权限处理的数据，若工具返回权限或状态错误，如实告知用户原因。
            4. 用户表述不明确（例如没有说明审批通过还是拒绝、没有给记录 ID）时，先向用户确认关键信息，不要猜测。
            5. 回答简洁清晰，涉及多条记录时用列表列出 ID 与关键字段，必要时说明下一步可执行操作。
            6. 使用中文回答。
            """;

    public static final String DEFAULT_WELCOME_MESSAGE = "你好，我是 Yifan AI 助手。可以让我查询场地、服务器、访客申请单、员工待审批记录、项目事务或资产，也可以帮你预览并批量处理这些数据。";

    private final AgentConfigMapper agentConfigMapper;

    private final JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void initSchema() {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS `sys_agent_config` (
                    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
                    `name` VARCHAR(100) NOT NULL DEFAULT 'Yifan 智能助手' COMMENT 'Agent 名称',
                    `provider` VARCHAR(50) NOT NULL DEFAULT 'openai-compatible' COMMENT '模型提供商类型',
                    `base_url` VARCHAR(255) DEFAULT NULL COMMENT 'OpenAI 兼容接口地址',
                    `api_key` VARCHAR(500) DEFAULT NULL COMMENT 'API Key',
                    `model` VARCHAR(120) DEFAULT NULL COMMENT '模型名称',
                    `system_prompt` TEXT COMMENT '系统提示词',
                    `temperature` DOUBLE NOT NULL DEFAULT 0.2 COMMENT '采样温度',
                    `max_tokens` INT NOT NULL DEFAULT 2048 COMMENT '最大输出 Token',
                    `max_tool_rounds` INT NOT NULL DEFAULT 6 COMMENT '最大工具调用轮数',
                    `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用',
                    `welcome_message` VARCHAR(1000) DEFAULT NULL COMMENT '欢迎语',
                    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    PRIMARY KEY (`id`)
                ) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI Agent 配置表'
                """);
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `sys_agent_config`", Long.class);
        if (count == null || count == 0) {
            AgentConfig config = new AgentConfig();
            config.setName("Yifan 智能助手");
            config.setProvider("openai-compatible");
            config.setBaseUrl("https://api.deepseek.com/v1");
            config.setApiKey("");
            config.setModel("deepseek-chat");
            config.setSystemPrompt(DEFAULT_SYSTEM_PROMPT);
            config.setTemperature(0.2);
            config.setMaxTokens(2048);
            config.setMaxToolRounds(6);
            config.setEnabled(true);
            config.setWelcomeMessage(DEFAULT_WELCOME_MESSAGE);
            LocalDateTime now = LocalDateTime.now();
            config.setCreatedAt(now);
            config.setUpdatedAt(now);
            agentConfigMapper.insert(config);
        }
    }

    public AgentConfig getConfig() {
        AgentConfig config = agentConfigMapper.selectById(CONFIG_ID);
        if (config == null) {
            config = agentConfigMapper.selectOne(new LambdaQueryWrapper<AgentConfig>().last("LIMIT 1"));
        }
        if (config == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "Agent 配置不存在");
        }
        return config;
    }

    public AgentConfigVo getConfigView() {
        return toView(getConfig());
    }

    @Transactional
    public AgentConfigVo saveConfig(AgentConfigDto dto) {
        AgentConfig config = getConfig();
        config.setName(dto.getName().trim());
        config.setProvider(StringUtils.hasText(dto.getProvider()) ? dto.getProvider().trim() : "openai-compatible");
        config.setBaseUrl(dto.getBaseUrl().trim());
        if (StringUtils.hasText(dto.getApiKey()) && !dto.getApiKey().contains("****")) {
            config.setApiKey(dto.getApiKey().trim());
        }
        config.setModel(dto.getModel().trim());
        config.setSystemPrompt(StringUtils.hasText(dto.getSystemPrompt()) ? dto.getSystemPrompt() : DEFAULT_SYSTEM_PROMPT);
        config.setTemperature(dto.getTemperature() == null ? 0.2 : dto.getTemperature());
        config.setMaxTokens(dto.getMaxTokens() == null ? 2048 : dto.getMaxTokens());
        config.setMaxToolRounds(dto.getMaxToolRounds() == null ? 6 : dto.getMaxToolRounds());
        config.setEnabled(dto.getEnabled() == null || dto.getEnabled());
        config.setWelcomeMessage(StringUtils.hasText(dto.getWelcomeMessage()) ? dto.getWelcomeMessage().trim() : DEFAULT_WELCOME_MESSAGE);
        config.setUpdatedAt(LocalDateTime.now());
        agentConfigMapper.updateById(config);
        return toView(config);
    }

    public AgentConfigVo toView(AgentConfig config) {
        AgentConfigVo vo = new AgentConfigVo();
        vo.setId(config.getId());
        vo.setName(config.getName());
        vo.setProvider(config.getProvider());
        vo.setBaseUrl(config.getBaseUrl());
        vo.setHasApiKey(StringUtils.hasText(config.getApiKey()));
        vo.setApiKeyMasked(maskApiKey(config.getApiKey()));
        vo.setModel(config.getModel());
        vo.setSystemPrompt(config.getSystemPrompt());
        vo.setTemperature(config.getTemperature());
        vo.setMaxTokens(config.getMaxTokens());
        vo.setMaxToolRounds(config.getMaxToolRounds());
        vo.setEnabled(config.getEnabled());
        vo.setWelcomeMessage(config.getWelcomeMessage());
        vo.setUpdatedAt(config.getUpdatedAt());
        return vo;
    }

    private String maskApiKey(String apiKey) {
        if (!StringUtils.hasText(apiKey)) {
            return "";
        }
        String trimmed = apiKey.trim();
        if (trimmed.length() <= 8) {
            return "****";
        }
        return trimmed.substring(0, 3) + "****" + trimmed.substring(trimmed.length() - 4);
    }
}
