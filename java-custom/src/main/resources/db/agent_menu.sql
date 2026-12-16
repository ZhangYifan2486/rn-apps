-- AI 助手配置 L1 菜单：放在"态势信息"之后，与"态势信息"同为一级菜单
-- 1) 原 sort_order = 0 的"管理后台"后移为 1，为 AI 助手配置（sort_order = 0）让出位置
UPDATE `sys_menu`
SET `sort_order` = 1
WHERE `parent_id` = 0
  AND `menu_level` = 1
  AND `name` = '管理后台'
  AND `sort_order` = 0;

-- 2) 新增或修正 AI 助手配置菜单（parent_id = 0、menu_level = 1、sort_order = 0，排在态势信息 -1 之后）
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    0, 'AI 助手配置', 'agent-config', '/agent-config',
    'views/AgentConfigView.vue', '智', 1, 0, 1, 1, 0, NULL
WHERE NOT EXISTS (
    SELECT 1 FROM `sys_menu` WHERE `route_name` = 'agent-config'
);

UPDATE `sys_menu`
SET `parent_id` = 0,
    `name` = 'AI 助手配置',
    `path` = '/agent-config',
    `component` = 'views/AgentConfigView.vue',
    `icon` = '智',
    `menu_level` = 1,
    `sort_order` = 0,
    `status` = 1,
    `visible` = 1,
    `keep_alive` = 0
WHERE `route_name` = 'agent-config';

-- 3) admin 角色补齐全部菜单权限
UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';
