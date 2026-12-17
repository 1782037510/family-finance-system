-- =============================================================
-- 同行检查意见整改：增量升级脚本（在已有库上执行，不重建表）
-- 关键要求：**可重复执行**。全新库跑完 01+02 后再执行本脚本不能报错中断，
-- 因此每处结构变更都先查 information_schema 再决定是否执行。
-- 执行方式：
--   docker exec -i finance-mysql mysql -uroot -p*** --default-character-set=utf8mb4 finance_db < 03_upgrade_review.sql
-- =============================================================

-- 1. 报销状态新增「3 已撤销」（MODIFY 本身幂等，重复执行只是再写一次定义）
ALTER TABLE `t_reimbursement`
    MODIFY COLUMN `status` TINYINT NOT NULL DEFAULT 0 COMMENT '状态 0待审核 1通过 2驳回 3已撤销';

-- 2. 待审核幂等唯一键：同一人 + 同账套 + 同分类 + 同金额，只允许存在一张待审核单
--    用生成列实现：只有 status=0 且未删除时才有值，其余为 NULL（NULL 不参与唯一约束），
--    所以历史单据、已通过/已驳回/已撤销的单据都不会互相冲突。
--    01_schema.sql 里已包含该列与索引，这里只在缺失时补，避免 1060 Duplicate column。
SET @has_pending_key := (
    SELECT COUNT(1) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 't_reimbursement'
      AND COLUMN_NAME = 'pending_key'
);
SET @sql := IF(@has_pending_key = 0,
    'ALTER TABLE `t_reimbursement` ADD COLUMN `pending_key` VARCHAR(120) GENERATED ALWAYS AS (IF(`status` = 0 AND `deleted` = 0, CONCAT(`user_id`, ''_'', `book_id`, ''_'', `category_id`, ''_'', `amount`), NULL)) STORED COMMENT ''待审核幂等键：仅待审核单据有值，其余为 NULL 不参与唯一约束'' AFTER `deleted`',
    'DO 0');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @has_pending_uk := (
    SELECT COUNT(1) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 't_reimbursement'
      AND INDEX_NAME = 'uk_reimb_pending'
);
SET @sql := IF(@has_pending_uk = 0,
    'ALTER TABLE `t_reimbursement` ADD UNIQUE KEY `uk_reimb_pending` (`pending_key`)',
    'DO 0');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 3. 新增「账单修改」权限点（初始化数据里已有则跳过），并授予超级管理员角色
INSERT INTO `t_permission` (`perm_name`, `perm_key`, `type`, `parent_id`, `path`, `icon`, `sort`)
SELECT '编辑账单', 'bill:edit', 2, 2, NULL, NULL, 22
WHERE NOT EXISTS (SELECT 1 FROM `t_permission` WHERE `perm_key` = 'bill:edit');

INSERT INTO `t_role_permission` (`role_id`, `perm_id`)
SELECT r.`id`, p.`id`
FROM `t_role` r
         JOIN `t_permission` p ON p.`perm_key` = 'bill:edit'
WHERE r.`role_key` = 'admin'
  AND NOT EXISTS (SELECT 1 FROM `t_role_permission` rp
                  WHERE rp.`role_id` = r.`id` AND rp.`perm_id` = p.`id`);

-- 4. 数据范围收敛为两档：把历史上表示「本账套」的 2 改成 3（可重复执行）
UPDATE `t_role` SET `data_scope` = 3 WHERE `data_scope` = 2;
