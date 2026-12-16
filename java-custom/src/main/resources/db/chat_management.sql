-- 员工聊天：一对一会话与聊天消息（App 聊天页会话列表、发起聊天、发送消息）

CREATE TABLE IF NOT EXISTS `biz_chat_conversation` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `user_one` VARCHAR(128) NOT NULL COMMENT '参与者一（用户名按字典序较小）',
    `user_two` VARCHAR(128) NOT NULL COMMENT '参与者二（用户名按字典序较大）',
    `last_message` VARCHAR(500) DEFAULT NULL COMMENT '最后一条消息摘要',
    `last_sender_username` VARCHAR(128) DEFAULT NULL COMMENT '最后一条消息发送人用户名',
    `last_message_at` DATETIME DEFAULT NULL COMMENT '最后一条消息时间',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_chat_conversation_pair` (`user_one`, `user_two`),
    KEY `idx_chat_conversation_last_time` (`last_message_at`, `updated_at`)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='一对一会话';

CREATE TABLE IF NOT EXISTS `biz_chat_message` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `conversation_id` BIGINT NOT NULL COMMENT '会话 ID，关联 biz_chat_conversation',
    `sender_username` VARCHAR(128) NOT NULL COMMENT '发送人用户名',
    `content` VARCHAR(2000) NOT NULL COMMENT '消息内容',
    `read_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '接收人是否已读：0 未读，1 已读',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
    PRIMARY KEY (`id`),
    KEY `idx_chat_message_conversation` (`conversation_id`, `id`),
    KEY `idx_chat_message_unread` (`conversation_id`, `read_flag`, `sender_username`),
    CONSTRAINT `fk_chat_message_conversation` FOREIGN KEY (`conversation_id`)
        REFERENCES `biz_chat_conversation` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='一对一聊天消息';
