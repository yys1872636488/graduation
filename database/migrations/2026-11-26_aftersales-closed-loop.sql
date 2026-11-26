-- 售后闭环：退货数量、退回仓库、验收数量、售后明细
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-11-26_aftersales-closed-loop.sql
-- 说明：
--   1. 售后主表增加退货数量、退回仓库、验收数量和创建人。
--   2. 新增售后明细表，按成品批次记录退货数量、处置方式和仓库。
--   3. 本脚本只执行一次；重复执行会因列已存在而报错。

ALTER TABLE after_sales_record
    ADD COLUMN return_quantity DECIMAL(14,2) NOT NULL DEFAULT 0.00 COMMENT '退货数量' AFTER finished_batch_id,
    ADD COLUMN warehouse_id BIGINT DEFAULT NULL COMMENT '退回仓库ID' AFTER return_quantity,
    ADD COLUMN accepted_quantity DECIMAL(14,2) NOT NULL DEFAULT 0.00 COMMENT '验收数量' AFTER warehouse_id,
    ADD COLUMN created_by BIGINT DEFAULT NULL COMMENT '创建人ID' AFTER handler,
    ADD INDEX idx_as_shipment (shipment_id);

CREATE TABLE IF NOT EXISTS after_sales_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    after_sales_id BIGINT NOT NULL COMMENT '售后记录ID',
    shipment_item_id BIGINT NOT NULL COMMENT '发货明细ID',
    finished_batch_id BIGINT NOT NULL COMMENT '成品批次ID',
    quantity DECIMAL(14,2) NOT NULL COMMENT '退货数量',
    disposition VARCHAR(30) DEFAULT '' COMMENT 'RESTOCK/REPAIR/QUARANTINE/SCRAP',
    warehouse_id BIGINT DEFAULT NULL COMMENT '退回仓库ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    UNIQUE KEY uk_asi_record_batch (after_sales_id, finished_batch_id),
    INDEX idx_asi_record (after_sales_id),
    INDEX idx_asi_shipment_item (shipment_item_id),
    INDEX idx_asi_batch (finished_batch_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='售后明细';