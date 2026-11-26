-- P2-4: 成品质检、成品批次创建人；发货单、售后单撤销人/时间。

ALTER TABLE finished_inspection
    ADD COLUMN created_by BIGINT DEFAULT NULL COMMENT '创建人ID' AFTER remark;

ALTER TABLE finished_batch
    ADD COLUMN created_by BIGINT DEFAULT NULL COMMENT '创建人ID' AFTER remark;

ALTER TABLE shipment
    ADD COLUMN cancelled_by BIGINT DEFAULT NULL COMMENT '撤销人ID' AFTER cancel_reason,
    ADD COLUMN cancelled_at DATETIME DEFAULT NULL COMMENT '撤销时间' AFTER cancelled_by;

ALTER TABLE after_sales_record
    ADD COLUMN cancelled_by BIGINT DEFAULT NULL COMMENT '撤销人ID' AFTER cancel_reason,
    ADD COLUMN cancelled_at DATETIME DEFAULT NULL COMMENT '撤销时间' AFTER cancelled_by;