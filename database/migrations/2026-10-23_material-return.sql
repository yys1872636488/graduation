-- 生产领料退料
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-10-23_material-return.sql
-- 说明：退料按领料明细记录已退数量，库存通过 MATERIAL_RETURN 反向流水回补，不修改历史领料记录。

ALTER TABLE material_issue_item
    ADD COLUMN returned_quantity DECIMAL(14,2) NOT NULL DEFAULT 0 COMMENT '已退数量' AFTER quantity;