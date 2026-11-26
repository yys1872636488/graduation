-- P2-1: 库存流水幂等键；业务单据锁与原子数量更新由服务层实现。

ALTER TABLE inventory_transaction
    ADD COLUMN idempotency_key VARCHAR(150) DEFAULT NULL
        COMMENT '幂等键：业务类型+单号+批次+方向' AFTER business_no;

ALTER TABLE inventory_transaction
    ADD UNIQUE KEY uk_it_idempotency (idempotency_key);