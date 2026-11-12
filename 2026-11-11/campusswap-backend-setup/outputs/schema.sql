-- =============================================================================
-- CampusSwap 校园二手交易平台 —— MySQL 8 DDL
-- 版本: 1.0    日期: 2026-11-11
-- 说明:
--   1. 共 14 张表，覆盖需求文档第 7 章实体：user / category / item / item_image /
--      trade_order / conversation / message / review / report / favorite /
--      admin_log / sensitive_word / notification / email_verification
--      （email_verification 为注册邮箱验证码的落地表，对应 F-ACC-02）。
--   2. 字符集统一 utf8mb4，引擎 InnoDB；所有表含主键、created_at、updated_at、
--      deleted 逻辑删除字段。
--   3. 不使用数据库外键：实体间关系由服务层维护，举报为多态关联，便于扩展。
--   4. 商品状态机（需求 7.11）：
--        PENDING_REVIEW -> ON_SALE -> RESERVED -> SOLD
--        ON_SALE -> OFF_SHELF / BANNED / EXPIRED
--        PENDING_REVIEW -> REJECTED -> PENDING_REVIEW
--        OFF_SHELF / EXPIRED / BANNED -> ON_SALE（重新上架/续期/申诉通过）
--        OFF_SHELF / REJECTED / EXPIRED / BANNED -> DELETED
--   5. 订单状态机（需求 7.12）：
--        PENDING_SELLER -> AGREED -> DELIVERED -> COMPLETED
--        PENDING_SELLER -> REJECTED / CANCELLED / EXPIRED
--        AGREED -> CANCELLED
--        DELIVERED -> DISPUTED -> COMPLETED / CANCELLED
--   6. 说明：OpenAPI 文档为兼容既有前端，订单状态对外仍使用
--      PENDING_PAYMENT / PAID / COMPLETED / CANCELLED；服务层负责与库内
--      8 状态机做映射（PENDING_PAYMENT≈PENDING_SELLER，PAID≈AGREED/DELIVERED）。
-- =============================================================================

SET NAMES utf8mb4;

CREATE DATABASE IF NOT EXISTS `campus_swap`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE `campus_swap`;

-- -----------------------------------------------------------------------------
-- 1. user 用户
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user` (
    `id`                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `student_no`        VARCHAR(32)     NOT NULL                COMMENT '学号，全局唯一；对外脱敏展示',
    `email`             VARCHAR(64)     NOT NULL                COMMENT '校园邮箱，唯一，用于身份校验与找回',
    `password_hash`     VARCHAR(100)    NOT NULL                COMMENT 'BCrypt 密码哈希',
    `nickname`          VARCHAR(32)     NOT NULL                COMMENT '昵称，唯一，需通过敏感词校验',
    `avatar_url`        VARCHAR(255)    NOT NULL DEFAULT ''     COMMENT '头像 URL',
    `bio`               VARCHAR(200)    NOT NULL DEFAULT ''     COMMENT '个人简介',
    `phone`             VARCHAR(20)              DEFAULT NULL   COMMENT '手机号，可选，默认不公开',
    `wechat`            VARCHAR(64)              DEFAULT NULL   COMMENT '微信号，可选',
    `default_location`  VARCHAR(100)             DEFAULT NULL   COMMENT '常用交付地点',
    `campus`            VARCHAR(50)     NOT NULL DEFAULT ''     COMMENT '校区',
    `role`              VARCHAR(20)     NOT NULL DEFAULT 'STUDENT' COMMENT '角色：STUDENT/ADMIN/SUPER_ADMIN',
    `status`            VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE'  COMMENT '状态：ACTIVE/LIMITED/MUTED/BANNED/DELETED',
    `identity_verified` TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '是否通过学籍校验：0 否 1 是',
    `credit_score`      INT             NOT NULL DEFAULT 100    COMMENT '信用分，初始 100',
    `rating_avg`        DECIMAL(2, 1)   NOT NULL DEFAULT 0.0    COMMENT '平均星级（冗余统计）',
    `rating_count`      INT             NOT NULL DEFAULT 0      COMMENT '评价数（冗余统计）',
    `sold_count`        INT             NOT NULL DEFAULT 0      COMMENT '累计卖出数（冗余统计）',
    `login_fail_count`  INT             NOT NULL DEFAULT 0      COMMENT '连续登录失败次数，用于锁定策略',
    `locked_until`      DATETIME                 DEFAULT NULL   COMMENT '登录锁定截止时间',
    `last_login_at`     DATETIME                 DEFAULT NULL   COMMENT '最后登录时间',
    `deleted`           TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常 1 已删除',
    `created_at`        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_student_no` (`student_no`),
    UNIQUE KEY `uk_user_email` (`email`),
    UNIQUE KEY `uk_user_nickname` (`nickname`),
    UNIQUE KEY `uk_user_phone` (`phone`),
    KEY `idx_user_status` (`status`),
    KEY `idx_user_role` (`role`),
    CONSTRAINT `chk_user_role` CHECK (`role` IN ('STUDENT', 'ADMIN', 'SUPER_ADMIN')),
    CONSTRAINT `chk_user_status` CHECK (`status` IN ('ACTIVE', 'LIMITED', 'MUTED', 'BANNED', 'DELETED')),
    CONSTRAINT `chk_user_rating` CHECK (`rating_avg` >= 0.0 AND `rating_avg` <= 5.0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户';

-- -----------------------------------------------------------------------------
-- 2. category 商品分类（树形自关联，parent_id = 0 为顶级）
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `category` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`        VARCHAR(50)     NOT NULL                COMMENT '分类名称，如“数码电子/手机”',
    `parent_id`   BIGINT UNSIGNED NOT NULL DEFAULT 0      COMMENT '父分类 ID，顶级为 0',
    `level`       TINYINT         NOT NULL DEFAULT 1      COMMENT '层级：1 顶级 / 2 二级',
    `icon_url`    VARCHAR(255)    NOT NULL DEFAULT ''     COMMENT '图标 URL 或 emoji',
    `sort`        INT             NOT NULL DEFAULT 0      COMMENT '排序值，升序展示',
    `status`      VARCHAR(10)     NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED/DISABLED',
    `item_count`  INT             NOT NULL DEFAULT 0      COMMENT '在售商品数（冗余统计，可异步刷新）',
    `deleted`     TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常 1 已删除',
    `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_category_parent_name` (`parent_id`, `name`),
    KEY `idx_category_parent` (`parent_id`),
    KEY `idx_category_status_sort` (`status`, `sort`),
    CONSTRAINT `chk_category_level` CHECK (`level` IN (1, 2)),
    CONSTRAINT `chk_category_status` CHECK (`status` IN ('ENABLED', 'DISABLED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品分类';

-- -----------------------------------------------------------------------------
-- 3. item 商品
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `item` (
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `seller_id`        BIGINT UNSIGNED NOT NULL                COMMENT '卖家用户 ID',
    `category_id`      BIGINT UNSIGNED NOT NULL                COMMENT '分类 ID',
    `title`            VARCHAR(80)     NOT NULL                COMMENT '标题，2~40 字',
    `description`      TEXT            NOT NULL                COMMENT '描述，10~1000 字',
    `price`            DECIMAL(10, 2)  NOT NULL                COMMENT '售价（元）',
    `original_price`   DECIMAL(10, 2)           DEFAULT NULL   COMMENT '原价（元），可选，用于展示折扣',
    `condition`        VARCHAR(20)     NOT NULL                COMMENT '成色：BRAND_NEW/LIKE_NEW/GOOD/FAIR',
    `trade_mode`       VARCHAR(20)     NOT NULL DEFAULT 'MEETUP' COMMENT '交付方式：MEETUP 面交 / DELIVERY 校内送达',
    `location`         VARCHAR(100)             DEFAULT NULL   COMMENT '交付地点文本',
    `campus`           VARCHAR(50)     NOT NULL DEFAULT ''     COMMENT '校区',
    `status`           VARCHAR(20)     NOT NULL DEFAULT 'ON_SALE' COMMENT '状态：PENDING_REVIEW/ON_SALE/RESERVED/SOLD/OFF_SHELF/REJECTED/EXPIRED/BANNED/DELETED',
    `cover_url`        VARCHAR(255)    NOT NULL DEFAULT ''     COMMENT '封面图（冗余，取首图）',
    `view_count`       INT             NOT NULL DEFAULT 0      COMMENT '浏览量',
    `favorite_count`   INT             NOT NULL DEFAULT 0      COMMENT '收藏数',
    `report_count`     INT             NOT NULL DEFAULT 0      COMMENT '被举报次数',
    `violation_count`  INT             NOT NULL DEFAULT 0      COMMENT '违规次数',
    `reject_reason`    VARCHAR(255)             DEFAULT NULL   COMMENT '审核驳回/下架原因',
    `published_at`     DATETIME                 DEFAULT NULL   COMMENT '首次上架时间',
    `expire_at`        DATETIME                 DEFAULT NULL   COMMENT '过期时间（发布后 60 天）',
    `sold_at`          DATETIME                 DEFAULT NULL   COMMENT '售出时间',
    `deleted`          TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常 1 已删除',
    `created_at`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_item_seller_status` (`seller_id`, `status`, `updated_at`),
    KEY `idx_item_category_status` (`category_id`, `status`, `published_at`),
    KEY `idx_item_status_published` (`status`, `published_at`),
    KEY `idx_item_status_price` (`status`, `price`),
    CONSTRAINT `chk_item_condition` CHECK (`condition` IN ('BRAND_NEW', 'LIKE_NEW', 'GOOD', 'FAIR')),
    CONSTRAINT `chk_item_trade_mode` CHECK (`trade_mode` IN ('MEETUP', 'DELIVERY')),
    CONSTRAINT `chk_item_status` CHECK (`status` IN ('PENDING_REVIEW', 'ON_SALE', 'RESERVED', 'SOLD', 'OFF_SHELF', 'REJECTED', 'EXPIRED', 'BANNED', 'DELETED')),
    CONSTRAINT `chk_item_price` CHECK (`price` > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品';

-- -----------------------------------------------------------------------------
-- 4. item_image 商品图片
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `item_image` (
    `id`         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `item_id`    BIGINT UNSIGNED NOT NULL                COMMENT '商品 ID',
    `url`        VARCHAR(255)    NOT NULL                COMMENT '图片访问地址',
    `sort`       INT             NOT NULL DEFAULT 0      COMMENT '排序，0 为封面',
    `width`      INT                      DEFAULT NULL   COMMENT '宽度（px），用于前端占位防抖动',
    `height`     INT                      DEFAULT NULL   COMMENT '高度（px），用于前端占位防抖动',
    `deleted`    TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常 1 已删除',
    `created_at` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_item_image_item_sort` (`item_id`, `sort`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品图片';

-- -----------------------------------------------------------------------------
-- 5. trade_order 交易订单
--    active_flag 生成列 + 唯一索引保证“一件商品同一时刻最多 1 个进行中订单”
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `trade_order` (
    `id`                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `order_no`          VARCHAR(32)     NOT NULL                COMMENT '业务订单号，如 CS202611110001，唯一',
    `item_id`           BIGINT UNSIGNED NOT NULL                COMMENT '商品 ID',
    `buyer_id`          BIGINT UNSIGNED NOT NULL                COMMENT '买家用户 ID',
    `seller_id`         BIGINT UNSIGNED NOT NULL                COMMENT '卖家用户 ID（冗余，便于查询）',
    `item_title`        VARCHAR(80)     NOT NULL                COMMENT '商品标题快照',
    `item_cover`        VARCHAR(255)    NOT NULL DEFAULT ''     COMMENT '商品封面快照',
    `price`             DECIMAL(10, 2)  NOT NULL                COMMENT '成交价快照（元）',
    `status`            VARCHAR(20)     NOT NULL DEFAULT 'PENDING_SELLER' COMMENT '状态：PENDING_SELLER/AGREED/DELIVERED/COMPLETED/CANCELLED/REJECTED/EXPIRED/DISPUTED',
    `buyer_message`     VARCHAR(200)             DEFAULT NULL   COMMENT '买家留言',
    `agree_time`        DATETIME                 DEFAULT NULL   COMMENT '约定交付时间',
    `agree_place`       VARCHAR(100)             DEFAULT NULL   COMMENT '约定交付地点',
    `reject_reason`     VARCHAR(255)             DEFAULT NULL   COMMENT '卖家拒绝理由',
    `cancel_reason`     VARCHAR(255)             DEFAULT NULL   COMMENT '取消原因',
    `cancel_by`         VARCHAR(20)              DEFAULT NULL   COMMENT '取消方：BUYER/SELLER/SYSTEM/ADMIN',
    `confirm_deadline`  DATETIME                 DEFAULT NULL   COMMENT '卖家确认截止时间（创建后 24h）',
    `receive_deadline`  DATETIME                 DEFAULT NULL   COMMENT '买家确认收货截止时间（交付后 48h）',
    `completed_at`      DATETIME                 DEFAULT NULL   COMMENT '完成时间',
    `active_flag`       TINYINT GENERATED ALWAYS AS (
                            CASE
                                WHEN `status` IN ('PENDING_SELLER', 'AGREED', 'DELIVERED', 'DISPUTED') THEN 1
                                ELSE NULL
                            END
                        ) STORED COMMENT '进行中订单标记：1 进行中，NULL 终态；配合唯一索引防重复下单',
    `deleted`           TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常 1 已删除',
    `created_at`        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_no` (`order_no`),
    UNIQUE KEY `uk_order_item_active` (`item_id`, `active_flag`),
    KEY `idx_order_buyer` (`buyer_id`, `status`, `created_at`),
    KEY `idx_order_seller` (`seller_id`, `status`, `created_at`),
    KEY `idx_order_item` (`item_id`, `created_at`),
    CONSTRAINT `chk_order_status` CHECK (`status` IN ('PENDING_SELLER', 'AGREED', 'DELIVERED', 'COMPLETED', 'CANCELLED', 'REJECTED', 'EXPIRED', 'DISPUTED')),
    CONSTRAINT `chk_order_cancel_by` CHECK (`cancel_by` IS NULL OR `cancel_by` IN ('BUYER', 'SELLER', 'SYSTEM', 'ADMIN'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '交易订单';

-- -----------------------------------------------------------------------------
-- 6. conversation 会话（(商品, 买家, 卖家) 唯一）
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `conversation` (
    `id`                   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `item_id`              BIGINT UNSIGNED NOT NULL                COMMENT '关联商品 ID',
    `buyer_id`             BIGINT UNSIGNED NOT NULL                COMMENT '买家用户 ID',
    `seller_id`            BIGINT UNSIGNED NOT NULL                COMMENT '卖家用户 ID',
    `last_message_at`      DATETIME                 DEFAULT NULL   COMMENT '最后消息时间（列表排序用）',
    `last_message_preview` VARCHAR(255)             DEFAULT NULL   COMMENT '最后一条消息摘要',
    `buyer_unread`         INT             NOT NULL DEFAULT 0      COMMENT '买家未读数',
    `seller_unread`        INT             NOT NULL DEFAULT 0      COMMENT '卖家未读数',
    `status`               VARCHAR(10)     NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/CLOSED',
    `deleted`              TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常 1 已删除',
    `created_at`           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_conversation_item_buyer_seller` (`item_id`, `buyer_id`, `seller_id`),
    KEY `idx_conversation_buyer` (`buyer_id`, `last_message_at`),
    KEY `idx_conversation_seller` (`seller_id`, `last_message_at`),
    CONSTRAINT `chk_conversation_status` CHECK (`status` IN ('ACTIVE', 'CLOSED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '会话';

-- -----------------------------------------------------------------------------
-- 7. message 消息
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `message` (
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `conversation_id` BIGINT UNSIGNED NOT NULL                COMMENT '会话 ID',
    `sender_id`       BIGINT UNSIGNED NOT NULL                COMMENT '发送者用户 ID',
    `type`            VARCHAR(10)     NOT NULL DEFAULT 'TEXT' COMMENT '类型：TEXT/IMAGE/SYSTEM',
    `content`         VARCHAR(1000)   NOT NULL                COMMENT '文本内容或图片 URL',
    `status`          VARCHAR(10)     NOT NULL DEFAULT 'NORMAL' COMMENT '状态：NORMAL/BLOCKED',
    `deleted`         TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常 1 已删除',
    `created_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间（消息列表主排序键）',
    `updated_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_message_conversation_created` (`conversation_id`, `created_at`),
    KEY `idx_message_sender` (`sender_id`, `created_at`),
    CONSTRAINT `chk_message_type` CHECK (`type` IN ('TEXT', 'IMAGE', 'SYSTEM')),
    CONSTRAINT `chk_message_status` CHECK (`status` IN ('NORMAL', 'BLOCKED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '消息';

-- -----------------------------------------------------------------------------
-- 8. review 评价（同一订单每人仅一条）
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `review` (
    `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `order_id`     BIGINT UNSIGNED NOT NULL                COMMENT '订单 ID',
    `item_id`      BIGINT UNSIGNED NOT NULL                COMMENT '商品 ID（冗余，便于商品页聚合）',
    `reviewer_id`  BIGINT UNSIGNED NOT NULL                COMMENT '评价人用户 ID',
    `reviewee_id`  BIGINT UNSIGNED NOT NULL                COMMENT '被评价人用户 ID',
    `role`         VARCHAR(20)     NOT NULL                COMMENT '评价方向：BUYER_TO_SELLER/SELLER_TO_BUYER',
    `rating`       TINYINT         NOT NULL                COMMENT '星级评分，1~5',
    `tags`         JSON                     DEFAULT NULL   COMMENT '标签集合，字符串数组',
    `content`      VARCHAR(200)             DEFAULT NULL   COMMENT '文字评价，≤200 字',
    `anonymous`    TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '是否匿名展示：0 否 1 是',
    `status`       VARCHAR(10)     NOT NULL DEFAULT 'VISIBLE' COMMENT '状态：VISIBLE/HIDDEN',
    `deleted`      TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常 1 已删除',
    `created_at`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_review_order_reviewer` (`order_id`, `reviewer_id`),
    KEY `idx_review_item` (`item_id`, `created_at`),
    KEY `idx_review_reviewee` (`reviewee_id`, `status`, `created_at`),
    CONSTRAINT `chk_review_role` CHECK (`role` IN ('BUYER_TO_SELLER', 'SELLER_TO_BUYER')),
    CONSTRAINT `chk_review_rating` CHECK (`rating` BETWEEN 1 AND 5),
    CONSTRAINT `chk_review_status` CHECK (`status` IN ('VISIBLE', 'HIDDEN'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '评价';

-- -----------------------------------------------------------------------------
-- 9. report 举报（多态关联 target_type + target_id）
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `report` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `reporter_id`   BIGINT UNSIGNED NOT NULL                COMMENT '举报人用户 ID',
    `target_type`   VARCHAR(10)     NOT NULL                COMMENT '目标类型：ITEM/USER/MESSAGE',
    `target_id`     BIGINT UNSIGNED NOT NULL                COMMENT '目标 ID（多态，不建外键）',
    `reason_type`   VARCHAR(30)     NOT NULL                COMMENT '原因：PROHIBITED/FAKE_DESCRIPTION/PRICE_FRAUD/ABUSIVE/AD_SPAM/PRIVACY/OTHER',
    `description`   VARCHAR(500)             DEFAULT NULL   COMMENT '补充说明',
    `evidence_urls` JSON                     DEFAULT NULL   COMMENT '证据图片 URL 数组',
    `status`        VARCHAR(10)     NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/ACCEPTED/REJECTED',
    `handler_id`    BIGINT UNSIGNED          DEFAULT NULL   COMMENT '处理人用户 ID',
    `handle_action` VARCHAR(20)     NOT NULL DEFAULT 'NONE' COMMENT '处置：NONE/WARN/TAKE_DOWN/MUTE/BAN',
    `handle_note`   VARCHAR(255)             DEFAULT NULL   COMMENT '处理说明',
    `handled_at`    DATETIME                 DEFAULT NULL   COMMENT '处理时间',
    `deleted`       TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常 1 已删除',
    `created_at`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_report_status_created` (`status`, `created_at`),
    KEY `idx_report_target` (`target_type`, `target_id`),
    KEY `idx_report_reporter` (`reporter_id`, `created_at`),
    CONSTRAINT `chk_report_target_type` CHECK (`target_type` IN ('ITEM', 'USER', 'MESSAGE')),
    CONSTRAINT `chk_report_reason` CHECK (`reason_type` IN ('PROHIBITED', 'FAKE_DESCRIPTION', 'PRICE_FRAUD', 'ABUSIVE', 'AD_SPAM', 'PRIVACY', 'OTHER')),
    CONSTRAINT `chk_report_status` CHECK (`status` IN ('PENDING', 'ACCEPTED', 'REJECTED')),
    CONSTRAINT `chk_report_action` CHECK (`handle_action` IN ('NONE', 'WARN', 'TAKE_DOWN', 'MUTE', 'BAN'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '举报';

-- -----------------------------------------------------------------------------
-- 10. favorite 收藏（(user_id, item_id) 唯一；取消后再次收藏请复用原记录并置 deleted=0）
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `favorite` (
    `id`         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`    BIGINT UNSIGNED NOT NULL                COMMENT '用户 ID',
    `item_id`    BIGINT UNSIGNED NOT NULL                COMMENT '商品 ID',
    `deleted`    TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常 1 已取消',
    `created_at` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
    `updated_at` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_favorite_user_item` (`user_id`, `item_id`),
    KEY `idx_favorite_user_created` (`user_id`, `created_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '收藏';

-- -----------------------------------------------------------------------------
-- 11. admin_log 管理操作审计日志（只增不删）
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `admin_log` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `admin_id`    BIGINT UNSIGNED NOT NULL                COMMENT '操作管理员用户 ID',
    `action`      VARCHAR(50)     NOT NULL                COMMENT '动作，如 AUDIT_ITEM/BAN_USER/HANDLE_REPORT',
    `target_type` VARCHAR(20)     NOT NULL                COMMENT '目标类型：ITEM/USER/MESSAGE/REPORT/CATEGORY',
    `target_id`   BIGINT UNSIGNED          DEFAULT NULL   COMMENT '目标 ID',
    `detail`      JSON                     DEFAULT NULL   COMMENT '操作详情快照',
    `ip`          VARCHAR(45)              DEFAULT NULL   COMMENT '操作 IP（兼容 IPv6）',
    `deleted`     TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：审计日志不物理删除，该字段仅保持表结构统一',
    `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    `updated_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_admin_log_admin` (`admin_id`, `created_at`),
    KEY `idx_admin_log_target` (`target_type`, `target_id`),
    KEY `idx_admin_log_action` (`action`, `created_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '管理操作审计日志';

-- -----------------------------------------------------------------------------
-- 12. sensitive_word 敏感词库
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sensitive_word` (
    `id`         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `word`       VARCHAR(64)     NOT NULL                COMMENT '敏感词',
    `category`   VARCHAR(20)     NOT NULL DEFAULT 'OTHER' COMMENT '分类：PROHIBITED/AD/ABUSE/OTHER',
    `enabled`    TINYINT(1)      NOT NULL DEFAULT 1      COMMENT '是否启用：0 否 1 是',
    `deleted`    TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常 1 已删除',
    `created_at` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_sensitive_word_word` (`word`),
    KEY `idx_sensitive_word_enabled` (`enabled`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '敏感词库';

-- -----------------------------------------------------------------------------
-- 13. notification 站内通知（P1）
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `notification` (
    `id`         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`    BIGINT UNSIGNED NOT NULL                COMMENT '接收用户 ID',
    `type`       VARCHAR(30)     NOT NULL                COMMENT '通知类型，如 ITEM_AUDITED/ORDER_UPDATED/REPORT_RESULT',
    `title`      VARCHAR(100)    NOT NULL                COMMENT '标题',
    `content`    VARCHAR(500)    NOT NULL                COMMENT '内容',
    `read_flag`  TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '是否已读：0 否 1 是',
    `ref_id`     BIGINT UNSIGNED          DEFAULT NULL   COMMENT '关联业务 ID',
    `deleted`    TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常 1 已删除',
    `created_at` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_notification_user_read` (`user_id`, `read_flag`, `created_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '站内通知';

-- -----------------------------------------------------------------------------
-- 14. email_verification 邮箱验证码（注册/找回密码）
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `email_verification` (
    `id`         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `email`      VARCHAR(64)     NOT NULL                COMMENT '目标邮箱',
    `code`       VARCHAR(10)     NOT NULL                COMMENT '验证码',
    `scene`      VARCHAR(20)     NOT NULL DEFAULT 'REGISTER' COMMENT '场景：REGISTER/RESET_PASSWORD',
    `used`       TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '是否已使用：0 否 1 是',
    `expire_at`  DATETIME        NOT NULL                COMMENT '过期时间（默认 5 分钟）',
    `ip`         VARCHAR(45)              DEFAULT NULL   COMMENT '请求 IP',
    `deleted`    TINYINT(1)      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常 1 已删除',
    `created_at` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_email_code_email_scene` (`email`, `scene`, `created_at`),
    KEY `idx_email_code_expire` (`expire_at`),
    CONSTRAINT `chk_email_scene` CHECK (`scene` IN ('REGISTER', 'RESET_PASSWORD'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '邮箱验证码';

-- =============================================================================
-- 分类种子数据（8 个顶级 + 24 个二级）
-- 使用显式 ID 便于前端与商品种子引用；INSERT IGNORE 保证脚本可重复执行。
-- =============================================================================
INSERT IGNORE INTO `category` (`id`, `name`, `parent_id`, `level`, `icon_url`, `sort`, `status`) VALUES
    (1,   '数码电子', 0, 1, '📱', 10, 'ENABLED'),
    (2,   '图书教材', 0, 1, '📚', 20, 'ENABLED'),
    (3,   '生活用品', 0, 1, '🧺', 30, 'ENABLED'),
    (4,   '运动户外', 0, 1, '🚴', 40, 'ENABLED'),
    (5,   '服饰鞋包', 0, 1, '👕', 50, 'ENABLED'),
    (6,   '美妆个护', 0, 1, '🧴', 60, 'ENABLED'),
    (7,   '乐器文娱', 0, 1, '🎸', 70, 'ENABLED'),
    (8,   '其他闲置', 0, 1, '📦', 80, 'ENABLED'),

    (101, '手机',       1, 2, '', 10, 'ENABLED'),
    (102, '电脑/笔记本', 1, 2, '', 20, 'ENABLED'),
    (103, '平板',       1, 2, '', 30, 'ENABLED'),
    (104, '相机/摄影',  1, 2, '', 40, 'ENABLED'),
    (105, '耳机/音响',  1, 2, '', 50, 'ENABLED'),
    (106, '数码配件',   1, 2, '', 60, 'ENABLED'),

    (201, '教材课本',   2, 2, '', 10, 'ENABLED'),
    (202, '考研/考证',  2, 2, '', 20, 'ENABLED'),
    (203, '课外读物',   2, 2, '', 30, 'ENABLED'),

    (301, '宿舍用品',   3, 2, '', 10, 'ENABLED'),
    (302, '日用百货',   3, 2, '', 20, 'ENABLED'),
    (303, '小家电',     3, 2, '', 30, 'ENABLED'),

    (401, '自行车',     4, 2, '', 10, 'ENABLED'),
    (402, '健身器材',   4, 2, '', 20, 'ENABLED'),
    (403, '球类装备',   4, 2, '', 30, 'ENABLED'),

    (501, '男装',       5, 2, '', 10, 'ENABLED'),
    (502, '女装',       5, 2, '', 20, 'ENABLED'),
    (503, '鞋靴',       5, 2, '', 30, 'ENABLED'),
    (504, '箱包',       5, 2, '', 40, 'ENABLED'),

    (601, '护肤',       6, 2, '', 10, 'ENABLED'),
    (602, '彩妆',       6, 2, '', 20, 'ENABLED'),

    (701, '乐器',       7, 2, '', 10, 'ENABLED'),
    (702, '桌游/手办',  7, 2, '', 20, 'ENABLED'),

    (801, '其他',       8, 2, '', 10, 'ENABLED');
