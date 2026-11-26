-- 成品复检：质检类型、父质检记录、复检数量
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-11-26_finished-inspection-recheck.sql
-- 说明：历史记录默认 FIRST，parent_inspection_id 为空，recheck_quantity 为 0。

ALTER TABLE finished_inspection
    ADD COLUMN inspection_type VARCHAR(20) NOT NULL DEFAULT 'FIRST'
        COMMENT 'FIRST=首次送检，RECHECK=复检' AFTER inspection_no,
    ADD COLUMN parent_inspection_id BIGINT DEFAULT NULL
        COMMENT '复检关联的原质检记录ID' AFTER inspection_type,
    ADD COLUMN recheck_quantity DECIMAL(14,2) NOT NULL DEFAULT 0.00
        COMMENT '复检数量' AFTER parent_inspection_id,
    ADD INDEX idx_fi_parent (parent_inspection_id);