INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    0, '系统管理', 'system-management', '/system-management', NULL, '设', 1,
    9, 1, 1, 0, NULL
WHERE NOT EXISTS (
    SELECT 1 FROM `sys_menu` WHERE `route_name` = 'system-management'
);

UPDATE `sys_menu`
SET `parent_id` = 0,
    `menu_level` = 1,
    `sort_order` = 9,
    `name` = '系统管理',
    `path` = '/system-management',
    `component` = NULL,
    `icon` = '设',
    `status` = 1,
    `visible` = 1
WHERE `route_name` = 'system-management';

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'system-management'
SET child.`parent_id` = parent.`id`,
    child.`menu_level` = 2,
    child.`sort_order` = 1
WHERE child.`route_name` = 'menus';

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '登录日志', 'login-logs', '/login-logs', 'views/LoginLogsView.vue',
    '录', 2, 2, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'system-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'login-logs'
  );

UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';
