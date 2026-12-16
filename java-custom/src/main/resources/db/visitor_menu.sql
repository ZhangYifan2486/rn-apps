INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    0, '访客业务', 'visitor-center', '/visitor-center', NULL, '访', 1,
    8, 1, 1, 0, NULL
WHERE NOT EXISTS (
    SELECT 1 FROM `sys_menu` WHERE `route_name` = 'visitor-center'
);

UPDATE `sys_menu`
SET `parent_id` = 0,
    `menu_level` = 1,
    `sort_order` = 8
WHERE `route_name` = 'visitor-center';

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'visitor-center'
SET child.`parent_id` = parent.`id`,
    child.`menu_level` = 2,
    child.`sort_order` = CASE child.`route_name`
        WHEN 'visitors' THEN 1
        WHEN 'visit-forms' THEN 2
        ELSE child.`sort_order`
    END
WHERE child.`route_name` IN ('visitors', 'visit-forms');

UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';
