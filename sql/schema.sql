-- CampusSwap 数据库结构（仅表结构，不含任何业务数据）
-- 使用方法：
--   CREATE DATABASE campus_swap DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
--   mysql -u<user> -p campus_swap < sql/schema.sql

-- MySQL dump 10.13  Distrib 8.0.34, for Win64 (x86_64)
--
-- Host: 127.0.0.1    Database: campus_swap
-- ------------------------------------------------------
-- Server version	8.0.34

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `admin_log`
--

DROP TABLE IF EXISTS `admin_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `admin_log` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `admin_id` bigint unsigned NOT NULL COMMENT '操作管理员用户 ID',
  `action` varchar(50) NOT NULL COMMENT '动作，如 AUDIT_ITEM/BAN_USER/HANDLE_REPORT',
  `target_type` varchar(20) NOT NULL COMMENT '目标类型：ITEM/USER/MESSAGE/REPORT/CATEGORY',
  `target_id` bigint unsigned DEFAULT NULL COMMENT '目标 ID',
  `detail` json DEFAULT NULL COMMENT '操作详情快照',
  `ip` varchar(45) DEFAULT NULL COMMENT '操作 IP（兼容 IPv6）',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：审计日志不物理删除，该字段仅保持表结构统一',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_admin_log_admin` (`admin_id`,`created_at`),
  KEY `idx_admin_log_target` (`target_type`,`target_id`),
  KEY `idx_admin_log_action` (`action`,`created_at`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='管理操作审计日志';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `admin_log`
--


--
-- Table structure for table `category`
--

DROP TABLE IF EXISTS `category`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `category` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(50) NOT NULL COMMENT '分类名称，如“数码电子/手机”',
  `parent_id` bigint unsigned NOT NULL DEFAULT '0' COMMENT '父分类 ID，顶级为 0',
  `level` tinyint NOT NULL DEFAULT '1' COMMENT '层级：1 顶级 / 2 二级',
  `icon_url` varchar(255) NOT NULL DEFAULT '' COMMENT '图标 URL 或 emoji',
  `sort` int NOT NULL DEFAULT '0' COMMENT '排序值，升序展示',
  `status` varchar(10) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED/DISABLED',
  `item_count` int NOT NULL DEFAULT '0' COMMENT '在售商品数（冗余统计，可异步刷新）',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0 正常 1 已删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_category_parent_name` (`parent_id`,`name`),
  KEY `idx_category_parent` (`parent_id`),
  KEY `idx_category_status_sort` (`status`,`sort`),
  CONSTRAINT `chk_category_level` CHECK ((`level` in (1,2))),
  CONSTRAINT `chk_category_status` CHECK ((`status` in (_utf8mb4'ENABLED',_utf8mb4'DISABLED')))
) ENGINE=InnoDB AUTO_INCREMENT=802 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品分类';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `category`
--


--
-- Table structure for table `conversation`
--

DROP TABLE IF EXISTS `conversation`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `conversation` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `item_id` bigint unsigned NOT NULL COMMENT '关联商品 ID',
  `buyer_id` bigint unsigned NOT NULL COMMENT '买家用户 ID',
  `seller_id` bigint unsigned NOT NULL COMMENT '卖家用户 ID',
  `last_message_at` datetime DEFAULT NULL COMMENT '最后消息时间（列表排序用）',
  `last_message_preview` varchar(255) DEFAULT NULL COMMENT '最后一条消息摘要',
  `buyer_unread` int NOT NULL DEFAULT '0' COMMENT '买家未读数',
  `seller_unread` int NOT NULL DEFAULT '0' COMMENT '卖家未读数',
  `status` varchar(10) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/CLOSED',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0 正常 1 已删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_conversation_item_buyer_seller` (`item_id`,`buyer_id`,`seller_id`),
  KEY `idx_conversation_buyer` (`buyer_id`,`last_message_at`),
  KEY `idx_conversation_seller` (`seller_id`,`last_message_at`),
  CONSTRAINT `chk_conversation_status` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'CLOSED')))
) ENGINE=InnoDB AUTO_INCREMENT=17 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='会话';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `conversation`
--


--
-- Table structure for table `email_verification`
--

DROP TABLE IF EXISTS `email_verification`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `email_verification` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `email` varchar(64) NOT NULL COMMENT '目标邮箱',
  `code` varchar(10) NOT NULL COMMENT '验证码',
  `scene` varchar(20) NOT NULL DEFAULT 'REGISTER' COMMENT '场景：REGISTER/RESET_PASSWORD',
  `used` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否已使用：0 否 1 是',
  `expire_at` datetime NOT NULL COMMENT '过期时间（默认 5 分钟）',
  `ip` varchar(45) DEFAULT NULL COMMENT '请求 IP',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0 正常 1 已删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_email_code_email_scene` (`email`,`scene`,`created_at`),
  KEY `idx_email_code_expire` (`expire_at`),
  CONSTRAINT `chk_email_scene` CHECK ((`scene` in (_utf8mb4'REGISTER',_utf8mb4'RESET_PASSWORD')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='邮箱验证码';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `email_verification`
--


--
-- Table structure for table `favorite`
--

DROP TABLE IF EXISTS `favorite`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `favorite` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint unsigned NOT NULL COMMENT '用户 ID',
  `item_id` bigint unsigned NOT NULL COMMENT '商品 ID',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0 正常 1 已取消',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_favorite_user_item` (`user_id`,`item_id`),
  KEY `idx_favorite_user_created` (`user_id`,`created_at`)
) ENGINE=InnoDB AUTO_INCREMENT=74 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='收藏';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `favorite`
--


--
-- Table structure for table `item`
--

DROP TABLE IF EXISTS `item`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `item` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `seller_id` bigint unsigned NOT NULL COMMENT '卖家用户 ID',
  `category_id` bigint unsigned NOT NULL COMMENT '分类 ID',
  `title` varchar(80) NOT NULL COMMENT '标题，2~40 字',
  `description` text NOT NULL COMMENT '描述，10~1000 字',
  `price` decimal(10,2) NOT NULL COMMENT '售价（元）',
  `original_price` decimal(10,2) DEFAULT NULL COMMENT '原价（元），可选，用于展示折扣',
  `condition` varchar(20) NOT NULL COMMENT '成色：BRAND_NEW/LIKE_NEW/GOOD/FAIR',
  `trade_mode` varchar(20) NOT NULL DEFAULT 'MEETUP' COMMENT '交付方式：MEETUP 面交 / DELIVERY 校内送达',
  `location` varchar(100) DEFAULT NULL COMMENT '交付地点文本',
  `campus` varchar(50) NOT NULL DEFAULT '' COMMENT '校区',
  `status` varchar(20) NOT NULL DEFAULT 'ON_SALE' COMMENT '状态：PENDING_REVIEW/ON_SALE/RESERVED/SOLD/OFF_SHELF/REJECTED/EXPIRED/BANNED/DELETED',
  `cover_url` varchar(255) NOT NULL DEFAULT '' COMMENT '封面图（冗余，取首图）',
  `view_count` int NOT NULL DEFAULT '0' COMMENT '浏览量',
  `favorite_count` int NOT NULL DEFAULT '0' COMMENT '收藏数',
  `report_count` int NOT NULL DEFAULT '0' COMMENT '被举报次数',
  `violation_count` int NOT NULL DEFAULT '0' COMMENT '违规次数',
  `reject_reason` varchar(255) DEFAULT NULL COMMENT '审核驳回/下架原因',
  `published_at` datetime DEFAULT NULL COMMENT '首次上架时间',
  `expire_at` datetime DEFAULT NULL COMMENT '过期时间（发布后 60 天）',
  `sold_at` datetime DEFAULT NULL COMMENT '售出时间',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0 正常 1 已删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_seller_status` (`seller_id`,`status`,`updated_at`),
  KEY `idx_item_category_status` (`category_id`,`status`,`published_at`),
  KEY `idx_item_status_published` (`status`,`published_at`),
  KEY `idx_item_status_price` (`status`,`price`),
  CONSTRAINT `chk_item_condition` CHECK ((`condition` in (_utf8mb4'BRAND_NEW',_utf8mb4'LIKE_NEW',_utf8mb4'GOOD',_utf8mb4'FAIR'))),
  CONSTRAINT `chk_item_price` CHECK ((`price` > 0)),
  CONSTRAINT `chk_item_status` CHECK ((`status` in (_utf8mb4'PENDING_REVIEW',_utf8mb4'ON_SALE',_utf8mb4'RESERVED',_utf8mb4'SOLD',_utf8mb4'OFF_SHELF',_utf8mb4'REJECTED',_utf8mb4'EXPIRED',_utf8mb4'BANNED',_utf8mb4'DELETED'))),
  CONSTRAINT `chk_item_trade_mode` CHECK ((`trade_mode` in (_utf8mb4'MEETUP',_utf8mb4'DELIVERY')))
) ENGINE=InnoDB AUTO_INCREMENT=9038 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `item`
--


--
-- Table structure for table `item_image`
--

DROP TABLE IF EXISTS `item_image`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `item_image` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `item_id` bigint unsigned NOT NULL COMMENT '商品 ID',
  `url` varchar(255) NOT NULL COMMENT '图片访问地址',
  `sort` int NOT NULL DEFAULT '0' COMMENT '排序，0 为封面',
  `width` int DEFAULT NULL COMMENT '宽度（px），用于前端占位防抖动',
  `height` int DEFAULT NULL COMMENT '高度（px），用于前端占位防抖动',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0 正常 1 已删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_image_item_sort` (`item_id`,`sort`)
) ENGINE=InnoDB AUTO_INCREMENT=90042 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品图片';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `item_image`
--


--
-- Table structure for table `message`
--

DROP TABLE IF EXISTS `message`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `message` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `conversation_id` bigint unsigned NOT NULL COMMENT '会话 ID',
  `sender_id` bigint unsigned NOT NULL COMMENT '发送者用户 ID',
  `type` varchar(10) NOT NULL DEFAULT 'TEXT' COMMENT '类型：TEXT/IMAGE/SYSTEM',
  `content` varchar(1000) NOT NULL COMMENT '文本内容或图片 URL',
  `status` varchar(10) NOT NULL DEFAULT 'NORMAL' COMMENT '状态：NORMAL/BLOCKED',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0 正常 1 已删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间（消息列表主排序键）',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_message_conversation_created` (`conversation_id`,`created_at`),
  KEY `idx_message_sender` (`sender_id`,`created_at`),
  CONSTRAINT `chk_message_status` CHECK ((`status` in (_utf8mb4'NORMAL',_utf8mb4'BLOCKED'))),
  CONSTRAINT `chk_message_type` CHECK ((`type` in (_utf8mb4'TEXT',_utf8mb4'IMAGE',_utf8mb4'SYSTEM')))
) ENGINE=InnoDB AUTO_INCREMENT=27 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='消息';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `message`
--


--
-- Table structure for table `notification`
--

DROP TABLE IF EXISTS `notification`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `notification` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint unsigned NOT NULL COMMENT '接收用户 ID',
  `type` varchar(30) NOT NULL COMMENT '通知类型，如 ITEM_AUDITED/ORDER_UPDATED/REPORT_RESULT',
  `title` varchar(100) NOT NULL COMMENT '标题',
  `content` varchar(500) NOT NULL COMMENT '内容',
  `read_flag` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否已读：0 否 1 是',
  `ref_id` bigint unsigned DEFAULT NULL COMMENT '关联业务 ID',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0 正常 1 已删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_notification_user_read` (`user_id`,`read_flag`,`created_at`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内通知';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `notification`
--


--
-- Table structure for table `report`
--

DROP TABLE IF EXISTS `report`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `report` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `reporter_id` bigint unsigned NOT NULL COMMENT '举报人用户 ID',
  `target_type` varchar(10) NOT NULL COMMENT '目标类型：ITEM/USER/MESSAGE',
  `target_id` bigint unsigned NOT NULL COMMENT '目标 ID（多态，不建外键）',
  `reason_type` varchar(30) NOT NULL COMMENT '原因：PROHIBITED/FAKE_DESCRIPTION/PRICE_FRAUD/ABUSIVE/AD_SPAM/PRIVACY/OTHER',
  `description` varchar(500) DEFAULT NULL COMMENT '补充说明',
  `evidence_urls` json DEFAULT NULL COMMENT '证据图片 URL 数组',
  `status` varchar(10) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/ACCEPTED/REJECTED',
  `handler_id` bigint unsigned DEFAULT NULL COMMENT '处理人用户 ID',
  `handle_action` varchar(20) NOT NULL DEFAULT 'NONE' COMMENT '处置：NONE/WARN/TAKE_DOWN/MUTE/BAN',
  `handle_note` varchar(255) DEFAULT NULL COMMENT '处理说明',
  `handled_at` datetime DEFAULT NULL COMMENT '处理时间',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0 正常 1 已删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_report_status_created` (`status`,`created_at`),
  KEY `idx_report_target` (`target_type`,`target_id`),
  KEY `idx_report_reporter` (`reporter_id`,`created_at`),
  CONSTRAINT `chk_report_action` CHECK ((`handle_action` in (_utf8mb4'NONE',_utf8mb4'WARN',_utf8mb4'TAKE_DOWN',_utf8mb4'MUTE',_utf8mb4'BAN'))),
  CONSTRAINT `chk_report_reason` CHECK ((`reason_type` in (_utf8mb4'PROHIBITED',_utf8mb4'FAKE_DESCRIPTION',_utf8mb4'PRICE_FRAUD',_utf8mb4'ABUSIVE',_utf8mb4'AD_SPAM',_utf8mb4'PRIVACY',_utf8mb4'OTHER'))),
  CONSTRAINT `chk_report_status` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'ACCEPTED',_utf8mb4'REJECTED'))),
  CONSTRAINT `chk_report_target_type` CHECK ((`target_type` in (_utf8mb4'ITEM',_utf8mb4'USER',_utf8mb4'MESSAGE')))
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='举报';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `report`
--


--
-- Table structure for table `review`
--

DROP TABLE IF EXISTS `review`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `review` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id` bigint unsigned NOT NULL COMMENT '订单 ID',
  `item_id` bigint unsigned NOT NULL COMMENT '商品 ID（冗余，便于商品页聚合）',
  `reviewer_id` bigint unsigned NOT NULL COMMENT '评价人用户 ID',
  `reviewee_id` bigint unsigned NOT NULL COMMENT '被评价人用户 ID',
  `role` varchar(20) NOT NULL COMMENT '评价方向：BUYER_TO_SELLER/SELLER_TO_BUYER',
  `rating` tinyint NOT NULL COMMENT '星级评分，1~5',
  `tags` json DEFAULT NULL COMMENT '标签集合，字符串数组',
  `content` varchar(200) DEFAULT NULL COMMENT '文字评价，≤200 字',
  `anonymous` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否匿名展示：0 否 1 是',
  `status` varchar(10) NOT NULL DEFAULT 'VISIBLE' COMMENT '状态：VISIBLE/HIDDEN',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0 正常 1 已删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_review_order_reviewer` (`order_id`,`reviewer_id`),
  KEY `idx_review_item` (`item_id`,`created_at`),
  KEY `idx_review_reviewee` (`reviewee_id`,`status`,`created_at`),
  CONSTRAINT `chk_review_rating` CHECK ((`rating` between 1 and 5)),
  CONSTRAINT `chk_review_role` CHECK ((`role` in (_utf8mb4'BUYER_TO_SELLER',_utf8mb4'SELLER_TO_BUYER'))),
  CONSTRAINT `chk_review_status` CHECK ((`status` in (_utf8mb4'VISIBLE',_utf8mb4'HIDDEN')))
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评价';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `review`
--


--
-- Table structure for table `sensitive_word`
--

DROP TABLE IF EXISTS `sensitive_word`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sensitive_word` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `word` varchar(64) NOT NULL COMMENT '敏感词',
  `category` varchar(20) NOT NULL DEFAULT 'OTHER' COMMENT '分类：PROHIBITED/AD/ABUSE/OTHER',
  `enabled` tinyint(1) NOT NULL DEFAULT '1' COMMENT '是否启用：0 否 1 是',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0 正常 1 已删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sensitive_word_word` (`word`),
  KEY `idx_sensitive_word_enabled` (`enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='敏感词库';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sensitive_word`
--


--
-- Table structure for table `trade_order`
--

DROP TABLE IF EXISTS `trade_order`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `trade_order` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_no` varchar(32) NOT NULL COMMENT '业务订单号，如 CS202611110001，唯一',
  `item_id` bigint unsigned NOT NULL COMMENT '商品 ID',
  `buyer_id` bigint unsigned NOT NULL COMMENT '买家用户 ID',
  `seller_id` bigint unsigned NOT NULL COMMENT '卖家用户 ID（冗余，便于查询）',
  `item_title` varchar(80) NOT NULL COMMENT '商品标题快照',
  `item_cover` varchar(255) NOT NULL DEFAULT '' COMMENT '商品封面快照',
  `price` decimal(10,2) NOT NULL COMMENT '成交价快照（元）',
  `status` varchar(20) NOT NULL DEFAULT 'PENDING_SELLER' COMMENT '状态：PENDING_SELLER/AGREED/DELIVERED/COMPLETED/CANCELLED/REJECTED/EXPIRED/DISPUTED',
  `buyer_message` varchar(200) DEFAULT NULL COMMENT '买家留言',
  `agree_time` datetime DEFAULT NULL COMMENT '约定交付时间',
  `agree_place` varchar(100) DEFAULT NULL COMMENT '约定交付地点',
  `reject_reason` varchar(255) DEFAULT NULL COMMENT '卖家拒绝理由',
  `cancel_reason` varchar(255) DEFAULT NULL COMMENT '取消原因',
  `cancel_by` varchar(20) DEFAULT NULL COMMENT '取消方：BUYER/SELLER/SYSTEM/ADMIN',
  `confirm_deadline` datetime DEFAULT NULL COMMENT '卖家确认截止时间（创建后 24h）',
  `receive_deadline` datetime DEFAULT NULL COMMENT '买家确认收货截止时间（交付后 48h）',
  `completed_at` datetime DEFAULT NULL COMMENT '完成时间',
  `active_flag` tinyint DEFAULT NULL COMMENT '进行中订单标记：1 进行中，NULL 终态；配合唯一索引防重复下单',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0 正常 1 已删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  UNIQUE KEY `uk_trade_order_active` (`item_id`,`active_flag`),
  KEY `idx_order_buyer` (`buyer_id`,`status`,`created_at`),
  KEY `idx_order_seller` (`seller_id`,`status`,`created_at`),
  KEY `idx_order_item` (`item_id`,`created_at`),
  CONSTRAINT `chk_order_cancel_by` CHECK (((`cancel_by` is null) or (`cancel_by` in (_utf8mb4'BUYER',_utf8mb4'SELLER',_utf8mb4'SYSTEM',_utf8mb4'ADMIN')))),
  CONSTRAINT `chk_order_status` CHECK ((`status` in (_utf8mb4'PENDING_SELLER',_utf8mb4'AGREED',_utf8mb4'DELIVERED',_utf8mb4'COMPLETED',_utf8mb4'CANCELLED',_utf8mb4'REJECTED',_utf8mb4'EXPIRED',_utf8mb4'DISPUTED')))
) ENGINE=InnoDB AUTO_INCREMENT=14 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='交易订单';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `trade_order`
--


--
-- Table structure for table `user`
--

DROP TABLE IF EXISTS `user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_no` varchar(32) NOT NULL COMMENT '学号，全局唯一；对外脱敏展示',
  `email` varchar(64) DEFAULT NULL COMMENT '校园邮箱，唯一，用于身份校验与找回',
  `password_hash` varchar(100) NOT NULL COMMENT 'BCrypt 密码哈希',
  `nickname` varchar(32) NOT NULL COMMENT '昵称，唯一，需通过敏感词校验',
  `avatar_url` varchar(255) DEFAULT '' COMMENT '头像 URL',
  `bio` varchar(200) NOT NULL DEFAULT '' COMMENT '个人简介',
  `phone` varchar(20) DEFAULT NULL COMMENT '手机号，可选，默认不公开',
  `wechat` varchar(64) DEFAULT NULL COMMENT '微信号，可选',
  `default_location` varchar(100) DEFAULT NULL COMMENT '常用交付地点',
  `campus` varchar(50) NOT NULL DEFAULT '' COMMENT '校区',
  `role` varchar(20) NOT NULL DEFAULT 'STUDENT' COMMENT '角色：STUDENT/ADMIN/SUPER_ADMIN',
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/LIMITED/MUTED/BANNED/DELETED',
  `identity_verified` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否通过学籍校验：0 否 1 是',
  `credit_score` int NOT NULL DEFAULT '100' COMMENT '信用分，初始 100',
  `rating_avg` decimal(2,1) NOT NULL DEFAULT '0.0' COMMENT '平均星级（冗余统计）',
  `rating_count` int NOT NULL DEFAULT '0' COMMENT '评价数（冗余统计）',
  `sold_count` int NOT NULL DEFAULT '0' COMMENT '累计卖出数（冗余统计）',
  `login_fail_count` int NOT NULL DEFAULT '0' COMMENT '连续登录失败次数，用于锁定策略',
  `locked_until` datetime DEFAULT NULL COMMENT '登录锁定截止时间',
  `last_login_at` datetime DEFAULT NULL COMMENT '最后登录时间',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0 正常 1 已删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_student_no` (`student_no`),
  UNIQUE KEY `uk_user_nickname` (`nickname`),
  UNIQUE KEY `uk_student_no` (`student_no`),
  UNIQUE KEY `uk_nickname` (`nickname`),
  UNIQUE KEY `uk_user_email` (`email`),
  UNIQUE KEY `uk_user_phone` (`phone`),
  KEY `idx_user_status` (`status`),
  KEY `idx_user_role` (`role`),
  CONSTRAINT `chk_user_rating` CHECK (((`rating_avg` >= 0.0) and (`rating_avg` <= 5.0))),
  CONSTRAINT `chk_user_role` CHECK ((`role` in (_utf8mb4'STUDENT',_utf8mb4'ADMIN',_utf8mb4'SUPER_ADMIN'))),
  CONSTRAINT `chk_user_status` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'LIMITED',_utf8mb4'MUTED',_utf8mb4'BANNED',_utf8mb4'DELETED')))
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user`
--

/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-03 16:58:24
