CREATE TABLE IF NOT EXISTS `project` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `name` VARCHAR(150) NOT NULL,
    `description` TEXT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    `created_by` VARCHAR(100) NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_project_status_updated` (`status`, `updated_at`)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='项目管理';

CREATE TABLE IF NOT EXISTS `project_task` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `project_id` BIGINT NOT NULL,
    `parent_id` BIGINT NULL,
    `relation_type` VARCHAR(20) NOT NULL DEFAULT 'TOP_LEVEL',
    `name` VARCHAR(200) NOT NULL,
    `detail` TEXT NULL,
    `description` TEXT NULL,
    `owner_staff_id` BIGINT NOT NULL,
    `start_date` DATE NULL,
    `end_date` DATE NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'TODO',
    `created_by` VARCHAR(100) NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_project_task_project_parent` (`project_id`, `parent_id`),
    KEY `idx_project_task_owner_status` (`owner_staff_id`, `status`),
    CONSTRAINT `fk_project_task_project` FOREIGN KEY (`project_id`)
        REFERENCES `project` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_project_task_parent` FOREIGN KEY (`parent_id`)
        REFERENCES `project_task` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_project_task_owner` FOREIGN KEY (`owner_staff_id`)
        REFERENCES `sys_staff` (`id`)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='项目事务';

CREATE TABLE IF NOT EXISTS `project_task_member` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `task_id` BIGINT NOT NULL,
    `staff_id` BIGINT NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_project_task_member` (`task_id`, `staff_id`),
    KEY `idx_project_task_member_staff` (`staff_id`, `task_id`),
    CONSTRAINT `fk_project_task_member_task` FOREIGN KEY (`task_id`)
        REFERENCES `project_task` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_project_task_member_staff` FOREIGN KEY (`staff_id`)
        REFERENCES `sys_staff` (`id`)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='项目事务参与人员';

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT 0, '项目事务管理', 'project-task-management', '/project-task-management', NULL, '项', 1,
       10, 1, 1, 0, NULL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `route_name` = 'project-task-management');

UPDATE `sys_menu`
SET `parent_id` = 0,
    `name` = '项目事务管理',
    `path` = '/project-task-management',
    `component` = NULL,
    `menu_level` = 1,
    `sort_order` = 10,
    `status` = 1,
    `visible` = 1
WHERE `route_name` = 'project-task-management';

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT parent.`id`, '项目管理', 'projects', '/projects', 'views/ProjectsView.vue', '项', 2,
       1, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'project-task-management'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `route_name` = 'projects');

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT parent.`id`, '事务管理', 'tasks', '/tasks', 'views/TasksView.vue', '事', 2,
       2, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'project-task-management'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `route_name` = 'tasks');

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'project-task-management'
SET child.`parent_id` = parent.`id`,
    child.`menu_level` = 2,
    child.`sort_order` = CASE child.`route_name` WHEN 'projects' THEN 1 ELSE 2 END
WHERE child.`route_name` IN ('projects', 'tasks');

UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';
