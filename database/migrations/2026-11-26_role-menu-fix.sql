-- 角色父菜单与领料权限修复
-- 执行方式：mysql -u root -p graduation_db < database/migrations/2026-11-26_role-menu-fix.sql
-- 说明：
--   1. 角色权限编辑页只勾选子菜单时，父菜单没有落库，导致菜单树丢弃孤儿子节点。
--   2. 仓管员缺少“生产管理/领料管理”菜单以及领料接口所需的读权限。
--   3. 本脚本只补权限，不删除已有权限，可重复执行。

-- 采购员：补基础档案父菜单
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.perm_code IN ('basic')
WHERE r.role_code = 'PURCHASER';

-- 质检员：补基础档案、采购管理、仓储管理父菜单
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.perm_code IN ('basic', 'procurement', 'warehouse')
WHERE r.role_code = 'PRODUCTION_QC';

-- 仓管员：补父菜单、领料菜单和领料接口所需权限
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.perm_code IN (
    'basic',
    'procurement',
    'production',
    'production:issue',
    'production:issue-material',
    'production:order:read'
)
WHERE r.role_code = 'WAREHOUSE_SALES';

-- 验证：查看四个角色的权限数量
-- SELECT r.role_code, COUNT(rp.permission_id) AS permission_count
-- FROM sys_role r
-- LEFT JOIN sys_role_permission rp ON rp.role_id = r.id
-- GROUP BY r.id, r.role_code
-- ORDER BY r.id;