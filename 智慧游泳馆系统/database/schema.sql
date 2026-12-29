-- 智慧游泳馆运营管理系统：公共基础表与初始化数据
-- 使用方式：mysql -h127.0.0.1 -P3307 -uroot -p < schema.sql
-- 演示账号：admin / admin123（管理员），user / user123（普通用户）

CREATE DATABASE IF NOT EXISTS smart_pool
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE smart_pool;

CREATE TABLE IF NOT EXISTS sys_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    username    VARCHAR(50)  NOT NULL,
    password    VARCHAR(255) NOT NULL,
    real_name   VARCHAR(50)  NOT NULL,
    role        VARCHAR(16)  NOT NULL DEFAULT 'USER',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS pool (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    pool_no     INT          NOT NULL,
    name        VARCHAR(50)  NOT NULL,
    capacity    INT          NOT NULL,
    light_on    TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_pool_pool_no (pool_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS booking (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    user_id       BIGINT      NOT NULL,
    pool_id       BIGINT      NOT NULL,
    booking_date  DATE        NOT NULL,
    slot          VARCHAR(16) NOT NULL,
    status        VARCHAR(16) NOT NULL DEFAULT 'BOOKED',
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_booking_capacity (pool_id, booking_date, slot, status),
    KEY idx_booking_user (user_id, booking_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS staff (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    name         VARCHAR(50)  NOT NULL,
    staff_type   VARCHAR(16)  NOT NULL,
    phone        VARCHAR(30),
    cert_no      VARCHAR(80),
    cert_expiry  DATE,
    pool_id      BIGINT,
    on_duty      TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_staff_type (staff_type),
    KEY idx_staff_pool (pool_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS cleaning_task (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    pool_id       BIGINT       NOT NULL,
    area          VARCHAR(50)  NOT NULL,
    content       VARCHAR(255) NOT NULL,
    status        VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at  DATETIME,
    PRIMARY KEY (id),
    KEY idx_cleaning_pool_status (pool_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 演示账号：admin / admin123，user / user123（数据库保存 PBKDF2 哈希，不保存明文）
INSERT INTO sys_user (username, password, real_name, role) VALUES
('admin', 'pbkdf2-sha256$120000$L6EDX9CHfQo+LCFcykpMfQ==$9kFOvd0SdXhu8fGuI7xJPYUK3g2WLjJusGjvr9YAYVw=', '系统管理员', 'ADMIN'),
('user',  'pbkdf2-sha256$120000$S94PkBibxflDyIe9lm8Prw==$45famgvlF9zFn+Y22cmvssU0xyzmql+p6Wxqzbp/Zfo=', '演示用户', 'USER')
ON DUPLICATE KEY UPDATE
    password = VALUES(password),
    real_name = VALUES(real_name),
    role = VALUES(role);

INSERT INTO pool (pool_no, name, capacity, light_on) VALUES
(1, '标准池', 40, 0),
(2, '训练池', 20, 0),
(3, '标准池', 40, 0),
(4, '儿童池', 15, 0),
(5, '培训池', 20, 0)
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    capacity = VALUES(capacity);
