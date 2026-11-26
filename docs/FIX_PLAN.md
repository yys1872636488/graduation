# 系统整改与优化计划（FIX_PLAN）

> 生成日期：2026-11-25
> 依据：对 `docs/SYSTEM_DESIGN.md`、后端 Service/Controller、前端页面和 `database/schema.sql` 的全链路代码审查
> 用途：按优先级逐项修改，每项都有验收标准，避免一次性大改
> 说明：文中文件路径和行号以当前代码为准，修改后行号会变化，优先按“文件 + 方法名”定位

---

## 0. 下一步先做这 4 件

按影响从大到小，建议按顺序做，每完成一项就编译、构建、验证：

- [x] **P0-1 权限与菜单修复**（2026-11-26 已完成：代码、迁移、接口和浏览器菜单/403 验收通过；真实领料/退料 UI 与库存流水均通过）
- [x] **P0-4 质检记录证据修正**（2026-11-26 已完成：移除最新检测回退；浏览器记录 2/4 详情验收通过）
- [x] **P0-3 检测失败状态恢复**（2026-11-26 已完成：失败/异常恢复原状态，成功与未配置模型行为不变；三条验收已实测）
- [x] **P0-2 流程“下一步”按钮**（2026-11-26 已完成：只读页面/链接检查、完整写操作主链路、逐项点击“下一步”按钮 22 项全部通过）
- [x] **P0-5 编号生成**（2026-11-26 已完成：到货号/批次号改用 `sys_sequence`；顺序、撤销、10 并发均通过）
- [x] **P0-6 工作台待办**（2026-11-26 已完成：快捷入口、待办数量和卡片下钻浏览器验收通过）

预计 P0 全部完成约 **1.5–2 天**。

---

## 1. 总体判断

- 主链路（采购→到货→批次→检测→复核→入库→计划→工单→领料→报工→成品质检→成品批次→入库→销售→发货→售后→追溯）**在顺利路径上能走通**。
- 核心规则底子不错：合格才能入库、库存变化必有流水、状态变更集中在 Service、AI 结果与人工结论分表。
- 主要问题集中在三类：
  1. **流程入口断裂**：用户需要在 12–16 个页面之间切换，绝大多数页面没有“下一步”。
  2. **异常分支没有出口**：检测失败、短产、返工、取消、售后等场景会形成死单或断链。
  3. **横切逻辑不统一**：菜单/路由权限、状态常量、编号生成各写一套，导致同类问题反复出现。
- **不建议重写**。按本计划小步修，优先修“入口”和“闭环”。

---

## 2. 修改原则与前置准备

### 2.1 原则

1. 一次只做一个主题，做完编译、构建、接口验证再进入下一项。
2. 先改后端业务规则，再改前端交互；前端不能作为唯一校验。
3. 涉及多表写入、库存变化、状态流转的方法必须使用事务。
4. 数据库变更必须写 `database/migrations/` 脚本，并同步更新 `schema.sql`。
5. 不删除历史业务数据；撤销用状态 + 原因，不物理删除。
6. 不重命名已有接口、字段和表，除非同时改完前后端并说明兼容方案。
7. 每项修改单独提交 Git，提交信息写清楚改了什么、测了什么。

### 2.2 前置准备

```bash
# 建议新建分支
git checkout -b fix/system-usability

# 备份数据库（示例）
mysqldump -u root -p graduation_db > backup_before_fix_20261126.sql
```

当前服务与端口：

- 后端 8080、前端 5173、视觉服务 8000、MySQL 3306。
- 修改后端代码后需要重启后端；前端 Vite 会热更新。
- 后端启动需要 `DB_PASSWORD` 和 `JWT_SECRET`（至少 32 字符）。

### 2.3 特别注意：DataInitializer 只对空库生效

`DataInitializer.initRolePermissions()` 在 `sys_role_permission` 已有数据时直接返回。
所以**只改 Java 里的权限分配，不会修复现有数据库**，必须同时提供迁移 SQL。

---

## 3. 问题总表

| ID | 优先级 | 模块 | 问题摘要 | 主要位置 |
|---|---|---|---|---|
| P0-1 | 高 | 权限/菜单 | 父菜单缺失导致角色菜单消失；路由只校验登录；仓管无法领料 | `DataInitializer.java`、`AuthServiceImpl.java`、`router/index.js` |
| P0-2 | 高 | 全流程 | 页面之间没有“下一步”，闭环需切换 12–16 个页面 | 各列表/详情页 |
| P0-3 | 高 | 来料质检 | 检测失败把批次卡在 `INSPECTING`，复核入口消失 | `InspectionServiceImpl.detect` |
| P0-4 | 高 | 质检记录 | 旧记录会回退展示最新检测，证据错配 | `InspectionRecordList.vue` |
| P0-5 | 高 | 编号 | “记录数 + 1”生成单号，撤销后撞号 | `ArrivalServiceImpl` 等 |
| P0-6 | 中 | 工作台 | 快捷入口不按权限，缺少待办和下钻 | `DashboardView.vue` |
| P1-1 | 高 | 售后 | 不落库存、可挂任意批次、状态随意跳 | `SalesServiceImpl`、售后表 |
| P1-2 | 高 | 来料质检 | 不合格只记文字，让步接收无法入库 | `InspectionServiceImpl` |
| P1-3 | 高 | 生产 | 返工/复检数量上限导致死循环；处置按单次质检聚合 | `WorkOrderServiceImpl` |
| P1-4 | 高 | 生产 | 短产/终止/取消无出口，取消不回收领料 | `WorkOrderServiceImpl`、`ProductionPlanServiceImpl` |
| P1-5 | 中 | 追溯/页面 | 追溯入口单一、节点不可点击、缺详情页枢纽 | 追溯与各详情页 |
| P1-6 | 中 | 状态/统计 | 销售无 `COMPLETED`；状态常量分散；合格率口径 | `SalesStatus`、`StatisticsServiceImpl` |
| P2-1 | 中 | 数据一致性 | 发货/退料/撤销缺锁和幂等，可超发或重复回补 | `SalesServiceImpl`、`WorkOrderServiceImpl` |
| P2-2 | 中 | 数据模型 | 无外键/CHECK，部分关联只存 ID；重复关联无唯一键 | `schema.sql` |
| P2-3 | 中 | 库存 | 仓库维度未真正参与计算；单位混用；库存三处来源 | `InventoryServiceImpl`、`schema.sql` |
| P2-4 | 低 | 审计/检测 | 检测框只存 JSON；审计字段和操作日志对象不完整 | `schema.sql`、`OperationLogAspect` |

> P2-2 已于 2026-11-26 完成：新增 4 个复合唯一键、29 个外键、17 个数量 CHECK，
> 迁移 `database/migrations/2026-11-26_p2-constraints.sql` 已应用并回归通过。
>
> P2-1 已于 2026-11-26 完成：销售订单/明细、发货单、领料单/明细加 `FOR UPDATE`，
> 已发/已退数量改用 SQL 原子更新，库存流水增加唯一幂等键；
> 并发发货、撤销、退料测试均只有一个请求成功。
>
> P2-4 的“检测框明细表”已完成：新增 `detection_box`，历史 JSON 已回填，
> 统计改为按明细表聚合。
>
> P2-4 审计字段已完成主要范围：成品质检/成品批次补 `created_by`；
> 发货单、售后单、采购订单、销售订单、到货、生产计划、工单补
> `cancelled_by/cancelled_at`，工单终止补 `terminated_by`；
> 操作日志补 `object_type/object_id`。个别辅助表的 `created_by` 尚未统一。
>
> P2-7 已完成：采购/销售/计划/工单/领料/成品质检/成品批次/发货/售后/库存流水
> 全部改用 `sys_sequence` 原子取号，历史最大序号已回填。
>
> P2-8 已完成：采购订单、销售订单取消必须填写原因，
> 后端校验并写入 `cancel_reason`，前端取消弹窗录入原因。
>
> P2-3 的单位部分已完成：采购明细单位强制继承原材料主数据，
> 前端传入的自由文本单位会被后端覆盖。
>
> P2-3 的库存来源部分已完成：新增“库存对账”，以 `inventory` 余额重算
> `material_batch.available_quantity` 并修正成品批次状态。
>
> P2-3 的仓库维度已完成“整批移库”：同一批次可在仓库间完整转移，
> 写 `INVENTORY_TRANSFER_OUT/IN` 流水，成品批次同步更新仓库。
> 同一批次拆分到多个仓库、领料/发货时选择仓库仍未实施。

---

# 4. P0 详细修改项

## P0-1 权限与菜单修复

### 问题

1. 采购员有 `basic:supplier`、`basic:material`，但没有父菜单 `basic`。
2. 质检员有 `basic:*`、`procurement:batch`、`warehouse:inventory`，但没有父菜单 `basic`、`procurement`、`warehouse`。
3. 仓管员有 `basic:*`、`procurement:batch`，但没有父菜单 `basic`、`procurement`。
4. 菜单树只从 `parentId=0` 组装，孤儿子菜单被丢弃，所以上述菜单不显示。
5. 路由守卫只判断 token，无权限页面可通过 URL 直接打开。
6. 仓管员被授予 `inventory:issue-material`，但领料接口要求 `production:issue-material`，该权限没有任何接口使用，仓管员无法领料。

### 修改方案

**A. 补齐角色父菜单（DataInitializer + 迁移 SQL）**

- 采购员：补 `basic`
- 质检员：补 `basic`、`procurement`、`warehouse`
- 仓管员：补 `basic`、`procurement`、`production`、`production:issue`、`production:issue-material`

**B. 领料权限统一（低风险方案）**

- 将 `WorkOrderController` 中领料/退料接口的权限改为：
  ```java
  @PreAuthorize("hasAnyAuthority('production:issue-material', 'inventory:issue-material')")
  ```
- 同时给仓管员授予 `production:issue` 菜单和 `production:issue-material`，保证能看到并操作“领料管理”。
- 确认领料列表/详情接口的读权限，给仓管员补齐（按实际接口调整）。
- 后续可删除未使用的 `inventory:issue-material`，但本次先保留兼容。

**C. 菜单树自动补祖先（防御性）**

- `AuthServiceImpl.buildMenuTree()`：如果用户拥有某个子菜单但缺少父菜单，自动把祖先节点加入菜单树。
- 这样即使以后角色配置漏勾父项，也不会出现“菜单消失”。

**D. 角色授权父子联动（前端）**

- `RoleManage.vue` 保存权限时：
  - 勾选子项自动勾选所有祖先；
  - 取消父项自动取消所有后代；
  - 后端保存时也可以做一次校验或自动补全。

**E. 路由级权限**

- 给 `router/index.js` 每个业务路由加：
  ```js
  meta: { title: '采购订单', permission: 'procurement:order' }
  ```
- 守卫中在 `ensureUserInfo()` 之后判断：
  ```js
  if (to.meta.permission && !userStore.hasPermission(to.meta.permission)) {
    next('/403')
  }
  ```
- 新增 `views/error/ForbiddenView.vue` 和 `/403` 路由，提供“返回工作台”。

### 涉及文件

- `backend/src/main/java/org/example/graduation/config/DataInitializer.java`
- `backend/src/main/java/org/example/graduation/service/impl/AuthServiceImpl.java`
- `backend/src/main/java/org/example/graduation/controller/WorkOrderController.java`
- `frontend/src/router/index.js`
- `frontend/src/views/system/RoleManage.vue`
- `frontend/src/views/error/ForbiddenView.vue`（新增）
- `frontend/src/layouts/MainLayout.vue`（如需 403 页面布局）
- `database/migrations/2026-11-26_role-menu-fix.sql`（新增）

### 迁移 SQL（核心内容）

实际执行脚本：`database/migrations/2026-11-26_role-menu-fix.sql`（可重复执行）。

```sql
-- 采购员补父菜单
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.perm_code IN ('basic')
WHERE r.role_code = 'PURCHASER';

-- 质检员补父菜单
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.perm_code IN ('basic', 'procurement', 'warehouse')
WHERE r.role_code = 'PRODUCTION_QC';

-- 仓管员补父菜单 + 领料菜单/按钮 + 领料读权限
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.perm_code IN (
    'basic', 'procurement', 'production', 'production:issue',
    'production:issue-material', 'production:order:read'
)
WHERE r.role_code = 'WAREHOUSE_SALES';
```

执行方式：

```bash
mysql -u root -p graduation_db < database/migrations/2026-11-26_role-menu-fix.sql
```

### 验收

1. 用四个账号分别登录，确认菜单：
   - `purchaser`：基础档案（供应商/原材料）、采购管理、来料质检-质检记录、追溯统计。
   - `qc`：基础档案、来料质检、生产管理、原材料批次（采购管理下）、库存查询（仓储管理下）、追溯统计。
   - `warehouse`：基础档案、仓储管理、领料管理（生产管理下）、原材料批次（采购管理下）、销售管理、追溯统计。
2. 直接输入无权限 URL（例如用 `purchaser` 打开 `/production/plans`）→ 跳 403，不显示空白页。
3. 仓管员能在“领料管理”中创建领料、退料，库存流水正确。
4. 角色授权页勾选子项会自动勾选父项，保存后重新登录菜单正常。

### 风险

- 菜单变多可能让侧边栏变长，属于预期。
- 迁移 SQL 只补权限，不删除已有权限；可重复执行。
- 若权限码有拼写差异，先在 `sys_permission` 中确认。

### 完成记录（2026-11-26）

- 已执行 `database/migrations/2026-11-26_role-menu-fix.sql`，权限数量：ADMIN 93、PURCHASER 25、PRODUCTION_QC 48、WAREHOUSE_SALES 46。
- 后端编译、前端构建通过；四角色菜单无孤儿节点；仓管员领料读/写权限接口验证通过。
- 路由级权限覆盖全部业务路由（含工作台），新增 `/403` 页面；授权抽屉增加模块级勾选/半选，并保留工作台权限。
- 浏览器菜单展示与 `/403` 跳转已通过 Playwright 验收；真实领料和退料写操作均通过 UI、库存流水和状态核对。
- 详细测试记录见 `docs/DEVELOPMENT_LOG.md` 第十一节。

---

## P0-2 流程“下一步”按钮

### 问题

完成一个闭环需要跨模块切换 12–16 个页面。现有“下一步”跳转只有检测 → 复核、计划 → 工单、
工单 → 领料/进度/质检，采购到销售主链路仍大量缺入口，用户必须记菜单、重复选单据。

### 修改方案

按下表逐页加按钮，目标页通过 query 参数自动筛选/打开对应记录。

| 来源页面 | 显示条件 | 按钮 | 目标路由 | 目标页需要支持 |
|---|---|---|---|---|
| 原材料批次列表 | `PENDING_INSPECTION` | 去检测 | `/inspection/detect?batchId={id}` | 已支持 |
| 原材料批次列表 | `PENDING_REVIEW` | 去复核 | `/inspection/review?batchId={id}` | 已支持 |
| 原材料批次列表 | `QUALIFIED` 且未入库 | 去入库 | `/warehouse/inbound?batchId={id}` | 需新增 query 读取 |
| 采购订单列表/详情 | `SUBMITTED` / `PARTIAL_RECEIVED` | 去登记到货 | `/procurement/arrivals?orderId={id}` | 需新增 query 读取 |
| 到货登记成功提示 | — | 去检测 | `/inspection/detect?batchId={newBatchId}` | 需确认到货返回批次 ID |
| 质检复核成功（合格） | 结论 `QUALIFIED` | 去入库 | `/warehouse/inbound?batchId={id}` | 需新增 query 读取 |
| 成品质检生成批次后 | — | 去成品入库 | `/warehouse/inbound?batchId={finishedBatchId}` | 需新增 query 读取 |
| 销售订单列表 | `PENDING_SHIPMENT` / `PARTIAL_SHIPPED` | 去发货 | `/sales/shipments?orderId={id}` | 需新增 query 读取 |
| 发货单列表 | `SHIPPED` | 去售后 | `/sales/aftersales?shipmentId={id}` | 需新增 query 读取 |
| 发货单列表 | `SHIPPED` | 去追溯 | `/traceability/reverse?batchNo={finishedBatchNo}` | 目标页和接口当前按批次号查询，需新增 query 读取 |
| 工单列表 | 已领料但未完工 | 追加领料 | `/production/issues?workOrderId={id}` | 现有页面已支持 workOrderId，确认是否允许追加 |

### 实现要点

1. 列表行操作列按状态显示按钮，不要所有状态都显示；无权限时隐藏。
2. 目标页 `onMounted` 读取 `route.query`，自动设置筛选条件并打开详情/弹窗；如果记录不存在，给明确提示，不要静默。
3. 成功提示使用 `ElMessageBox.confirm` 或带“下一步”按钮的 `ElNotification`，让用户可以直接继续。
4. 不要改变现有接口，只加前端跳转和目标页 query 读取。

### 验收

从采购订单开始，按“提交订单 → 登记到货 → 去检测 → 去复核 → 去入库 → 建计划 → 建工单 → 领料 → 报工 → 去质检 → 生成批次 → 去成品入库 → 建销售订单 → 去发货 → 去售后 → 去追溯”逐项点击，确认每次都能自动带出上一步的单据，不需要手动搜索。

### 完成记录（2026-11-26）

- 已按下表接入按钮和 query 读取：
  - 原材料批次 → 去检测 / 去复核 / 去入库
  - 采购订单列表和详情 → 去登记到货
  - 到货登记成功 → 去检测
  - 质检复核合格 → 去入库
  - 成品批次生成 → 去成品入库
  - 销售订单 → 去发货
  - 发货单 → 去售后 / 去追溯
  - 工单已领料未完工 → 追加领料
- 目标页均读取 query 并自动打开/筛选；记录不存在或状态变化时给出明确提示。
- 入库页使用 `batchId + type=material|finished` 区分原材料批次和成品批次（两表 id 可能重复），
  同时保留仅传 `batchId` 的兼容回退。
- 所有按钮按权限隐藏；未修改后端接口。
- 前端 `npm run build` 通过。
- 当前演示数据缺少 `SUBMITTED`/`PARTIAL_RECEIVED` 采购订单和 `QUALIFIED` 原材料批次，
  “去登记到货/去入库”需在验收时先推进单据状态才能看到。
- 只读页面/链接检查、完整写操作主链路（采购→售后→追溯）和逐项点击“下一步”按钮均通过；
  22 项按钮校验全部通过，目标页能自动带出上一步单据。
- 详细测试记录见 `docs/DEVELOPMENT_LOG.md` 第十五节。

---

## P0-3 检测失败状态恢复

### 问题

`InspectionServiceImpl.detect()` 在调用视觉服务前无条件把批次改为 `INSPECTING`，只有 `SUCCESS` 或 `MODEL_NOT_CONFIGURED` 才改为 `PENDING_REVIEW`。服务失败、返回空、抛异常时不恢复，批次卡在“检测中”，复核接口又只接受 `PENDING_REVIEW/ON_HOLD`。

### 修改方案

1. 在设置 `INSPECTING` 前记录原状态：
   ```java
   String previousStatus = batch.getInspectionStatus();
   ```
2. 定义一个“失败后恢复状态”的规则：
   - 原状态 `PENDING_REVIEW` → 恢复 `PENDING_REVIEW`（保留之前可复核的能力）
   - 原状态 `ON_HOLD` → 恢复 `ON_HOLD`
   - 原状态 `PENDING_INSPECTION` 或 `INSPECTING` → 恢复 `PENDING_INSPECTION`（可重试）
   - 其他 → 恢复原状态
3. 在以下分支恢复：
   - `response == null`
   - `normalizeDetectionStatus` 为 `FAILED`
   - `catch (Exception e)`（视觉服务不可用）
4. 失败记录仍然写入 `vision_detection_result`，供审计和页面提示。
5. 前端在检测结果区域已经有失败提示，无需大改；批次列表仍显示“待检”，用户可以重试。

### 验收

1. 停掉视觉服务（8000），对一个 `PENDING_INSPECTION` 批次执行检测：
   - 返回 `SERVICE_UNAVAILABLE`；
   - 批次仍为 `PENDING_INSPECTION`，不是“检测中”；
   - 重新启动视觉服务后可以再次检测成功。
2. 对一个 `PENDING_REVIEW` 批次再点检测，视觉服务不可用：
   - 批次仍为 `PENDING_REVIEW`，复核入口仍然可用。
3. 检测成功/未配置模型的行为保持不变。

### 完成记录（2026-11-26）

- 在设置 `INSPECTING` 前记录 `previousStatus`；新增 `restoreBatchStatus()` / `resolveRestoredStatus()`。
- 失败恢复规则严格按文档：`PENDING_REVIEW`→`PENDING_REVIEW`，`ON_HOLD`→`ON_HOLD`，`PENDING_INSPECTION`/`INSPECTING`→`PENDING_INSPECTION`，其他→原状态。
- `response == null`、`FAILED`、`catch (Exception)` 三个分支均恢复；失败记录仍写入 `vision_detection_result`。
- 实际测试（批次 4 / 图片 8）：
  - 视觉服务关闭 + 原状态 `PENDING_INSPECTION`：返回 `SERVICE_UNAVAILABLE`，批次恢复 `PENDING_INSPECTION`，失败记录 id 13。
  - 视觉服务关闭 + 原状态 `PENDING_REVIEW`：返回 `SERVICE_UNAVAILABLE`，批次保持 `PENDING_REVIEW`，失败记录 id 14。
  - 重启视觉服务后再次检测：`SUCCESS`，3 个检测框，批次转 `PENDING_REVIEW`，检测记录 id 15。
  - 无模型权重：返回 `MODEL_NOT_CONFIGURED`，批次转 `PENDING_REVIEW`，检测记录 id 16。
- 测试后已将批次 4 状态恢复为 `UNQUALIFIED`；测试产生的检测记录 13–16 保留，未删除。
- 详细记录见 `docs/DEVELOPMENT_LOG.md` 第十四节。

---

## P0-4 质检记录证据修正

### 问题

`InspectionRecordList.vue` 中 `machineDetection` 在 `record.detectionId` 为空或匹配不到时会回退到 `detections[0]`（批次最新检测），导致旧记录展示与结论无关的新检测和标注图；列表“检测图”列却显示“—”，前后矛盾。

### 修改方案

```js
const machineDetection = computed(() => {
  if (!inspection.value || !record.value?.detectionId) return null
  return (inspection.value.detections || [])
    .find(item => item.id === record.value.detectionId) || null
})
```

- 模板中 `machineDetection` 为 `null` 时显示：
  `该记录未关联机器视觉检测，复核结论由人工给出。`
- “检测图片”区域按 `record.imageId` 过滤；没有关联图片时显示“该记录未关联检测图片”。
- 不要回退到最新检测。

### 验收

1. 打开一条有 `detectionId` 的记录：详情显示对应检测和标注图。
2. 打开一条 `detectionId` 为空的旧记录：明确显示“未关联机器视觉检测”，不显示任何最新检测图。
3. 列表“检测图”列与详情一致。

### 完成记录（2026-11-26）

- 已移除 `machineDetection` 对 `detections[0]` 的回退；`machineDetection` 为 `null` 时统一显示文档指定文案“该记录未关联机器视觉检测，复核结论由人工给出。”；检测图片按 `record.imageId` 过滤。
- 前端构建通过。
- 真实接口数据核对通过：
  - 记录 2：`detectionId=null`、`imageId=null`、`annotatedImageUrl=null`；批次 2 虽有检测 3/图片 2，但不再展示。
  - 记录 4：`detectionId=8`、`imageId=8`、`annotatedImageUrl` 非空；批次 4 的检测 `[8,7,6]`/图片 `[8,7]` 中精确匹配 8。
- 已用 Playwright 打开记录 2 和记录 4 的详情抽屉验证：记录 2 显示未关联检测/图片，记录 4 显示检测结果和标注图。
- 详细测试记录见 `docs/DEVELOPMENT_LOG.md` 第十二节。

---

## P0-5 编号生成修复

### 问题

`generateArrivalNo()`、`generateBatchNo()` 等方法使用“当天记录数 + 1”。并发会撞号；
撤销到货时 `ArrivalServiceImpl.cancel()` 会逻辑删除批次（`MaterialBatch.deleted=1`），
MyBatis-Plus 的 `selectCount` 默认排除已逻辑删除数据，导致 `generateBatchNo()` 的下一条
重复使用已存在的号码，触发唯一约束，导致到货登记失败。

> 说明：到货撤销使用 `@TableLogic` 逻辑删除，符合 §2.1 第 5 条，不需要改为物理删除；
> 问题在于旧编号逻辑按未删除记录数取号，仍会复用已删除批次的号码，本次用序列表解决。

### 修改方案

**A. 新增序列表**

```sql
CREATE TABLE IF NOT EXISTS sys_sequence (
    seq_key VARCHAR(50) NOT NULL COMMENT '业务类型，如 ARRIVAL/BATCH/WORK_ORDER',
    seq_date CHAR(8) NOT NULL COMMENT '日期 yyyyMMdd',
    current_value BIGINT NOT NULL DEFAULT 0 COMMENT '当前序号',
    PRIMARY KEY (seq_key, seq_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='业务单号序列';
```

**B. 原子取号（任一方式）**

- 方式一（推荐，数据库原子）：
  ```sql
  INSERT INTO sys_sequence(seq_key, seq_date, current_value) VALUES (?, ?, 1)
  ON DUPLICATE KEY UPDATE current_value = LAST_INSERT_ID(current_value + 1);
  SELECT LAST_INSERT_ID();
  ```
  用 MyBatis 在同一个连接/事务中执行。
- 方式二（简单，项目规模可接受）：
  `SELECT ... FOR UPDATE` 锁行 → `current_value + 1` → `UPDATE` → 返回，方法加 `@Transactional`。

**C. 替换范围**

- 本次至少替换：到货号、原材料批次号。
- 后续逐步替换：工单号、领料号、质检号、成品批次号、销售订单号、发货单号、售后单号、基础档案编码。
- 编号格式保持现状（前缀 + 日期 + 3 位序号），超过 999 时自动变 4 位。

### 验收

1. 同一天登记两条到货，批次号连续。
2. 撤销其中一条到货，再登记新到货：新批次号不与已存在（含已逻辑删除）的号码冲突。
3. 可选并发测试：同时发起 10 个到货登记，全部成功且号码不重复。

### 完成记录（2026-11-26）

- 新增 `sys_sequence` 表和 `SysSequenceMapper`，使用
  `INSERT ... ON DUPLICATE KEY UPDATE current_value = LAST_INSERT_ID(current_value + 1)` 原子取号。
- 到货号、原材料批次号已改用序列；编号格式保持 `ARR/MB-yyyyMMdd-序号`，超过 999 自动变 4 位。
- 新增迁移 `database/migrations/2026-11-26_sys-sequence.sql`，同步更新 `database/schema.sql`；
  迁移会用当天已有旧单号的最大序号初始化，避免从 001 重开。
- 实际测试（临时订单，测试后已清理）：
  - 同一天连续登记 A/B：`ARR-20261126-001/002`，`MB-20261126-001/002`。
  - 撤销 B 后再登记 C：`ARR-20261126-003`，`MB-20261126-003`；B 的批次为逻辑删除
    （`deleted=1`），未复用 002。
  - 10 个并发到货：`ARR/MB-20261126-004` 到 `013` 全部成功且唯一，`sys_sequence` 到达 13。
- 测试订单、到货、批次已清理，当天序号已复位为 0。
- 未替换范围：工单号、领料号、质检号、成品批次号、销售订单号、发货单号、售后单号、
  基础档案编码，按文档留到后续。
- 详细记录见 `docs/DEVELOPMENT_LOG.md` 第十七节。

---

## P0-6 工作台待办与权限过滤

### 问题

工作台快捷入口固定 6 个，不按权限过滤，不同角色点击会 403；没有待办卡片，用户不知道今天该处理什么。

### 修改方案

**A. 快捷入口按权限过滤**

```js
const shortcuts = [
  { title: '采购订单', path: '/procurement/orders', permission: 'procurement:order' },
  ...
].filter(item => userStore.hasPermission(item.permission))
```

**B. 增加待办卡片**

后端扩展工作台接口（或新增 `/api/dashboard/todos`），返回当前用户有权限看到的待办数量：

- 待检批次：`material_batch.inspection_status = PENDING_INSPECTION`
- 待复核批次：`PENDING_REVIEW`
- 待质检工单：工单状态 `PENDING_QC`
- 待入库成品批次：成品批次 `PENDING_INBOUND`
- 待发货销售订单：`PENDING_SHIPMENT` / `PARTIAL_SHIPPED`
- 待处理售后：`PENDING` / `PROCESSING` / `PENDING_ACCEPTANCE`

每张卡片可点击，跳到对应列表并带上状态筛选参数（需要列表页支持读取 query 状态）。

**C. 接口失败提示**

工作台接口失败时显示明确错误，不要把 KPI 静默显示为“—”。

### 验收

1. 四个角色登录，快捷入口只显示有权限的页面。
2. 待办数量与列表中对应状态的数量一致。
3. 点击待办卡片，列表自动筛选到对应状态。

### 完成记录（2026-11-26）

- 新增 `/api/statistics/todos`，按当前用户权限返回 6 类待办数量：
  待检批次、待复核批次、待质检工单、待入库成品批次、待发货销售订单、待处理售后。
- `DashboardView.vue`：快捷入口按权限过滤；新增待办卡片，点击携带状态参数下钻；
  工作台统计/待办接口失败时显示明确错误，不再静默显示“—”。
- 各列表页支持 query 状态：
  - 批次 `inspectionStatus`、复核 `inspectionStatus`、工单 `status`
  - 入库 `tab=finished`
  - 销售订单/售后 `status`（支持逗号分隔多状态）
- 销售订单/售后列表后端支持逗号分隔多状态筛选，单状态查询保持兼容。
- 实测（当前测试数据）：
  - `admin` 6 条待办；`purchaser` 0 条；`qc` 3 条；`warehouse` 3 条。
  - 待办数量与列表 total 一致：待检 0、待复核 3、待质检 3、待入库 2、待发货 1、待售后 0。
  - 多状态筛选 `PENDING_SHIPMENT,PARTIAL_SHIPPED` 与
    `PENDING,PROCESSING,PENDING_ACCEPTANCE` 返回正确。
- 后端 `mvn compile`、前端 `npm run build` 通过。
- 浏览器验收通过：四角色快捷入口数量/内容、待办卡片数量、待复核/待发货卡片下钻 URL 筛选均正确。
- 详细记录见 `docs/DEVELOPMENT_LOG.md` 第十八节。

---

# 5. P1 详细修改项

> 以下项目改动较大，建议 P0 完成并稳定后再做。每项都涉及数据库或接口变更，必须先写迁移脚本。

## P1-1 售后闭环

### 目标

售后不再只是“改状态 + 写备注”，而是能记录退货数量、验收入库、隔离/报废，并与原发货批次对应。

### 数据库变更（新增迁移）

1. `after_sales_record` 增加：
   - `return_quantity DECIMAL(14,2)` 退货数量
   - `warehouse_id BIGINT` 退回仓库
   - `accepted_quantity DECIMAL(14,2)` 验收数量
   - `created_by BIGINT`
2. 新增 `after_sales_item`：
   - `id`、`after_sales_id`、`shipment_item_id`、`finished_batch_id`、`quantity`、`disposition`、`warehouse_id`
   - 唯一键 `(after_sales_id, finished_batch_id)`
3. 新增库存业务类型（如 `SALES_RETURN_IN`、`QUARANTINE`），避免与“撤销发货”共用 `SALES_RETURN`。

### 后端规则

1. 创建售后：
   - 必须选择有效发货单（`SHIPPED`）；
   - 成品批次必须出现在该发货单明细中；
   - 退货数量 ≤ 该批次已发数量 - 已退数量；
   - 已撤销发货单不能创建售后。
2. 状态机：
   - `PENDING → PROCESSING → PENDING_ACCEPTANCE → COMPLETED / CLOSED`
   - 禁止 `COMPLETED/CLOSED` 回退；
   - 完成前必须有验收结果和库存处理结果。
3. 验收通过：
   - 按原成品批次恢复可用库存，写 `SALES_RETURN_IN` 流水；
   - 验收不通过：进入维修/隔离/报废，报废也要写流水。
4. 所有写操作加 `@Transactional`。

### 前端

- 售后创建：先选订单 → 再选发货单 → 再选该发货单下的批次；
- 显示已发数量、已退数量、可退数量；
- 状态操作按状态机显示按钮；
- 售后列表/详情可跳转发货单、成品批次、追溯。

### 验收

1. 一张已发货订单创建退货售后，退货 2 件，验收通过后成品库存 +2，流水类型正确。
2. 退货数量超过可退数量被拒绝。
3. 已撤销发货单不能创建售后。
4. 售后状态不能从“已完成”改回“处理中”。

### 完成记录（2026-11-26）

- 数据库：新增迁移 `2026-11-26_aftersales-closed-loop.sql`；`after_sales_record` 增加
  `return_quantity`、`warehouse_id`、`accepted_quantity`、`created_by`；新增 `after_sales_item`
  （唯一键 `after_sales_id + finished_batch_id`）。
- 后端：
  - 创建售后必须选择 `SHIPPED` 发货单；退货批次必须在发货明细中；退货数量不得超过
    “已发数量 - 已退数量”；已撤销发货单拒绝创建。
  - 状态机 `PENDING → PROCESSING → PENDING_ACCEPTANCE → COMPLETED / CLOSED`；禁止回退；
    最终状态必须填写验收结果，并为每条售后明细选择处置方式。
  - `RESTOCK` 调用售后退货入库，写 `SALES_RETURN_IN` 流水并恢复可用库存；
    `REPAIR` / `QUARANTINE` / `SCRAP` 写 `QUARANTINE` 审计流水，不恢复可用库存。
  - 创建、处理、撤销均使用 `@Transactional`。
- 前端：
  - 新增售后：订单 → 已发货发货单 → 退货明细，显示已发/已退/可退数量并录入本次退货数量。
  - 处理售后：只展示状态机允许的下一状态；最终状态填写验收结果和逐批次处置方式。
  - 详情抽屉展示退货明细，可跳转发货单、成品批次（需 `production:qc` 权限）和反向追溯。
- 实测（演示数据保留）：
  - 超退 6/5 拒绝；已撤销发货单创建售后拒绝。
  - 退货 2 件 → `COMPLETED` / `RESTOCK`：库存 4→6，`SALES_RETURN_IN` 流水 2，
    `accepted_quantity=2`。
  - 退货 1 件 → `COMPLETED` / `SCRAP`：库存保持 6，`QUARANTINE` 流水 1，
    `accepted_quantity=0`。
  - `COMPLETED → PROCESSING` 拒绝；二次超退 4/3 拒绝。
  - 演示记录：`AS-20261126-001`（验收合格入库）、`AS-20261126-002`（报废）。
- 简化说明：
  - 退回仓库由后端按成品批次原库存仓库自动填充，前端不单独选择仓库。
  - 多批次退货时主记录 `finished_batch_id` 为空，详情按 `after_sales_item` 展示。
  - 浏览器视觉验收尚未执行；成品批次跳转对无 `production:qc` 权限的角色隐藏，可用追溯查看批次。

## P1-2 来料不合格处置落地

### 目标

不合格批次不再停在 `UNQUALIFIED` 只有文字，而是有可执行的处置结果。

### 方案

1. 给 `material_batch` 或新增 `material_disposition` 表记录处置：
   - `RETURNED` 退货：记录退货数量、退货日期、原因；
   - `ISOLATED` 隔离：批次标记为隔离，不可领料；
   - `SCRAPPED` 报废：记录报废数量；
   - `CONCESSION_ACCEPTED` 让步接收：需要审批人、原因，允许入库。
2. 后端校验 `disposition` 必须属于四种合法值，不能只校验非空。
3. 让步接收：批次状态允许进入 `QUALIFIED` 或独立 `CONCESSION_STOCKED`，入库接口显式支持。
4. 不合格批次禁止正常领料；退货/报废后库存和采购到货数量要能对上。
5. 前端复核页按处置方式显示不同表单；批次列表显示处置结果。

### 验收

1. 复核不合格选择“退货”，批次显示已退货，不能被领料。
2. 复核不合格选择“让步接收”，填写审批信息后可以入库，追溯中能看到让步接收记录。
3. 非法处置值被后端拒绝。

### 完成记录（2026-11-26）

- 数据库：新增迁移 `2026-11-26_material-disposition.sql`；`material_batch` 增加 `disposition`
  摘要字段；新增 `material_disposition` 明细表（唯一键 `batch_id`）；迁移旧处置值并回填历史批次。
- 后端：
  - 复核不合格只接受 `RETURNED` / `ISOLATED` / `SCRAPPED` / `CONCESSION_ACCEPTED` 四种处置。
  - 退货/报废必须填写数量（0 < 数量 ≤ 批次数量）；隔离/让步接收按整批数量处理。
  - 处置原因必填；让步接收审批人必填。
  - 退货/隔离/报废分别把批次置为 `RETURNED` / `ISOLATED` / `SCRAPPED`，可用库存清零；
    让步接收把批次置为 `QUALIFIED`，沿用原入库接口。
  - 领料接口显式要求批次为 `STOCKED` / `DEPLETED`，不合格处置批次不能领料。
  - 批次 VO 和追溯返回处置结果、数量、日期、原因、审批人。
- 前端：
  - 复核页按处置方式显示数量/日期/审批人/原因表单；让步接收可继续去入库。
  - 批次列表新增“处置结果”列，详情显示处置信息。
  - 正向追溯显示处置结果和复核记录中的处理方式。
- 实测：
  - 非法处置值和超量处置被拒绝，批次保持 `PENDING_REVIEW`。
  - 批次 7 退货 2000 → `RETURNED`，处置数量/原因正确。
  - 批次 8 让步接收（审批人王主管）→ `QUALIFIED` → 入库后 `STOCKED`，库存 5；
    追溯显示 `CONCESSION_ACCEPTED`、审批人和原因。
  - 从退货批次领料被拒绝。
- 说明/遗留：
  - 退货/报废数量允许小于批次数量，但批次状态仍按处置结果终止；剩余数量未单独跟踪。
  - 退货/报废批次未入库，库存为 0；采购到货数量保持到货事实，处置数量在处置明细中记录。
  - 历史批次 2/4 的处置明细原因为“历史数据迁移”。
  - 浏览器视觉验收未执行。

## P1-3 返工/复检闭环

### 问题

当前 `addInspection` 用“历史送检总数 + 本次送检数 ≤ 已完成数”做上限。历史送检数包含返工品第一次被检验的数量，返工品再复检时必然超限，返工永远转不回合格。

### 方案

1. 新增复检记录表或字段：
   - `finished_inspection.inspection_type`（FIRST/RECHECK）
   - `parent_inspection_id`
   - `recheck_quantity`
2. 复检数量不计入首次送检上限；允许复检范围 = 该工单未结不合格数量。
3. 工单完成条件：
   - 汇总所有质检记录的“不合格 - 已处置 - 复检合格” = 0；
   - 不能因为某一条质检全部报废就把整单置为完成。
4. 前端“复检”按钮默认带出可复检数量，而不是 0；弹窗显示已处置/剩余。
5. 处置记录增加查询接口，工单详情和质检记录页展示返工/复检/报废历史。

### 验收

1. 100 件全检：90 合格、10 不合格 → 工单进入返工。
2. 对 10 件返工品复检：允许登记 10 件，复检合格后工单可完成。
3. 工单完成前，所有不合格数量必须已处置或复检结清。
4. 处置历史可在工单详情查到。

### 完成记录（2026-11-26）

- 数据库：新增迁移 `2026-11-26_finished-inspection-recheck.sql`；
  `finished_inspection` 增加 `inspection_type`、`parent_inspection_id`、`recheck_quantity`。
- 后端：
  - 首次送检上限只统计 `FIRST` 记录；复检不占用首次送检上限。
  - 复检必须关联原质检记录，数量不能超过该记录未结不合格数量。
  - 复检合格结清父记录；复检不合格形成新的未结不合格池。
  - 工单完成条件：首次送检覆盖完成数量，且所有质检记录的未结不合格数量为 0；
    单条质检全部报废不会让整单完成。
  - 工单合格数量汇总首次 + 复检合格；工单状态按完成条件重算。
  - 新增 `GET /api/quality-dispositions`，支持 `workOrderId`、`inspectionId`、`keyword`。
  - 工单详情返回处置记录和未结数量；质检 VO 返回类型、复检数量、已处置/未结。
- 前端：
  - `REWORKING` 工单的“复检”打开复检弹窗，默认带出未结数量，并显示已处置/剩余。
  - 质检记录页增加类型、复检数量、未结列和处置历史弹窗。
  - 工单详情增加“不合格处置”页签。
- 实测：
  - `WO-20261126-101`：首次 100/90/10 → `REWORKING`；复检 11/10 拒绝；
    REWORK 10 后复检 10 合格 → `COMPLETED`，合格 100，未结 0。
  - `WO-20261126-102`：两次首次 50/45/5 → `REWORKING`，未结 10；
    报废 A 5 后仍 `REWORKING`、未结 5（未完成）；复检 B 5 → `COMPLETED`，合格 95。
  - 处置历史查询返回 REWORK/SCRAP 记录。
- 遗留：
  - 成品质检号仍使用旧的“记录数 + 1”生成逻辑，P0-5 未覆盖该单号。
  - 演示工单 101/102 为测试数据，无生产计划/进度/领料。
  - 浏览器视觉验收未执行。

## P1-4 工单终止/短产与取消退料

### 方案

1. 新增“终止/提前完工”接口：
   - 填写实际完成数量、终止原因；
   - 剩余数量作废或转下批；
   - 未使用领料自动生成退料单并回补库存。
2. 取消工单/计划时：
   - 检查是否有净领料、已生成成品批次、已质检记录；
   - 有净领料则自动退料或要求先退料；
   - 计划取消时先处理下属工单。
3. 允许 `IN_PROGRESS/PENDING_QC/REWORKING` 在原因必填、库存已处理的前提下终止。
4. 计划 `adjust` 后重新调用 `syncPlanStatus`。

### 验收

1. 100 件工单只完成 95 件，终止后工单不再挂在生产中，剩余 5 件有明确记录。
2. 已领料 50 米，终止后自动退回未使用部分，库存流水正确。
3. 计划取消后，下属待生产工单级联取消，已领料工单要求先处理。

### 完成记录（2026-11-26）

- 数据库：`work_order` 增加 `terminated_quantity`、`terminate_reason`、`terminated_at`；
  新增状态 `TERMINATED`。
- 后端：
  - 新增 `POST /work-orders/{id}/terminate`，允许 `IN_PROGRESS` / `PENDING_QC` / `REWORKING`；
    终止原因必填，实际完成数量不能小于已报工数量且不能超过计划数量。
  - 已生成成品批次、已有质检合格数量或存在未结不合格数量时拒绝终止。
  - 终止时自动退回全部净领料，写 `MATERIAL_RETURN` 流水，领料单置为 `RETURNED`。
  - 待生产工单取消时同样自动退回净领料；存在成品批次或质检记录时拒绝取消。
  - 计划取消允许 `DRAFT` / `RELEASED` / `IN_PROGRESS`，但下属工单只能是待生产/已取消/已终止；
    存在净领料的待生产工单拒绝计划取消；取消时级联取消待生产工单。
  - 计划 `adjust` 后调用 `syncPlanStatus`。
- 前端：
  - 工单状态增加“已终止”和对应页签。
  - 生产中的工单增加“终止”操作，弹窗填写实际完成数量、展示净领料、填写终止原因。
  - 工单详情展示终止作废数量、净领料、终止原因和时间。
- 实测：
  - `WO-20261023-001`：报工 95/100，领料 50 米，终止后 `TERMINATED`，
    作废 5；库存自动回补，`MATERIAL_RETURN` 流水 24+26 米；净领料 0。
  - 计划 `PP-20261126-001`：下达两个 50 件工单，adjust 到 120 后状态 `RELEASED`；
    对其中一个领料 10 米后取消计划被拒绝；退料 10 米后取消成功，
    下属两个待生产工单同步 `CANCELLED`。
- 遗留：
  - 终止时按“净领料全部退回”处理，系统没有按件跟踪实际材料消耗；
    已产生质检合格数量或成品批次时禁止终止。
  - 演示数据：`WO-20261023-001` 已终止；测试计划及两个工单已取消，可按需清理。
  - 浏览器视觉验收未执行。

## P1-5 详情页枢纽与追溯增强

### 建议新增三个详情页

- 原材料批次详情：批次信息、供应商/采购、图片、检测历史、复核记录、库存、状态轨迹、下一步按钮、追溯入口。
- 生产工单详情：计划、领料明细（含批次）、报工、质检、成品批次、不合格处置、状态轨迹、追溯入口。
- 销售订单详情：明细、发货记录、售后记录、成品批次、追溯入口。

### 追溯增强

1. 追溯接口支持按 `batchNo`、`orderNo`、`shipmentNo`、`afterSalesNo` 查询。
2. 追溯结果节点可点击跳转对应详情页。
3. 正向追溯补：到货登记、领料明细、生产进度。
4. 反向追溯补：到货、领料、生产进度、售后。
5. 业务列表增加“追溯”按钮，带参跳转。

### 验收

从批次、工单、成品批次、发货单、售后单都能一键进入追溯；追溯节点可点击回到原单据；空节点有明确“暂无记录”。

### 完成记录（2026-11-26）

- 后端新增：
  - `GET /traceability/orders/{orderNo}`
  - `GET /traceability/shipments/{shipmentNo}`
  - `GET /traceability/after-sales/{recordNo}`
  - 返回订单/发货单/售后单及其成品批次、售后记录等节点。
- 前端新增 `/traceability/detail` 通用追溯页，按 `type + no` 查询并展示。
- `ForwardTrace` / `ReverseTrace` 支持 query 自动搜索，并补充：
  - 正向：到货登记、领料明细、生产进度、工单/成品批次跳转。
  - 反向：到货单/到货日期、领料明细、生产进度、发货单/销售订单/售后单跳转。
  - 空节点使用“暂无记录”/`el-empty`。
- 业务列表增加追溯入口：
  - 原材料批次 → 正向追溯
  - 销售订单 → 订单追溯
  - 发货单 → 发货单追溯
  - 售后单 → 售后单追溯
  - 成品批次 → 反向追溯
  - 工单详情 → 成品批次反向追溯 / 原材料正向追溯
- 相关列表支持 `keyword` query，追溯节点可跳回带筛选的原单据列表。
- 实测：
  - 5 个追溯接口均返回 200，返回键符合预期。
  - 后端编译、前端构建通过。
- 说明/遗留：
  - 未单独新建三个详情页，沿用现有详情抽屉并增加追溯入口；追溯节点跳转到带筛选的列表。
  - 浏览器视觉验收未执行。

## P1-6 状态与统计统一

1. `SalesStatus` 增加 `ORDER_COMPLETED`，增加“确认完成/确认收货”接口；或从数据库和前端删除 `COMPLETED`，二选一，不能保留一个永远不产生的状态。
2. 领料单、发货单状态改为公共常量，前端标签与后端一致。
3. 明确来料批次“质量状态”和“库存状态”的职责，避免 `QUALIFIED` 被 `STOCKED` 覆盖后无法做质量统计。
4. 统计合格率改为“按批次的最新有效复核结论”计算，页面展示分子/分母和公式；`ON_HOLD` 单独统计。
5. 增加缺陷类别分布（来自检测结果 `class_name`）、到货数、工单完成/返工/报废、日期范围筛选。

### 完成记录（2026-11-26）

- 销售订单：
  - `SalesStatus` 增加 `ORDER_COMPLETED`。
  - 新增 `POST /sales-orders/{id}/complete`，仅 `SHIPPED` 订单可确认完成。
  - 已完成订单不能撤销发货；前端已发货订单增加“确认完成”操作。
- 状态常量：
  - 领料单状态统一使用 `ISSUED` / `PARTIALLY_RETURNED` / `RETURNED` 常量，前后端一致。
  - 发货单状态统一使用 `SHIPPED` / `CANCELLED` 常量。
- 批次质量状态：
  - `material_batch` 增加独立的 `quality_status`，不再被 `STOCKED` 等流转状态覆盖。
  - 迁移脚本按最新复核结论回填历史数据。
  - 批次列表增加“质量状态”列，详情/追溯展示质量状态。
- 统计：
  - 合格率改为按批次最新有效复核结论计算，返回分子/分母和公式口径。
  - `ON_HOLD` 单独统计，不计入合格率。
  - 增加批次质量状态分布、批次流转状态分布、缺陷类别分布。
  - 增加到货单数、工单完成/返工中/已终止、返工数量、报废数量。
  - `GET /statistics/quality` 支持 `startDate`/`endDate`，前端增加日期范围筛选。
- 实测：
  - 销售订单 1 确认完成 → `COMPLETED`。
  - 质量统计：2 合格 / 6 已复核批次 → 33.33%；质量状态 QUALIFIED 2、UNQUALIFIED 4；
    缺陷类别 stain 6、cut 6；到货 9；工单完成 6、终止 1；返工 11、报废 5。
  - 日期筛选 2026-11-26：0 合格 / 2 不合格，合格率 0%。
  - 批次列表返回 `qualityStatus`，批次 8 为 `STOCKED` 但质量仍为 `UNQUALIFIED`（让步接收）。
- 遗留：
  - 工单完成/返工中/已终止数量未按日期过滤，为当前全量。
  - 缺陷类别统计使用日期范围内所有成功检测记录，不做批次去重。
  - `ON_HOLD` 当前无测试数据，仅代码路径覆盖。
  - 浏览器视觉验收未执行。

---

# 6. P2 数据一致性与模型加固

> 时间不够时，这些可以作为论文“已知限制”说明，不要求答辩前全部完成。
>
> 截至 2026-11-26，P0 与 P1 已完成；P2 未实施，具体遗留见
> `docs/DEVELOPMENT_LOG.md` 第二十五节。

1. **发货/退料/撤销的锁与幂等**：
   - 对销售订单/明细、发货单、领料单加 `FOR UPDATE`；
   - 数量用 SQL 原子累加，不用“读旧值 + 内存相加”；
   - 库存流水增加幂等键（业务类型 + 业务单号 + 批次 + 方向）。
2. **外键/唯一键/CHECK**：
   - 核心关联补外键（到货、批次、订单、发货、成品批次、SKU）；
   - 补复合唯一键：`material_batch.arrival_id`、`shipment_item(shipment_id, finished_batch_id)`、`material_issue_item(issue_id, material_batch_id)`、`finished_batch_material(finished_batch_id, material_batch_id)`；
   - 数量字段加 `CHECK >= 0`。
3. **仓库维度与单位**：
   - 所有库存查询/扣减带 `warehouse_id`；
   - 明确单仓还是多仓策略；
   - 单位从物料/SKU 主数据继承，禁止自由文本；统计按单位分组或折算。
4. **库存来源统一**：
   - 明确 `inventory` 为唯一余额来源；
   - `material_batch.available_quantity` 改为查询/视图或触发器同步；
   - 库存调整限制在 `[0, 批次总量]`，记录调整前后数量和来源。
5. **检测框明细**：
   - 将 `detections_json` 拆为 `detection_box` 明细表，或至少定义 JSON Schema 并在写入时校验；
   - 支持按缺陷类别、置信度统计。
6. **审计字段**：
   - 售后、成品质检、成品批次等补 `created_by`；
   - 撤销类补 `cancelled_by/cancelled_at/reason`；
   - 操作日志切面设置 `object_type/object_id`，支持按单据查询。
7. **编号生成**：
   - 把 P0-5 的序列表推广到所有业务单号。
8. **采购/销售订单取消原因**：
   - 增加 `cancel_reason`、`cancelled_by`、`cancelled_at`。

---

# 7. 回归测试清单

## 7.1 角色与权限

- [ ] `admin/admin123` 登录，所有菜单可见。
- [ ] `purchaser/123456` 登录，基础档案、采购、质检记录、追溯可见；生产计划页直接输 URL → 403。
- [ ] `qc/123456` 登录，来料质检、生产、原材料批次、库存查询可见。
- [ ] `warehouse/123456` 登录，仓储、领料管理、批次、销售可见；能创建领料和退料。
- [ ] 无权限页面直接输 URL → 403 页面，不是空白页或接口 403 弹窗。

## 7.2 主流程

- [ ] 采购订单提交 → 登记到货 → 生成批次。
- [ ] 上传图片 → 检测成功 → 批次转待复核。
- [ ] 复核合格 → 原材料入库 → 库存和流水正确。
- [ ] 建生产计划 → 下达工单 → 领料 → 开工 → 报工 → 完工待检。
- [ ] 成品质检合格 → 生成成品批次 → 成品入库。
- [ ] 销售订单 → 发货 → 售后 → 追溯。
- [ ] 每一步都能从当前页面点“下一步”到下一环节。

## 7.3 异常场景

- [ ] 停掉视觉服务检测：批次不被卡死，可重试。
- [ ] 检测失败后恢复服务，重新检测成功。
- [ ] 复核不合格：处置动作可执行；让步接收能入库。
- [ ] 撤销到货后再登记：批次号不冲突。
- [ ] 工单短产/终止：有出口，已领料能退回。
- [ ] 返工 10 件复检：可以登记并转合格。
- [ ] 售后退货 2 件：验收后库存 +2，流水正确；超退被拒绝。
- [ ] 并发/重复提交：至少手工快速点两次，确认不会重复生成单据或重复扣库存（P2 完成前作为已知限制）。

## 7.4 数据一致性

- [ ] 每次库存变化都有 `inventory_transaction`，余额与流水方向一致。
- [ ] 发票/订单/批次/工单/成品批次/发货/售后关联可追溯。
- [ ] 撤销类操作填写原因并出现在记录中。
- [ ] 旧质检记录不展示与自身无关的最新检测图。

## 7.5 构建与启动

```bash
# 后端编译
cd backend && mvn -q -DskipTests compile

# 前端构建
cd frontend && npm run build

# 启动后端（示例）
cd backend
DB_PASSWORD=你的密码 JWT_SECRET=至少32位随机字符串 mvn spring-boot:run

# 前端
cd frontend && npm run dev

# 视觉服务
cd vision-service
venv/Scripts/python -m uvicorn app.main:app --port 8000
```

---

# 8. 不要破坏的现有能力

1. **YOLO DFL 补丁**：`vision-service/scripts/patch_dfl_matmul.py` 是训练能跑的前提；
   重装/升级 Ultralytics 后必须重新执行。
2. **视觉服务默认 CPU**：本机 GPU 推理会触发 cuBLASLt `Illegal instruction`，
   `DEVICE` 默认 `cpu`；不要为了“性能”改回 GPU 而不测试。
3. **`YOLO_AUTOINSTALL=false`**：防止 Ultralytics 运行时自动 pip 安装导致请求阻塞。
4. **`/uploads/**` 静态映射**：修改图片路径时保证标注图仍可通过该前缀访问。
5. **JWT_SECRET**：不要在代码或 Git 中写死；本地开发可以用固定值，部署前更换。
6. **已有测试数据**：不要为了演示清空数据库；需要清理时先备份并确认。
7. **接口兼容**：新增字段可以，重命名/删除字段必须同时改前后端和文档。
8. **DataInitializer 只对空库生效**：任何权限/角色改动都要配迁移 SQL。

---

# 9. 每项修改的记录模板

每完成一项，在 `docs/DEVELOPMENT_LOG.md` 或提交说明中记录：

```markdown
### P0-x 标题

- 修改内容：
- 涉及文件：
- 数据库/接口变更：
- 执行的测试：
- 测试结果：
- 已知问题/后续：
```

---

## 10. 建议的提交拆分

```text
fix: 修复角色父菜单与路由权限
fix: 修正质检记录检测图关联
fix: 检测失败恢复批次状态
feat: 增加采购到售后流程下一步入口
fix: 业务编号改用数据库序列
feat: 工作台待办与权限过滤
feat: 售后闭环与退货库存
feat: 来料不合格处置
feat: 返工复检闭环
feat: 工单终止与取消退料
feat: 批次/工单/销售订单详情页与追溯跳转
```

每项单独提交，便于回退和答辩时说明。