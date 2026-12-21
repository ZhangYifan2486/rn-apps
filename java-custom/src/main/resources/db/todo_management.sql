-- 待办管理：biz_todo 表 + 菜单「待办管理」（挂在项目事务管理下）
-- 前置依赖：project_task_management.sql（biz_todo.task_id 外键引用 project_task.id，事务删除时自动置空）
-- 分类字典 todo_category 在 dict_management.sql 中初始化（数组类型字典）。

CREATE TABLE IF NOT EXISTS `biz_todo` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `title` VARCHAR(200) NOT NULL COMMENT '待办标题',
    `description` TEXT DEFAULT NULL COMMENT '待办详情/描述',
    `status` VARCHAR(20) NOT NULL DEFAULT 'CREATED' COMMENT '状态：CREATED 已创建 / PROCESSING 办理中 / COMPLETED 已完结',
    `repeat_type` VARCHAR(10) NOT NULL DEFAULT 'ONCE' COMMENT 'ONCE 一次性 / WEEKLY 每周 / MONTHLY 每月',
    `category` VARCHAR(100) DEFAULT NULL COMMENT '分类（取自字典 todo_category 数组）',
    `image_url` VARCHAR(500) DEFAULT NULL COMMENT '图片地址：上传的 /public/todo-images/... 或外部链接',
    `start_date` DATE DEFAULT NULL COMMENT '开始日期',
    `end_date` DATE DEFAULT NULL COMMENT '结束日期',
    `task_id` BIGINT DEFAULT NULL COMMENT '可选绑定的项目事务 ID',
    `owner_username` VARCHAR(100) NOT NULL COMMENT '创建人用户名',
    `owner_user_type` VARCHAR(20) NOT NULL DEFAULT 'ADMIN' COMMENT '创建人身份：ADMIN / STAFF',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_biz_todo_owner` (`owner_username`, `owner_user_type`),
    KEY `idx_biz_todo_status` (`status`),
    KEY `idx_biz_todo_repeat_end` (`repeat_type`, `end_date`),
    KEY `idx_biz_todo_category` (`category`),
    KEY `idx_biz_todo_task` (`task_id`),
    CONSTRAINT `fk_biz_todo_task` FOREIGN KEY (`task_id`) REFERENCES `project_task` (`id`)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='待办管理';

-- 菜单：待办管理 L2（挂在项目事务管理 L1 下，排在项目管理、事务管理之后）
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '待办管理', 'todos', '/todos',
    'views/TodosView.vue', '办', 2, 3, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'project-task-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'todos'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'project-task-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '待办管理',
    child.`path` = '/todos',
    child.`component` = 'views/TodosView.vue',
    child.`icon` = '办',
    child.`menu_level` = 2,
    child.`sort_order` = 3,
    child.`status` = 1,
    child.`visible` = 1,
    child.`keep_alive` = 0
WHERE child.`route_name` = 'todos';

-- admin 角色补齐全部菜单权限
UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';
