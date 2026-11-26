-- 工单终止/短产：记录作废数量和终止原因
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-11-26_work-order-terminate.sql

ALTER TABLE work_order
    ADD COLUMN terminated_quantity DECIMAL(14,2) NOT NULL DEFAULT 0.00
        COMMENT '终止时作废的剩余计划数量' AFTER qualified_quantity,
    ADD COLUMN terminate_reason VARCHAR(500) DEFAULT ''
        COMMENT '终止原因' AFTER cancel_reason,
    ADD COLUMN terminated_at DATETIME DEFAULT NULL
        COMMENT '终止时间' AFTER actual_end_time;