CREATE TABLE IF NOT EXISTS `sys_menu` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父级菜单 ID，顶级菜单为 0',
    `name` VARCHAR(100) NOT NULL COMMENT '菜单显示名称',
    `route_name` VARCHAR(100) DEFAULT NULL COMMENT 'Vue Router 路由名称',
    `path` VARCHAR(255) NOT NULL COMMENT '前端路由路径',
    `component` VARCHAR(255) DEFAULT NULL COMMENT '前端页面组件路径',
    `icon` VARCHAR(100) DEFAULT NULL COMMENT '菜单图标标识',
    `menu_level` TINYINT UNSIGNED NOT NULL COMMENT '菜单层级：1、2 或 3',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '同级菜单显示顺序，值越小越靠前',
    `status` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用：1 启用，0 禁用',
    `visible` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否在侧边栏显示：1 显示，0 隐藏',
    `keep_alive` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '页面是否使用 keep-alive 缓存',
    `permission` VARCHAR(100) DEFAULT NULL COMMENT '菜单权限标识',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_sys_menu_route_name` (`route_name`),
    KEY `idx_sys_menu_parent_sort` (`parent_id`, `sort_order`),
    KEY `idx_sys_menu_level_status` (`menu_level`, `status`),
    CONSTRAINT `chk_sys_menu_level` CHECK (`menu_level` BETWEEN 1 AND 3)
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='后台菜单表';
