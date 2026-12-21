CREATE TABLE IF NOT EXISTS `property_fund` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `name` VARCHAR(128) NOT NULL COMMENT '资金名称',
    `account_name` VARCHAR(128) DEFAULT NULL COMMENT '账户名称',
    `account_number` VARCHAR(128) DEFAULT NULL COMMENT '账户号码',
    `icon` VARCHAR(500) DEFAULT NULL COMMENT 'Emoji 或已上传图标地址',
    `balance` DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '当前余额',
    `manager_staff_id` BIGINT DEFAULT NULL COMMENT '管理人职员 ID',
    `owner_staff_id` BIGINT DEFAULT NULL COMMENT '所属人职员 ID',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
    `status` VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE 或 ARCHIVED',
    `created_by` VARCHAR(255) DEFAULT NULL COMMENT '创建人用户名',
    `creator_type` VARCHAR(16) NOT NULL DEFAULT 'UNKNOWN' COMMENT '创建者身份 ADMIN/STAFF/UNKNOWN',
    `creator_staff_id` BIGINT DEFAULT NULL COMMENT '创建职员 ID，决定个人可见范围',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_property_fund_status_updated` (`status`, `updated_at`),
    KEY `idx_property_fund_manager` (`manager_staff_id`),
    KEY `idx_property_fund_owner` (`owner_staff_id`),
    CONSTRAINT `fk_property_fund_manager` FOREIGN KEY (`manager_staff_id`)
        REFERENCES `sys_staff` (`id`) ON DELETE SET NULL,
    CONSTRAINT `fk_property_fund_owner` FOREIGN KEY (`owner_staff_id`)
        REFERENCES `sys_staff` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='资金账户';

CREATE TABLE IF NOT EXISTS `property_fund_category` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `name` VARCHAR(100) NOT NULL COMMENT '分类名称',
    `description` VARCHAR(255) DEFAULT NULL COMMENT '分类说明',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '显示顺序',
    `status` VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE 或 INACTIVE',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_property_fund_category_name` (`name`),
    KEY `idx_property_fund_category_status_sort` (`status`, `sort_order`, `id`)
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='资金流水分类';

CREATE TABLE IF NOT EXISTS `property_fund_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `fund_id` BIGINT NOT NULL COMMENT '资金账户 ID',
    `action` VARCHAR(16) NOT NULL COMMENT 'CREATE、UPDATE、INCREASE、DECREASE 或 ARCHIVE',
    `amount` DECIMAL(18, 2) DEFAULT NULL COMMENT '本次变动金额',
    `category` VARCHAR(100) DEFAULT NULL COMMENT '资金变动分类',
    `category_id` BIGINT DEFAULT NULL COMMENT '资金分类 ID',
    `responsible_staff_id` BIGINT DEFAULT NULL COMMENT '本次经办负责人职员 ID',
    `proof_image_url` VARCHAR(2000) DEFAULT NULL COMMENT '证明图片链接',
    `location` VARCHAR(255) DEFAULT NULL COMMENT '操作地点',
    `occurred_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '业务发生时间',
    `recipient` VARCHAR(255) DEFAULT NULL COMMENT '收款方',
    `balance_before` DECIMAL(18, 2) NOT NULL COMMENT '变动前余额',
    `balance_after` DECIMAL(18, 2) NOT NULL COMMENT '变动后余额',
    `operator_username` VARCHAR(255) NOT NULL COMMENT '操作人用户名',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '操作说明',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (`id`),
    KEY `idx_property_fund_log_fund_time` (`fund_id`, `created_at`),
    KEY `idx_property_fund_log_occurred` (`occurred_at`, `id`),
    KEY `idx_property_fund_log_category` (`category_id`, `occurred_at`),
    CONSTRAINT `fk_property_fund_log_fund` FOREIGN KEY (`fund_id`)
        REFERENCES `property_fund` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='资金操作流水';

CREATE TABLE IF NOT EXISTS `property_asset` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `parent_id` BIGINT DEFAULT NULL COMMENT '父级资产 ID',
    `name` VARCHAR(128) NOT NULL COMMENT '资产名称',
    `category` VARCHAR(100) DEFAULT NULL COMMENT '资产分类',
    `icon` VARCHAR(500) DEFAULT NULL COMMENT 'Emoji 或已上传图标地址',
    `estimated_value` DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '预估价值',
    `purchase_price` DECIMAL(18, 2) DEFAULT NULL COMMENT '购入金额',
    `purchase_date` DATETIME DEFAULT NULL COMMENT '购入时间',
    `manager_staff_id` BIGINT DEFAULT NULL COMMENT '管理人职员 ID',
    `owner_staff_id` BIGINT DEFAULT NULL COMMENT '所属人职员 ID',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
    `status` VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE、CONSUMED 或 ARCHIVED',
    `created_by` VARCHAR(255) DEFAULT NULL COMMENT '创建人用户名',
    `creator_type` VARCHAR(16) NOT NULL DEFAULT 'UNKNOWN' COMMENT '创建者身份 ADMIN/STAFF/UNKNOWN',
    `creator_staff_id` BIGINT DEFAULT NULL COMMENT '创建职员 ID，决定个人可见范围',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_property_asset_parent` (`parent_id`, `id`),
    KEY `idx_property_asset_status` (`status`, `updated_at`),
    KEY `idx_property_asset_manager` (`manager_staff_id`),
    KEY `idx_property_asset_owner` (`owner_staff_id`),
    CONSTRAINT `fk_property_asset_parent` FOREIGN KEY (`parent_id`)
        REFERENCES `property_asset` (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_property_asset_manager` FOREIGN KEY (`manager_staff_id`)
        REFERENCES `sys_staff` (`id`) ON DELETE SET NULL,
    CONSTRAINT `fk_property_asset_owner` FOREIGN KEY (`owner_staff_id`)
        REFERENCES `sys_staff` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='资产';

CREATE TABLE IF NOT EXISTS `property_asset_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `asset_id` BIGINT NOT NULL COMMENT '资产 ID',
    `action` VARCHAR(16) NOT NULL COMMENT 'CREATE、PURCHASE、UPDATE、CONSUME 或 ARCHIVE',
    `amount` DECIMAL(18, 2) DEFAULT NULL COMMENT '购入金额',
    `value_before` DECIMAL(18, 2) DEFAULT NULL COMMENT '操作前预估价值',
    `value_after` DECIMAL(18, 2) NOT NULL COMMENT '操作后预估价值',
    `status_before` VARCHAR(16) DEFAULT NULL COMMENT '操作前状态',
    `status_after` VARCHAR(16) NOT NULL COMMENT '操作后状态',
    `operator_username` VARCHAR(255) NOT NULL COMMENT '操作人用户名',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '操作说明',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (`id`),
    KEY `idx_property_asset_log_asset_time` (`asset_id`, `created_at`),
    CONSTRAINT `fk_property_asset_log_asset` FOREIGN KEY (`asset_id`)
        REFERENCES `property_asset` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='资产操作记录';

DELIMITER //
DROP PROCEDURE IF EXISTS `ensure_property_fund_log_columns`//
CREATE PROCEDURE `ensure_property_fund_log_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_fund_log'
          AND `COLUMN_NAME` = 'category'
    ) THEN
        ALTER TABLE `property_fund_log`
            ADD COLUMN `category` VARCHAR(100) DEFAULT NULL COMMENT '资金变动分类' AFTER `amount`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_fund_log'
          AND `COLUMN_NAME` = 'category_id'
    ) THEN
        ALTER TABLE `property_fund_log`
            ADD COLUMN `category_id` BIGINT DEFAULT NULL COMMENT '资金分类 ID' AFTER `category`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_fund_log'
          AND `COLUMN_NAME` = 'responsible_staff_id'
    ) THEN
        ALTER TABLE `property_fund_log`
            ADD COLUMN `responsible_staff_id` BIGINT DEFAULT NULL COMMENT '本次经办负责人职员 ID' AFTER `category_id`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_fund_log'
          AND `COLUMN_NAME` = 'proof_image_url'
    ) THEN
        ALTER TABLE `property_fund_log`
            ADD COLUMN `proof_image_url` VARCHAR(2000) DEFAULT NULL COMMENT '证明图片链接' AFTER `responsible_staff_id`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_fund_log'
          AND `COLUMN_NAME` = 'location'
    ) THEN
        ALTER TABLE `property_fund_log`
            ADD COLUMN `location` VARCHAR(255) DEFAULT NULL COMMENT '操作地点' AFTER `proof_image_url`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_fund_log'
          AND `COLUMN_NAME` = 'occurred_at'
    ) THEN
        ALTER TABLE `property_fund_log`
            ADD COLUMN `occurred_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '业务发生时间' AFTER `location`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_fund_log'
          AND `COLUMN_NAME` = 'recipient'
    ) THEN
        ALTER TABLE `property_fund_log`
            ADD COLUMN `recipient` VARCHAR(255) DEFAULT NULL COMMENT '收款方' AFTER `occurred_at`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`STATISTICS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_fund_log'
          AND `INDEX_NAME` = 'idx_property_fund_log_category'
    ) THEN
        ALTER TABLE `property_fund_log`
            ADD KEY `idx_property_fund_log_category` (`category_id`, `occurred_at`);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`STATISTICS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_fund_log'
          AND `INDEX_NAME` = 'idx_property_fund_log_occurred'
    ) THEN
        ALTER TABLE `property_fund_log`
            ADD KEY `idx_property_fund_log_occurred` (`occurred_at`, `id`);
    END IF;
END//
DELIMITER ;

CALL `ensure_property_fund_log_columns`();
DROP PROCEDURE `ensure_property_fund_log_columns`;

INSERT INTO `property_fund_category` (`name`, `description`, `sort_order`, `status`)
VALUES
    ('工资', '工资及薪酬支出', 1, 'ACTIVE'),
    ('办公', '办公日常支出', 2, 'ACTIVE'),
    ('采购', '物品及服务采购', 3, 'ACTIVE'),
    ('差旅', '出差及交通住宿支出', 4, 'ACTIVE'),
    ('报销', '员工报销款项', 5, 'ACTIVE'),
    ('其他', '其他资金变动', 6, 'ACTIVE')
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`);

UPDATE `property_fund_log` AS log
JOIN `property_fund_category` AS category ON category.`name` = log.`category`
SET log.`category_id` = category.`id`
WHERE log.`category_id` IS NULL;

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    0, '财产管理', 'property-management', '/property-management', NULL, '财', 1,
    10, 1, 1, 0, NULL
WHERE NOT EXISTS (
    SELECT 1 FROM `sys_menu` WHERE `route_name` = 'property-management'
);

UPDATE `sys_menu`
SET `parent_id` = 0,
    `menu_level` = 1,
    `sort_order` = 10,
    `name` = '财产管理',
    `path` = '/property-management',
    `component` = NULL,
    `icon` = '财',
    `status` = 1,
    `visible` = 1
WHERE `route_name` = 'property-management';

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '资产管理', 'property-assets', '/property-assets',
    'views/PropertyAssetsView.vue', '资', 2, 1, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'property-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'property-assets'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'property-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '资产管理',
    child.`path` = '/property-assets',
    child.`component` = 'views/PropertyAssetsView.vue',
    child.`icon` = '资',
    child.`menu_level` = 2,
    child.`sort_order` = 1,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'property-assets';

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '资金管理', 'property-funds', '/property-funds',
    'views/PropertyFundsView.vue', '金', 2, 2, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'property-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'property-funds'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'property-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '资金管理',
    child.`path` = '/property-funds',
    child.`component` = 'views/PropertyFundsView.vue',
    child.`icon` = '金',
    child.`menu_level` = 2,
    child.`sort_order` = 2,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'property-funds';

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '财产流水', 'property-logs', '/property-logs',
    'views/PropertyLogsView.vue', '记', 2, 3, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'property-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'property-logs'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'property-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '财产流水',
    child.`path` = '/property-logs',
    child.`component` = 'views/PropertyLogsView.vue',
    child.`icon` = '记',
    child.`menu_level` = 2,
    child.`sort_order` = 3,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'property-logs';

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '分类管理', 'property-categories', '/property-categories',
    'views/PropertyCategoriesView.vue', '类', 2, 4, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'property-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'property-categories'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'property-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '分类管理',
    child.`path` = '/property-categories',
    child.`component` = 'views/PropertyCategoriesView.vue',
    child.`icon` = '类',
    child.`menu_level` = 2,
    child.`sort_order` = 4,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'property-categories';

UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';

CREATE TABLE IF NOT EXISTS `property_reservation` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `name` VARCHAR(150) NOT NULL COMMENT '预定物品名称',
    `image_url` VARCHAR(1000) DEFAULT NULL COMMENT '物品图片链接（本地 /public/images/... 或外部图片 URL）',
    `customer` VARCHAR(100) DEFAULT NULL COMMENT '客户/预定方',
    `contact` VARCHAR(64) DEFAULT NULL COMMENT '联系方式',
    `status` VARCHAR(32) NOT NULL DEFAULT 'UNPUBLISHED' COMMENT 'UNPUBLISHED、RESERVING、PRODUCING、FINAL_PAYMENT 或 COMPLETED',
    `total_amount` DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '总金额',
    `deposit_amount` DECIMAL(18, 2) DEFAULT NULL COMMENT '定金',
    `start_date` DATE DEFAULT NULL COMMENT '开始日期',
    `expected_date` DATE DEFAULT NULL COMMENT '预计交付日期',
    `owner_staff_id` BIGINT DEFAULT NULL COMMENT '负责人职员 ID',
    `description` VARCHAR(1000) DEFAULT NULL COMMENT '说明',
    `remark` VARCHAR(1000) DEFAULT NULL COMMENT '备注',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序',
    `created_by` VARCHAR(255) DEFAULT NULL COMMENT '创建人用户名',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_property_reservation_status` (`status`, `updated_at`),
    KEY `idx_property_reservation_owner` (`owner_staff_id`),
    CONSTRAINT `fk_property_reservation_owner` FOREIGN KEY (`owner_staff_id`)
        REFERENCES `sys_staff` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='预定物品跟踪';

DELIMITER //
DROP PROCEDURE IF EXISTS `ensure_property_reservation_schema`//
CREATE PROCEDURE `ensure_property_reservation_schema`()
BEGIN
    IF EXISTS (
        SELECT 1 FROM `information_schema`.`TABLE_CONSTRAINTS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_reservation'
          AND `CONSTRAINT_NAME` = 'fk_property_reservation_parent'
    ) THEN
        ALTER TABLE `property_reservation` DROP FOREIGN KEY `fk_property_reservation_parent`;
    END IF;

    IF EXISTS (
        SELECT 1 FROM `information_schema`.`STATISTICS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_reservation'
          AND `INDEX_NAME` = 'idx_property_reservation_parent'
    ) THEN
        ALTER TABLE `property_reservation` DROP KEY `idx_property_reservation_parent`;
    END IF;

    IF EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_reservation'
          AND `COLUMN_NAME` = 'parent_id'
    ) THEN
        ALTER TABLE `property_reservation` DROP COLUMN `parent_id`;
    END IF;

    IF EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_reservation'
          AND `COLUMN_NAME` = 'relation_type'
    ) THEN
        ALTER TABLE `property_reservation` DROP COLUMN `relation_type`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'property_reservation'
          AND `COLUMN_NAME` = 'image_url'
    ) THEN
        ALTER TABLE `property_reservation`
            ADD COLUMN `image_url` VARCHAR(1000) DEFAULT NULL
            COMMENT '物品图片链接（本地 /public/images/... 或外部图片 URL）' AFTER `name`;
    END IF;
END//
DELIMITER ;

CALL `ensure_property_reservation_schema`();
DROP PROCEDURE `ensure_property_reservation_schema`;

CREATE TABLE IF NOT EXISTS `property_reservation_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `reservation_id` BIGINT NOT NULL COMMENT '预定项 ID',
    `action` VARCHAR(16) NOT NULL COMMENT 'CREATE、UPDATE 或 STATUS',
    `status_before` VARCHAR(32) DEFAULT NULL COMMENT '操作前状态',
    `status_after` VARCHAR(32) DEFAULT NULL COMMENT '操作后状态',
    `operator_username` VARCHAR(255) NOT NULL COMMENT '操作人用户名',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '操作说明',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (`id`),
    KEY `idx_property_reservation_log_res_time` (`reservation_id`, `created_at`),
    CONSTRAINT `fk_property_reservation_log_res` FOREIGN KEY (`reservation_id`)
        REFERENCES `property_reservation` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='预定操作记录';

CREATE TABLE IF NOT EXISTS `property_subscription` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `name` VARCHAR(150) NOT NULL COMMENT '订阅名称',
    `url` VARCHAR(1000) DEFAULT NULL COMMENT '订阅地址',
    `price` DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '价格',
    `usage_amount` DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '当前用量',
    `total_amount` DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '总量',
    `start_date` DATE DEFAULT NULL COMMENT '开始日期',
    `end_date` DATE DEFAULT NULL COMMENT '结束日期',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
    `created_by` VARCHAR(255) DEFAULT NULL COMMENT '创建人用户名',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_property_subscription_end` (`end_date`, `id`),
    KEY `idx_property_subscription_updated` (`updated_at`, `id`)
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='虚拟订阅物';

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '预定管理', 'property-reservations', '/property-reservations',
    'views/PropertyReservationsView.vue', '定', 2, 5, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'property-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'property-reservations'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'property-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '预定管理',
    child.`path` = '/property-reservations',
    child.`component` = 'views/PropertyReservationsView.vue',
    child.`icon` = '定',
    child.`menu_level` = 2,
    child.`sort_order` = 5,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'property-reservations';

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '订阅管理', 'property-subscriptions', '/property-subscriptions',
    'views/PropertySubscriptionsView.vue', '阅', 2, 6, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'property-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'property-subscriptions'
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'property-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '订阅管理',
    child.`path` = '/property-subscriptions',
    child.`component` = 'views/PropertySubscriptionsView.vue',
    child.`icon` = '阅',
    child.`menu_level` = 2,
    child.`sort_order` = 6,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` = 'property-subscriptions';

UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';
