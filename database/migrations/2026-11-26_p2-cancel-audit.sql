-- P2-4: 采购订单、销售订单、到货、生产计划、工单取消/终止审计字段。

ALTER TABLE purchase_order
    ADD COLUMN cancelled_by BIGINT DEFAULT NULL COMMENT '取消人ID',
    ADD COLUMN cancelled_at DATETIME DEFAULT NULL COMMENT '取消时间';

ALTER TABLE sales_order
    ADD COLUMN cancelled_by BIGINT DEFAULT NULL COMMENT '取消人ID',
    ADD COLUMN cancelled_at DATETIME DEFAULT NULL COMMENT '取消时间';

ALTER TABLE arrival_record
    ADD COLUMN cancelled_by BIGINT DEFAULT NULL COMMENT '撤销人ID',
    ADD COLUMN cancelled_at DATETIME DEFAULT NULL COMMENT '撤销时间';

ALTER TABLE production_plan
    ADD COLUMN cancelled_by BIGINT DEFAULT NULL COMMENT '取消人ID',
    ADD COLUMN cancelled_at DATETIME DEFAULT NULL COMMENT '取消时间';

ALTER TABLE work_order
    ADD COLUMN cancelled_by BIGINT DEFAULT NULL COMMENT '取消人ID',
    ADD COLUMN cancelled_at DATETIME DEFAULT NULL COMMENT '取消时间',
    ADD COLUMN terminated_by BIGINT DEFAULT NULL COMMENT '终止人ID';