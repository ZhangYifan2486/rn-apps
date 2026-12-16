-- 系统字典：字典表、上下班时间配置、待办分类字典、字典管理菜单
-- 字典值支持三种类型（value_type）：TEXT 文本、OBJECT 对象（可再嵌套一层对象）、ARRAY 数组；
-- OBJECT/ARRAY 的 dict_value 存储紧凑 JSON 字符串，因此列类型为 TEXT。

CREATE TABLE IF NOT EXISTS `sys_dict` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `dict_key` VARCHAR(100) NOT NULL COMMENT '字典键（唯一）',
    `dict_value` TEXT NOT NULL COMMENT '字典值（文本，或 OBJECT/ARRAY 的 JSON 字符串）',
    `value_type` VARCHAR(20) NOT NULL DEFAULT 'TEXT' COMMENT '字典值类型：TEXT 文本 / OBJECT 对象 / ARRAY 数组',
    `label` VARCHAR(100) NOT NULL COMMENT '显示名称',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注说明',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_sys_dict_key` (`dict_key`)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='系统字典';

-- 旧库迁移：补充 value_type 列，并将 dict_value 扩展为 TEXT（存储 JSON 对象/数组）
DELIMITER //
DROP PROCEDURE IF EXISTS `ensure_sys_dict_extended_columns`//
CREATE PROCEDURE `ensure_sys_dict_extended_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'sys_dict'
          AND `COLUMN_NAME` = 'value_type'
    ) THEN
        ALTER TABLE `sys_dict`
            ADD COLUMN `value_type` VARCHAR(20) NOT NULL DEFAULT 'TEXT'
                COMMENT '字典值类型：TEXT 文本 / OBJECT 对象 / ARRAY 数组' AFTER `dict_value`;
    END IF;
    IF EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'sys_dict'
          AND `COLUMN_NAME` = 'dict_value'
          AND `DATA_TYPE` <> 'text'
    ) THEN
        ALTER TABLE `sys_dict`
            MODIFY COLUMN `dict_value` TEXT NOT NULL COMMENT '字典值（文本，或 OBJECT/ARRAY 的 JSON 字符串）';
    END IF;
END//
DELIMITER ;
CALL `ensure_sys_dict_extended_columns`();
DROP PROCEDURE IF EXISTS `ensure_sys_dict_extended_columns`;

-- 员工状态计算使用的时间字典：上班 08:00、下班 17:00
INSERT INTO `sys_dict` (`dict_key`, `dict_value`, `value_type`, `label`, `remark`)
SELECT 'work_start_time', '08:00', 'TEXT', '上班时间', '员工状态计算：晚于该时间打卡视为迟到'
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `dict_key` = 'work_start_time');

INSERT INTO `sys_dict` (`dict_key`, `dict_value`, `value_type`, `label`, `remark`)
SELECT 'work_end_time', '17:00', 'TEXT', '下班时间', '员工状态计算：早于该时间打下班卡视为早退，超过仍未打下班卡视为未退'
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `dict_key` = 'work_end_time');

-- 事务管理当前项目字典 task_current_project_id：字典值保存当前选中的项目 ID，
-- 由事务管理页面选择项目时自动创建/更新，无需在此预置初始值（TEXT 类型）。

-- 待办分类字典 todo_category：字典值为字符串数组，可在字典管理中按「数组」类型编辑
INSERT INTO `sys_dict` (`dict_key`, `dict_value`, `value_type`, `label`, `remark`)
SELECT 'todo_category', '["日常工作","采购","招聘","培训","安全检查","其他"]', 'ARRAY',
       '待办分类', '待办管理页面的分类选项，数组类型字典，每项为一个分类名称'
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `dict_key` = 'todo_category');

-- 菜单：字典管理 L2（挂在系统管理 L1 下）
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '字典管理', 'dictionaries', '/dictionaries',
    'views/DictionariesView.vue', '典', 2, 3, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'system-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'dictionaries'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'system-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '字典管理',
    child.`path` = '/dictionaries',
    child.`component` = 'views/DictionariesView.vue',
    child.`icon` = '典',
    child.`menu_level` = 2,
    child.`sort_order` = 3,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'dictionaries';

-- admin 角色补齐全部菜单权限
UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';

-- leader 角色追加字典管理菜单（去重）
UPDATE `sys_role` AS r
JOIN `sys_menu` AS m ON m.`route_name` = 'dictionaries'
SET r.`menu` = CASE
        WHEN r.`menu` IS NULL OR r.`menu` = '' THEN CONCAT('[', m.`id`, ']')
        ELSE CONCAT(LEFT(r.`menu`, CHAR_LENGTH(r.`menu`) - 1), ',', m.`id`, ']')
    END
WHERE r.`id` = 1 AND r.`name` = 'leader'
  AND FIND_IN_SET(CAST(m.`id` AS CHAR),
      REPLACE(REPLACE(REPLACE(r.`menu`, '[', ''), ']', ''), ' ', '')) = 0;
