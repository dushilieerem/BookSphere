-- =============================================
-- BookSphere 数据库初始化脚本
-- =============================================

CREATE TABLE `t_user` (
    `id` BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    `username` VARCHAR(50) NOT NULL COMMENT '用户名',
    `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号（唯一）',
    `email` VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
    `password` VARCHAR(255) NOT NULL COMMENT 'BCrypt加密密码',
    `nickname` VARCHAR(50) DEFAULT NULL COMMENT '昵称',
    `avatar` VARCHAR(255) DEFAULT NULL COMMENT '头像URL',
    `bio` VARCHAR(255) DEFAULT NULL COMMENT '个人简介',
    `status` TINYINT DEFAULT 0 COMMENT '账号状态: 0-正常, 1-封禁',
    `is_deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除: 0-未删, 1-已删',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY `uk_username` (`username`),
    UNIQUE KEY `uk_phone` (`phone`)
) ENGINE=InnoDB COMMENT='用户表';
CREATE TABLE `t_book` (
    `id` BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    `title` VARCHAR(255) NOT NULL COMMENT '书名',
    `author` VARCHAR(100) DEFAULT NULL COMMENT '作者',
    `cover` VARCHAR(255) DEFAULT NULL COMMENT '封面图URL',
    `file_url` VARCHAR(255) NOT NULL COMMENT 'MinIO中的存储路径',
    `category` VARCHAR(50) DEFAULT NULL COMMENT '分类',
    `ai_summary` TEXT DEFAULT NULL COMMENT 'AI生成的摘要',
    `ai_outline` JSON DEFAULT NULL COMMENT 'AI生成的结构化大纲',
    `parse_status` TINYINT DEFAULT 0 COMMENT '解析状态: 0-待解析, 1-解析中, 2-解析成功, 3-解析失败',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB COMMENT='书籍元数据表';
CREATE TABLE `t_post` (
    `id` BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT NOT NULL COMMENT '作者ID',
    `book_id` BIGINT DEFAULT NULL COMMENT '关联书籍ID',
    `content` TEXT NOT NULL COMMENT '书评正文',
    `ai_style` VARCHAR(50) DEFAULT NULL COMMENT 'AI模拟的文风(如:鲁迅)',
    `like_count` INT DEFAULT 0 COMMENT '点赞数',
    `comment_count` INT DEFAULT 0 COMMENT '评论数',
    `is_ai_assisted` TINYINT(1) DEFAULT 0 COMMENT '是否为AI辅助创作',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_book_id` (`book_id`),
    INDEX `idx_create_time` (`create_time`)
) ENGINE=InnoDB COMMENT='书评动态表';
CREATE TABLE `t_follow` (
    `id` BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    `follower_id` BIGINT NOT NULL COMMENT '粉丝ID',
    `following_id` BIGINT NOT NULL COMMENT '博主ID',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY `uk_follow` (`follower_id`, `following_id`)
) ENGINE=InnoDB COMMENT='社交关系表';
CREATE TABLE `t_interaction` (
    `id` BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT NOT NULL,
    `target_id` BIGINT NOT NULL COMMENT '目标ID(书评或书籍)',
    `type` TINYINT NOT NULL COMMENT '类型: 1-点赞, 2-收藏',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY `uk_interact` (`user_id`, `target_id`, `type`)
) ENGINE=InnoDB COMMENT='用户交互记录表';