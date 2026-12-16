-- 态势信息 L1 菜单：置于所有一级菜单最前
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    0, '态势信息', 'situation', '/situation',
    'views/SituationView.vue', '势', 1, -1, 1, 1, 0, NULL
WHERE NOT EXISTS (
    SELECT 1 FROM `sys_menu` WHERE `route_name` = 'situation'
);

UPDATE `sys_menu`
SET `parent_id` = 0,
    `name` = '态势信息',
    `path` = '/situation',
    `component` = 'views/SituationView.vue',
    `icon` = '势',
    `menu_level` = 1,
    `sort_order` = -1,
    `status` = 1,
    `visible` = 1
WHERE `route_name` = 'situation';

UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';
