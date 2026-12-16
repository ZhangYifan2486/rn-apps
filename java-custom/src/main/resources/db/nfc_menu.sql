-- NFC 设备管理菜单：挂在"财产管理"L1 下面（与资产管理、资金管理等平级）
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, 'NFC 管理', 'nfc-devices', '/nfc-devices',
    'views/NfcDevicesView.vue', 'N', 2, 5, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'property-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'nfc-devices'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'property-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = 'NFC 管理',
    child.`path` = '/nfc-devices',
    child.`component` = 'views/NfcDevicesView.vue',
    child.`icon` = 'N',
    child.`menu_level` = 2,
    child.`sort_order` = 5,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'nfc-devices';

-- admin 角色补齐全部菜单权限
UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';
