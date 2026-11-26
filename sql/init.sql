-- ============================================================
-- 汽车销售管理系统 · 基础数据初始化脚本（init.sql）
-- 执行顺序：1) schema.sql   2) dict.sql   3) init.sql
--
-- 内容：
--   1. 管理员账号（首次登录强制修改密码）
--   2. 常用品牌与车型（可按门店实际情况调整）
--   3. 系统参数默认值说明（阈值兜底值写在 application.yml，不落库）
-- 说明：脚本可重复执行（账号按 account 判定是否存在，品牌/车型按名称判定，
--      已存在的记录不覆盖，便于在已有数据环境上补跑）。
-- ============================================================

SET NAMES utf8mb4;
USE `car_sales`;

-- ------------------------------------------------------------
-- 1. 管理员账号
--   账号：admin   初始密码：Admin@123（BCrypt 密文见下）
--   must_change_pwd=1 表示首次登录必须修改密码（FR-9.1）
-- ------------------------------------------------------------
INSERT INTO `t_employee`
  (`name`, `account`, `password`, `role`, `phone`, `status`, `must_change_pwd`, `remark`, `create_by`)
SELECT
  '系统管理员', 'admin',
  '$2a$10$fuDu2B1mHmtkWZzd3AjbWeVr24ysUyjcenlPoSP/FhgNn.iwQdiWe',
  'ADMIN', '13800000000', 1, 1, '内置管理员账号，初始密码 Admin@123',
  'system'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `t_employee` WHERE `account` = 'admin');

-- ------------------------------------------------------------
-- 2. 品牌
-- ------------------------------------------------------------
INSERT INTO `t_brand` (`brand_name`, `status`, `sort_no`, `create_by`)
SELECT t.n, 1, t.s, 'system'
FROM (
  SELECT '丰田' AS n, 1 AS s UNION ALL
  SELECT '大众' AS n, 2 AS s UNION ALL
  SELECT '比亚迪' AS n, 3 AS s UNION ALL
  SELECT '本田' AS n, 4 AS s UNION ALL
  SELECT '日产' AS n, 5 AS s
) t
WHERE NOT EXISTS (
  SELECT 1 FROM `t_brand` b WHERE b.`brand_name` = t.n AND b.`deleted` = 0
);

-- ------------------------------------------------------------
-- 3. 车型（库存预警阈值留空，运行时读取 application.yml 默认值兜底）
-- ------------------------------------------------------------
INSERT INTO `t_vehicle_model`
  (`brand_id`, `model_name`, `price_min`, `price_max`, `status`, `create_by`)
SELECT b.`id`, m.`model_name`, m.`price_min`, m.`price_max`, 1, 'system'
FROM (
  SELECT '丰田' AS brand, '卡罗拉' AS model_name, 119800.00 AS price_min, 159800.00 AS price_max UNION ALL
  SELECT '丰田', '凯美瑞', 179800.00, 269800.00 UNION ALL
  SELECT '大众', '朗逸', 109900.00, 159900.00 UNION ALL
  SELECT '大众', '迈腾', 189900.00, 259900.00 UNION ALL
  SELECT '比亚迪', '秦PLUS', 79800.00, 139800.00 UNION ALL
  SELECT '比亚迪', '汉', 209800.00, 299800.00 UNION ALL
  SELECT '本田', '雅阁', 169800.00, 259800.00 UNION ALL
  SELECT '日产', '轩逸', 99800.00, 149800.00
) m
JOIN `t_brand` b ON b.`brand_name` = m.brand AND b.`deleted` = 0
WHERE NOT EXISTS (
  SELECT 1 FROM `t_vehicle_model` vm
  WHERE vm.`brand_id` = b.`id` AND vm.`model_name` = m.model_name AND vm.`deleted` = 0
);

-- ------------------------------------------------------------
-- 4. 结果核对
-- ------------------------------------------------------------
SELECT 'employee' AS tbl, COUNT(*) AS cnt FROM `t_employee`
UNION ALL SELECT 'brand', COUNT(*) FROM `t_brand`
UNION ALL SELECT 'vehicle_model', COUNT(*) FROM `t_vehicle_model`;