-- 生产进度报工撤销
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-10-23_progress-void.sql
-- 说明：已存在的进度记录默认 voided=0（有效）；撤销只做逻辑标记，不物理删除历史。

ALTER TABLE production_progress
    ADD COLUMN voided TINYINT NOT NULL DEFAULT 0 COMMENT '是否撤销：0有效 1已撤销' AFTER remark,
    ADD COLUMN void_reason VARCHAR(200) DEFAULT '' COMMENT '撤销原因' AFTER voided,
    ADD COLUMN voided_by BIGINT DEFAULT NULL COMMENT '撤销人ID' AFTER void_reason,
    ADD COLUMN voided_at DATETIME DEFAULT NULL COMMENT '撤销时间' AFTER voided_by,
    ADD INDEX idx_progress_order_voided (work_order_id, voided);