CREATE TABLE IF NOT EXISTS `sys_department` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `name` VARCHAR(100) NOT NULL COMMENT '部门名称',
    `leader` VARCHAR(100) DEFAULT NULL COMMENT '部门负责人',
    `phone` VARCHAR(32) DEFAULT NULL COMMENT '部门联系电话',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '部门说明',
    `status` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用：1 启用，0 停用',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '显示顺序，值越小越靠前',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_sys_department_name` (`name`),
    KEY `idx_sys_department_status_sort` (`status`, `sort_order`)
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='部门信息表';

INSERT INTO `sys_department` (`name`, `description`, `sort_order`) VALUES
    ('行政部', '行政事务与综合协调', 1),
    ('人事部', '人员招聘、入转调离与员工服务', 2),
    ('财务部', '财务核算与资金管理', 3),
    ('技术部', '系统研发与技术支持', 4),
    ('市场部', '市场拓展与客户关系', 5),
    ('运营部', '日常运营与业务协调', 6),
    ('安保部', '门岗管理与安全保障', 7)
ON DUPLICATE KEY UPDATE
    `description` = VALUES(`description`),
    `sort_order` = VALUES(`sort_order`);

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    1, '部门管理', 'departments', '/departments', 'views/DepartmentsView.vue', '部', 2,
    7, 1, 1, 0, NULL
WHERE NOT EXISTS (
    SELECT 1 FROM `sys_menu` WHERE `route_name` = 'departments'
);

UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';
