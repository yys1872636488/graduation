-- 生产计划取消原因
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-10-23_plan-cancel-reason.sql

ALTER TABLE production_plan
    ADD COLUMN cancel_reason VARCHAR(200) DEFAULT '' COMMENT '取消原因' AFTER completed_at;