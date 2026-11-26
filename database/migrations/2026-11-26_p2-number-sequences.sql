-- P2-7: 将现有单号的最大序号回填到 sys_sequence，避免切换后从 001 重新开始。
-- 只回填当天；后续日期由业务自动创建序列行。

REPLACE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'PURCHASE_ORDER', DATE_FORMAT(CURDATE(), '%Y%m%d'),
       COALESCE(MAX(CAST(SUBSTRING_INDEX(order_no, '-', -1) AS UNSIGNED)), 0)
FROM purchase_order
WHERE order_no LIKE CONCAT('PO-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%');

REPLACE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'PRODUCTION_PLAN', DATE_FORMAT(CURDATE(), '%Y%m%d'),
       COALESCE(MAX(CAST(SUBSTRING_INDEX(plan_no, '-', -1) AS UNSIGNED)), 0)
FROM production_plan
WHERE plan_no LIKE CONCAT('PP-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%');

REPLACE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'WORK_ORDER', DATE_FORMAT(CURDATE(), '%Y%m%d'),
       COALESCE(MAX(CAST(SUBSTRING_INDEX(work_order_no, '-', -1) AS UNSIGNED)), 0)
FROM work_order
WHERE work_order_no LIKE CONCAT('WO-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%');

REPLACE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'MATERIAL_ISSUE', DATE_FORMAT(CURDATE(), '%Y%m%d'),
       COALESCE(MAX(CAST(SUBSTRING_INDEX(issue_no, '-', -1) AS UNSIGNED)), 0)
FROM material_issue
WHERE issue_no LIKE CONCAT('MI-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%');

REPLACE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'FINISHED_INSPECTION', DATE_FORMAT(CURDATE(), '%Y%m%d'),
       COALESCE(MAX(CAST(SUBSTRING_INDEX(inspection_no, '-', -1) AS UNSIGNED)), 0)
FROM finished_inspection
WHERE inspection_no LIKE CONCAT('FI-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%');

REPLACE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'FINISHED_BATCH', DATE_FORMAT(CURDATE(), '%Y%m%d'),
       COALESCE(MAX(CAST(SUBSTRING_INDEX(batch_no, '-', -1) AS UNSIGNED)), 0)
FROM finished_batch
WHERE batch_no LIKE CONCAT('FB-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%');

REPLACE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'SALES_ORDER', DATE_FORMAT(CURDATE(), '%Y%m%d'),
       COALESCE(MAX(CAST(SUBSTRING_INDEX(order_no, '-', -1) AS UNSIGNED)), 0)
FROM sales_order
WHERE order_no LIKE CONCAT('SO-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%');

REPLACE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'SHIPMENT', DATE_FORMAT(CURDATE(), '%Y%m%d'),
       COALESCE(MAX(CAST(SUBSTRING_INDEX(shipment_no, '-', -1) AS UNSIGNED)), 0)
FROM shipment
WHERE shipment_no LIKE CONCAT('SH-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%');

REPLACE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'AFTER_SALES', DATE_FORMAT(CURDATE(), '%Y%m%d'),
       COALESCE(MAX(CAST(SUBSTRING_INDEX(record_no, '-', -1) AS UNSIGNED)), 0)
FROM after_sales_record
WHERE record_no LIKE CONCAT('AS-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%');

REPLACE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'ARRIVAL', DATE_FORMAT(CURDATE(), '%Y%m%d'),
       COALESCE(MAX(CAST(SUBSTRING_INDEX(arrival_no, '-', -1) AS UNSIGNED)), 0)
FROM arrival_record
WHERE arrival_no LIKE CONCAT('ARR-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%');

REPLACE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'BATCH', DATE_FORMAT(CURDATE(), '%Y%m%d'),
       COALESCE(MAX(CAST(SUBSTRING_INDEX(batch_no, '-', -1) AS UNSIGNED)), 0)
FROM material_batch
WHERE batch_no LIKE CONCAT('MB-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%');

REPLACE INTO sys_sequence (seq_key, seq_date, current_value)
SELECT 'INVENTORY_TRANSACTION', DATE_FORMAT(CURDATE(), '%Y%m%d'),
       COALESCE(MAX(CAST(SUBSTRING_INDEX(transaction_no, '-', -1) AS UNSIGNED)), 0)
FROM inventory_transaction
WHERE transaction_no LIKE CONCAT('IT-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-%');