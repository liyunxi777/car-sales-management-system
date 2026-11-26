-- ============================================================
-- 汽车销售管理系统 · 业务表结构脚本（schema.sql）
-- 对应需求文档 6.1 实体关系 / 6.2 字段字典 / 6.6 数据约束，与 CLAUDE.md 2.5 保持一致
--
-- 版本：v1.3（2026-11-26）
-- 执行顺序：1) schema.sql   2) dict.sql   3) init.sql
-- 字符集：utf8mb4 / utf8mb4_general_ci；引擎 InnoDB
--
-- 统一约定（CLAUDE.md 2.5）：
--   1. 主键 `id BIGINT AUTO_INCREMENT`；业务表带审计字段
--        create_by/create_time/update_by/update_time/deleted(0 未删除、1 已删除)
--      需要并发控制的表（车辆、库存预警、回访任务）加 `version INT NOT NULL DEFAULT 0` 乐观锁。
--   2. 删除一律逻辑删除；唯一约束统一写成「业务键 + deleted（0 未删除 / 1 已删除）」：
--        uk_employee_account (account, deleted)     —— 账号在未删除记录中唯一
--        uk_vehicle_vin      (vin_code, deleted)    —— VIN 在未删除记录中唯一
--      这正是 MyBatis-Plus 逻辑删除场景的标准写法：未删除行 deleted=0 参与唯一性判定，
--      已删除行 deleted=1，同一业务键只能被删除一次；再次录入相同业务键不会与已删除行冲突。
--      （未采用「生成列 + 唯一索引」方案：MySQL 8.0 禁止生成列引用 AUTO_INCREMENT 列，ERROR 3109。）
--   3. 不建物理外键，关联字段建普通索引；状态/类型字段用 TINYINT/CHAR/VARCHAR 存编码，
--      编码含义见 dict.sql（t_dict / t_dict_item）与需求文档 6.4.1 / 6.5。
--   4. 金额统一 DECIMAL(12,2)（单位：元）且不允许负数；单价类可空字段允许 NULL 表示「未填」。
--   5. 日期时间统一 DATETIME；「日期」类字段（如交车日期）用 DATE。
--   6. 本脚本可重复执行（按外键无关顺序 DROP + CREATE），执行前请确认数据可丢弃。
-- ============================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ------------------------------------------------------------
-- 0. 库
-- ------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS `car_sales` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `car_sales`;

-- ------------------------------------------------------------
-- 依赖顺序倒序删除
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `t_export_task`;
DROP TABLE IF EXISTS `t_message`;
DROP TABLE IF EXISTS `t_stock_log`;
DROP TABLE IF EXISTS `t_stock_alert`;
DROP TABLE IF EXISTS `t_revisit_record`;
DROP TABLE IF EXISTS `t_revisit_task`;
DROP TABLE IF EXISTS `t_contract`;
DROP TABLE IF EXISTS `t_order_log`;
DROP TABLE IF EXISTS `t_sales_order`;
DROP TABLE IF EXISTS `t_follow_record`;
DROP TABLE IF EXISTS `t_customer`;
DROP TABLE IF EXISTS `t_vehicle_image`;
DROP TABLE IF EXISTS `t_vehicle`;
DROP TABLE IF EXISTS `t_vehicle_model`;
DROP TABLE IF EXISTS `t_brand`;
DROP TABLE IF EXISTS `t_employee`;

-- ============================================================
-- 一、后台与基础数据
-- ============================================================

-- 1. 员工（角色：1 管理员 / 2 销售顾问 / 3 库存管理员 / 4 财务人员）
--    角色用字符串存，便于与 CLAUDE.md 的 Role.ADMIN 等常量一一对应；
--    字段类型与 6.4.1 的 TINYINT 约定不同，属于「统一枚举」受控例外，见 2.5。
CREATE TABLE `t_employee` (
  `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '员工ID',
  `name`            VARCHAR(32)  NOT NULL COMMENT '姓名',
  `account`         VARCHAR(32)  NOT NULL COMMENT '登录账号，全局唯一',
  `password`        VARCHAR(100) NOT NULL COMMENT '密码（BCrypt 密文，60 位，预留长度）',
  `role`            VARCHAR(16)  NOT NULL COMMENT '角色：ADMIN/SALES/STOCK/FINANCE',
  `phone`           VARCHAR(20)  NOT NULL COMMENT '联系电话',
  `status`          TINYINT      NOT NULL DEFAULT 1 COMMENT '员工状态 EmployeeStatus：1 在职、0 停用',
  `login_fail_count` INT         NOT NULL DEFAULT 0 COMMENT '连续登录失败次数，登录成功清零',
  `lock_until`      DATETIME     DEFAULT NULL COMMENT '锁定截止时间，NULL 表示未锁定',
  `must_change_pwd` TINYINT      NOT NULL DEFAULT 1 COMMENT '是否需强制修改密码：1 是、0 否',
  `token_version`   INT          NOT NULL DEFAULT 0 COMMENT '令牌版本号，改密/停用/改角色时 +1，使旧 token 失效',
  `pwd_update_time` DATETIME     DEFAULT NULL COMMENT '最近一次修改密码时间',
  `last_login_time` DATETIME     DEFAULT NULL COMMENT '最近一次登录时间',
  `remark`          VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `create_by`       VARCHAR(64)  DEFAULT NULL COMMENT '创建人',
  `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`       VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_employee_account` (`account`, `deleted`),
  KEY `idx_employee_role` (`role`),
  KEY `idx_employee_status` (`status`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='员工';

-- 2. 品牌
CREATE TABLE `t_brand` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '品牌ID',
  `brand_name`  VARCHAR(64)  NOT NULL COMMENT '品牌名称，全局唯一',
  `logo_path`   VARCHAR(255) DEFAULT NULL COMMENT 'Logo 相对路径（P2）',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT 'EnableStatus：1 启用、0 停用',
  `sort_no`     INT          NOT NULL DEFAULT 0 COMMENT '排序号',
  `remark`      VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `create_by`   VARCHAR(64)  DEFAULT NULL COMMENT '创建人',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`   VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_brand_name` (`brand_name`, `deleted`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='品牌';

-- 3. 车型（库存预警上下限按车型配置，NULL 时用 application.yml 默认值兜底）
CREATE TABLE `t_vehicle_model` (
  `id`              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '车型ID',
  `brand_id`        BIGINT        NOT NULL COMMENT '品牌ID',
  `model_name`      VARCHAR(64)   NOT NULL COMMENT '车型名称，同一品牌下唯一',
  `price_min`       DECIMAL(12,2) DEFAULT NULL COMMENT '指导价区间下限（元）',
  `price_max`       DECIMAL(12,2) DEFAULT NULL COMMENT '指导价区间上限（元）',
  `stock_alert_min` INT           DEFAULT NULL COMMENT '库存预警下限（低于即预警）；NULL 用系统默认值',
  `stock_alert_max` INT           DEFAULT NULL COMMENT '库存预警上限（高于即提醒积压）；NULL 用系统默认值',
  `status`          TINYINT       NOT NULL DEFAULT 1 COMMENT 'EnableStatus：1 启用、0 停用',
  `remark`          VARCHAR(255)  DEFAULT NULL COMMENT '备注',
  `create_by`       VARCHAR(64)   DEFAULT NULL COMMENT '创建人',
  `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`       VARCHAR(64)   DEFAULT NULL COMMENT '更新人',
  `update_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`         TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_model_brand_name` (`brand_id`, `model_name`, `deleted`),
  KEY `idx_model_status` (`status`),
  CONSTRAINT `ck_model_price` CHECK (`price_min` IS NULL OR `price_max` IS NULL OR `price_min` <= `price_max`),
  CONSTRAINT `ck_model_alert` CHECK (`stock_alert_min` IS NULL OR `stock_alert_max` IS NULL OR `stock_alert_min` <= `stock_alert_max`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='车型';

-- ============================================================
-- 二、车辆与库存
-- ============================================================

-- 4. 车辆档案（库存状态见 6.4；VIN 全局唯一；被占用的状态由订单流程原子更新）
CREATE TABLE `t_vehicle` (
  `id`              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '车辆ID',
  `model_id`        BIGINT        NOT NULL COMMENT '车型ID',
  `vin_code`        CHAR(17)      NOT NULL COMMENT '车架号 VIN，全局唯一（^[A-HJ-NPR-Z0-9]{17}$）',
  `color`           VARCHAR(32)   NOT NULL COMMENT '车身颜色',
  `fuel_type`       TINYINT       NOT NULL COMMENT 'FuelType：1 汽油、2 柴油、3 混动、4 纯电',
  `gearbox_type`    TINYINT       NOT NULL COMMENT 'GearboxType：1 手动、2 自动',
  `guide_price`     DECIMAL(12,2) NOT NULL COMMENT '指导价（元）',
  `sale_price`      DECIMAL(12,2) NOT NULL COMMENT '档案销售价（元），仅作参考，成交价以订单为准',
  `engine_no`       VARCHAR(32)   DEFAULT NULL COMMENT '发动机号（P1）',
  `produce_date`    DATE          DEFAULT NULL COMMENT '生产日期（P1）',
  `inbound_date`    DATE          NOT NULL COMMENT '入库日期',
  `status`          TINYINT       NOT NULL DEFAULT 1 COMMENT '车辆库存状态：1 在库、2 已预定、3 已售、4 停售/异常',
  `version`         INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号（防一车多卖）',
  `remark`          VARCHAR(500)  DEFAULT NULL COMMENT '备注',
  `create_by`       VARCHAR(64)   DEFAULT NULL COMMENT '创建人',
  `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`       VARCHAR(64)   DEFAULT NULL COMMENT '更新人',
  `update_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`         TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_vehicle_vin` (`vin_code`, `deleted`),
  KEY `idx_vehicle_model` (`model_id`),
  KEY `idx_vehicle_status` (`status`),
  KEY `idx_vehicle_color` (`color`),
  KEY `idx_vehicle_inbound` (`inbound_date`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='车辆档案';

-- 5. 车辆图片（多图子表，FR-2.3）
CREATE TABLE `t_vehicle_image` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '图片ID',
  `vehicle_id`  BIGINT       NOT NULL COMMENT '车辆ID',
  `file_path`   VARCHAR(255) NOT NULL COMMENT '相对存储路径（UUID 文件名）',
  `file_name`   VARCHAR(128) DEFAULT NULL COMMENT '原始文件名（仅展示用，不用于落盘）',
  `file_size`   BIGINT       DEFAULT NULL COMMENT '文件大小（字节）',
  `sort_no`     INT          NOT NULL DEFAULT 0 COMMENT '排序号，首图用于列表缩略图',
  `create_by`   VARCHAR(64)  DEFAULT NULL COMMENT '创建人',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`   VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_image_vehicle` (`vehicle_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='车辆图片';

-- 6. 库存预警（按「车型 + 预警类型」唯一，upsert 维护，CLAUDE.md 2.5）
CREATE TABLE `t_stock_alert` (
  `id`                    BIGINT      NOT NULL AUTO_INCREMENT COMMENT '预警ID',
  `model_id`              BIGINT      NOT NULL COMMENT '车型ID',
  `alert_type`            TINYINT     NOT NULL COMMENT 'AlertType：1 低于下限、2 高于上限',
  `current_stock`         INT         NOT NULL COMMENT '触发时的在库数量',
  `threshold_value`       INT         NOT NULL COMMENT '触发时的阈值（车型配置或系统默认）',
  `handle_status`         TINYINT     NOT NULL DEFAULT 1 COMMENT 'AlertHandleStatus：1 未处理、2 已处理',
  `alert_time`            DATETIME    NOT NULL COMMENT '最近一次触发时间',
  `handled_by`            BIGINT      DEFAULT NULL COMMENT '处理人员工ID',
  `handled_time`          DATETIME    DEFAULT NULL COMMENT '处理时间',
  `remark`                VARCHAR(255) DEFAULT NULL COMMENT '处理说明',
  `version`               INT         NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `create_by`             VARCHAR(64) DEFAULT NULL COMMENT '创建人（系统任务留空）',
  `create_time`           DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`             VARCHAR(64) DEFAULT NULL COMMENT '更新人',
  `update_time`           DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`               TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_model_type` (`model_id`, `alert_type`),
  KEY `idx_alert_status` (`handle_status`, `alert_time`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='库存预警';

-- 7. 库存变动日志（FR-4.5，随车辆状态变更同事务写入）
CREATE TABLE `t_stock_log` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `vehicle_id`   BIGINT       NOT NULL COMMENT '车辆ID',
  `before_status` TINYINT     DEFAULT NULL COMMENT '变动前库存状态，NULL 表示新增入库',
  `after_status` TINYINT      NOT NULL COMMENT '变动后库存状态',
  `reason`       TINYINT      NOT NULL COMMENT 'StockChangeReason：1 入库、2 订单提交、3 撤回、4 驳回、5 取消、6 收款完成、7 手工停售、8 手工恢复',
  `order_id`     BIGINT       DEFAULT NULL COMMENT '关联订单ID（原因非订单类时为空）',
  `remark`       VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `create_by`    VARCHAR(64)  DEFAULT NULL COMMENT '操作人',
  `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  `update_by`    VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  `update_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_stock_log_vehicle` (`vehicle_id`, `create_time`),
  KEY `idx_stock_log_order` (`order_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='库存变动日志';

-- ============================================================
-- 三、客户与跟进
-- ============================================================

-- 8. 客户（归属销售顾问唯一；同一顾问名下手机号唯一，跨顾问可重复）
CREATE TABLE `t_customer` (
  `id`               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '客户ID',
  `name`             VARCHAR(32)   NOT NULL COMMENT '客户姓名',
  `gender`           TINYINT       NOT NULL DEFAULT 0 COMMENT '性别 Gender：1 男、2 女、0 未知（字典 Gender 见需求 6.4.2）',
  `phone`            VARCHAR(20)   NOT NULL COMMENT '联系电话（^1[3-9]\\d{9}$）',
  `intent_brand_id`  BIGINT        DEFAULT NULL COMMENT '意向品牌ID',
  `intent_model_id`  BIGINT        DEFAULT NULL COMMENT '意向车型ID',
  `intent_level`     CHAR(1)       NOT NULL DEFAULT 'C' COMMENT 'IntentLevel：H 高、A 中、B 低、C 无明确意向',
  `source`           TINYINT       NOT NULL COMMENT 'CustomerSource：1 门店进店、2 电话咨询、3 网络平台、4 老客户转介绍、5 其他',
  `status`           TINYINT       NOT NULL DEFAULT 1 COMMENT 'CustomerStatus：1 跟进中、2 已成交、3 已流失',
  `sales_id`         BIGINT        NOT NULL COMMENT '归属销售顾问ID（t_employee.id）',
  `next_follow_time` DATETIME      DEFAULT NULL COMMENT '下次跟进时间（"今日待跟进"提醒依据）',
  `deal_time`        DATETIME      DEFAULT NULL COMMENT '成交时间（订单收款确认时写入）',
  `remark`           VARCHAR(500)  DEFAULT NULL COMMENT '备注',
  `create_by`        VARCHAR(64)   DEFAULT NULL COMMENT '创建人',
  `create_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`        VARCHAR(64)   DEFAULT NULL COMMENT '更新人',
  `update_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`          TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_customer_sales_phone` (`sales_id`, `phone`, `deleted`),
  KEY `idx_customer_sales` (`sales_id`),
  KEY `idx_customer_status` (`status`),
  KEY `idx_customer_level` (`intent_level`),
  KEY `idx_customer_next_follow` (`next_follow_time`),
  KEY `idx_customer_intent_model` (`intent_model_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='客户';

-- 9. 跟进记录
CREATE TABLE `t_follow_record` (
  `id`               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '记录ID',
  `customer_id`      BIGINT       NOT NULL COMMENT '客户ID',
  `sales_id`         BIGINT       NOT NULL COMMENT '跟进人员工ID',
  `follow_way`       TINYINT      NOT NULL COMMENT 'FollowWay：1 电话、2 微信、3 到店、4 试驾、5 其他',
  `content`          VARCHAR(1000) NOT NULL COMMENT '跟进内容',
  `follow_time`      DATETIME     NOT NULL COMMENT '跟进时间',
  `next_follow_time` DATETIME     DEFAULT NULL COMMENT '本次约定的下次跟进时间',
  `create_by`        VARCHAR(64)  DEFAULT NULL COMMENT '创建人',
  `create_time`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`        VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  `update_time`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`          TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_follow_customer` (`customer_id`, `follow_time`),
  KEY `idx_follow_sales` (`sales_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='客户跟进记录';

-- ============================================================
-- 四、销售订单与合同
-- ============================================================

-- 10. 销售订单（状态机见 4.2 / CLAUDE.md 3.1；草稿与已驳回不占车）
CREATE TABLE `t_sales_order` (
  `id`               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '订单ID',
  `order_no`         VARCHAR(32)   NOT NULL COMMENT '订单号 DD+yyyyMMdd+4位流水，全局唯一且永不复用',
  `customer_id`      BIGINT        NOT NULL COMMENT '客户ID',
  `vehicle_id`       BIGINT        NOT NULL COMMENT '车辆ID',
  `sales_id`         BIGINT        NOT NULL COMMENT '销售顾问ID（订单创建人）',
  `deal_price`       DECIMAL(12,2) NOT NULL COMMENT '成交价（元），以订单为准',
  `deposit_amount`   DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '定金金额（元，P1）',
  `discount_amount`  DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '优惠金额（元，P1）',
  `status`           TINYINT       NOT NULL DEFAULT 1 COMMENT 'OrderStatus：1 草稿、2 待审核、3 已审核、4 已完成、5 已驳回、6 已取消',
  `audit_by`         BIGINT        DEFAULT NULL COMMENT '审核管理员ID',
  `audit_remark`     VARCHAR(500)  DEFAULT NULL COMMENT '审核意见（驳回原因必填）',
  `audit_time`       DATETIME      DEFAULT NULL COMMENT '审核时间',
  `submit_time`      DATETIME      DEFAULT NULL COMMENT '最近一次提交时间',
  `complete_time`    DATETIME      DEFAULT NULL COMMENT '收款确认（完成）时间',
  `cancel_by`        BIGINT        DEFAULT NULL COMMENT '取消操作人员工ID',
  `cancel_time`      DATETIME      DEFAULT NULL COMMENT '取消时间',
  `cancel_reason`    VARCHAR(500)  DEFAULT NULL COMMENT '取消原因',
  `delivered`        TINYINT       NOT NULL DEFAULT 0 COMMENT '是否已交车：1 已交车、0 未交车',
  `delivery_date`    DATE          DEFAULT NULL COMMENT '交车日期（delivered=1 时必填，不得早于完成日期）',
  `delivery_by`      BIGINT        DEFAULT NULL COMMENT '交车登记人员工ID',
  `delivery_time`    DATETIME      DEFAULT NULL COMMENT '交车登记时间',
  `remark`           VARCHAR(500)  DEFAULT NULL COMMENT '备注',
  `version`          INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号（状态流转防并发）',
  `create_by`        VARCHAR(64)   DEFAULT NULL COMMENT '创建人',
  `create_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`        VARCHAR(64)   DEFAULT NULL COMMENT '更新人',
  `update_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`          TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_order_customer` (`customer_id`),
  KEY `idx_order_vehicle` (`vehicle_id`),
  KEY `idx_order_sales` (`sales_id`),
  KEY `idx_order_status` (`status`),
  KEY `idx_order_create` (`create_time`),
  KEY `idx_order_delivered` (`delivered`, `delivery_date`),
  CONSTRAINT `ck_order_delivery` CHECK (`delivered` = 0 OR `delivery_date` IS NOT NULL),
  CONSTRAINT `ck_order_amount` CHECK (`deal_price` >= 0 AND `deposit_amount` >= 0 AND `discount_amount` >= 0)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='销售订单';

-- 11. 订单流转日志（每次状态/关键动作写一条，CLAUDE.md 3.1）
CREATE TABLE `t_order_log` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `order_id`       BIGINT       NOT NULL COMMENT '订单ID',
  `action`         TINYINT      NOT NULL COMMENT 'OrderAction：1 创建、2 提交、3 审核通过、4 驳回、5 撤回、6 收款确认、7 取消、8 交车登记、9 修改',
  `before_status`  TINYINT      DEFAULT NULL COMMENT '操作前订单状态',
  `after_status`   TINYINT      DEFAULT NULL COMMENT '操作后订单状态（无状态变化时为空）',
  `operator_id`    BIGINT       NOT NULL COMMENT '操作人员工ID',
  `remark`         VARCHAR(500) DEFAULT NULL COMMENT '备注（驳回原因、取消原因等）',
  `create_by`      VARCHAR(64)  DEFAULT NULL COMMENT '创建人',
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  `update_by`      VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  `update_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`        TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_order_log_order` (`order_id`, `create_time`),
  KEY `idx_order_log_operator` (`operator_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='订单流转日志';

-- 12. 购车合同（仅「已审核」「已完成」订单可登记；一条订单最多一份有效合同）
CREATE TABLE `t_contract` (
  `id`              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '合同ID',
  `contract_no`     VARCHAR(32)   NOT NULL COMMENT '合同编号，全局唯一',
  `order_id`        BIGINT        NOT NULL COMMENT '订单ID',
  `customer_id`     BIGINT        NOT NULL COMMENT '客户ID（冗余，便于查询）',
  `vehicle_id`      BIGINT        NOT NULL COMMENT '车辆ID（冗余，便于查询）',
  `deal_price`      DECIMAL(12,2) DEFAULT NULL COMMENT '合同成交价（元），默认取订单成交价',
  `deposit_amount`  DECIMAL(12,2) DEFAULT NULL COMMENT '合同定金（元）',
  `sign_date`       DATE          NOT NULL COMMENT '签约日期',
  `delivery_date`   DATE          DEFAULT NULL COMMENT '约定交付日期（P1）',
  `status`          TINYINT       NOT NULL DEFAULT 1 COMMENT 'ContractStatus：1 待签、2 已签、3 已作废',
  `file_path`       VARCHAR(255)  DEFAULT NULL COMMENT '合同附件相对路径（P1，pdf/jpg/png）',
  `file_name`       VARCHAR(128)  DEFAULT NULL COMMENT '附件原始文件名',
  `remark`          VARCHAR(500)  DEFAULT NULL COMMENT '备注',
  `create_by`       VARCHAR(64)   DEFAULT NULL COMMENT '创建人',
  `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`       VARCHAR(64)   DEFAULT NULL COMMENT '更新人',
  `update_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`         TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_contract_no` (`contract_no`, `deleted`),
  UNIQUE KEY `uk_contract_order` (`order_id`, `deleted`),
  KEY `idx_contract_customer` (`customer_id`),
  KEY `idx_contract_sign` (`sign_date`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='购车合同';

-- ============================================================
-- 五、售后回访
-- ============================================================

-- 13. 回访任务（交车后生成，FR-7.3；按订单唯一）
CREATE TABLE `t_revisit_task` (
  `id`                   BIGINT      NOT NULL AUTO_INCREMENT COMMENT '任务ID',
  `order_id`             BIGINT      NOT NULL COMMENT '订单ID',
  `customer_id`          BIGINT      NOT NULL COMMENT '客户ID',
  `sales_id`             BIGINT      NOT NULL COMMENT '归属销售顾问ID',
  `status`               TINYINT     NOT NULL DEFAULT 1 COMMENT 'VisitTaskStatus：1 待回访、2 已回访待关闭、3 已关闭',
  `plan_visit_date`      DATE        NOT NULL COMMENT '计划回访日期（交车日期 + 回访间隔天数）',
  `last_record_id`       BIGINT      DEFAULT NULL COMMENT '最近一次关联回访记录ID',
  `visit_count`          INT         NOT NULL DEFAULT 0 COMMENT '已回访次数',
  `close_time`           DATETIME    DEFAULT NULL COMMENT '关闭时间',
  `close_by`             BIGINT      DEFAULT NULL COMMENT '关闭人员工ID',
  `version`              INT         NOT NULL DEFAULT 0 COMMENT '乐观锁版本号（防重复关闭/重复生成）',
  `create_by`            VARCHAR(64) DEFAULT NULL COMMENT '创建人（系统任务留空）',
  `create_time`          DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`            VARCHAR(64) DEFAULT NULL COMMENT '更新人',
  `update_time`          DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`              TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_revisit_order` (`order_id`, `deleted`),
  KEY `idx_revisit_sales` (`sales_id`, `status`),
  KEY `idx_revisit_plan` (`status`, `plan_visit_date`),
  KEY `idx_revisit_customer` (`customer_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='回访任务';

-- 14. 回访记录（待回访任务页签即查询 status=1 的任务；关闭时写 close_time）
CREATE TABLE `t_revisit_record` (
  `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '回访ID',
  `task_id`         BIGINT       DEFAULT NULL COMMENT '回访任务ID（无任务的历史回访可为空）',
  `order_id`        BIGINT       NOT NULL COMMENT '订单ID',
  `customer_id`     BIGINT       NOT NULL COMMENT '客户ID',
  `visit_by`        BIGINT       NOT NULL COMMENT '回访人员工ID',
  `visit_time`      DATETIME     NOT NULL COMMENT '回访时间',
  `visit_way`       TINYINT      NOT NULL COMMENT '回访方式（取 FollowWay）：1 电话、2 微信、3 到店、4 试驾、5 其他',
  `visit_type`      TINYINT      NOT NULL COMMENT 'VisitType：1 售后回访、2 投诉回访、3 首保提醒、4 其他',
  `content`         VARCHAR(1000) NOT NULL COMMENT '回访内容',
  `satisfaction`    TINYINT      DEFAULT NULL COMMENT 'Satisfaction：1 非常满意、2 满意、3 一般、4 不满意',
  `need_follow`     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否需跟进处理：1 是、0 否',
  `create_by`       VARCHAR(64)  DEFAULT NULL COMMENT '创建人',
  `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`       VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_revisit_record_order` (`order_id`, `visit_time`),
  KEY `idx_revisit_record_task` (`task_id`),
  KEY `idx_revisit_record_by` (`visit_by`),
  KEY `idx_revisit_record_satis` (`satisfaction`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='回访记录';

-- ============================================================
-- 六、站内消息与导出任务
-- ============================================================

-- 15. 站内消息（先落库后推送；event_type 为字符串编码，见 6.5）
CREATE TABLE `t_message` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '消息ID',
  `receiver_id`  BIGINT       NOT NULL COMMENT '接收人员工ID',
  `event_type`   VARCHAR(32)  NOT NULL COMMENT 'EventType 字符串编码，见需求 6.5',
  `title`        VARCHAR(128) NOT NULL COMMENT '消息标题',
  `content`      VARCHAR(500) NOT NULL COMMENT '消息内容摘要',
  `biz_type`     VARCHAR(32)  DEFAULT NULL COMMENT 'BizType 字符串编码：SALES_ORDER/CUSTOMER/VEHICLE_MODEL/CONTRACT/REVISIT_TASK',
  `biz_id`       BIGINT       DEFAULT NULL COMMENT '关联业务ID（弱关联，不建物理外键）',
  `is_read`      TINYINT      NOT NULL DEFAULT 0 COMMENT '是否已读：1 已读、0 未读（ReadStatus）',
  `read_time`    DATETIME     DEFAULT NULL COMMENT '阅读时间',
  `push_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '推送时间',
  `create_by`    VARCHAR(64)  DEFAULT NULL COMMENT '创建人（系统消息留空）',
  `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`    VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  `update_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_message_receiver` (`receiver_id`, `is_read`, `push_time`),
  KEY `idx_message_event` (`event_type`),
  KEY `idx_message_time` (`push_time`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='站内消息';

-- 16. 异步导出任务（提交后异步生成；文件存本地 export/ 目录，到期清理）
CREATE TABLE `t_export_task` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '任务ID',
  `report_type`  VARCHAR(32)  NOT NULL COMMENT 'ReportType，见需求 6.5.2',
  `query_params` TEXT         DEFAULT NULL COMMENT '导出时的筛选条件（JSON 字符串）',
  `status`       TINYINT      NOT NULL DEFAULT 1 COMMENT 'ExportStatus：1 处理中、2 成功、3 失败',
  `file_name`    VARCHAR(128) DEFAULT NULL COMMENT '下载文件名（含 xlsx 后缀）',
  `file_path`    VARCHAR(255) DEFAULT NULL COMMENT '文件相对路径',
  `file_size`    BIGINT       DEFAULT NULL COMMENT '文件大小（字节）',
  `fail_reason`  VARCHAR(500) DEFAULT NULL COMMENT '失败原因',
  `finish_time`  DATETIME     DEFAULT NULL COMMENT '完成时间（成功/失败）',
  `create_by`    VARCHAR(64)  DEFAULT NULL COMMENT '创建人（发起人员工ID字符串）',
  `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`    VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  `update_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_export_creator` (`create_by`, `status`, `create_time`),
  KEY `idx_export_finish` (`finish_time`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='异步导出任务';

SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================
-- 代码字典（字段 ↔ 字典编码），与 dict.sql、需求 6.4.1 保持一致
-- ------------------------------------------------------------
--   t_employee.status：EmployeeStatus = 1 在职 / 0 停用
--   t_employee.role：Role = ADMIN 系统管理员 / SALES 销售顾问 / STOCK 库存管理员 / FINANCE 财务人员
--   t_vehicle_model.status：EnableStatus = 1 启用 / 0 停用
--   t_vehicle.status：1 在库 / 2 已预定 / 3 已售 / 4 停售-异常
--   t_stock_alert.alert_type：AlertType = 1 低于下限 / 2 高于上限
--   t_stock_alert.handle_status：AlertHandleStatus = 1 未处理 / 2 已处理
--   t_stock_log.reason：StockChangeReason = 1 入库 / 2 订单提交 / 3 撤回 / 4 驳回 / 5 取消 / 6 收款完成 / 7 手工停售 / 8 手工恢复
--   t_customer.intent_level：IntentLevel = H 高意向 / A 中意向 / B 低意向 / C 无明确意向
--   t_sales_order.status：OrderStatus = 1 草稿 / 2 待审核 / 3 已审核 / 4 已完成 / 5 已驳回 / 6 已取消
--   t_order_log.action：OrderAction = 1 创建 / 2 提交 / 3 审核通过 / 4 驳回 / 5 撤回 / 6 收款确认 / 7 取消 / 8 交车登记 / 9 修改
--   t_contract.status：ContractStatus = 1 待签 / 2 已签 / 3 已作废
--   t_revisit_task.status：VisitTaskStatus = 1 待回访 / 2 已回访待关闭 / 3 已关闭
--   t_message.event_type：EventType = 见 6.5；t_message.biz_type：BizType = 见 6.5.1
--   t_export_task.report_type：ReportType = 见 6.5.2
-- ============================================================

