-- 销售发货撤销
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-10-23_shipment-cancel.sql
-- 说明：撤销发货会回补成品库存并生成 SALES_RETURN 入库流水，不删除历史发货记录。

ALTER TABLE shipment
    ADD COLUMN cancel_reason VARCHAR(200) DEFAULT '' COMMENT '撤销原因' AFTER status;