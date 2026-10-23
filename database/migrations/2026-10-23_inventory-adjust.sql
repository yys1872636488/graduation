-- 库存调整（盘点）权限
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-10-23_inventory-adjust.sql

INSERT INTO sys_permission
    (parent_id, perm_code, perm_name, type, path, component, icon, sort_order)
SELECT (SELECT id FROM sys_permission WHERE perm_code = 'warehouse' LIMIT 1),
       'inventory:adjust', '库存调整', 'button', '', '', '', 72
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE perm_code = 'inventory:adjust');

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.perm_code = 'inventory:adjust'
WHERE r.role_code IN ('ADMIN', 'WAREHOUSE_SALES')
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_permission rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );