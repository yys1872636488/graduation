-- 售后记录撤销
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-10-23_aftersales-cancel.sql

ALTER TABLE after_sales_record
    ADD COLUMN cancel_reason VARCHAR(200) DEFAULT '' COMMENT '撤销原因' AFTER status;