-- AI Agent 配置表与默认配置（后端启动时也会自动执行等效建表与初始化逻辑）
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
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='AI Agent 配置表';

INSERT INTO `sys_agent_config`
    (`id`, `name`, `provider`, `base_url`, `api_key`, `model`, `system_prompt`,
     `temperature`, `max_tokens`, `max_tool_rounds`, `enabled`, `welcome_message`)
SELECT
    1, 'Yifan 智能助手', 'openai-compatible',
    'https://api.deepseek.com/v1', '', 'deepseek-chat',
    '你是 Yifan Console 内置的 AI 数据助手，负责通过已提供的工具查询和批量处理内部业务数据。',
    0.2, 2048, 6, 1,
    '你好，我是 Yifan AI 助手。可以让我查询场地、服务器、访客申请单、员工待审批记录、项目事务或资产，也可以帮你预览并批量处理这些数据。'
WHERE NOT EXISTS (SELECT 1 FROM `sys_agent_config` WHERE `id` = 1);

-- AI Agent 批量操作预览表（后端启动时也会自动创建）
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
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='AI Agent 批量操作预览表';

-- AI 权限仅在角色已分配且已启用的业务子菜单内生效。显式保存空数组时关闭全部业务工具。
CREATE TABLE IF NOT EXISTS sys_agent_role_permission (
    role_id INT NOT NULL PRIMARY KEY,
    grants_json TEXT NOT NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
