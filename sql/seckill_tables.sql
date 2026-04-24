-- =============================================
-- BookSphere 秒杀系统数据库表结构
-- =============================================

-- 秒杀活动表
CREATE TABLE `t_seckill_book` (
    `id` BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    `book_id` BIGINT NOT NULL COMMENT '书籍ID',
    `title` VARCHAR(255) NOT NULL COMMENT '书籍标题',
    `cover` VARCHAR(255) DEFAULT NULL COMMENT '封面图',
    `seckill_price` DECIMAL(10,2) NOT NULL COMMENT '秒杀价格（元）',
    `original_price` DECIMAL(10,2) NOT NULL COMMENT '原价（元）',
    `stock` INT NOT NULL COMMENT '秒杀库存',
    `sold` INT DEFAULT 0 COMMENT '已售数量',
    `start_time` DATETIME NOT NULL COMMENT '秒杀开始时间',
    `end_time` DATETIME NOT NULL COMMENT '秒杀结束时间',
    `status` TINYINT DEFAULT 0 COMMENT '状态: 0-未开始, 1-进行中, 2-已结束, 3-已下架',
    `version` INT DEFAULT 0 COMMENT '乐观锁版本号',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_book_id` (`book_id`),
    INDEX `idx_start_time` (`start_time`),
    INDEX `idx_status` (`status`)
) ENGINE=InnoDB COMMENT='秒杀活动表';

-- 秒杀订单表
CREATE TABLE `t_seckill_order` (
    `id` BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    `order_no` VARCHAR(32) NOT NULL COMMENT '订单号（唯一）',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `seckill_id` BIGINT NOT NULL COMMENT '秒杀活动ID',
    `book_id` BIGINT NOT NULL COMMENT '书籍ID',
    `seckill_price` DECIMAL(10,2) NOT NULL COMMENT '秒杀价格',
    `status` TINYINT DEFAULT 0 COMMENT '状态: 0-待支付, 1-已支付, 2-已取消, 3-已退款',
    `pay_time` DATETIME DEFAULT NULL COMMENT '支付时间',
    `cancel_time` DATETIME DEFAULT NULL COMMENT '取消时间',
    `expire_time` DATETIME NOT NULL COMMENT '订单过期时间（15分钟）',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY `uk_order_no` (`order_no`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_seckill_id` (`seckill_id`),
    INDEX `idx_status` (`status`),
    INDEX `idx_create_time` (`create_time`)
) ENGINE=InnoDB COMMENT='秒杀订单表';

-- 秒杀成功记录表（防重复购买）
CREATE TABLE `t_seckill_success` (
    `id` BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    `seckill_id` BIGINT NOT NULL COMMENT '秒杀活动ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `order_id` BIGINT DEFAULT NULL COMMENT '订单ID',
    `status` TINYINT DEFAULT 0 COMMENT '状态: 0-秒杀成功, 1-已下单, 2-已支付',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY `uk_seckill_user` (`seckill_id`, `user_id`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_create_time` (`create_time`)
) ENGINE=InnoDB COMMENT='秒杀成功记录表';

-- 秒杀访问记录表（用于风控分析）
CREATE TABLE `t_seckill_access_log` (
    `id` BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT DEFAULT NULL COMMENT '用户ID',
    `ip` VARCHAR(45) DEFAULT NULL COMMENT 'IP地址',
    `user_agent` VARCHAR(500) DEFAULT NULL COMMENT 'User-Agent',
    `seckill_id` BIGINT DEFAULT NULL COMMENT '秒杀活动ID',
    `access_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '访问时间',
    `result` TINYINT DEFAULT 0 COMMENT '结果: 0-访问, 1-成功, 2-失败',
    `fail_reason` VARCHAR(100) DEFAULT NULL COMMENT '失败原因',
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_ip` (`ip`),
    INDEX `idx_access_time` (`access_time`),
    INDEX `idx_seckill_id` (`seckill_id`)
) ENGINE=InnoDB COMMENT='秒杀访问记录表';

-- 插入测试数据
INSERT INTO `t_seckill_book` (
    `book_id`, `title`, `cover`, `seckill_price`, `original_price`, 
    `stock`, `start_time`, `end_time`, `status`
) VALUES 
(1, '人工智能导论', 'https://example.com/ai.jpg', 1.00, 99.00, 100, 
 DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 2 DAY), 0),
(2, 'Spring Boot实战', 'https://example.com/spring.jpg', 1.00, 89.00, 50, 
 DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 2 DAY), 0),
(3, 'Redis深度历险', 'https://example.com/redis.jpg', 1.00, 79.00, 30, 
 DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 2 DAY), 0);

-- 创建秒杀库存扣减存储过程（备用方案）
DELIMITER $$
CREATE PROCEDURE `sp_seckill_decrement`(
    IN p_seckill_id BIGINT,
    IN p_user_id BIGINT,
    OUT p_result INT
)
BEGIN
    DECLARE v_stock INT;
    DECLARE v_version INT;
    DECLARE v_count INT;
    
    START TRANSACTION;
    
    -- 检查用户是否已经购买过
    SELECT COUNT(*) INTO v_count 
    FROM `t_seckill_success` 
    WHERE `seckill_id` = p_seckill_id AND `user_id` = p_user_id;
    
    IF v_count > 0 THEN
        SET p_result = -1; -- 重复购买
        ROLLBACK;
    ELSE
        -- 乐观锁扣减库存
        SELECT `stock`, `version` INTO v_stock, v_version
        FROM `t_seckill_book` 
        WHERE `id` = p_seckill_id FOR UPDATE;
        
        IF v_stock > 0 THEN
            UPDATE `t_seckill_book` 
            SET `stock` = `stock` - 1, 
                `sold` = `sold` + 1,
                `version` = `version` + 1
            WHERE `id` = p_seckill_id AND `version` = v_version;
            
            IF ROW_COUNT() > 0 THEN
                -- 插入秒杀成功记录
                INSERT INTO `t_seckill_success` (`seckill_id`, `user_id`, `status`)
                VALUES (p_seckill_id, p_user_id, 0);
                
                SET p_result = 1; -- 成功
                COMMIT;
            ELSE
                SET p_result = 0; -- 库存不足或版本冲突
                ROLLBACK;
            END IF;
        ELSE
            SET p_result = 0; -- 库存不足
            ROLLBACK;
        END IF;
    END IF;
END$$
DELIMITER ;