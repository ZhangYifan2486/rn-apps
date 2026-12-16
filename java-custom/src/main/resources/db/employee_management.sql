-- 员工管理域：考勤、请假、加班、出差、外勤、报销表结构与菜单

CREATE TABLE IF NOT EXISTS `attendance_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `staff_id` BIGINT NOT NULL COMMENT '职员 ID，关联 sys_staff',
    `work_date` DATE NOT NULL COMMENT '考勤日期',
    `check_in` DATETIME DEFAULT NULL COMMENT '上班打卡时间',
    `check_in_longitude` DECIMAL(10, 6) DEFAULT NULL COMMENT '上班打卡位置经度（WGS84），非必填',
    `check_in_latitude` DECIMAL(10, 6) DEFAULT NULL COMMENT '上班打卡位置纬度（WGS84），非必填',
    `check_out` DATETIME DEFAULT NULL COMMENT '下班打卡时间',
    `check_out_longitude` DECIMAL(10, 6) DEFAULT NULL COMMENT '下班打卡位置经度（WGS84），非必填',
    `check_out_latitude` DECIMAL(10, 6) DEFAULT NULL COMMENT '下班打卡位置纬度（WGS84），非必填',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注（补卡原因、异常说明）',
    `status` VARCHAR(16) NOT NULL DEFAULT 'APPROVED' COMMENT 'PENDING 待审批、APPROVED 已通过、REJECTED 已驳回；仅 APPROVED 参与员工状态计算',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_attendance_staff_date` (`staff_id`, `work_date`),
    KEY `idx_attendance_date` (`work_date`),
    CONSTRAINT `fk_attendance_staff` FOREIGN KEY (`staff_id`)
        REFERENCES `sys_staff` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='考勤记录';

CREATE TABLE IF NOT EXISTS `leave_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `staff_id` BIGINT NOT NULL COMMENT '职员 ID，关联 sys_staff',
    `leave_type` VARCHAR(32) NOT NULL COMMENT '请假类型：事假/病假/年假/调休/婚假/产假/其他',
    `start_time` DATETIME NOT NULL COMMENT '请假开始时间',
    `end_time` DATETIME NOT NULL COMMENT '请假结束时间',
    `reason` VARCHAR(500) DEFAULT NULL COMMENT '请假事由',
    `status` VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING 待审批、APPROVED 已通过、REJECTED 已驳回',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_leave_staff_time` (`staff_id`, `start_time`),
    KEY `idx_leave_status_time` (`status`, `start_time`),
    CONSTRAINT `fk_leave_staff` FOREIGN KEY (`staff_id`)
        REFERENCES `sys_staff` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='请假记录';

CREATE TABLE IF NOT EXISTS `overtime_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `staff_id` BIGINT NOT NULL COMMENT '职员 ID，关联 sys_staff',
    `work_date` DATE NOT NULL COMMENT '加班日期',
    `start_time` DATETIME NOT NULL COMMENT '加班开始时间',
    `end_time` DATETIME NOT NULL COMMENT '加班结束时间',
    `hours` DECIMAL(5, 2) NOT NULL DEFAULT 0.00 COMMENT '加班时长（小时，服务端计算）',
    `reason` VARCHAR(500) DEFAULT NULL COMMENT '加班事由',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_overtime_staff_date` (`staff_id`, `work_date`),
    CONSTRAINT `fk_overtime_staff` FOREIGN KEY (`staff_id`)
        REFERENCES `sys_staff` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='加班记录';

CREATE TABLE IF NOT EXISTS `business_trip` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `staff_id` BIGINT NOT NULL COMMENT '职员 ID，关联 sys_staff',
    `destination` VARCHAR(255) NOT NULL COMMENT '出差目的地',
    `start_date` DATE NOT NULL COMMENT '出差开始日期',
    `end_date` DATE NOT NULL COMMENT '出差结束日期',
    `reason` VARCHAR(500) DEFAULT NULL COMMENT '出差事由',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_trip_staff_date` (`staff_id`, `start_date`),
    CONSTRAINT `fk_trip_staff` FOREIGN KEY (`staff_id`)
        REFERENCES `sys_staff` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='出差记录';

CREATE TABLE IF NOT EXISTS `field_work_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `staff_id` BIGINT NOT NULL COMMENT '职员 ID，关联 sys_staff',
    `work_date` DATE NOT NULL COMMENT '外勤日期',
    `location` VARCHAR(255) NOT NULL COMMENT '外勤地点',
    `start_time` DATETIME DEFAULT NULL COMMENT '外勤开始时间',
    `end_time` DATETIME DEFAULT NULL COMMENT '外勤结束时间',
    `reason` VARCHAR(500) DEFAULT NULL COMMENT '外勤事由',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_fieldwork_staff_date` (`staff_id`, `work_date`),
    CONSTRAINT `fk_fieldwork_staff` FOREIGN KEY (`staff_id`)
        REFERENCES `sys_staff` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='外勤记录';

CREATE TABLE IF NOT EXISTS `reimbursement_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `staff_id` BIGINT NOT NULL COMMENT '职员 ID，关联 sys_staff',
    `category` VARCHAR(100) DEFAULT NULL COMMENT '报销分类：差旅/办公/招待/交通/其他',
    `amount` DECIMAL(18, 2) NOT NULL COMMENT '报销金额',
    `occurred_date` DATE NOT NULL COMMENT '费用发生日期',
    `reason` VARCHAR(500) DEFAULT NULL COMMENT '报销事由/费用说明',
    `status` VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING 待审批、APPROVED 已通过、REJECTED 已驳回',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_reimbursement_staff_date` (`staff_id`, `occurred_date`),
    KEY `idx_reimbursement_status` (`status`),
    CONSTRAINT `fk_reimbursement_staff` FOREIGN KEY (`staff_id`)
        REFERENCES `sys_staff` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='报销记录';

-- 菜单：员工管理 L1
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    0, '员工管理', 'employee-management', '/employee-management', NULL, '员', 1,
    12, 1, 1, 0, NULL
WHERE NOT EXISTS (
    SELECT 1 FROM `sys_menu` WHERE `route_name` = 'employee-management'
);

UPDATE `sys_menu`
SET `parent_id` = 0,
    `name` = '员工管理',
    `path` = '/employee-management',
    `component` = NULL,
    `menu_level` = 1,
    `sort_order` = 12,
    `icon` = '员',
    `status` = 1,
    `visible` = 1
WHERE `route_name` = 'employee-management';

-- 菜单：考勤记录 L2
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '考勤记录', 'attendance-records', '/attendance-records',
    'views/AttendanceRecordsView.vue', '考', 2, 1, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'employee-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'attendance-records'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'employee-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '考勤记录',
    child.`path` = '/attendance-records',
    child.`component` = 'views/AttendanceRecordsView.vue',
    child.`icon` = '考',
    child.`menu_level` = 2,
    child.`sort_order` = 1,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'attendance-records';

-- 菜单：员工状态 L2
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '员工状态', 'employee-status', '/employee-status',
    'views/EmployeeStatusView.vue', '态', 2, 2, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'employee-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'employee-status'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'employee-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '员工状态',
    child.`path` = '/employee-status',
    child.`component` = 'views/EmployeeStatusView.vue',
    child.`icon` = '态',
    child.`menu_level` = 2,
    child.`sort_order` = 2,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'employee-status';

-- 菜单：请假管理 L2
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '请假管理', 'leave-records', '/leave-records',
    'views/LeaveRecordsView.vue', '假', 2, 3, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'employee-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'leave-records'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'employee-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '请假管理',
    child.`path` = '/leave-records',
    child.`component` = 'views/LeaveRecordsView.vue',
    child.`icon` = '假',
    child.`menu_level` = 2,
    child.`sort_order` = 3,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'leave-records';

-- 菜单：加班管理 L2
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '加班管理', 'overtime-records', '/overtime-records',
    'views/OvertimeRecordsView.vue', '加', 2, 4, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'employee-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'overtime-records'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'employee-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '加班管理',
    child.`path` = '/overtime-records',
    child.`component` = 'views/OvertimeRecordsView.vue',
    child.`icon` = '加',
    child.`menu_level` = 2,
    child.`sort_order` = 4,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'overtime-records';

-- 菜单：出差管理 L2
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '出差管理', 'trip-records', '/trip-records',
    'views/TripRecordsView.vue', '差', 2, 5, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'employee-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'trip-records'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'employee-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '出差管理',
    child.`path` = '/trip-records',
    child.`component` = 'views/TripRecordsView.vue',
    child.`icon` = '差',
    child.`menu_level` = 2,
    child.`sort_order` = 5,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'trip-records';

-- 菜单：外勤管理 L2
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '外勤管理', 'fieldwork-records', '/fieldwork-records',
    'views/FieldworkRecordsView.vue', '外', 2, 6, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'employee-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'fieldwork-records'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'employee-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '外勤管理',
    child.`path` = '/fieldwork-records',
    child.`component` = 'views/FieldworkRecordsView.vue',
    child.`icon` = '外',
    child.`menu_level` = 2,
    child.`sort_order` = 6,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'fieldwork-records';

-- 菜单：报销管理 L2
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '报销管理', 'reimbursement-records', '/reimbursement-records',
    'views/ReimbursementRecordsView.vue', '报', 2, 7, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'employee-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'reimbursement-records'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'employee-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '报销管理',
    child.`path` = '/reimbursement-records',
    child.`component` = 'views/ReimbursementRecordsView.vue',
    child.`icon` = '报',
    child.`menu_level` = 2,
    child.`sort_order` = 7,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'reimbursement-records';

-- admin 角色补齐全部菜单权限
UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';

-- 旧库迁移：考勤表补充审批状态列与打卡位置经纬度列（新库建表已含这些列，此处仅兜底）
DELIMITER //
DROP PROCEDURE IF EXISTS `ensure_attendance_record_columns`//
CREATE PROCEDURE `ensure_attendance_record_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'attendance_record'
          AND `COLUMN_NAME` = 'status'
    ) THEN
        ALTER TABLE `attendance_record`
            ADD COLUMN `status` VARCHAR(16) NOT NULL DEFAULT 'APPROVED'
                COMMENT 'PENDING 待审批、APPROVED 已通过、REJECTED 已驳回；仅 APPROVED 参与员工状态计算'
                AFTER `remark`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'attendance_record'
          AND `COLUMN_NAME` = 'check_in_longitude'
    ) THEN
        ALTER TABLE `attendance_record`
            ADD COLUMN `check_in_longitude` DECIMAL(10, 6) DEFAULT NULL
                COMMENT '上班打卡位置经度（WGS84），非必填' AFTER `check_in`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'attendance_record'
          AND `COLUMN_NAME` = 'check_in_latitude'
    ) THEN
        ALTER TABLE `attendance_record`
            ADD COLUMN `check_in_latitude` DECIMAL(10, 6) DEFAULT NULL
                COMMENT '上班打卡位置纬度（WGS84），非必填' AFTER `check_in_longitude`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'attendance_record'
          AND `COLUMN_NAME` = 'check_out_longitude'
    ) THEN
        ALTER TABLE `attendance_record`
            ADD COLUMN `check_out_longitude` DECIMAL(10, 6) DEFAULT NULL
                COMMENT '下班打卡位置经度（WGS84），非必填' AFTER `check_out`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'attendance_record'
          AND `COLUMN_NAME` = 'check_out_latitude'
    ) THEN
        ALTER TABLE `attendance_record`
            ADD COLUMN `check_out_latitude` DECIMAL(10, 6) DEFAULT NULL
                COMMENT '下班打卡位置纬度（WGS84），非必填' AFTER `check_out_longitude`;
    END IF;
END//
DELIMITER ;

CALL `ensure_attendance_record_columns`();
DROP PROCEDURE `ensure_attendance_record_columns`;
