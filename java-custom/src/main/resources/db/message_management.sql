-- 消息通知：站内消息与接收记录（App 拉取消息、未读数、本地通知；管理端态势页聊天面板发送）
-- 说明：当前为单实例 MySQL 方案，暂不依赖 Kafka / WebSocket。

CREATE TABLE IF NOT EXISTS `biz_message` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `title` VARCHAR(200) NOT NULL COMMENT '消息标题',
    `content` VARCHAR(2000) NOT NULL COMMENT '消息内容',
    `type` VARCHAR(32) NOT NULL DEFAULT 'SYSTEM' COMMENT '消息类型：SYSTEM 系统消息 / TASK 事务 / AUDIT 审批 等',
    `biz_type` VARCHAR(32) DEFAULT NULL COMMENT '关联业务类型（可选）',
    `biz_id` BIGINT DEFAULT NULL COMMENT '关联业务 ID（可选）',
    `sender_username` VARCHAR(128) DEFAULT NULL COMMENT '发送人用户名（系统自动触发时可为空）',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_message_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='站内消息';

CREATE TABLE IF NOT EXISTS `biz_message_receiver` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID（App 增量拉取游标）',
    `message_id` BIGINT NOT NULL COMMENT '消息 ID，关联 biz_message',
    `receiver_username` VARCHAR(128) NOT NULL COMMENT '接收人用户名',
    `receiver_type` VARCHAR(16) NOT NULL DEFAULT 'STAFF' COMMENT '接收人身份类型：STAFF 职员 / ADMIN 管理员',
    `read_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '是否已读：0 未读，1 已读',
    `read_at` DATETIME DEFAULT NULL COMMENT '已读时间',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_message_receiver` (`message_id`, `receiver_username`, `receiver_type`),
    KEY `idx_receiver_user_unread` (`receiver_username`, `receiver_type`, `read_flag`, `id`),
    CONSTRAINT `fk_message_receiver_message` FOREIGN KEY (`message_id`)
        REFERENCES `biz_message` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='站内消息接收记录（按接收人维护已读状态）';
