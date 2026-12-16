CREATE TABLE IF NOT EXISTS `datacenter_site` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `name` VARCHAR(120) NOT NULL COMMENT '场地名称',
    `address` VARCHAR(255) DEFAULT NULL COMMENT '场地地址',
    `longitude` DECIMAL(10, 6) DEFAULT NULL COMMENT '经度（WGS84）',
    `latitude` DECIMAL(10, 6) DEFAULT NULL COMMENT '纬度（WGS84）',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '场地说明',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_datacenter_site_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='机房场地';

CREATE TABLE IF NOT EXISTS `datacenter_server` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `name` VARCHAR(150) NOT NULL COMMENT '服务器名称',
    `ip_address` VARCHAR(45) NOT NULL COMMENT '服务器 IPv4 或 IPv6 地址',
    `network_type` VARCHAR(16) NOT NULL COMMENT 'PUBLIC 或 INTERNAL',
    `site_id` BIGINT DEFAULT NULL COMMENT '所属场地 ID',
    `description` VARCHAR(1000) DEFAULT NULL COMMENT '服务器说明',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_datacenter_server_site` (`site_id`, `name`),
    KEY `idx_datacenter_server_network` (`network_type`),
    CONSTRAINT `fk_datacenter_server_site` FOREIGN KEY (`site_id`)
        REFERENCES `datacenter_site` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='机房服务器';

CREATE TABLE IF NOT EXISTS `datacenter_server_service` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `server_id` BIGINT NOT NULL COMMENT '所属服务器 ID',
    `name` VARCHAR(120) NOT NULL COMMENT '服务名称',
    `port` INT NOT NULL COMMENT 'TCP 服务端口',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '服务说明',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '显示顺序',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_datacenter_service_server_port` (`server_id`, `port`),
    KEY `idx_datacenter_service_server_sort` (`server_id`, `sort_order`, `id`),
    CONSTRAINT `fk_datacenter_service_server` FOREIGN KEY (`server_id`)
        REFERENCES `datacenter_server` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='服务器已登记服务及端口';

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT 0, '机房管理', 'datacenter-management', '/datacenter-management', NULL, '机', 1,
       11, 1, 1, 0, NULL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `route_name` = 'datacenter-management');

UPDATE `sys_menu`
SET `parent_id` = 0,
    `name` = '机房管理',
    `path` = '/datacenter-management',
    `component` = NULL,
    `menu_level` = 1,
    `sort_order` = 11,
    `icon` = '机',
    `status` = 1,
    `visible` = 1
WHERE `route_name` = 'datacenter-management';

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT parent.`id`, '服务器管理', 'datacenter-servers', '/datacenter-servers',
       'views/DatacenterServersView.vue', '服', 2, 1, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'datacenter-management'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `route_name` = 'datacenter-servers');

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT parent.`id`, '场地管理', 'datacenter-sites', '/datacenter-sites',
       'views/DatacenterSitesView.vue', '场', 2, 2, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'datacenter-management'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `route_name` = 'datacenter-sites');

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'datacenter-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = CASE child.`route_name`
        WHEN 'datacenter-servers' THEN '服务器管理' ELSE '场地管理' END,
    child.`path` = CASE child.`route_name`
        WHEN 'datacenter-servers' THEN '/datacenter-servers' ELSE '/datacenter-sites' END,
    child.`component` = CASE child.`route_name`
        WHEN 'datacenter-servers' THEN 'views/DatacenterServersView.vue'
        ELSE 'views/DatacenterSitesView.vue' END,
    child.`icon` = CASE child.`route_name`
        WHEN 'datacenter-servers' THEN '服' ELSE '场' END,
    child.`menu_level` = 2,
    child.`sort_order` = CASE child.`route_name`
        WHEN 'datacenter-servers' THEN 1 ELSE 2 END,
    child.`status` = 1,
    child.`visible` = 1
WHERE child.`route_name` IN ('datacenter-servers', 'datacenter-sites');

UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';

DELIMITER //
DROP PROCEDURE IF EXISTS `ensure_datacenter_site_location_columns`//
CREATE PROCEDURE `ensure_datacenter_site_location_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'datacenter_site'
          AND `COLUMN_NAME` = 'longitude'
    ) THEN
        ALTER TABLE `datacenter_site`
            ADD COLUMN `longitude` DECIMAL(10, 6) DEFAULT NULL COMMENT '经度（WGS84）' AFTER `address`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM `information_schema`.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME` = 'datacenter_site'
          AND `COLUMN_NAME` = 'latitude'
    ) THEN
        ALTER TABLE `datacenter_site`
            ADD COLUMN `latitude` DECIMAL(10, 6) DEFAULT NULL COMMENT '纬度（WGS84）' AFTER `longitude`;
    END IF;
END//
DELIMITER ;

CALL `ensure_datacenter_site_location_columns`();
DROP PROCEDURE `ensure_datacenter_site_location_columns`;
