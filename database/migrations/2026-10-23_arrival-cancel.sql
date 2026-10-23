-- 到货登记撤销
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-10-23_arrival-cancel.sql
-- 说明：仅未开始检验、未入库的批次可撤销到货；撤销后作废批次并回滚采购到货数量。

ALTER TABLE arrival_record
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'RECEIVED' COMMENT 'RECEIVED/CANCELLED' AFTER supplier_batch_no,
    ADD COLUMN cancel_reason VARCHAR(200) DEFAULT '' COMMENT '撤销原因' AFTER status;