-- 原材料批次质量状态：与库存/流转状态分离
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-11-26_material-batch-quality-status.sql

ALTER TABLE material_batch
    ADD COLUMN quality_status VARCHAR(30) NOT NULL DEFAULT ''
        COMMENT 'QUALIFIED/UNQUALIFIED/ON_HOLD，独立于库存流转状态'
        AFTER disposition;

-- 用最新复核结论回填；没有复核记录的，用当前状态中的质量结论兜底
UPDATE material_batch b
SET b.quality_status = COALESCE(
    (SELECT ir.conclusion
     FROM inspection_record ir
     WHERE ir.batch_id = b.id
     ORDER BY ir.id DESC
     LIMIT 1),
    CASE
        WHEN b.inspection_status IN ('QUALIFIED', 'UNQUALIFIED', 'ON_HOLD')
            THEN b.inspection_status
        ELSE ''
    END
);