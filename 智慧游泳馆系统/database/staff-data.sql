-- 教练/救生员演示数据（虚构姓名、虚构证书，不含真实个人敏感信息）
-- 使用方式：先执行 schema.sql，再执行本脚本：
--   mysql -h127.0.0.1 -P3307 -uroot -p < staff-data.sql

USE smart_pool;

-- 证书有效期覆盖三种状态：有效、即将到期（30 天内）、已过期，方便演示高亮提示。
INSERT INTO staff (id, name, staff_type, phone, cert_no, cert_expiry, pool_id, on_duty) VALUES
(1, '张教练',   'COACH',     '13800000001', 'CERT-2026-001', '2027-06-30', 1, 1),
(2, '李教练',   'COACH',     '13800000002', 'CERT-2026-002', '2027-01-10', 2, 1),
(3, '王救生员', 'LIFEGUARD', '13800000003', 'CERT-2026-003', '2026-12-20', 3, 1),
(4, '赵救生员', 'LIFEGUARD', '13800000004', 'CERT-2026-004', '2027-03-15', 4, 0),
(5, '陈教练',   'COACH',     '13800000005', 'CERT-2026-005', '2025-11-30', 5, 1)
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    staff_type = VALUES(staff_type),
    phone = VALUES(phone),
    cert_no = VALUES(cert_no),
    cert_expiry = VALUES(cert_expiry),
    pool_id = VALUES(pool_id),
    on_duty = VALUES(on_duty);
