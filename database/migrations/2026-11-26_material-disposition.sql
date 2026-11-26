-- 来料不合格处置：批次处置摘要 + 处置明细
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-11-26_material-disposition.sql
-- 说明：
--   1. material_batch 增加 disposition 摘要字段，便于列表显示。
--   2. 新增 material_disposition 记录退货/隔离/报废/让步接收的明细。
--   3. 迁移旧处置值：RETURN→RETURNED、ISOLATE→ISOLATED、SCRAP→SCRAPPED、CONCESSION→CONCESSION_ACCEPTED。
--   4. 本脚本只执行一次。

ALTER TABLE material_batch
    ADD COLUMN disposition VARCHAR(30) NOT NULL DEFAULT ''
        COMMENT 'RETURNED/ISOLATED/SCRAPPED/CONCESSION_ACCEPTED，空表示未处置'
        AFTER inspection_status;

CREATE TABLE IF NOT EXISTS material_disposition (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    batch_id BIGINT NOT NULL COMMENT '原材料批次ID',
    disposition VARCHAR(30) NOT NULL COMMENT 'RETURNED/ISOLATED/SCRAPPED/CONCESSION_ACCEPTED',
    quantity DECIMAL(14,2) NOT NULL DEFAULT 0.00 COMMENT '处置数量',
    disposition_date DATE NOT NULL COMMENT '处置日期',
    reason VARCHAR(500) NOT NULL DEFAULT '' COMMENT '处置原因',
    approver VARCHAR(50) DEFAULT '' COMMENT '让步接收审批人',
    created_by BIGINT DEFAULT NULL COMMENT '登记人ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    UNIQUE KEY uk_md_batch (batch_id),
    INDEX idx_md_disposition (disposition)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='来料不合格处置明细';

-- 迁移旧处置值
UPDATE inspection_record SET disposition = 'RETURNED' WHERE disposition = 'RETURN';
UPDATE inspection_record SET disposition = 'ISOLATED' WHERE disposition = 'ISOLATE';
UPDATE inspection_record SET disposition = 'SCRAPPED' WHERE disposition = 'SCRAP';
UPDATE inspection_record SET disposition = 'CONCESSION_ACCEPTED' WHERE disposition = 'CONCESSION';

-- 回填不合格批次的处置摘要
UPDATE material_batch b
SET b.disposition = COALESCE((
    SELECT ir.disposition
    FROM inspection_record ir
    WHERE ir.batch_id = b.id AND ir.disposition <> ''
    ORDER BY ir.id DESC
    LIMIT 1
), '')
WHERE b.inspection_status = 'UNQUALIFIED';

-- 同步旧批次状态
UPDATE material_batch SET inspection_status = 'RETURNED'
WHERE inspection_status = 'UNQUALIFIED' AND disposition = 'RETURNED';
UPDATE material_batch SET inspection_status = 'ISOLATED'
WHERE inspection_status = 'UNQUALIFIED' AND disposition = 'ISOLATED';
UPDATE material_batch SET inspection_status = 'SCRAPPED'
WHERE inspection_status = 'UNQUALIFIED' AND disposition = 'SCRAPPED';
UPDATE material_batch SET inspection_status = 'QUALIFIED'
WHERE inspection_status = 'UNQUALIFIED' AND disposition = 'CONCESSION_ACCEPTED';

-- 为历史处置补明细（原因标记为迁移）
INSERT INTO material_disposition
    (batch_id, disposition, quantity, disposition_date, reason, approver, created_by, created_at)
SELECT b.id, b.disposition, b.quantity,
       COALESCE((
           SELECT DATE(ir.review_time)
           FROM inspection_record ir
           WHERE ir.batch_id = b.id AND ir.disposition = b.disposition
           ORDER BY ir.id DESC
           LIMIT 1
       ), CURDATE()),
       '历史数据迁移', '', b.created_by, NOW()
FROM material_batch b
WHERE b.disposition <> ''
  AND NOT EXISTS (SELECT 1 FROM material_disposition md WHERE md.batch_id = b.id);