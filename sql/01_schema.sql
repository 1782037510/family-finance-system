SET NAMES utf8mb4;
-- =============================================================
-- 家庭财务系统 建表脚本（MySQL 8.0）
-- 数据库: finance_db   字符集: utf8mb4
-- 执行方式: mysql -u root -p < 01_schema.sql
-- =============================================================

CREATE DATABASE IF NOT EXISTS `finance_db`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE `finance_db`;

-- -------------------------------------------------------------
-- 1. 用户表
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `t_user`;
CREATE TABLE `t_user` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    `username`        VARCHAR(50)  NOT NULL                COMMENT '登录账号',
    `password`        VARCHAR(100) NOT NULL                COMMENT '登录密码(BCrypt加密)',
    `nickname`        VARCHAR(50)  NOT NULL                COMMENT '姓名/昵称',
    `role_id`         BIGINT       NOT NULL                COMMENT '角色ID',
    `second_pwd`      VARCHAR(100) DEFAULT NULL            COMMENT '资金操作二次密码(BCrypt加密)',
    `status`          TINYINT      NOT NULL DEFAULT 1      COMMENT '账号状态 0禁用 1正常',
    `login_fail_count` INT         NOT NULL DEFAULT 0      COMMENT '连续登录失败次数',
    `lock_until`      DATETIME     DEFAULT NULL            COMMENT '账号锁定截止时间',
    `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`         TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除 0未删 1已删',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '用户表';

-- -------------------------------------------------------------
-- 2. 角色表
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `t_role`;
CREATE TABLE `t_role` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '角色ID',
    `role_name`   VARCHAR(50) NOT NULL                COMMENT '角色名称',
    `role_key`    VARCHAR(50) NOT NULL                COMMENT '角色标识 user/finance/admin',
    `data_scope`  INT         NOT NULL                COMMENT '数据权限 1仅本人 3全部账套（2 为历史值，已不用）',
    `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT     NOT NULL DEFAULT 0      COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_key` (`role_key`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '角色表';

-- -------------------------------------------------------------
-- 3. 权限表（菜单 / 按钮）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `t_permission`;
CREATE TABLE `t_permission` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '权限ID',
    `perm_name`  VARCHAR(50)  NOT NULL                COMMENT '权限名称',
    `perm_key`   VARCHAR(100) NOT NULL                COMMENT '权限标识 如 bill:add',
    `type`       TINYINT      NOT NULL                COMMENT '类型 1菜单 2按钮',
    `parent_id`  BIGINT       NOT NULL DEFAULT 0      COMMENT '父级权限ID',
    `path`       VARCHAR(100) DEFAULT NULL            COMMENT '前端路由路径(菜单用)',
    `icon`       VARCHAR(50)  DEFAULT NULL            COMMENT '菜单图标',
    `sort`       INT          NOT NULL DEFAULT 0      COMMENT '排序号',
    `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_parent` (`parent_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '权限表';

-- -------------------------------------------------------------
-- 4. 角色权限关联表
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `t_role_permission`;
CREATE TABLE `t_role_permission` (
    `id`      BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `role_id` BIGINT NOT NULL                COMMENT '角色ID',
    `perm_id` BIGINT NOT NULL                COMMENT '权限ID',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_perm` (`role_id`, `perm_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '角色权限关联表';

-- -------------------------------------------------------------
-- 5. 账套表
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `t_account_book`;
CREATE TABLE `t_account_book` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '账套ID',
    `book_name`   VARCHAR(50)  NOT NULL                COMMENT '账套名称',
    `remark`      VARCHAR(200) DEFAULT NULL            COMMENT '备注',
    `status`      TINYINT      NOT NULL DEFAULT 1      COMMENT '状态 0禁用 1启用',
    `create_user` BIGINT       NOT NULL                COMMENT '创建人ID',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    KEY `idx_create_user` (`create_user`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '账套表';

-- -------------------------------------------------------------
-- 6. 收支分类表（含月度预算额度）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `t_category`;
CREATE TABLE `t_category` (
    `id`            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '分类ID',
    `book_id`       BIGINT        NOT NULL                COMMENT '所属账套ID',
    `category_name` VARCHAR(50)   NOT NULL                COMMENT '分类名称',
    `type`          TINYINT       NOT NULL                COMMENT '类型 1收入 2支出',
    `budget_amount` DECIMAL(12,2) NOT NULL DEFAULT 0.00   COMMENT '月度预算额度',
    `create_time`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`       TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    KEY `idx_book_type` (`book_id`, `type`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '收支分类表';

-- -------------------------------------------------------------
-- 7. 收支账单表（核心业务表）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `t_bill`;
CREATE TABLE `t_bill` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '账单ID',
    `bill_no`     VARCHAR(32)   NOT NULL                COMMENT '单据流水号',
    `book_id`     BIGINT        NOT NULL                COMMENT '所属账套ID',
    `category_id` BIGINT        NOT NULL                COMMENT '收支分类ID',
    `reimb_id`    BIGINT        DEFAULT NULL            COMMENT '关联报销单ID(报销通过生成账单时写入)',
    `amount`      DECIMAL(12,2) NOT NULL                COMMENT '金额',
    `type`        TINYINT       NOT NULL                COMMENT '类型 1收入 2支出',
    `pay_type`    VARCHAR(20)   DEFAULT NULL            COMMENT '支付方式',
    `remark`      VARCHAR(200)  DEFAULT NULL            COMMENT '备注',
    `user_id`     BIGINT        NOT NULL                COMMENT '录入人ID',
    `bill_time`   DATETIME      NOT NULL                COMMENT '收支发生时间',
    `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '录入时间',
    `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_bill_no` (`bill_no`),
    UNIQUE KEY `uk_bill_reimb_id` (`reimb_id`),
    KEY `idx_bill_book_time` (`book_id`, `bill_time`),
    KEY `idx_bill_category` (`category_id`),
    KEY `idx_bill_user` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '收支账单表';

-- -------------------------------------------------------------
-- 8. 报销申请表
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `t_reimbursement`;
CREATE TABLE `t_reimbursement` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '报销单ID',
    `reimb_no`    VARCHAR(32)   NOT NULL                COMMENT '报销流水号',
    `book_id`     BIGINT        NOT NULL                COMMENT '所属账套ID',
    `category_id` BIGINT        NOT NULL                COMMENT '费用分类ID',
    `amount`      DECIMAL(12,2) NOT NULL                COMMENT '报销金额',
    `reason`      VARCHAR(200)  NOT NULL                COMMENT '报销事由',
    `status`      TINYINT       NOT NULL DEFAULT 0      COMMENT '状态 0待审核 1通过 2驳回 3已撤销',
    `reject_msg`  VARCHAR(200)  DEFAULT NULL            COMMENT '驳回意见',
    `user_id`     BIGINT        NOT NULL                COMMENT '申请人ID',
    `audit_user`  BIGINT        DEFAULT NULL            COMMENT '审核人ID',
    `audit_time`  DATETIME      DEFAULT NULL            COMMENT '审核时间',
    `version`     INT           NOT NULL DEFAULT 0      COMMENT '乐观锁版本号',
    `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
    `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除',
    `pending_key` VARCHAR(120)  GENERATED ALWAYS AS (
        IF(`status` = 0 AND `deleted` = 0,
           CONCAT(`user_id`, '_', `book_id`, '_', `category_id`, '_', `amount`),
           NULL)
    ) STORED COMMENT '待审核幂等键：仅待审核单据有值，其余为 NULL 不参与唯一约束',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_reimb_no` (`reimb_no`),
    UNIQUE KEY `uk_reimb_pending` (`pending_key`),
    KEY `idx_reimb_book_status` (`book_id`, `status`),
    KEY `idx_reimb_create_time` (`create_time`),
    KEY `idx_reimb_user` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '报销申请表';

-- -------------------------------------------------------------
-- 9. 附件表
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `t_attachment`;
CREATE TABLE `t_attachment` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '附件ID',
    `business_type` VARCHAR(20)  NOT NULL                COMMENT '业务类型 bill/reimbursement',
    `business_id`   BIGINT       NOT NULL                COMMENT '关联业务单据ID',
    `file_name`     VARCHAR(100) NOT NULL                COMMENT '文件原始名称',
    `file_url`      VARCHAR(255) NOT NULL                COMMENT '存储路径/URL',
    `file_size`     BIGINT       DEFAULT NULL            COMMENT '文件大小(字节)',
    `content_type`  VARCHAR(50)  DEFAULT NULL            COMMENT '文件MIME类型',
    `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    PRIMARY KEY (`id`),
    KEY `idx_att_business` (`business_type`, `business_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '附件表';

-- -------------------------------------------------------------
-- 10. 操作审计日志表（只增不删）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `t_operate_log`;
CREATE TABLE `t_operate_log` (
    `id`            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '日志ID',
    `user_id`       BIGINT      NOT NULL                COMMENT '操作人ID',
    `username`      VARCHAR(50) DEFAULT NULL            COMMENT '操作人账号(冗余便于查询)',
    `ip`            VARCHAR(50) DEFAULT NULL            COMMENT '请求IP',
    `business_type` VARCHAR(30) NOT NULL                COMMENT '业务模块',
    `operate_type`  VARCHAR(20) NOT NULL                COMMENT '操作类型 新增/修改/审核/删除',
    `before_data`   TEXT        DEFAULT NULL            COMMENT '修改前数据JSON',
    `after_data`    TEXT        DEFAULT NULL            COMMENT '修改后数据JSON',
    `trace_id`      VARCHAR(64) DEFAULT NULL            COMMENT '链路ID',
    `operate_time`  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (`id`),
    KEY `idx_log_user_time` (`user_id`, `operate_time`),
    KEY `idx_log_business` (`business_type`, `operate_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '操作审计日志表';

-- -------------------------------------------------------------
-- 11. 幂等记录表（可选增强）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `t_idempotent`;
CREATE TABLE `t_idempotent` (
    `id`             BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    `idempotent_key` VARCHAR(64) NOT NULL                COMMENT '幂等键',
    `business_type`  VARCHAR(30) NOT NULL                COMMENT '业务类型',
    `status`         TINYINT     NOT NULL DEFAULT 0      COMMENT '0处理中 1成功 2失败',
    `result_ref`     VARCHAR(64) DEFAULT NULL            COMMENT '生成单据号',
    `create_time`    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_idempotent_key` (`idempotent_key`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '幂等记录表';
