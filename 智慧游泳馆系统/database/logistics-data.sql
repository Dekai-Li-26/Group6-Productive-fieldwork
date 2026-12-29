-- 后勤管理演示数据：不同泳池、不同状态的保洁任务，以及部分开启的泳池灯源。
-- 使用方式：先执行 schema.sql，再执行本脚本：
--   mysql -h127.0.0.1 -P3307 -uroot -p < logistics-data.sql

USE smart_pool;

INSERT INTO cleaning_task
    (id, pool_id, area, content, status, created_at, completed_at)
VALUES
    (1, 1, '更衣室',       '地面清洁与消毒，补充防滑垫',             'PENDING', '2026-12-29 08:10:00', NULL),
    (2, 2, '池边通道',     '清理积水并检查排水口是否通畅',           'DONE',    '2026-12-29 08:00:00', '2026-12-29 08:40:00'),
    (3, 3, '淋浴区',       '清洁淋浴隔间、地漏和墙面水渍',           'PENDING', '2026-12-29 08:20:00', NULL),
    (4, 4, '儿童池周边',   '擦拭护栏并整理救生圈',                   'PENDING', '2026-12-29 08:30:00', NULL),
    (5, 5, '器材室',       '整理训练器材并清点浮板数量',             'DONE',    '2026-12-29 08:05:00', '2026-12-29 09:00:00'),
    (6, 1, '泳池周边',     '打捞水面漂浮物并清洁池岸',               'PENDING', '2026-12-29 09:10:00', NULL)
ON DUPLICATE KEY UPDATE
    pool_id = VALUES(pool_id),
    area = VALUES(area),
    content = VALUES(content),
    status = VALUES(status),
    created_at = VALUES(created_at),
    completed_at = VALUES(completed_at);

-- 演示部分灯源开启、部分关闭：1、2、4 号池开启，3、5 号池关闭。
UPDATE pool
SET light_on = CASE pool_no
    WHEN 1 THEN 1
    WHEN 2 THEN 1
    WHEN 3 THEN 0
    WHEN 4 THEN 1
    WHEN 5 THEN 0
    ELSE light_on
END
WHERE pool_no BETWEEN 1 AND 5;
