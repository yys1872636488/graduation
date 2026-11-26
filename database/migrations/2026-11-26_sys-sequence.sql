-- 业务单号序列表
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-11-26_sys-sequence.sql
-- 说明：
--   1. 到货号、原材料批次号改为从 sys_sequence 原子取号，避免并发和撤销后撞号。
--   2. 脚本可重复执行；已存在的序号不会被回退。
--   3. 如果迁移当天已有旧编号，脚本会按已有最大序号初始化，避免从 001 重新开始。

CREATE TABLE IF NOT EXISTS sys_sequence (
    seq_key VARCHAR(50) NOT NULL COMMENT '业务类型，如 ARRIVAL/BATCH/WORK_ORDER',
    seq_date CHAR(8) NOT NULL COMMENT '日期 yyyyMMdd',
    current_value BIGINT NOT NULL DEFAULT 0 COMMENT '当前序号',
    PRIMARY KEY (seq_key, seq_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='业务单号序列';

-- 用当天已有到货号的最大序号初始化
INSERT IGNORE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'ARRIVAL', DATE_FORMAT(CURDATE(), '%Y%m%d'), 0;

UPDATE sys_sequence
SET current_value = GREATEST(current_value, (
    SELECT COALESCE(MAX(CAST(SUBSTRING_INDEX(arrival_no, '-', -1) AS UNSIGNED)), 0)
    FROM arrival_record
    WHERE arrival_no LIKE CONCAT('ARR-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%')
))
WHERE seq_key = 'ARRIVAL' AND seq_date = DATE_FORMAT(CURDATE(), '%Y%m%d');

-- 用当天已有原材料批次号的最大序号初始化
INSERT IGNORE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'BATCH', DATE_FORMAT(CURDATE(), '%Y%m%d'), 0;

UPDATE sys_sequence
SET current_value = GREATEST(current_value, (
    SELECT COALESCE(MAX(CAST(SUBSTRING_INDEX(batch_no, '-', -1) AS UNSIGNED)), 0)
    FROM material_batch
    WHERE batch_no LIKE CONCAT('MB-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%')
))
WHERE seq_key = 'BATCH' AND seq_date = DATE_FORMAT(CURDATE(), '%Y%m%d');

-- 验证
-- SELECT seq_key, seq_date, current_value FROM sys_sequence ORDER BY seq_key, seq_date;