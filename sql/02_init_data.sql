SET NAMES utf8mb4;
-- =============================================================
-- 家庭财务系统 初始化数据脚本
-- 依赖 01_schema.sql 已执行完毕
-- 默认管理员：admin / 123456（首次登录请立即修改）
-- =============================================================

USE `finance_db`;

-- -------------------------------------------------------------
-- 1. 角色
-- -------------------------------------------------------------
DELETE FROM `t_role`;
-- 数据范围只有两档：1 仅本人 / 3 全部账套（历史值 2 表示本账套，已随实现收敛到 3）
INSERT INTO `t_role` (`id`, `role_name`, `role_key`, `data_scope`) VALUES
    (1, '系统管理员', 'admin',   3),
    (2, '财务管理员', 'finance', 3),
    (3, '普通成员',   'user',    1);

-- -------------------------------------------------------------
-- 2. 权限（菜单 type=1 / 按钮 type=2）
-- -------------------------------------------------------------
DELETE FROM `t_permission`;
INSERT INTO `t_permission` (`id`, `perm_name`, `perm_key`, `type`, `parent_id`, `path`, `icon`, `sort`) VALUES
    -- 一级菜单
    (1,  '财务看板',   'menu:dashboard',      1, 0,  '/dashboard',   'Odometer',   10),
    (2,  '收支账单',   'menu:bill',           1, 0,  '/bill',        'Money',      20),
    (3,  '报销管理',   'menu:reimbursement',  1, 0,  '/reimbursement','Document',  30),
    (4,  '报表统计',   'menu:report',         1, 0,  '/report',      'DataLine',   40),
    (5,  '分类预算',   'menu:category',       1, 0,  '/category',    'Grid',       50),
    (6,  '账套管理',   'menu:book',           1, 0,  '/accountBook', 'Notebook',   60),
    (7,  '系统管理',   'menu:system',         1, 0,  '/system',      'Setting',    70),
    -- 系统管理子菜单
    (8,  '用户管理',   'menu:user',           1, 7,  '/system/user', 'User',       71),
    (9,  '角色管理',   'menu:role',           1, 7,  '/system/role', 'Avatar',     72),
    (10, '审计日志',   'menu:log',            1, 7,  '/system/log',  'Tickets',    73),
    -- 账单按钮
    (20, '新增账单',   'bill:add',            2, 2,  NULL, NULL, 21),
    (21, '编辑账单',   'bill:edit',           2, 2,  NULL, NULL, 22),
    (22, '作废账单',   'bill:delete',         2, 2,  NULL, NULL, 23),
    (23, '导出账单',   'bill:export',         2, 2,  NULL, NULL, 24),
    -- 报销按钮
    (24, '提交报销',   'reimbursement:add',   2, 3,  NULL, NULL, 31),
    (25, '撤销报销',   'reimbursement:cancel',2, 3,  NULL, NULL, 32),
    (26, '审核报销',   'reimbursement:audit', 2, 3,  NULL, NULL, 33),
    -- 分类按钮
    (27, '维护分类',   'category:add',        2, 5,  NULL, NULL, 51),
    (28, '设置预算',   'category:edit',       2, 5,  NULL, NULL, 52),
    -- 账套按钮
    (29, '新增账套',   'book:add',            2, 6,  NULL, NULL, 61),
    (30, '编辑账套',   'book:edit',           2, 6,  NULL, NULL, 62),
    -- 用户按钮
    (31, '新增用户',   'user:add',            2, 8,  NULL, NULL, 81),
    (32, '编辑用户',   'user:edit',           2, 8,  NULL, NULL, 82),
    (33, '删除用户',   'user:delete',         2, 8,  NULL, NULL, 83),
    (34, '重置密码',   'user:reset',          2, 8,  NULL, NULL, 84),
    -- 角色按钮
    (35, '新增角色',   'role:add',            2, 9,  NULL, NULL, 91),
    (36, '编辑角色',   'role:edit',           2, 9,  NULL, NULL, 92),
    (37, '分配权限',   'role:assign',         2, 9,  NULL, NULL, 93),
    -- 日志按钮
    (38, '查询日志',   'log:query',           2, 10, NULL, NULL, 101),
    -- 票据附件按钮
    (40, '上传票据',   'attachment:upload',   2, 2,  NULL, NULL, 25),
    (41, '删除票据',   'attachment:delete',   2, 2,  NULL, NULL, 26);

-- -------------------------------------------------------------
-- 3. 角色-权限关联
-- -------------------------------------------------------------
DELETE FROM `t_role_permission`;

-- 管理员：全部权限
INSERT INTO `t_role_permission` (`role_id`, `perm_id`)
SELECT 1, `id` FROM `t_permission`;

-- 财务：看板/账单/报销/报表/分类 + 审核与导出等按钮
INSERT INTO `t_role_permission` (`role_id`, `perm_id`) VALUES
    (2, 1), (2, 2), (2, 3), (2, 4), (2, 5),
    (2, 20), (2, 21), (2, 23),
    (2, 24), (2, 25), (2, 26),
    (2, 27), (2, 28),
    (2, 40), (2, 41);

-- 普通成员：看板/账单/报销/报表 + 记账与提交报销（可上传本人单据票据，不能删）
INSERT INTO `t_role_permission` (`role_id`, `perm_id`) VALUES
    (3, 1), (3, 2), (3, 3), (3, 4),
    (3, 20), (3, 24), (3, 25),
    (3, 40);

-- -------------------------------------------------------------
-- 4. 用户（默认管理员，密码 123456，上线后必须改）
-- -------------------------------------------------------------
DELETE FROM `t_user`;
INSERT INTO `t_user` (`id`, `username`, `password`, `nickname`, `role_id`, `second_pwd`, `status`) VALUES
    (1, 'admin', '$2a$10$OZnONaYhiavpVpFQF1m/OuGGw.9.nJD8V/TzQHnwx33gNudeZYA8.', '系统管理员', 1, '$2a$10$TiNO5T8KSC5aOrGiIGoa9eutWCEMtKcCQIH8h64zVB9Fz6.2tN1Rq', 1);

-- -------------------------------------------------------------
-- 5. 账套
-- -------------------------------------------------------------
DELETE FROM `t_account_book`;
INSERT INTO `t_account_book` (`id`, `book_name`, `remark`, `status`, `create_user`) VALUES
    (1, '家庭账本',   '默认家庭收支账套', 1, 1),
    (2, '工作室台账', '示例：小型工作室费用台账', 1, 1);

-- -------------------------------------------------------------
-- 6. 收支分类与预算
-- -------------------------------------------------------------
DELETE FROM `t_category`;
INSERT INTO `t_category` (`id`, `book_id`, `category_name`, `type`, `budget_amount`) VALUES
    (1, 1, '工资收入',   1, 0.00),
    (2, 1, '餐饮',       2, 1500.00),
    (3, 1, '房租',       2, 2000.00),
    (4, 1, '交通',       2, 500.00),
    (5, 1, '购物',       2, 1000.00),
    (6, 1, '其他支出',   2, 500.00),
    (7, 2, '项目收入',   1, 0.00),
    (8, 2, '办公用品',   2, 1000.00),
    (9, 2, '差旅',       2, 800.00);

-- -------------------------------------------------------------
-- 7. 说明
-- -------------------------------------------------------------
-- 1) 默认管理员 admin / 123456，资金二次密码同为 123456，务必首次登录修改。
-- 2) 权限树已预置，前端登录后按角色动态渲染菜单。
-- 3) 若要新增角色，在 t_role 与 t_role_permission 中补充记录即可。
