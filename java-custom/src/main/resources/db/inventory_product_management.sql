-- 库存管理 & 商品管理模块：建表 + 菜单 + admin 角色菜单权限

-- 1) 库存表
CREATE TABLE IF NOT EXISTS `biz_inventory` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `sku` VARCHAR(120) NOT NULL COMMENT 'SKU',
    `product_name` VARCHAR(200) NOT NULL COMMENT '商品名',
    `spec` VARCHAR(100) DEFAULT NULL COMMENT '规格',
    `color` VARCHAR(60) DEFAULT NULL COMMENT '颜色',
    `size` VARCHAR(60) DEFAULT NULL COMMENT '大小',
    `warehouse` VARCHAR(120) NOT NULL COMMENT '仓库名称',
    `warehouse_location` VARCHAR(120) DEFAULT NULL COMMENT '库位',
    `warehouse_keeper` VARCHAR(100) DEFAULT NULL COMMENT '仓管员',
    `quantity` INT NOT NULL DEFAULT 0 COMMENT '库存数量',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
    `created_at` DATETIME NOT NULL COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_biz_inventory_sku_warehouse` (`sku`, `warehouse`),
    KEY `idx_biz_inventory_product_name` (`product_name`)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存管理表';

-- 2) 商品表
CREATE TABLE IF NOT EXISTS `biz_product` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `sku` VARCHAR(120) NOT NULL COMMENT 'SKU',
    `name` VARCHAR(200) NOT NULL COMMENT '商品名',
    `main_image` VARCHAR(500) DEFAULT NULL COMMENT '主图地址',
    `front_url` VARCHAR(500) DEFAULT NULL COMMENT '前台链接',
    `back_url` VARCHAR(500) DEFAULT NULL COMMENT '后台链接',
    `inventory_id` BIGINT DEFAULT NULL COMMENT '绑定的库存记录 ID',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
    `created_at` DATETIME NOT NULL COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_biz_product_sku` (`sku`),
    KEY `idx_biz_product_inventory` (`inventory_id`)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品管理表';

-- 3) 库存出入库流水表
CREATE TABLE IF NOT EXISTS `biz_inventory_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `inventory_id` BIGINT NOT NULL COMMENT '库存记录 ID',
    `sku` VARCHAR(120) NOT NULL COMMENT 'SKU',
    `product_name` VARCHAR(200) NOT NULL COMMENT '商品名',
    `spec` VARCHAR(100) DEFAULT NULL COMMENT '规格',
    `color` VARCHAR(60) DEFAULT NULL COMMENT '颜色',
    `size` VARCHAR(60) DEFAULT NULL COMMENT '大小',
    `warehouse` VARCHAR(120) NOT NULL COMMENT '仓库名称',
    `warehouse_location` VARCHAR(120) DEFAULT NULL COMMENT '库位',
    `change_type` VARCHAR(20) NOT NULL COMMENT '流水类型：INCREASE 入库 / DECREASE 出库',
    `quantity` INT NOT NULL COMMENT '本次变动数量（正数绝对值）',
    `before_quantity` INT NOT NULL DEFAULT 0 COMMENT '变动前库存',
    `after_quantity` INT NOT NULL DEFAULT 0 COMMENT '变动后库存',
    `operator` VARCHAR(100) DEFAULT NULL COMMENT '操作人',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
    `created_at` DATETIME NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_biz_inventory_log_inventory` (`inventory_id`),
    KEY `idx_biz_inventory_log_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存出入库流水表';

-- 若历史环境已建表但缺少 remark 字段，请执行：
-- ALTER TABLE `biz_inventory_log` ADD COLUMN `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注' AFTER `operator`;

-- 4) 菜单：市场管理（一级）及 库存管理 / 商品管理（二级）
INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    0, '市场管理', 'market-management', '/market-management', NULL, '市', 1,
    13, 1, 1, 0, NULL
WHERE NOT EXISTS (
    SELECT 1 FROM `sys_menu` WHERE `route_name` = 'market-management'
);

UPDATE `sys_menu`
SET `parent_id` = 0,
    `name` = '市场管理',
    `path` = '/market-management',
    `component` = NULL,
    `icon` = '市',
    `menu_level` = 1,
    `sort_order` = 13,
    `status` = 1,
    `visible` = 1,
    `keep_alive` = 0
WHERE `route_name` = 'market-management';

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '库存管理', 'inventory', '/inventory',
    'views/InventoryView.vue', '库', 2, 1, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'market-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` = 'inventory'
  );

INSERT INTO `sys_menu`
    (`parent_id`, `name`, `route_name`, `path`, `component`, `icon`, `menu_level`,
     `sort_order`, `status`, `visible`, `keep_alive`, `permission`)
SELECT
    parent.`id`, '商品管理', 'products', '/products',
    'views/ProductsView.vue', '品', 2, 2, 1, 1, 0, NULL
FROM `sys_menu` AS parent
WHERE parent.`route_name` = 'market-management'
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` WHERE `route_name` IN ('products', 'product-management')
  );

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'market-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '库存管理',
    child.`path` = '/inventory',
    child.`component` = 'views/InventoryView.vue',
    child.`icon` = '库',
    child.`menu_level` = 2,
    child.`sort_order` = 1,
    child.`status` = 1,
    child.`visible` = 1,
    child.`keep_alive` = 0
WHERE child.`route_name` = 'inventory';

UPDATE `sys_menu` AS child
JOIN `sys_menu` AS parent ON parent.`route_name` = 'market-management'
SET child.`parent_id` = parent.`id`,
    child.`name` = '商品管理',
    child.`path` = '/products',
    child.`component` = 'views/ProductsView.vue',
    child.`icon` = '品',
    child.`menu_level` = 2,
    child.`sort_order` = 2,
    child.`status` = 1,
    child.`visible` = 1,
    child.`keep_alive` = 0
WHERE child.`route_name` IN ('products', 'product-management');

-- 5) admin 角色补齐全部菜单权限
UPDATE `sys_role`
SET `menu` = (
    SELECT CONCAT('[', GROUP_CONCAT(`id` ORDER BY `id` SEPARATOR ','), ']')
    FROM `sys_menu`
)
WHERE `id` = 0 AND `name` = 'admin';
