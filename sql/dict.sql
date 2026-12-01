-- ============================================================
-- 汽车销售管理系统 · 编码字典初始化脚本
-- 对应需求文档 6.3 / 6.4 / 6.4.1 / 6.5 / 6.5.1 / 6.5.2，与 CLAUDE.md 2.5 保持一致
-- 字符集 utf8mb4；脚本可重复执行（表重建 + 唯一键幂等插入）
--
-- 说明：
--  1. TINYINT 类字典在数据库层没有 CHECK 约束，本文件用两张表把编码固化下来：
--       t_dict        —— 字典头（字段名 + 枚举类名 + 存储类型 + 0 值语义）
--       t_dict_item   —— 字典项（编码 + 名称 + 顺序 + 备注）
--     同时作为「编码 ↔ 名称」的唯一权威来源（列表回显、EasyExcel 导出译码、需求/文档对照）。
--  2. 业务表的状态字段仍存 TINYINT / CHAR(1) / VARCHAR 编码，不建物理外键；
--     Java 侧用枚举（IEnum<Integer> / @EnumValue）映射，禁止散落魔法数字（CLAUDE.md 2.5）。
--  3. 0 值语义统一：
--       1/0  —— 有效/失效类（EmployeeStatus、EnableStatus、ReadStatus；Gender 的 0=未知亦按本类，默认 0）
--       1..n —— 进行中类，不出现 0（VisitTaskStatus、AlertHandleStatus、ExportStatus）
--     其余字典从 1 开始编号，不出现 0。
--  4. 下拉框加载：GET /api/dicts/{dictCode} 返回 t_dict_item，按 sort_no 升序，enabled=1。
--  5. 本脚本只建字典表与静态编码，不建业务表（业务表见后续 sql/schema.sql）。
-- ============================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ------------------------------------------------------------
-- 1. 字典头
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `t_dict`;
CREATE TABLE `t_dict` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `dict_code`   VARCHAR(32)  NOT NULL COMMENT '字典编码 = Java 枚举类名/字段名，如 OrderStatus、EventType',
  `dict_name`   VARCHAR(64)  NOT NULL COMMENT '字典名称，如「订单状态」',
  `column_name` VARCHAR(64)  NOT NULL COMMENT '对应业务字段（snake_case），如 order.status',
  `value_type`  VARCHAR(16)  NOT NULL COMMENT '存储类型：TINYINT / CHAR / VARCHAR',
  `zero_semantic` VARCHAR(16) DEFAULT NULL COMMENT '0 值语义：VALID_INVALID 有效/失效、IN_PROGRESS 进行中、NULL 不涉及',
  `remark`      VARCHAR(255) DEFAULT NULL COMMENT '备注/文档引用',
  `create_by`   VARCHAR(64)  DEFAULT NULL COMMENT '创建人',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`   VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_code` (`dict_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='字典头（状态/类型编码字典）';

-- ------------------------------------------------------------
-- 2. 字典项
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `t_dict_item`;
CREATE TABLE `t_dict_item` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `dict_code`   VARCHAR(32)  NOT NULL COMMENT '所属字典编码',
  `value`       VARCHAR(32)  NOT NULL COMMENT '编码，TINYINT 类存数字字符串（"1"）；有意用 VARCHAR 以兼容 CHAR/VARCHAR 字典',
  `name`        VARCHAR(32)  NOT NULL COMMENT '显示名称',
  `sort_no`     INT          NOT NULL DEFAULT 0 COMMENT '排序号',
  `enabled`     TINYINT      NOT NULL DEFAULT 1 COMMENT '启用状态：1 启用、0 停用（下拉框过滤用）',
  `remark`      VARCHAR(255) DEFAULT NULL COMMENT '说明',
  `create_by`   VARCHAR(64)  DEFAULT NULL COMMENT '创建人',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`   VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_value` (`dict_code`, `value`),
  KEY `idx_dict_sort` (`dict_code`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='字典项（编码 ↔ 名称）';

-- ------------------------------------------------------------
-- 3. 字典头数据
-- ------------------------------------------------------------
INSERT INTO `t_dict` (`dict_code`, `dict_name`, `column_name`, `value_type`, `zero_semantic`, `remark`) VALUES
('Role',               '员工角色',           'employee.role',                 'VARCHAR', NULL,           '权限唯一依据，无岗位维度；字符串编码 ADMIN/SALES/STOCK/FINANCE'),
('EmployeeStatus',     '员工状态',           'employee.status',               'TINYINT', 'VALID_INVALID','停用禁止登录，禁止删除账号'),
('EnableStatus',       '通用启用状态',       'brand.status / vehicle_model.status', 'TINYINT', 'VALID_INVALID', '品牌、车型共用'),
('FuelType',           '燃油类型',           'vehicle_model.fuel_type / vehicle.fuel_type', 'TINYINT', NULL, ''),
('GearboxType',        '变速箱类型',         'vehicle_model.gearbox_type',    'TINYINT', NULL,           ''),
('CustomerSource',     '客户来源',           'customer.source',               'TINYINT', NULL,           'FR-3.1 含「车展」，编码 5 覆盖'),
('Gender',             '客户性别',           'customer.gender',               'TINYINT', 'VALID_INVALID','0 未知为默认值（有效/失效类语义）；仅客户表使用，员工表无性别字段'),
('IntentLevel',        '意向等级',           'customer.intent_level',         'CHAR',    NULL,           '见需求 6.3，H/A/B/C'),
('CustomerStatus',     '客户状态',           'customer.status',               'TINYINT', NULL,           '收款确认后置「已成交」'),
('FollowWay',          '跟进方式',           'customer_follow.way',           'TINYINT', NULL,           '回访方式复用本字典'),
('OrderStatus',        '订单状态',           'sales_order.status',            'TINYINT', NULL,           '见需求 4.2 状态机'),
('OrderAction',        '订单操作',           'order_log.action',              'TINYINT', NULL,           '写入订单流转日志'),
('AuditResult',        '审核结果',           'sales_order.audit_result',      'TINYINT', NULL,           '与 OrderAction 3/4 对应'),
('ContractStatus',     '合同状态',           'contract.status',               'TINYINT', NULL,           '作废为逻辑删除的业务表现'),
('VisitType',          '回访类型',           'revisit.type',                  'TINYINT', NULL,           ''),
('Satisfaction',       '满意度',             'revisit.satisfaction',          'TINYINT', NULL,           ''),
('VisitTaskStatus',    '回访任务状态',       'revisit_task.status',           'TINYINT', 'IN_PROGRESS',  '进行中类，从 1 起'),
('AlertType',          '预警类型',           'stock_alert.alert_type',        'TINYINT', NULL,           '与 uk_model_type 唯一键配合'),
('AlertHandleStatus',  '预警处理状态',       'stock_alert.handle_status',     'TINYINT', 'IN_PROGRESS',  '进行中类，从 1 起；再次触发重置为未处理'),
('StockChangeReason',  '库存变动原因',       'stock_log.reason',              'TINYINT', NULL,           '写入库存变动日志 FR-4.5'),
('VehicleStatus',      '车辆库存状态',       'vehicle.status',                'TINYINT', NULL,           '见需求 6.4：1 在库 2 已预定 3 已售 4 停售'),
('ReadStatus',         '是否已读',           'message.is_read',               'TINYINT', 'VALID_INVALID','注意列名不能叫 read（MySQL 保留字）'),
('ExportStatus',       '导出任务状态',       'export_task.status',            'TINYINT', 'IN_PROGRESS',  '进行中类，从 1 起');

-- ------------------------------------------------------------
-- 4. 字典项数据（TINYINT 类，编码 1..n 或 1/0）
-- ------------------------------------------------------------
INSERT INTO `t_dict_item` (`dict_code`, `value`, `name`, `sort_no`, `remark`) VALUES
-- 员工角色 Role（字符串编码，对应 CLAUDE.md 的 Role.ADMIN 等常量）
('Role', 'ADMIN',   '系统管理员', 1, '全部权限'),
('Role', 'SALES',   '销售顾问',   2, '本人客户/订单/合同/回访'),
('Role', 'STOCK',   '库存管理员', 3, '车辆/库存维护、预警处理'),
('Role', 'FINANCE', '财务人员',   4, '订单/合同只读 + 收款确认'),
-- 客户性别 Gender（本行补录：t_customer.gender）
('Gender', '1', '男', 1, NULL),
('Gender', '2', '女', 2, NULL),
('Gender', '0', '未知', 3, '默认值'),
-- 员工状态 EmployeeStatus（有效/失效类）
('EmployeeStatus', '1', '在职', 1, '可登录'),
('EmployeeStatus', '0', '停用', 2, '禁止登录，保留历史数据关联'),
-- 通用启用状态 EnableStatus（有效/失效类）
('EnableStatus', '1', '启用', 1, '可被引用'),
('EnableStatus', '0', '停用', 2, '保留但不可用于新车录入'),
-- 燃油类型 FuelType
('FuelType', '1', '汽油', 1, NULL),
('FuelType', '2', '柴油', 2, NULL),
('FuelType', '3', '混动', 3, '含插混/油混'),
('FuelType', '4', '纯电', 4, NULL),
-- 变速箱类型 GearboxType
('GearboxType', '1', '手动', 1, NULL),
('GearboxType', '2', '自动', 2, NULL),
-- 客户来源 CustomerSource
('CustomerSource', '1', '门店进店',     1, 'FR-3.1「进店」'),
('CustomerSource', '2', '电话咨询',     2, 'FR-3.1「电话」'),
('CustomerSource', '3', '网络平台',     3, 'FR-3.1「网络」'),
('CustomerSource', '4', '老客户转介绍', 4, 'FR-3.1「转介绍」'),
('CustomerSource', '5', '车展/其他',    5, 'FR-3.1「车展」并入此项'),
-- 客户状态 CustomerStatus
('CustomerStatus', '1', '跟进中', 1, NULL),
('CustomerStatus', '2', '已成交', 2, '订单收款确认后自动置此状态'),
('CustomerStatus', '3', '已流失', 3, '原「战败/休眠」合并；休眠为扩展项'),
-- 跟进/回访方式 FollowWay
('FollowWay', '1', '电话', 1, NULL),
('FollowWay', '2', '微信', 2, NULL),
('FollowWay', '3', '到店', 3, NULL),
('FollowWay', '4', '试驾', 4, '仅跟进使用'),
('FollowWay', '5', '其他', 5, NULL),
-- 订单状态 OrderStatus
('OrderStatus', '1', '草稿',   1, '不占用车辆'),
('OrderStatus', '2', '待审核', 2, '占用车辆；只读，可撤回'),
('OrderStatus', '3', '已审核', 3, '占用车辆；仅 ADMIN 可取消'),
('OrderStatus', '4', '已完成', 4, '车辆已售；交车另记 delivered'),
('OrderStatus', '5', '已驳回', 5, '释放车辆，可修改后重新提交'),
('OrderStatus', '6', '已取消', 6, '终态，释放车辆'),
-- 订单操作 OrderAction
('OrderAction', '1', '创建',     1, NULL),
('OrderAction', '2', '提交',     2, '草稿/已驳回 → 待审核，原子占车'),
('OrderAction', '3', '审核通过', 3, NULL),
('OrderAction', '4', '驳回',     4, '须填写原因'),
('OrderAction', '5', '撤回',     5, '待审核 → 草稿，释放车辆'),
('OrderAction', '6', '收款确认', 6, '已审核 → 已完成'),
('OrderAction', '7', '取消',     7, NULL),
('OrderAction', '8', '交车登记', 8, 'delivered=1 + delivery_date，不改变状态'),
('OrderAction', '9', '修改',     9, '草稿/已驳回编辑'),
-- 审核结果 AuditResult
('AuditResult', '1', '通过', 1, NULL),
('AuditResult', '2', '驳回', 2, '须填写 reason'),
-- 合同状态 ContractStatus
('ContractStatus', '1', '待签',   1, NULL),
('ContractStatus', '2', '已签',   2, NULL),
('ContractStatus', '3', '已作废', 3, '逻辑删除的业务表现'),
-- 回访类型 VisitType
('VisitType', '1', '售后回访', 1, NULL),
('VisitType', '2', '投诉回访', 2, NULL),
('VisitType', '3', '首保提醒', 3, NULL),
('VisitType', '4', '其他',     4, NULL),
-- 满意度 Satisfaction
('Satisfaction', '1', '非常满意', 1, NULL),
('Satisfaction', '2', '满意',     2, NULL),
('Satisfaction', '3', '一般',     3, NULL),
('Satisfaction', '4', '不满意',   4, '标记为待处理，需继续跟进'),
-- 回访任务状态 VisitTaskStatus（进行中类）
('VisitTaskStatus', '1', '待回访',       1, '交车登记后自动生成'),
('VisitTaskStatus', '2', '已回访待关闭', 2, '已登记回访，质量问题未闭环'),
('VisitTaskStatus', '3', '已关闭',       3, '满意或问题已解决'),
-- 预警类型 AlertType
('AlertType', '1', '低于下限', 1, '库存不足'),
('AlertType', '2', '高于上限', 2, '库存积压'),
-- 预警处理状态 AlertHandleStatus（进行中类）
('AlertHandleStatus', '1', '未处理', 1, '再次触发时重置'),
('AlertHandleStatus', '2', '已处理', 2, NULL),
-- 库存变动原因 StockChangeReason
('StockChangeReason', '1', '入库',     1, 'FR-4.1'),
('StockChangeReason', '2', '订单提交', 2, '在库 → 已预定'),
('StockChangeReason', '3', '撤回',     3, '已预定 → 在库'),
('StockChangeReason', '4', '驳回',     4, '已预定 → 在库'),
('StockChangeReason', '5', '取消',     5, '已预定 → 在库'),
('StockChangeReason', '6', '收款完成', 6, '已预定 → 已售'),
('StockChangeReason', '7', '手工停售', 7, '在库 → 停售/异常'),
('StockChangeReason', '8', '手工恢复', 8, '停售/异常 → 在库'),
-- 车辆库存状态 VehicleStatus（需求 6.4）
('VehicleStatus', '1', '在库',   1, '可售'),
('VehicleStatus', '2', '已预定', 2, '待审核/已审核订单占用'),
('VehicleStatus', '3', '已售',   3, '收款确认后置此状态'),
('VehicleStatus', '4', '停售',   4, '停售/异常，不可售'),
-- 是否已读 ReadStatus（有效/失效类）
('ReadStatus', '1', '已读', 1, NULL),
('ReadStatus', '0', '未读', 2, '顶部角标统计依据'),
-- 导出任务状态 ExportStatus（进行中类）
('ExportStatus', '1', '处理中', 1, '提交即返回此状态'),
('ExportStatus', '2', '成功',   2, '可下载，完成后推 DELIVERY 类消息由消息中心提示'),
('ExportStatus', '3', '失败',   3, '见 fail_reason');

-- ------------------------------------------------------------
-- 5. 字符类字典（CHAR / VARCHAR）
--    备注：意向等级用 CHAR(1)；事件/业务/报表类型用 VARCHAR 字符串编码，
--    便于前端分流与后续扩展，Java 侧用 @EnumValue 映射。
-- ------------------------------------------------------------
-- 意向等级 IntentLevel（需求 6.3）
INSERT INTO `t_dict_item` (`dict_code`, `value`, `name`, `sort_no`, `remark`) VALUES
('IntentLevel', 'H', '高意向',     1, '1 个月内明确购车计划'),
('IntentLevel', 'A', '中意向',     2, '3 个月内可能购车'),
('IntentLevel', 'B', '低意向',     3, '有购车想法，时间不确定'),
('IntentLevel', 'C', '无明确意向', 4, '仅咨询/了解');

-- 非 TINYINT 类字典头（单独补插，避免与上面 TINYINT 段的注释混淆）
INSERT INTO `t_dict` (`dict_code`, `dict_name`, `column_name`, `value_type`, `zero_semantic`, `remark`) VALUES
('EventType',  '站内消息事件类型', 'message.event_type',  'VARCHAR', NULL, '见需求 6.5；Java 侧 @EnumValue'),
('BizType',    '关联业务类型',     'message.biz_type',    'VARCHAR', NULL, '见需求 6.5.1；弱关联，不建物理外键'),
('ReportType', '导出报表类型',     'export_task.report_type', 'VARCHAR', NULL, '见需求 6.5.2；导出任务以此分流');

-- 站内消息事件类型 EventType（需求 6.5，共 9 项）
INSERT INTO `t_dict_item` (`dict_code`, `value`, `name`, `sort_no`, `remark`) VALUES
('EventType', 'ORDER_PENDING_AUDIT',   '订单待审核',     1, 'biz=SALES_ORDER；接收人：管理员'),
('EventType', 'ORDER_AUDITED',         '订单审核通过',   2, 'biz=SALES_ORDER；接收人：订单创建人'),
('EventType', 'ORDER_REJECTED',        '订单审核驳回',   3, 'biz=SALES_ORDER；含驳回原因；接收人：订单创建人'),
('EventType', 'ORDER_CANCELED',        '订单取消',       4, 'biz=SALES_ORDER；接收人：订单创建人'),
('EventType', 'PAYMENT_CONFIRMED',     '收款确认',       5, 'biz=SALES_ORDER；接收人：订单创建人、管理员'),
('EventType', 'DELIVERY_REGISTERED',   '交车登记完成',   6, 'biz=SALES_ORDER；接收人：订单创建人'),
('EventType', 'REVISIT_TASK_CREATED',  '待回访任务生成', 7, 'biz=REVISIT_TASK；接收人：订单创建人'),
('EventType', 'FOLLOW_UP_DUE',         '跟进到期提醒',   8, 'biz=CUSTOMER；接收人：客户所属销售顾问'),
('EventType', 'STOCK_ALERT',           '库存预警触发',   9, 'biz=VEHICLE_MODEL；接收人：管理员、库存管理员');

-- 关联业务类型 BizType（需求 6.5.1）
INSERT INTO `t_dict_item` (`dict_code`, `value`, `name`, `sort_no`, `remark`) VALUES
('BizType', 'SALES_ORDER',   '销售订单', 1, '跳转订单详情 /order/{id}'),
('BizType', 'CUSTOMER',      '客户',     2, '跳转客户详情 /customer/{id}'),
('BizType', 'VEHICLE_MODEL', '车型',     3, '跳转库存预警 /stock/alert?modelId='),
('BizType', 'CONTRACT',      '合同',     4, '跳转合同详情 /contract/{id}'),
('BizType', 'REVISIT_TASK',  '回访任务', 5, '跳转回访任务 /revisit/task/{id}');

-- 导出报表类型 ReportType（需求 6.5.2）
INSERT INTO `t_dict_item` (`dict_code`, `value`, `name`, `sort_no`, `remark`) VALUES
('ReportType', 'SALES_SUMMARY',    '销量/销售额汇总', 1, 'FR-10.1/10.2；角色：ADMIN、FINANCE'),
('ReportType', 'BRAND_SALES',      '按品牌销量统计',  2, 'FR-10.3；角色：ADMIN、FINANCE'),
('ReportType', 'MODEL_SALES',      '按车型销量统计',  3, 'FR-10.3；角色：ADMIN、FINANCE'),
('ReportType', 'SALES_BY_STAFF',   '按销售顾问统计',  4, 'FR-10.3/10.7；角色：ADMIN、FINANCE'),
('ReportType', 'CUSTOMER_SUMMARY', '客户统计',        5, 'FR-10.6/10.8；角色：ADMIN'),
('ReportType', 'STOCK_SUMMARY',    '库存统计',        6, 'FR-10.5；角色：ADMIN、STOCK');

SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================
-- 附：编码 ↔ Java 枚举对照（实现时按此建 common/enums 包，
--     包内类名与 t_dict.dict_code 一一对应，禁止改名）
--   Role              → common.enums.Role              @EnumValue（字符串 ADMIN/SALES/STOCK/FINANCE）
--   Gender            → Gender(Integer)                 1 男 / 2 女 / 0 未知
--   EmployeeStatus    → EmployeeStatus(Integer)
--   EnableStatus      → EnableStatus(Integer)
--   FuelType          → FuelType(Integer)
--   GearboxType       → GearboxType(Integer)
--   CustomerSource    → CustomerSource(Integer)
--   IntentLevel       → IntentLevel(String)            @EnumValue（CHAR(1)）
--   CustomerStatus    → CustomerStatus(Integer)
--   FollowWay         → FollowWay(Integer)
--   OrderStatus       → OrderStatus(Integer)
--   OrderAction       → OrderAction(Integer)
--   AuditResult       → AuditResult(Integer)
--   ContractStatus    → ContractStatus(Integer)
--   VisitType         → VisitType(Integer)
--   Satisfaction      → Satisfaction(Integer)
--   VisitTaskStatus   → VisitTaskStatus(Integer)
--   AlertType         → AlertType(Integer)
--   AlertHandleStatus → AlertHandleStatus(Integer)
--   StockChangeReason → StockChangeReason(Integer)
--   VehicleStatus     → VehicleStatus(Integer)
--   ReadStatus        → ReadStatus(Integer)
--   ExportStatus      → ExportStatus(Integer)
--   EventType         → EventType(String)              @EnumValue
--   BizType           → BizType(String)                @EnumValue
--   ReportType        → ReportType(String)             @EnumValue
-- ============================================================