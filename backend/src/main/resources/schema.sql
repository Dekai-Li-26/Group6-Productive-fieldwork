-- MySQL 8.4 建表脚本：创建 book_lab 数据库和 book 表，并初始化 3 条示例图书。
-- 可在 MySQL 命令行直接执行本文件，不会删除已有表。
CREATE DATABASE IF NOT EXISTS book_lab
  CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE book_lab;

CREATE TABLE IF NOT EXISTS book (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  name VARCHAR(200) NOT NULL COMMENT '图书名称',
  author VARCHAR(100) NOT NULL COMMENT '作者',
  price DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '价格',
  isbn VARCHAR(20) DEFAULT NULL COMMENT 'ISBN号',
  publisher VARCHAR(100) DEFAULT NULL COMMENT '出版社',
  publish_date DATE DEFAULT NULL COMMENT '出版日期',
  category_id BIGINT UNSIGNED DEFAULT NULL COMMENT '分类ID',
  stock INT NOT NULL DEFAULT 0 COMMENT '库存数量',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1上架，0下架',
  is_deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_isbn (isbn),
  KEY idx_name (name),
  KEY idx_author (author),
  KEY idx_category (category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='图书表';

INSERT IGNORE INTO book
  (name, author, price, isbn, publisher, publish_date, category_id, stock, status)
VALUES
  ('Java基础', '测试', 20.00, '978-7-111-00001-1', '机械工业出版社', '2024-01-01', 1, 10, 1),
  ('数据库系统概论', '测试', 30.00, '978-7-111-00002-8', '机械工业出版社', '2024-02-01', 2, 5, 1),
  ('Spring Boot实战', '测试', 40.00, '978-7-111-00003-5', '机械工业出版社', '2024-03-01', 3, 8, 1);
