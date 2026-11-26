-- P2-8: 采购订单、销售订单取消原因。

ALTER TABLE purchase_order
    ADD COLUMN cancel_reason VARCHAR(200) DEFAULT '' COMMENT '取消原因' AFTER cancelled_at;

ALTER TABLE sales_order
    ADD COLUMN cancel_reason VARCHAR(200) DEFAULT '' COMMENT '取消原因' AFTER cancelled_at;