# DEVELOPMENT_LOG.md

> 本文档用于记录毕业设计项目的实际开发进度，帮助开发者和 Claude Code 在中断后恢复工作。

---

## 一、项目基本信息

- **项目名称：** 集成机器视觉的服装产品数字化追溯管理系统设计与实现
- **项目阶段：** 开发中
- **最近更新时间：** 2026-11-26
- **当前开发任务：** P0-1～P0-6、P1-1～P1-6、P2-1、P2-2、P2-4、P2-7、P2-8 已完成；P2-3 单位一致性、库存对账与整批移库已完成；剩余批次拆仓/领料发货选仓
- **总体完成度：** 六个业务模块已全部实现，共 38 张表，93 个权限，4 个角色，105 个 API 接口；单据编辑/撤销/退料/库存调整等生命周期能力已补齐

## 二、整体开发进度

| 序号 | 开发模块 | 状态 | 备注 |
|---|---|---|---|
| 0 | 项目骨架与环境验证 | ✅ 已完成 | 三端骨架建立，环境验证通过 |
| 1 | 系统管理与基础档案 | ✅ 已完成 | 用户/角色/权限 + 供应商/原材料/产品/SKU/仓库 |
| 2 | 采购与来料质检 | ✅ 已完成 | 采购订单、到货登记、原材料批次、图片上传、视觉检测、人工复核 |
| 3 | 生产与质量管理 | ✅ 已完成 | 生产计划、工单、领料、进度、成品质检、返工/报废、成品批次 |
| 4 | 仓储与库存管理 | ✅ 已完成 | 原材料/成品入库、领料出库、销售出库、库存余额与流水 |
| 5 | 销售与售后管理 | ✅ 已完成 | 销售订单、发货、退货/售后处理 |
| 6 | 生命周期追溯与统计分析 | ✅ 已完成 | 原材料批次正向追溯、成品批次反向追溯、工作台统计 |
| 7 | 系统测试与部署 | 🔜 下一步 | 功能测试、异常测试、部署说明 |
| 8 | YOLO 模型接入 | ✅ 已完成 | 模型已训练并部署，测试集 mAP50 0.864；推理默认 CPU，详见 `docs/AI_DETECTION.md` |

## 三、当前项目状态

### 3.1 已完成的工作

- [x] 项目目录及基础配置
- [x] 前端工程初始化（Vue 3 + Element Plus + Vite）
- [x] 后端工程初始化（Spring Boot 3.3 + MyBatis-Plus + JWT）
- [x] 数据库连接与初始化（38 张表）
- [x] Python 视觉服务骨架（MODEL_AVAILABLE=False）
- [x] 登录与权限控制（JWT + Spring Security + @PreAuthorize）
- [x] 用户管理（CRUD + 禁用/启用 + 重置密码 + 修改角色）
- [x] 角色管理（卡片展示 + 抽屉式按模块分组权限分配）
- [x] 操作日志（AOP 自动记录 + 分页查询）
- [x] 供应商/原材料/产品/SKU/仓库 新增/编辑/查询/启停（按设计不提供物理删除）
- [x] 前端设计系统（工业精准风格，CSS 变量 + Element Plus 主题覆盖）
- [x] 自动编号生成（SUP/MAT/PRD/SKU/WH-YYYYMMDD-XXX）
- [x] 时间格式修复（ISO 8601 → yyyy-MM-dd HH:mm:ss）
- [x] 基础修复：操作日志敏感字段脱敏、未认证统一返回 401、刷新页面恢复用户与菜单

### 3.2 当前可运行状态

- 前端：可启动（npm run dev），登录可用，系统管理+基础档案页面可用
- 后端：可编译启动（mvn spring-boot:run），105 个 API 接口可用
- 数据库：38 张表已创建，4 角色/93 权限/4 用户已初始化
- 机器视觉服务：模型已部署，检测成功返回真实检测框和标注图；无权重时返回 `model_not_configured`，不伪造检测结果

### 3.3 测试账号

| 用户名 | 密码 | 角色 | 权限数 |
|--------|------|------|--------|
| admin | admin123 | 系统管理员 | 93（全部） |
| purchaser | 123456 | 采购人员 | 24 |
| qc | 123456 | 生产与质检人员 | 45 |
| warehouse | 123456 | 仓储与销售人员 | 46 |

> 以上账号仅用于开发演示环境，登录页已不再展示默认账号。部署前必须修改初始密码或移除测试账号。

### 3.4 基础修复记录（2026-10-22）

在不新增业务模块的前提下完成以下修复：

1. **操作日志脱敏**（`OperationLogAspect`）
   - 使用 Spring 统一配置的 ObjectMapper，支持时间字段序列化；
   - 递归屏蔽 `password`、`oldPassword`、`newPassword`、`confirmPassword`、`token`、`secret`、`authorization` 字段，写日志前替换为 `***`。
2. **未认证响应统一为 401**（`SecurityConfig`）
   - 未登录/令牌失效返回 401 JSON：`{"code":401,"message":"未登录或登录已过期","data":null}`；
   - 已登录但无权限返回 403 JSON，与前端拦截器逻辑一致。
3. **刷新页面恢复用户信息**（`stores/user.js`、`router/index.js`、`main.js`）
   - 新增 `ensureUserInfo()`；路由守卫在有 token 但 Store 为空时重新请求 `/api/auth/me`；
   - `main.js` 调整为先安装 Pinia 再安装 Router。
4. **版本管理**：完成首次 Git 提交，固化阶段 1-2 成果。

验证结果：

| 测试 | 结果 |
|---|---|
| `mvn -DskipTests compile` | 通过 |
| `npm run build` | 通过 |
| 未登录访问 `/api/auth/me`、`/api/suppliers` | 401，JSON 正确 |
| admin 登录后访问 `/api/auth/me`、`/api/suppliers` | 200 |
| purchaser 访问 `/api/users` | 403，JSON 正确 |
| 登录后的操作日志 | 密码显示为 `***` |

**注意：** 修复前已产生的历史日志中仍存在明文密码（如日志 id 52）。是否清理这些历史记录需用户确认，未自动修改历史数据。

### 3.5 安全加固记录（2026-10-22）

针对代码安全审查发现的问题，处理了以下三项：

1. **用户管理接口越权防护**（`SysUserServiceImpl`）
   - 管理员可管理任意账号，但不能通过用户管理接口操作自己；
   - 非管理员只能管理角色权限严格低于自己的账号，禁止操作管理员账号和同级账号；
   - 创建/编辑用户时，非管理员只能分配自己已拥有的角色，防止提权。
2. **移除 JWT 默认密钥**（`application.yml`、`JwtTokenProvider`）
   - `JWT_SECRET` 改为必填环境变量，不再提供可猜测的默认值；
   - 启动时校验：为空、等于示例值或不足 32 字节时直接启动失败。
3. **登录安全**（`LoginAttemptService`、`AuthController`、`AuthServiceImpl`、`LoginView.vue`）
   - 同一“用户名 + IP”在 15 分钟内失败 5 次后锁定 15 分钟；
   - 登录成功后清除失败计数；
   - 移除登录页“测试账号：admin / admin123”提示。

验证结果：

| 测试 | 结果 |
|---|---|
| `mvn -DskipTests compile` | 通过 |
| `npm run build` | 通过 |
| 未配置 `JWT_SECRET` 启动 | 按预期启动失败并提示配置方式 |
| 连续 5 次错误密码后再次登录 | 返回“登录失败次数过多，请15分钟后再试” |
| 管理员通过用户管理接口重置自己的密码（触发权限守卫） | 403，被拒绝 |
| 管理员正常登录与基础查询 | 正常 |

说明：跨账号越权场景需要临时调整角色权限，本次未执行该测试；守卫逻辑已通过自身账号场景验证。

### 3.6 修改密码功能（2026-10-22）

- 后端新增 `PUT /api/auth/password`：校验当前密码；新密码 6-128 位；不允许与当前密码相同。
- 前端右上角“修改密码”弹窗：当前密码、新密码、确认新密码；修改成功后提示并退出登录。
- 操作日志 AOP 跳过 `ServletRequest` / `ServletResponse` 参数，修复摘要显示“参数序列化失败”的问题。

验证结果：

| 测试 | 结果 |
|---|---|
| 当前密码错误 | 400 |
| 新密码过短 | 400 |
| 正确修改密码 | 200 |
| 旧密码登录 | 失败 |
| 新密码登录 | 成功 |
| 操作日志摘要 | `oldPassword` / `newPassword` 均为 `***` |

### 3.7 采购管理模块（2026-10-22）

本阶段只实现采购三块，来料质检留到下一模块。

**数据库（4 张新表）**
- `purchase_order`、`purchase_order_item`、`arrival_record`、`material_batch`
- 新建库执行更新后的 `database/schema.sql`；已有库执行 `database/migrations/2026-10-22_procurement.sql`

**后端**
- 采购订单：列表、详情、新增、编辑（仅草稿）、提交、取消
- 到货登记：按采购明细登记，生成 `PENDING_INSPECTION` 批次，事务内更新已到货数量和订单状态
- 原材料批次：列表、详情
- 编号规则：`PO/ARR/MB-YYYYMMDD-序号`
- 到货使用 `SELECT ... FOR UPDATE` 锁定明细，防止并发超收

**前端**
- 替换占位页：`PurchaseOrderList.vue`、`ArrivalManage.vue`、`MaterialBatchList.vue`
- 新增 API：`purchase.js`、`arrival.js`、`batch.js`
- 状态标签统一放在 `utils/constants.js`

**测试结果**

| 测试 | 结果 |
|---|---|
| 后端编译 / 前端构建 | 通过 |
| 新建采购订单 | 200，生成 `PO-20261022-001`，状态 `DRAFT` |
| 提交订单 | 200，状态 `SUBMITTED` |
| 到货 40 | 200，生成 `ARR-20261022-001` / `MB-20261022-001`，订单 `PARTIAL_RECEIVED` |
| 超量到货 100（剩余 60） | 400，提示不能超过剩余数量 |
| 再到货 60 | 200，生成 `MB-20261022-002`，订单 `COMPLETED` |
| 批次初始状态 | `PENDING_INSPECTION`，可用数量 0 |
| 编辑已提交订单 | 400，被拒绝 |
| 取消已完成订单 | 400，被拒绝 |
| 仓储人员读取采购订单 | 403 |
| 仓储人员读取批次 | 200 |
| 采购人员数量为 0 新建 | 400，被拒绝 |

**测试数据：** 本地库保留了 `PO-20261022-001` 及其两条到货、两个批次，可直接用于页面演示。

### 3.8 来料质检模块（2026-10-22）

**数据库（3 张新表）**
- `inspection_image`、`vision_detection_result`、`inspection_record`
- 已有库执行 `database/migrations/2026-10-22_inspection.sql`

**后端**
- 图片上传：格式/大小校验、`ImageIO` 解析、UUID 文件名、本地目录存储
- 检测：调用 Python 视觉服务，保存模型信息、检测框 JSON、耗时、错误信息
- 复核：正式结论与检测结果分开保存，更新批次状态
- 静态资源：`/uploads/**` 映射本地上传目录
- 视觉服务不可用时保存 `SERVICE_UNAVAILABLE`，不生成虚假检测框
- 补充 `@RequestBody` 参数校验异常处理，统一返回 400

**前端**
- 替换占位页：`InspectionUpload.vue`、`InspectionReview.vue`
- 新增 API：`api/inspection.js`
- 检测结果按 `SUCCESS / MODEL_NOT_CONFIGURED / SERVICE_UNAVAILABLE / FAILED` 分类展示
- 复核页支持合格/不合格/暂停使用，以及不合格处理方式

**测试结果**

| 测试 | 结果 |
|---|---|
| 上传 PNG 图片 | 200，保存 20×20 图片 |
| 图片访问 `/uploads/**` | 200（后端直连与前端代理均通过） |
| 视觉服务未启动时检测 | 200，状态 `SERVICE_UNAVAILABLE`，检测框为空 |
| 缺失 imageId | 400，提示“请选择要检测的图片” |
| 视觉服务启动后检测 | 200，状态 `MODEL_NOT_CONFIGURED`，批次进入 `PENDING_REVIEW` |
| 复核合格 | 200，批次变为 `QUALIFIED` |
| 不合格未填处理方式 | 400，被拒绝 |
| 不合格并选择退货 | 200，批次变为 `UNQUALIFIED` |
| 仓储人员上传图片 | 403 |
| 操作日志 | 图片上传/检测/复核均有记录 |

**测试数据：**
- `MB-20261022-001`：QUALIFIED
- `MB-20261022-002`：UNQUALIFIED（处理方式 RETURN）
- `MB-20261022-003`：PENDING_INSPECTION（30 米，供页面演示）

**说明：** 视觉服务当前只安装了 FastAPI/Uvicorn/python-multipart 最小依赖，没有模型权重；`/detect` 明确返回 `model_not_configured`。

### 3.9 质检记录查询页（2026-10-22）

定位为**只读查询页**，复用现有 `inspection_record`、`vision_detection_result`、`inspection_image`、`material_batch`，不新增业务表。

- 菜单：来料质检 → 质检记录 → `/inspection/records`
- 权限：`inspection:record`，分配给 ADMIN、PRODUCTION_QC、PURCHASER
  - 采购人员同时补充“来料质检”父菜单授权，否则菜单树无法显示该页面
- 接口：`GET /api/inspection-records`，支持批次号、结论、日期范围分页查询
- 页面：列表 + 详情抽屉（复核信息、批次信息、图片、机器检测结果）
- 增量脚本：`database/migrations/2026-10-22_inspection-record.sql`
- `DataInitializer` 同步新权限，保证新建数据库初始化一致

验证结果：

| 测试 | 结果 |
|---|---|
| 质检人员查询记录 | 200，返回 2 条历史复核记录 |
| 按结论筛选（QUALIFIED） | 200，返回 1 条 |
| 按日期范围筛选 | 200，返回 2 条 |
| 采购人员查询记录 | 200 |
| 采购人员查看批次质检详情 | 200（详情接口已允许 `inspection:record`） |
| 仓储人员查询记录 | 403 |
| 管理员菜单/权限 | 包含 `inspection:record` |
| 前端构建 | 通过 |

**注意：** 已登录用户需要刷新页面或重新登录，才能看到新增的“质检记录”菜单。

### 3.10 删除布料图片（2026-10-22）

- 新增 `DELETE /api/material-batches/{id}/inspection-images/{imageId}`
- 仅批次处于待检/检测中/待复核/暂停使用时可删除
- 图片已被检测结果或复核记录引用时禁止删除
- 删除数据库记录的同时清理本地文件；文件删除失败只记录日志，不影响业务记录
- 前端批次图片区域增加“删除”按钮，已检测的图片不显示删除入口
- 删除不存在的静态图片返回 404，而不是 500

验证结果：

| 测试 | 结果 |
|---|---|
| 删除未被引用的图片 | 200，数据库记录和文件均删除 |
| 删除已检测图片 | 400，提示已被引用 |
| 删除已完成质检批次的图片 | 400，提示已完成质检 |
| 仓储人员删除图片 | 403 |
| 删除后的图片地址 | 404 |

### 3.11 生产与成品质检（2026-10-22）

- 新增 9 张表：生产计划、工单、领料单/明细、生产进度、成品质检、不合格品处理、成品批次、成品与原材料批次关联
- 前端替换 5 个占位页：生产计划、生产工单、领料管理、生产进度、成品质检
- 生产计划：草稿 → 下达 → 生产中 → 完成，可取消
- 工单：待执行 → 生产中 → 待质检/返工 → 完成
- 领料：按原材料批次登记，调用库存服务扣减并生成流水
- 成品质检：送检/合格/不合格数量校验，不合格必须处理；合格数量生成成品批次并关联使用的原材料批次

测试结果：

| 测试 | 结果 |
|---|---|
| 新建/下达计划、生成工单、开始生产 | 通过 |
| 领料 5 米（合格批次） | 通过，生成领料单 |
| 领料不合格批次 | 400 拒绝 |
| 超批次数量领料 | 400 拒绝 |
| 登记进度 10/10 | 通过，完成率 100% |
| 成品质检 10/9/1 | 通过，结果 PARTIAL，工单返工中 |
| 不合格处理（返工） | 通过 |
| 生成成品批次 | `FB-20261022-001`，数量 9，待入库 |

### 3.12 库存、销售与售后（2026-10-22）

- 新增 2 张库存表、5 张销售/售后表
- 原材料合格入库：生成库存余额和 `MATERIAL_INBOUND` 流水，批次转为已入库
- 成品入库：生成成品库存和 `FINISHED_INBOUND` 流水，批次转为可售
- 生产领料：扣减原材料库存并生成 `MATERIAL_ISSUE` 流水
- 销售发货：按成品批次扣减库存并生成 `SALES_OUTBOUND` 流水，更新订单发货状态
- 退货/售后：只记录状态和处理结论，不自动恢复可售库存
- 前端替换 4 个仓储页面和 3 个销售页面

测试结果：

| 测试 | 结果 |
|---|---|
| 原材料入库（批次 1） | 通过，入库 35 米（扣除历史领料 5 米） |
| 重复入库 | 400 拒绝 |
| 领料 10 米 | 通过，原材料库存 35 → 25 |
| 成品入库（批次 1） | 通过，成品库存 9 |
| 创建销售订单并发货 5 件 | 通过，成品库存 9 → 4 |
| 重复/超量发货 | 400 拒绝 |
| 新增售后并处理完成 | 通过，状态 COMPLETED |
| 库存流水 | 入库/领料/成品入库/销售出库 4 类流水完整 |

### 3.13 追溯与统计（2026-10-22）

- 正向追溯：原材料批次 → 采购/到货 → 质检 → 领料/工单 → 成品批次 → 发货 → 售后
- 反向追溯：成品批次 → 工单/成品质检 → 原材料批次及来料质检 → 发货/售后
- 统计：采购、待检、生产中工单、待入库、原材料/成品库存、销售、售后待处理
- 质量统计：批次状态分布、复核合格率
- 工作台改为读取真实统计数据，不再显示占位“—”
- 前端替换 3 个追溯/统计页面

测试结果：

| 测试 | 结果 |
|---|---|
| 正向追溯 `MB-20261022-001` | 返回采购、质检、工单、成品批次、发货、售后 |
| 反向追溯 `FB-20261022-001` | 返回工单、原材料批次、发货、售后 |
| 统计概览 | 采购 2、待检 1、生产中 1、原材料库存 25、成品库存 4、销售 1 |
| 质量统计 | 复核 2 条，合格率 50% |

### 3.14 生产流程企业化改造（2026-10-22）

修复内容：

1. **计划下达自动生成工单**：下达时可按数量拆分，默认全额；生成 `PENDING` 待生产工单。
2. **计划状态自动汇总**：工单开工/报工/质检/取消后，计划自动变为已下达/生产中/已完成；仍存在未生成数量时不会误判完成。
3. **报工完成自动转待质检**：累计完成数量达到计划数量时，工单自动转为 `PENDING_QC`。
4. **成品质检数量闭环**：累计送检小于完成数量时保持待质检；全部送检且无不合格才完成。
5. **返工/报废闭环**：返工、复检、报废处理后重新计算工单状态。
6. **待生产工单取消**：只有 `PENDING` 可取消，取消后计划状态回算，剩余数量可继续追加工单。
7. **状态轨迹**：新增 `production_status_log`，记录计划/工单每次状态变化、操作人和说明。
8. **权限细化**：新增下达计划、开始生产、生产报工、取消工单 4 个权限。

前端交互：

- 计划页：下达/追加工单弹窗、已生成/剩余数量、查看工单、状态轨迹。
- 工单页：待生产/生产中/待质检/返工中/已完成页签；进度条；已检/待检数量；按状态显示开始、报工、去质检、取消。
- 进度页：支持从工单页跳转并自动打开；报工完成提示转入待质检。
- 质检页：新增“待质检任务”页签；支持从工单页跳转直接质检；限制待送检数量。

测试结果：

| 测试 | 结果 |
|---|---|
| 计划 20，分两次下达 12 + 8 | 生成 2 张 `PENDING` 工单，计划 `RELEASED`，剩余 0 |
| 再次下达 | 400 拒绝 |
| 工单开始生产 | 工单/计划均进入 `IN_PROGRESS` |
| 报工 8/8 | 工单自动 `PENDING_QC` |
| 送检 4/8 全合格 | 工单保持 `PENDING_QC` |
| 再送检 4/4 全合格 | 工单 `COMPLETED` |
| 取消另一张未开工工单 | 计划回到 `IN_PROGRESS`，剩余 12，不误判完成 |
| 追加工单 12 并完成 | 计划最终 `COMPLETED`，已生成数量 20，剩余 0 |
| 状态轨迹 | 计划/工单均记录完整流转 |
| 权限 | 共 92 个权限，质检角色 45 个 |

### 3.15 成品批次半自动生成（2026-10-22）

采用“质检合格后生成待办，用户确认后生成批次”的方式，避免质检与批次职责混在一起。

- 工单新增 `batchedQuantity`、`pendingBatchQuantity` 计算字段
- 成品质检页新增“待生成批次”页签
- 质检提交后，如仍有合格数量未生成批次，自动提示并切换到待生成批次页签
- 生成批次弹窗支持：本次数量、生产日期、备注
- 后端校验本次数量不能超过剩余合格数量
- 一个工单可分多次生成成品批次
- 原材料使用量按本次批次数量占合格数量的比例分摊到 `finished_batch_material`
- `finished_batch` 新增 `remark` 字段

测试结果：

| 测试 | 结果 |
|---|---|
| 工单合格 8，生成 5 | 批次 `FB-...-002`，待生成 3 |
| 再生成 10 | 400，提示不能超过剩余 3 |
| 再生成 3 | 批次 `FB-...-003`，待生成 0 |
| 批次备注 | 正确保存 |
| 待生成批次字段 | 工单列表/详情返回正确 |

### 3.16 生产进度工序下拉（2026-10-22）

- 将自由文本“工序/说明”改为“当前工序”下拉选择：
  - 裁剪 CUTTING、缝制 SEWING、整烫 IRONING、包装 PACKING、其他 OTHER
- 进度登记时必选当前工序；进度百分比仍按累计完成数量自动计算
- 生产工单列表新增“当前工序”列，取最近一次进度记录的工序
- 工单详情和进度记录中的工序统一显示中文
- 历史自由文本记录仍按原值显示，不做数据迁移

验证：

| 测试 | 结果 |
|---|---|
| 工单列表返回 `currentProcess` | 通过，如 `CUTTING` |
| 进度记录工序显示 | 通过，代码映射为中文 |
| 前端构建 | 通过 |

### 3.17 领料前置与生产阶段展示（2026-10-22）

业务规则：

1. **未领料不能开工**：工单开始生产前必须至少存在一张领料单，否则后端返回“请先登记领料，再开始生产”。
2. **领料与工单关联**：
   - 工单列表显示“已领料/未领料”；
   - 未领料工单提供“去领料”入口，跳转到领料管理并自动选中该工单；
   - 领料管理支持按工单筛选，并显示“仅看当前工单”提示。
3. **生产阶段展示**：
   - 生产进度页新增“当前工序”列；
   - 工单列表“当前阶段”按状态显示：未开工、当前工序、完工待检、返工中、已完成、已取消；
   - 生产完成时，“当前工序”记录实际最后一道工序（通常为包装），工单状态自动变为“完工待检”。
4. **进度登记提示**：最后一批报工时选择最后一道实际工序，系统自动转待质检。

说明：当前系统没有 BOM/用料定额，因此只校验“至少领过料”，不校验领料数量是否覆盖理论用量。

测试结果：

| 测试 | 结果 |
|---|---|
| 未领料直接开工 | 400，提示先领料 |
| 登记领料后开工 | 200 |
| 领料按工单筛选 | 返回该工单 1 条记录 |
| 报工 5/5，工序包装 | 工单转 `PENDING_QC`，当前工序 `PACKING` |
| 工单列表领料状态/当前阶段 | 正确返回 |


### 3.18 单据生命周期增强（2026-10-23）

**背景**：原系统只支持创建与少量取消，单据一旦产生下游影响（领料、入库、发货、质检）就无法更正或回退。本次按“更正（未产生影响）/ 取消作废（无实物影响）/ 冲销反向（已产生影响）”三档模型补齐关键流程。

**已实现能力**

| 模块 | 能力 | 接口 | 关键规则 |
|---|---|---|---|
| 生产工单 | 编辑 | `PUT /api/work-orders/{id}` | 仅待生产且未领料；校验计划数量、产品/SKU、日期 |
| 生产报工 | 撤销 | `POST /api/work-orders/{id}/progress/{progressId}/void` | 仅最后一条有效报工、未开始成品质检；回退完成数量，待质检自动退回生产中 |
| 生产计划 | 变更/取消 | `PUT /api/production-plans/{id}/adjust`、`POST /api/production-plans/{id}/cancel` | 已下达/生产中可变更数量、结束日期、优先级（数量不得低于已生成工单）；取消需原因，仅草稿/已下达且无已开工工单 |
| 生产领料 | 退料 | `POST /api/material-issues/{id}/return` | 按明细退料，数量不超过可退；回补库存并生成 MATERIAL_RETURN 流水 |
| 库存 | 调整（盘点） | `POST /api/inventory/adjust` | 按批次调整可用数量，原因必填，生成 INVENTORY_ADJUST 流水 |
| 销售订单 | 编辑 | `PUT /api/sales-orders/{id}` | 仅待发货、无有效发货；明细整体替换 |
| 销售发货 | 撤销 | `POST /api/shipments/{id}/cancel` | 有售后记录禁止；回补成品库存、回算订单状态，生成 SALES_RETURN 流水 |
| 采购到货 | 撤销 | `POST /api/arrivals/{id}/cancel` | 仅批次仍为待检时允许；作废批次并回滚采购到货数量 |
| 售后 | 撤销 | `POST /api/after-sales/{id}/cancel` | 仅待处理/处理中；已撤销记录禁止再处理 |

**新增数据库迁移（按顺序执行）**

```bash
mysql -u root -p graduation_db < database/migrations/2026-10-23_progress-void.sql
mysql -u root -p graduation_db < database/migrations/2026-10-23_plan-cancel-reason.sql
mysql -u root -p graduation_db < database/migrations/2026-10-23_material-return.sql
mysql -u root -p graduation_db < database/migrations/2026-10-23_shipment-cancel.sql
mysql -u root -p graduation_db < database/migrations/2026-10-23_arrival-cancel.sql
mysql -u root -p graduation_db < database/migrations/2026-10-23_aftersales-cancel.sql
mysql -u root -p graduation_db < database/migrations/2026-10-23_inventory-adjust.sql
```

**轨迹记录补充**：状态轨迹服务新增 `event()`，用于“编辑工单、变更计划、撤销报工”等状态不变的业务事件，避免被同状态逻辑丢弃。

**新增权限**：`inventory:adjust`（库存调整），已分配给 ADMIN、WAREHOUSE_SALES。

**验证结果（2026-10-23）**

- 后端编译、前端构建通过；12 个主要列表接口返回 200。
- 14 个页面浏览器回归：登录后逐页访问工作台、生产、采购、仓储、销售、统计页面，控制台无错误，新增按钮/状态标签正常显示。
- 生命周期接口逐项验证：正常路径、缺失原因、重复撤销、超量退料、已完成/已质检禁用等异常场景均符合预期。
- 测试过程产生的测试数据：`WO-20261023-002`、`PP-20261023-002`、`MI-20261023-002/003`、`SO-20261023-001`、`SH-20261023-001`、`AS-20261023-001/002`、`PO-20261023-002`、`ARR-20261023-002`，以及若干库存调整/撤销流水。

**遗留事项**：撤销类操作暂时复用原操作权限，后续建议拆分独立权限码；售后退货仍不自动恢复库存（发货撤销会回补）。

### 3.19 生产计划变更与界面微调（2026-10-24）

- 生产计划新增“变更计划”：已下达/生产中可调整计划数量（不得低于已生成工单数量）、结束日期、优先级和备注；接口 `PUT /api/production-plans/{id}/adjust`，已完成/已取消计划只读。
- 状态轨迹服务新增 `event()`，修复“状态未变化”事件被丢弃的问题；工单编辑、报工撤销（生产中）、计划变更均改为写事件轨迹。
- 到货登记操作列调整为 105px，查看/撤销按钮使用横向容器与 8px 间距，修复按钮挤压；同步微调列宽，1440 下无横向滚动。
- 验证：计划数量 100→120→100 正常；低于已生成工单数量、已完成计划、数量为 0 均被拒绝；轨迹可看到变更事件；到货列表按钮同行显示、单号与日期单行；前端构建通过。

## 四、设计决策记录

### 权限系统
- 格式：`module:action`（如 `purchase:read`、`inspection:review`）
- 角色权限分配从模糊前缀匹配改为精确 code 列表（DataInitializer.java `assign` 方法）
- "工作台"不纳入权限配置（所有角色通用）
- 后端 @PreAuthorize + 前端 v-if 双重控制

### 业务编号
- 格式：`{前缀}-{日期8位}-{序号3位}`，如 `SUP-20261022-001`
- 后端自动生成，前端不输入
- 创建后不可修改

### 下拉标准化
- 所有分类字段使用 `frontend/src/utils/constants.js` 统一管理
- 原材料类别/颜色/单位、产品品类/款式/季节、SKU 颜色/尺码/单位 均标准化

### 设计风格
- 工业精准风：钢蓝主色 #3d5980，深蓝灰侧栏 #1b1f2d，微冷灰背景 #f2f3f6
- 1px 边框替代阴影，统一 4px 圆角
- PingFang SC 中文字体优先

## 五、数据库表清单（35 张）

| 表名 | 说明 | 阶段 |
|------|------|------|
| sys_user | 系统用户 | 阶段 1 |
| sys_role | 系统角色 | 阶段 1 |
| sys_permission | 权限定义 | 阶段 1 |
| sys_user_role | 用户角色关联 | 阶段 1 |
| sys_role_permission | 角色权限关联 | 阶段 1 |
| sys_operation_log | 操作日志 | 阶段 1 |
| supplier | 供应商 | 阶段 2 |
| material | 原材料主数据 | 阶段 2 |
| product | 服装产品 | 阶段 2 |
| product_sku | 产品 SKU | 阶段 2 |
| warehouse | 仓库 | 阶段 2 |
| purchase_order | 采购订单 | 阶段 3 |
| purchase_order_item | 采购订单明细 | 阶段 3 |
| arrival_record | 到货登记 | 阶段 3 |
| material_batch | 原材料批次 | 阶段 3 |
| inspection_image | 布料检测图片 | 阶段 3 |
| vision_detection_result | 机器视觉检测结果 | 阶段 3 |
| inspection_record | 人工质检复核记录 | 阶段 3 |
| production_plan | 生产计划 | 阶段 4 |
| work_order | 生产工单 | 阶段 4 |
| material_issue | 领料单 | 阶段 4 |
| material_issue_item | 领料明细 | 阶段 4 |
| production_progress | 生产进度 | 阶段 4 |
| finished_inspection | 成品质检 | 阶段 4 |
| quality_disposition | 不合格品处理 | 阶段 4 |
| finished_batch | 成品批次 | 阶段 4 |
| finished_batch_material | 成品批次与原材料批次关联 | 阶段 4 |
| production_status_log | 生产计划/工单状态流转日志 | 阶段 4 |
| inventory | 库存余额 | 阶段 5 |
| inventory_transaction | 库存流水 | 阶段 5 |
| sales_order | 销售订单 | 阶段 5 |
| sales_order_item | 销售订单明细 | 阶段 5 |
| shipment | 发货单 | 阶段 5 |
| shipment_item | 发货明细 | 阶段 5 |
| after_sales_record | 售后记录 | 阶段 5 |

## 六、API 接口清单（89 个）

### 认证
- POST /api/auth/login — 登录
- POST /api/auth/logout — 登出
- GET /api/auth/me — 当前用户信息（含角色/权限/菜单树）
- PUT /api/auth/password — 修改本人密码（校验当前密码）

### 用户管理
- GET/POST /api/users — 列表/新增
- PUT /api/users/{id} — 编辑
- PUT /api/users/{id}/disable — 禁用
- PUT /api/users/{id}/enable — 启用
- PUT /api/users/{id}/reset-password — 重置密码
- GET /api/users/{id}/role-ids — 获取角色ID

### 角色管理
- GET /api/roles — 列表
- GET /api/roles/{id}/permissions — 已有权限
- PUT /api/roles/{id}/permissions — 分配权限
- GET /api/permissions — 所有权限

### 操作日志
- GET /api/operation-logs — 分页查询

### 基础档案
- GET/POST /api/suppliers, PUT /{id}, PUT /{id}/toggle-status
- GET/POST /api/materials, PUT /{id}, PUT /{id}/toggle-status
- GET/POST /api/products, PUT /{id}, PUT /{id}/toggle-status
- GET/POST /api/skus, PUT /{id}, PUT /{id}/toggle-status
- GET/POST /api/warehouses, PUT /{id}, PUT /{id}/toggle-status

### 采购管理
- GET/POST /api/purchase-orders — 采购订单列表/新增
- GET/PUT /api/purchase-orders/{id} — 详情/编辑（仅草稿）
- POST /api/purchase-orders/{id}/submit — 提交订单
- POST /api/purchase-orders/{id}/cancel — 取消订单
- POST /api/purchase-orders/{id}/arrivals — 登记到货并生成批次
- GET /api/arrivals — 到货记录列表
- GET /api/material-batches — 原材料批次列表
- GET /api/material-batches/{id} — 批次详情

### 来料质检
- POST /api/material-batches/{id}/inspection-images — 上传布料图片
- DELETE /api/material-batches/{id}/inspection-images/{imageId} — 删除未被引用的图片
- POST /api/material-batches/{id}/detect — 调用视觉服务检测
- GET /api/material-batches/{id}/inspection — 批次质检详情（图片/检测/复核记录）
- POST /api/material-batches/{id}/review — 人工质检复核
- GET /api/inspection-records — 质检记录分页查询（只读）

### 生产与成品质检
- GET/POST /api/production-plans, PUT /{id}
- POST /api/production-plans/{id}/release — 下达/追加工单（可指定数量）
- POST /api/production-plans/{id}/cancel
- GET /api/production-plans/{id}/status-logs — 计划状态轨迹
- GET/POST /api/work-orders, GET /{id}, POST /{id}/start
- POST /api/work-orders/{id}/cancel — 取消待生产工单
- GET /api/work-orders/{id}/status-logs — 工单状态轨迹
- POST /api/work-orders/{id}/material-issues, GET /api/material-issues
- POST /api/work-orders/{id}/progress
- POST /api/work-orders/{id}/finished-inspections, GET /api/finished-inspections
- POST /api/quality-dispositions
- POST /api/work-orders/{id}/finished-batches, GET /api/finished-batches

### 库存
- GET /api/inventory, GET /api/inventory/transactions
- POST /api/inventory/material-inbound, POST /api/inventory/finished-inbound

### 销售与售后
- GET/POST /api/sales-orders, GET /api/sales-orders/{id}, POST /api/sales-orders/{id}/cancel
- POST /api/sales-orders/{id}/shipments, GET /api/shipments
- GET/POST /api/after-sales, POST /api/after-sales/{id}/process

### 追溯与统计
- GET /api/traceability/material-batches/{batchNo}
- GET /api/traceability/finished-batches/{batchNo}
- GET /api/statistics/overview, GET /api/statistics/quality

### 单据生命周期接口（2026-10-23）

| 方法 | 路径 | 说明 |
|---|---|---|
| PUT | `/api/work-orders/{id}` | 编辑待生产工单 |
| PUT | `/api/production-plans/{id}/adjust` | 变更已下达/生产中计划 |
| POST | `/api/work-orders/{id}/progress/{progressId}/void` | 撤销最后一条报工 |
| POST | `/api/production-plans/{id}/cancel` | 取消计划（需原因） |
| POST | `/api/material-issues/{id}/return` | 生产退料 |
| POST | `/api/inventory/adjust` | 库存调整 |
| PUT | `/api/sales-orders/{id}` | 编辑待发货销售订单 |
| POST | `/api/shipments/{id}/cancel` | 撤销发货 |
| POST | `/api/arrivals/{id}/cancel` | 撤销到货 |
| POST | `/api/after-sales/{id}/cancel` | 撤销售后 |

## 七、下一步开发计划：系统测试、部署与 YOLO 接入

### 功能范围
1. 前后端页面人工验收，修复交互问题
2. 补充核心成功路径、失败路径、越权访问和库存边界测试
3. 整理演示数据、测试账号和操作说明
4. 完善 README、数据库脚本和部署说明
5. 接入真实 YOLO 模型权重，替换 `vision-service/app/main.py` 中的推理 TODO
6. 安装视觉服务完整依赖（opencv、numpy、Pillow 等）并验证真实检测结果

### 重点测试场景
- 未登录、越权访问返回 401/403
- 采购到货不能超收；不合格批次不能入库/领料
- 库存不足时领料/发货失败，库存和流水不产生部分更新
- 成品未质检合格不能生成可售库存
- 退货未验收不自动恢复库存
- 追溯能展示完整链路和所有关联原材料批次
- YOLO 服务不可用、模型未配置、图片损坏时的提示

### 实现顺序
1. 逐页人工验收并修复
2. 补充自动化/接口回归测试
3. 准备演示数据与截图
4. 完善文档与部署说明
5. 接入模型权重并验证真实推理

### 启动命令
```bash
# 后端（JWT_SECRET 必填，至少 32 个字符）
cd backend && set DB_PASSWORD=你的数据库密码 && set JWT_SECRET=你的随机密钥 && mvn spring-boot:run   # Windows CMD
# Git Bash / macOS / Linux：
# DB_PASSWORD=你的数据库密码 JWT_SECRET=$(openssl rand -base64 32) mvn spring-boot:run

# 前端
cd frontend && npm run dev

# 视觉服务（无模型权重时返回 model_not_configured）
cd vision-service && venv/Scripts/python -m uvicorn app.main:app --port 8000
```

---

## 八、已知问题与风险

| 编号 | 问题 | 优先级 | 状态 |
|------|------|--------|------|
| 1 | 历史操作日志中存在明文密码（修复前产生） | 高 | 待用户确认是否清理 |
| 2 | 操作日志 `user_id` 仍为 NULL（principal 为用户名，无法直接解析为 ID） | 低 | 未修复 |
| 3 | 路由守卫只校验登录状态，尚未做菜单/按钮级路由权限校验 | 中 | 未修复 |
| 4 | 工作台快捷入口未按权限过滤 | 低 | 未修复 |
| 6 | 视觉服务无模型权重，检测返回 `model_not_configured` | 中 | ✅ 已解决：模型已训练并部署到 `vision-service/models/fabric-defect.pt` |
| 7 | 自动编号采用“计数+1”，并发或逻辑删除后存在撞号风险 | 低 | 未修复 |
| 8 | 后端无自动化测试（`src/test` 为空） | 中 | 未开始 |
| 9 | 开发演示账号仍使用初始密码（admin/admin123 等） | 中 | 部署前需修改或移除 |
| 10 | 退出登录、重置密码后旧 JWT 仍然有效（无状态令牌，未实现吊销） | 中 | 未修复 |
| 11 | `/uploads/**` 图片地址免登录访问，仅适合内网/演示环境 | 中 | 未修复 |
| 12 | 上传图片仅保存在本地目录，未做容量清理或对象存储 | 低 | 未处理 |
| 13 | 追溯页面使用表格展示，未做时间线/图形化链路 | 低 | 可后续优化 |
| 14 | 库存已支持盘点调整；调拨、多仓拆分未实现 | 中 | 部分完成 |
| 15 | 售后退货只记录状态，不自动恢复库存；发货撤销会回补成品库存 | — | 设计如此 |
| 16 | 编号仍为“计数+1”，并发下依赖唯一约束兜底 | 低 | 未修复 |
| 17 | 前端页面未逐页人工验收 | 中 | 已做 14 个页面自动回归，仍需人工验收 |

| 18 | 撤销/变更类操作复用原权限码（如报工撤销用 report、退料用 issue-material），未拆分独立权限 | 中 | 待拆分 |
| 19 | 生产中计划/工单的“终止”未实现，目前只能取消未开工单据 | 高 | 未实现 |
| 20 | 入库/出库流水不支持按单冲销，暂用库存调整、退料、发货撤销替代 | 中 | 设计限制 |
| 21 | 到货撤销仅限未检验批次，未提供退货/让步接收流程 | 中 | 未实现 |
| 22 | 计划变更只能上调数量，不支持计划拆分/合并 | 低 | 设计限制 |
| 23 | 报工撤销仅支持最后一条且未质检，已质检报工不可撤回 | 低 | 设计限制 |
| 24 | 销售订单编辑采用整单替换明细；已有撤销发货历史时仍允许编辑 | 低 | 设计限制 |
| 25 | 数据库中保留多批测试数据（工单/计划/领料/发货/售后/调整流水），演示前需决定保留或清理 | 低 | 待确认 |
| 26 | 本机 GPU 推理触发 cuBLASLt `Illegal instruction`，视觉服务默认使用 CPU | 中 | 已规避：训练用 GPU，推理 CPU；其他机器可设 `DEVICE=0` |
| 27 | 重装/升级 Ultralytics 会覆盖 DFL matmul 补丁 | 中 | 需重新执行 `scripts/patch_dfl_matmul.py` |

## 九、Claude Code 交接说明

- **当前项目能否运行：** 可以。后端和前端均可正常启动
- **当前所在分支：** feature/lifecycle-and-ui
- **是否存在未提交修改：** 是（AI 布料瑕疵检测模块、标注图展示、文档与忽略规则）
- **最近一次测试结果：** 2026-11-25 完成 AI 检测模块：后端编译、前端构建通过；模型训练 100 epochs，测试集 mAP50 0.864 / mAP50-95 0.564；批次 4 完成"上传图片 → 检测 SUCCESS → 批次转 PENDING_REVIEW → 标注图可访问"的接口联调；损坏图片返回 400，无模型权重时返回 `model_not_configured`。2026-11-26 完成 P0-1 权限与菜单修复：后端编译、前端构建通过，四个角色菜单无孤儿节点，仓管员领料读/写权限接口验证通过；完成 P0-4 质检记录证据修正：前端构建通过，记录 2/4 的检测与图片关联接口数据核对通过；完成 P0-3 检测失败状态恢复：视觉服务关闭时批次恢复原状态，重启后检测成功，未配置模型行为不变；完成 P0-2 流程“下一步”入口：13 个页面/目标页 query 已接入，前端构建通过，浏览器逐项点击待验收；完成 P0-5 编号生成：到货号/原材料批次号改用 `sys_sequence`，顺序、撤销和 10 并发测试通过；完成 P0-6 工作台待办：快捷入口按权限过滤，6 类待办接口与列表筛选数量核对通过；完成 P1-1 售后闭环：退货 2 件验收后库存 +2 且写 `SALES_RETURN_IN` 流水，报废写 `QUARANTINE` 流水，超退/撤销发货单/状态回退均被拒绝；完成 P1-2 来料不合格处置：退货/让步接收/非法值拒绝均验证通过，让步接收入库成功且追溯可见；完成 P1-3 返工/复检闭环：首次送检上限与复检分离，复检 10 件后工单完成；多条质检一条全报废不会误完成整单；完成 P1-4 工单终止/短产与取消退料：95/100 终止后作废 5，50 米领料自动退回，计划取消净领料拦截与级联取消验证通过；完成 P1-5 追溯增强：新增订单/发货单/售后单追溯接口，追溯页补齐到货、领料、生产进度和节点跳转；完成 P1-6 状态与统计统一：销售订单可确认完成，批次质量状态独立于流转状态，合格率改为按批次最新复核结论计算并支持日期筛选；完成 Playwright 浏览器验收：只读 161 项 + 写操作主链路 34 项 + 下一步按钮 22 项全部通过，0 页面错误；完成生产退料 UI：7 项通过，退料 1 米库存回补，已完成工单隐藏退料按钮且后端拒绝退料；完成 P2-2 数据模型约束：4 个复合唯一键、29 个外键、17 个数量 CHECK，迁移应用后只读回归 126 项与领料/退料写冒烟均通过；完成 P2-1 锁与幂等：并发发货/撤销/退料均只有一个请求成功，库存流水幂等键无重复；完成 P2-4 检测框明细表：历史 14 条 JSON 回填，新检测写入明细，统计改按明细聚合，126 项回归通过；完成 P2-4 部分审计字段：成品质检/成品批次创建人、发货/售后撤销人时间、操作日志对象类型/ID；修复售后可退数量按批次全局汇总的问题；补齐采购/销售/到货/计划/工单撤销与终止审计字段；完成 P2-7 全量单号序列：10 个并发采购订单号唯一，生产/销售/售后链路单号均按序列生成；完成 P2-8 订单取消原因：后端必填校验、前端弹窗录入，取消原因正确落库；完成 P2-3 单位一致性：采购明细单位强制继承原材料主数据；完成库存对账：按 inventory 余额修复批次缓存和成品状态；完成整批移库：原材料/成品可跨仓完整转移并写转出/转入流水，页面移库往返通过，126 项回归通过
- **下次开始前必须阅读：**
  1. `CLAUDE.md`
  2. `docs/SYSTEM_DESIGN.md` 第 5 节（采购与来料质检）
  3. `docs/DEVELOPMENT_LOG.md`（本文）
  4. `docs/AI_DETECTION.md`（AI 检测数据集、环境、训练与联调记录）
  5. `docs/FIX_PLAN.md`（2026-11-25 全链路审查后的整改计划，按 P0/P1/P2 排序）
  6. 现有 `pom.xml`、已创建的实体类和服务

---

## 十、2026-11-25 AI 布料瑕疵检测进展

详见 `docs/AI_DETECTION.md`，本节只做摘要。

### 数据集

- 选用 Roboflow `fabricDD v2`（YOLOv8 格式），经 Kaggle `afiahafiah/7-defect-dataset` 下载。
- 2792 张图片：train 1950 / valid 562 / test 280；7 个类别；训练集共 2709 个标注框。
- 本地路径：`datasets/7-defect/fabricdd/`，已加入 `.gitignore`，不提交 Git。
- 原始 `data.yaml` 路径不适用，新增 `data.local.yaml`。
- TILDA 因只有文字描述、没有边界框而放弃；ZJU-Leaper 因只有单一 `defect` 类别，仅作备选。

### 环境

- Python 3.14.8、PyTorch 2.9.1+cu126、torchvision 0.24.1+cu126、Ultralytics 8.4.218、NumPy 2.5.5、OpenCV 5.1.0.95。
- GPU：RTX 4060 Laptop 8GB，驱动 621.01。
- 问题记录：
  - PyPI 大文件下载挂起，改为 curl 下载 wheel + 清华镜像安装依赖。
  - 本机 cuBLASLt 执行矩阵乘法触发 `Illegal instruction`，多个 CUDA 版本均复现；已定位到 YOLO DFL 解码中的 matmul，
    通过 `scripts/patch_dfl_matmul.py` 改写为等价逐元素乘加绕开，GPU 训练恢复。
  - 1 epoch 冒烟训练通过，正式训练已完成 100 epochs，最优权重已部署为 `models/fabric-defect.pt`。
- 验证集（部署的 `best.pt`）：P 0.784、R 0.802、mAP50 0.833、mAP50-95 0.539；测试集：P 0.826、R 0.851、mAP50 0.864、mAP50-95 0.564（每类指标见 `docs/AI_DETECTION.md`）。
- 本机 GPU 推理仍会触发 cuBLASLt 崩溃，视觉服务默认使用 CPU；实测单张约 72–2294ms，多数约 70–110ms。

### 代码改动

- `vision-service/app/main.py`：实现真实 YOLO 推理、模型状态检查、图片解码校验、标注图生成与 base64 回传。
- `VisionDetectionResultVO`：新增 `annotatedImageUrl`。
- `InspectionServiceImpl`：解码并保存标注图到 `backend/uploads/inspection/annotated/{batchId}/`。
- `InspectionUpload.vue`、`InspectionReview.vue`：展示标注图。
- `InspectionRecordList.vue`：列表新增检测图缩略图，详情按记录的 `detectionId` 展示标注图。
- `InspectionRecordQueryVO` / `listRecords`：返回 `annotatedImageUrl`、`imageUrl`、`detectionStatus`、`detectionCount`。
- `.gitignore`：排除 `datasets/`、`runs/`、预训练权重和结果图。

### 验证状态

- 后端编译通过，前端构建通过。
- 模型训练、测试集评估与端到端联调均已完成；剩余为浏览器页面人工验收与正式复核结论。

---

## 十一、2026-11-26 P0-1 权限与菜单修复

对应 `docs/FIX_PLAN.md` 的 P0-1。

### 修改内容

- 补齐采购员、质检员、仓管员的父菜单权限，修复角色只勾选子菜单时菜单树丢失整组的问题。
- 菜单树构建时沿 `parent_id` 自动补齐祖先，避免历史配置缺父项导致菜单消失。
- 角色权限保存时前后端都自动补齐祖先权限；权限抽屉增加模块级勾选/半选状态。
- 修复授权抽屉保存时误删“工作台”权限的问题。
- 仓管员增加“生产管理/领料管理”菜单及 `production:issue-material`、`production:order:read` 权限。
- 领料/退料接口权限改为 `production:issue-material` 或 `inventory:issue-material` 任一即可。
- 路由增加 `meta.permission` 校验（含工作台在内的全部业务路由），新增 `/403` 页面；直接输入无权限 URL 会跳转 403。

### 涉及文件

- `backend/src/main/java/org/example/graduation/config/DataInitializer.java`
- `backend/src/main/java/org/example/graduation/service/impl/AuthServiceImpl.java`
- `backend/src/main/java/org/example/graduation/service/impl/SysRoleServiceImpl.java`
- `backend/src/main/java/org/example/graduation/controller/WorkOrderController.java`
- `frontend/src/router/index.js`
- `frontend/src/views/system/RoleManage.vue`
- `frontend/src/views/error/ForbiddenView.vue`（新增）
- `database/migrations/2026-11-26_role-menu-fix.sql`（新增）

### 数据库与接口变更

- 新增迁移脚本 `2026-11-26_role-menu-fix.sql`，只补 `sys_role_permission` 数据，不修改表结构。
- 迁移后权限数量：ADMIN 93、PURCHASER 25、PRODUCTION_QC 48、WAREHOUSE_SALES 46。
- 接口路径和请求/响应结构未变；领料/退料接口的权限表达式放宽为两种权限任一。

### 实际执行的测试

| 测试 | 结果 |
|---|---|
| `mvn -DskipTests compile` | 通过 |
| `npm run build` | 通过 |
| 执行权限迁移脚本 | 通过 |
| 四角色 `/api/auth/me` 菜单树 | 通过，无孤儿菜单 |
| 仓管员 `GET /api/work-orders`、`GET /api/material-issues` | 200 |
| 仓管员领料/退料空请求 | 400（已通过权限，参数校验拦截） |
| 采购员 `GET /api/work-orders`、`GET /api/material-issues` | 403 |
| 后端保存权限时自动补父项 | 通过（提交缺少 `basic` 的权限集合后自动补回，集合与保存前一致） |
| 菜单树自动补父项 | 通过（删除采购员 `basic` 后 `/api/auth/me` 仍返回基础档案分组，随后已恢复） |

### 遗留问题

1. **浏览器人工验收未执行**：需用四个账号分别确认侧边栏菜单分组、无权限 URL 跳转 `/403`、仓管员“领料管理”页面展示。
2. **真实领料/退料业务未执行**：本次只验证了权限放行，没有实际创建领料单、退料单和库存流水；验收时需用真实工单/批次各做一次并核对库存余额与流水方向。
3. **后端自动化测试仍为空**：`backend/src/test` 尚未建立，当前回归依赖编译、启动、接口实测和人工验收。
4. **迁移只在当前本地库执行**：其他环境需执行 `database/migrations/2026-11-26_role-menu-fix.sql`，脚本可重复执行。
5. **本次修改未提交 Git**：当前分支 `feature/lifecycle-and-ui` 同时包含 AI 检测改动与 P0-1 改动，提交前需按功能拆分，避免混合提交。
6. **管理员权限比例为 100%**：授权抽屉不展示“工作台”，但保存时会保留该权限；权限总数按 93 计算，避免出现 101% 的显示问题。

### 建议下一步

按 `docs/FIX_PLAN.md` 的顺序继续（P0-4 见第十二节，P0-3 见第十四节，P0-2 见第十五节）：

1. **浏览器逐项验收**：按 P0-2 文档链路从采购订单开始逐项点击，确认自动带出上一步单据；同时完成 P0-1/P0-4 的人工验收项。
2. P0-5、P0-6 已完成（见第十七、十八节）；P1-1～P1-6 已完成（见第十九至二十四节）；下一步重点转向浏览器验收、系统测试、部署文档和论文材料。
3. 每完成一项单独编译、构建、验证并记录到本文档；全部完成后再统一整理提交。

---

## 十二、2026-11-26 P0-4 质检记录证据修正

对应 `docs/FIX_PLAN.md` 的 P0-4。

### 修改内容

- `machineDetection` 不再回退到 `detections[0]`；仅在 `record.detectionId` 存在且能匹配时展示对应检测。
- `machineDetection` 为 `null`（`detectionId` 为空或匹配不到）时，按 FIX_PLAN 要求统一显示：
  “该记录未关联机器视觉检测，复核结论由人工给出。”
- “检测图片”区域改为按 `record.imageId` 过滤；没有关联图片时显示“该记录未关联检测图片”。
- 列表“检测图”列继续使用后端按 `record.detectionId` 返回的 `annotatedImageUrl`，与详情保持一致。

### 涉及文件

- `frontend/src/views/inspection/InspectionRecordList.vue`

### 数据库与接口变更

- 无数据库变更。
- 无接口路径或结构变更；仅调整前端对已有字段 `detectionId`、`imageId` 的使用方式。

### 实际执行的测试

| 测试 | 结果 |
|---|---|
| `npm run build` | 通过 |
| `GET /api/inspection-records` 记录 2 | `detectionId=null`、`imageId=null`、`annotatedImageUrl=null` |
| `GET /api/inspection-records` 记录 4 | `detectionId=8`、`imageId=8`、`annotatedImageUrl` 非空 |
| `GET /api/material-batches/2/inspection` | 批次 2 存在检测 3、图片 2；记录 2 因 `detectionId=null` 不再展示它们 |
| `GET /api/material-batches/4/inspection` | 检测 `[8,7,6]`、图片 `[8,7]`；记录 4 精确匹配检测 8 和图片 8 |

### 未执行/遗留

- 浏览器内打开记录 2 和记录 4 的详情抽屉进行视觉确认尚未执行。
- 后端自动化测试仍为空，本次为构建 + 真实接口数据核对。

---

## 十三、P0-1 / P0-4 对照 FIX_PLAN 复核（2026-11-26）

复核方式：逐条对照 `docs/FIX_PLAN.md` 的“问题 / 修改方案 / 涉及文件 / 验收”，检查代码、迁移脚本和实际接口数据。

### P0-1

| 文档要求 | 实施情况 | 结论 |
|---|---|---|
| 采购员补 `basic`；质检员补 `basic`、`procurement`、`warehouse`；仓管员补 `basic`、`procurement`、`production`、`production:issue`、`production:issue-material` | `DataInitializer` 和迁移脚本均已补齐；另外按 B 项给仓管员补 `production:order:read` 以访问领料列表/工单接口 | 符合，含 B 项必要补充 |
| 领料/退料接口改为 `hasAnyAuthority('production:issue-material','inventory:issue-material')` | `WorkOrderController` 两个接口均已修改 | 符合 |
| 仓管员能看到并操作领料管理 | 已授予 `production`、`production:issue`、`production:issue-material`、`production:order:read`；`/api/auth/me` 菜单含“领料管理”，接口读权限 200 | 符合 |
| 菜单树自动补祖先 | `AuthServiceImpl.buildMenuTree` 沿 `parent_id` 补齐；已用“删除 basic 后仍返回基础档案分组”验证 | 符合 |
| 授权页子项联动父项、取消父项清空后代 | 模块级勾选/半选；保存时前端自动补祖先；取消模块勾选清空全部子项 | 符合 |
| 后端保存时校验或自动补全 | `SysRoleServiceImpl.assignPermissions` 自动补齐祖先；已验证提交缺少 `basic` 时自动补回 | 符合 |
| 每个业务路由加 `meta.permission` | 全部业务路由（含工作台）已加；`/403` 除外 | 符合 |
| 守卫在 `ensureUserInfo()` 后判断并跳 `/403` | 已实现，新增 `ForbiddenView.vue` 和 `/403` | 符合；浏览器待验收 |
| 迁移 SQL 可重复执行、不删已有权限 | `INSERT IGNORE`，已在本地库执行 | 符合 |

**P0-1 验收状态**

- 已通过：编译、构建、迁移、四角色菜单无孤儿、仓管领料接口读权限、后端补父项、菜单树补父项。
- 待人工：浏览器菜单/403、真实领料退料及库存流水。

### P0-4

| 文档要求 | 实施情况 | 结论 |
|---|---|---|
| `machineDetection` 不再回退到 `detections[0]` | 已删除回退，仅在 `detectionId` 匹配时返回 | 符合 |
| `machineDetection` 为 `null` 时显示指定文案 | 已统一为“该记录未关联机器视觉检测，复核结论由人工给出。” | 符合（复核时已修正此前多余的分支文案） |
| 检测图片按 `record.imageId` 过滤，无图时提示 | `recordImages` 精确过滤；提示“该记录未关联检测图片” | 符合 |
| 列表“检测图”列与详情一致 | 列表使用后端按 `detectionId` 返回的 `annotatedImageUrl`；记录 2 为空、记录 4 非空 | 符合 |
| 验收 1/2/3 | 记录 4 精确匹配检测 8/图片 8；批次 2 有检测 3/图片 2 但记录 2 不再展示；列表与详情的 `annotatedImageUrl` 一致 | 代码与接口数据符合；浏览器视觉待验收 |

### 复核发现并已修正的偏差

1. P0-4 原实现对“`detectionId` 有值但匹配不到”使用了另一套提示，不符合文档“`machineDetection` 为 `null` 时显示指定文案”的要求，已改回文档文案。
2. 路由 `meta.permission` 原未覆盖工作台，已补 `permission: 'dashboard'`，确保“每个业务路由”均有权限声明。

### 仍需人工验收

- P0-1：浏览器内四角色菜单展示、无权限 URL 跳 `/403`、仓管员实际创建领料/退料并核对库存流水。
- P0-4：浏览器打开记录 2 和记录 4 的详情抽屉确认展示。
- 后端自动化测试仍为空。

---

## 十四、2026-11-26 P0-3 检测失败状态恢复

对应 `docs/FIX_PLAN.md` 的 P0-3。

### 修改内容

- 在设置 `INSPECTING` 前记录 `previousStatus`。
- 新增 `restoreBatchStatus()` / `resolveRestoredStatus()`，失败后恢复规则严格按文档：
  - `PENDING_REVIEW` → `PENDING_REVIEW`
  - `ON_HOLD` → `ON_HOLD`
  - `PENDING_INSPECTION` / `INSPECTING` → `PENDING_INSPECTION`
  - 其他 → 原状态
- 在以下分支恢复批次状态：
  - `response == null`
  - `normalizeDetectionStatus` 返回 `FAILED`
  - `catch (Exception e)`（视觉服务不可用）
- 失败记录仍写入 `vision_detection_result`，供审计和页面提示。
- 未修改前端；检测结果区域已有失败提示。

### 涉及文件

- `backend/src/main/java/org/example/graduation/service/impl/InspectionServiceImpl.java`

### 数据库与接口变更

- 无表结构变更。
- 无接口路径或响应结构变更。
- 行为变化：检测失败/异常时批次不再卡在 `INSPECTING`，而是恢复原状态。

### 实际执行的测试

测试对象：批次 4（`MB-20261022-004`）、图片 8；测试后批次状态已恢复为 `UNQUALIFIED`。

| 测试 | 结果 |
|---|---|
| `mvn -DskipTests compile` | 通过 |
| 视觉服务关闭 + 原状态 `PENDING_INSPECTION` | 返回 `SERVICE_UNAVAILABLE`；批次恢复 `PENDING_INSPECTION`；失败记录 id 13 已写入 |
| 视觉服务关闭 + 原状态 `PENDING_REVIEW` | 返回 `SERVICE_UNAVAILABLE`；批次保持 `PENDING_REVIEW`；失败记录 id 14 已写入 |
| 重启视觉服务后再次检测 | 返回 `SUCCESS`，3 个检测框，批次转 `PENDING_REVIEW`，检测记录 id 15 |
| 无模型权重（`MODEL_PATH=models/__missing__.pt`） | 返回 `MODEL_NOT_CONFIGURED`，批次转 `PENDING_REVIEW`，检测记录 id 16 |
| 测试后批次状态恢复 | 已恢复为 `UNQUALIFIED` |

### 遗留

- 测试产生的检测记录 13–16 保留在 `vision_detection_result`，未删除。
- 本次为接口级验证，未做浏览器回归；前端已有失败提示，未改动。
- 后端自动化测试仍为空。

---

## 十五、2026-11-26 P0-2 流程“下一步”入口

对应 `docs/FIX_PLAN.md` 的 P0-2。

### 修改内容

- 原材料批次列表：`PENDING_INSPECTION` → 去检测；`PENDING_REVIEW` → 去复核；`QUALIFIED` → 去入库。
- 采购订单列表和详情：`SUBMITTED` / `PARTIAL_RECEIVED` → 去登记到货。
- 到货登记成功：按权限提示去检测，使用接口返回的 `batchId`。
- 质检复核合格：按权限提示去入库。
- 成品批次生成：按权限提示去成品入库，使用新批次 `id`。
- 销售订单：`PENDING_SHIPMENT` / `PARTIAL_SHIPPED` → 去发货。
- 发货单：`SHIPPED` → 去售后 / 去追溯；追溯使用发货明细第一个成品批次号。
- 工单已领料未完工：增加“追加领料”。
- 目标页读取 query 并自动打开/筛选：
  - `/procurement/arrivals?orderId=`
  - `/warehouse/inbound?batchId=&type=material|finished`（兼容仅 `batchId` 的旧入口）
  - `/sales/shipments?orderId=`
  - `/sales/aftersales?shipmentId=`
  - `/traceability/reverse?batchNo=`
  - `/production/issues?workOrderId=`（原有能力）
  - `/inspection/detect?batchId=`、`/inspection/review?batchId=`（原有能力）
- 记录不存在、参数无效或状态已变化时给出明确提示。
- 所有下一步按钮均按权限隐藏；未修改后端接口。

### 涉及文件

- `frontend/src/views/procurement/MaterialBatchList.vue`
- `frontend/src/views/procurement/PurchaseOrderList.vue`
- `frontend/src/views/procurement/ArrivalManage.vue`
- `frontend/src/views/warehouse/InboundManage.vue`
- `frontend/src/views/inspection/InspectionReview.vue`
- `frontend/src/views/inspection/InspectionUpload.vue`
- `frontend/src/views/production/FinishedInspection.vue`
- `frontend/src/views/production/MaterialIssue.vue`
- `frontend/src/views/production/WorkOrderList.vue`
- `frontend/src/views/sales/SalesOrderList.vue`
- `frontend/src/views/sales/ShipmentManage.vue`
- `frontend/src/views/sales/AfterSalesManage.vue`
- `frontend/src/views/traceability/ReverseTrace.vue`

### 数据库与接口变更

- 无数据库变更。
- 无后端接口路径或响应结构变更；仅使用已有接口返回的 `batchId`、`shipmentId`、`items[].batchNo` 等字段。

### 实际执行的测试

| 测试 | 结果 |
|---|---|
| `npm run build` | 通过 |
| query 映射静态核对 | 13 个页面/目标页均已按 P0-2 表格接入 |
| 入库批次类型区分 | 原材料入口传 `type=material`，成品入口传 `type=finished`；仅传 `batchId` 时保留兼容回退 |
| 状态数据覆盖检查 | `material_batch`：待检 2、待复核 3、已入库 2、不合格 2；`purchase_order`：已取消 1、已完成 6；`sales_order`：待发货 1、已发货 1；`shipment`：已发货 1、已撤销 1；`finished_batch`：可售 4、待入库 2 |
| 浏览器逐项点击 | **未执行** |

### 遗留

- 当前演示数据缺少 `SUBMITTED` / `PARTIAL_RECEIVED` 采购订单和 `QUALIFIED` 原材料批次，
  “去登记到货/去入库”需在验收时先推进单据状态。
- 浏览器逐项点击验收未执行；P0-1、P0-4 的人工验收项仍待完成。
- 本次修改未提交 Git。

---

## 十六、当前遗留问题与建议（2026-11-26 汇总）

### 遗留问题

1. **P0-2 浏览器逐项点击未验收**：`FIX_PLAN.md` 中 P0-2 保持未勾选，需用 `admin` 账号按文档链路走一遍。
2. **P0-1 人工验收未完成**：四角色菜单展示、无权限 URL 跳 `/403`、仓管员真实创建领料/退料并核对库存流水。
3. **P0-4 浏览器视觉验收未完成**：打开记录 2（无检测关联）和记录 4（`detectionId=8`）的详情抽屉确认展示。
4. **后端自动化测试仍为空**：`backend/src/test` 未建立，当前回归依赖编译、启动、接口实测和人工验收。
5. **测试数据**：P0-3 测试产生的检测记录 13–16 保留在 `vision_detection_result`；批次 4 已恢复 `UNQUALIFIED`。
6. **演示数据缺口**：当前没有 `SUBMITTED` / `PARTIAL_RECEIVED` 采购订单，也没有 `QUALIFIED` 原材料批次，验收“去登记到货/去入库”前需先推进单据状态。
7. **多批次发货追溯限制**：发货单“去追溯”目前只取发货明细第一个成品批次号。
8. **未提交 Git**：当前分支 `feature/lifecycle-and-ui` 同时包含 AI 检测和 P0 系列改动，提交前需按功能拆分。
9. **迁移脚本只在当前本地库执行**：`2026-11-26_role-menu-fix.sql` 等脚本在其他环境需手动执行。

### 建议

1. 先用 `admin/admin123` 按 P0-2 验收链路逐项点击：采购订单 → 到货 → 检测 → 复核 → 入库 → 生产 → 成品质检 → 成品入库 → 销售 → 发货 → 售后 → 追溯。
2. 再用 `purchaser`、`qc`、`warehouse` 分别验证菜单、权限隐藏和 403 跳转。
3. 验收 P0-4 记录 2/4 详情抽屉，以及 P0-1 仓管员真实领料/退料和库存流水。
4. 补充后端自动化测试，优先覆盖状态流转、权限校验和库存流水一致性。
5. 验收通过后按功能拆分 Git 提交：AI 检测、P0-1、P0-4、P0-3、P0-2，避免混合提交。
6. P0-5、P0-6 已完成（见第十七、十八节）；P1-1～P1-6 已完成（见第十九至二十四节）；下一步浏览器验收、系统测试与部署文档；演示前决定是否清理检测记录 13–16。

---

## 十七、2026-11-26 P0-5 编号生成修复

对应 `docs/FIX_PLAN.md` 的 P0-5。

### 修改内容

- 新增 `sys_sequence` 表（`seq_key`、`seq_date`、`current_value`）。
- 新增 `SysSequenceMapper`：
  `INSERT ... ON DUPLICATE KEY UPDATE current_value = LAST_INSERT_ID(current_value + 1)`，
  再读取 `LAST_INSERT_ID()`，在事务内原子取号。
- `ArrivalServiceImpl.generateArrivalNo()` / `generateBatchNo()` 改用
  `nextSequence("ARRIVAL")` / `nextSequence("BATCH")`，编号格式保持
  “前缀 + yyyyMMdd + 3 位序号”，超过 999 自动变 4 位。
- 新增迁移 `database/migrations/2026-11-26_sys-sequence.sql`，同步更新 `database/schema.sql`；
  迁移会用当天已有旧单号的最大序号初始化，避免从 001 重开。
- 修正文档描述：到货撤销实际是 `@TableLogic` 逻辑删除（`deleted=1`），不是物理删除；
  旧编号逻辑按未删除记录数取号，才会复用已删除批次的号码。

### 涉及文件

- `backend/src/main/java/org/example/graduation/mapper/SysSequenceMapper.java`（新增）
- `backend/src/main/java/org/example/graduation/service/impl/ArrivalServiceImpl.java`
- `database/schema.sql`
- `database/migrations/2026-11-26_sys-sequence.sql`（新增）
- `docs/FIX_PLAN.md`
- `docs/DEVELOPMENT_LOG.md`

### 数据库与接口变更

- 新增 `sys_sequence` 表；未修改现有表结构。
- 接口路径和响应结构未变；到货号/批次号生成逻辑改为数据库序列。
- 迁移已在当前本地库执行。

### 实际执行的测试

| 测试 | 结果 |
|---|---|
| `mvn -DskipTests compile` | 通过 |
| 执行 `2026-11-26_sys-sequence.sql` | 通过，`ARRIVAL/BATCH` 当天序号初始化为 0 |
| 同一天连续登记 A/B | `ARR-20261126-001/002`、`MB-20261126-001/002` |
| 撤销 B 后再登记 C | `ARR-20261126-003`、`MB-20261126-003`；B 批次 `deleted=1`，未复用 002 |
| 10 个并发到货 | `ARR/MB-20261126-004` 到 `013` 全部成功且唯一，`sys_sequence` 到达 13 |
| 测试数据清理 | 临时采购订单/到货/批次已删除；当天序号已复位为 0 |

### 遗留

- 其他单号（工单、领料、质检、成品批次、销售订单、发货单、售后、基础档案编码）
  仍使用旧逻辑，按文档留到后续逐步替换。
- 本次并发测试通过同一采购订单的 `selectForUpdate` 串行化验证取号唯一，
  未做多订单混合并发压力测试。
- 临时采购订单号仍由旧逻辑生成，已随测试数据清理；采购订单号未纳入本次替换范围。

---

## 十八、2026-11-26 P0-6 工作台待办与权限过滤

对应 `docs/FIX_PLAN.md` 的 P0-6。

### 修改内容

- 新增 `GET /api/statistics/todos`，按当前用户权限返回 6 类待办数量：
  - 待检批次：`material_batch.inspection_status = PENDING_INSPECTION`
  - 待复核批次：`PENDING_REVIEW`
  - 待质检工单：`work_order.status = PENDING_QC`
  - 待入库成品批次：`finished_batch.status = PENDING_INBOUND`
  - 待发货销售订单：`PENDING_SHIPMENT` / `PARTIAL_SHIPPED`
  - 待处理售后：`PENDING` / `PROCESSING` / `PENDING_ACCEPTANCE`
- `DashboardView.vue`：
  - 快捷入口按 `userStore.hasPermission()` 过滤。
  - 新增待办卡片，显示数量；点击后携带 query 参数跳到对应列表。
  - 工作台统计/待办接口失败时显示明确错误，不再静默显示“—”。
- 列表页支持 query 状态：
  - 批次列表：`inspectionStatus`
  - 质检复核：`inspectionStatus`
  - 工单列表：`status`
  - 入库管理：`tab=finished`
  - 销售订单/售后：`status`，支持逗号分隔多状态
- `SalesServiceImpl` 的销售订单、售后列表支持逗号分隔多状态筛选，单状态查询保持兼容。

### 涉及文件

- `backend/src/main/java/org/example/graduation/vo/DashboardTodoVO.java`（新增）
- `backend/src/main/java/org/example/graduation/controller/StatisticsController.java`
- `backend/src/main/java/org/example/graduation/service/StatisticsService.java`
- `backend/src/main/java/org/example/graduation/service/impl/StatisticsServiceImpl.java`
- `backend/src/main/java/org/example/graduation/service/impl/SalesServiceImpl.java`
- `frontend/src/api/statistics.js`
- `frontend/src/views/dashboard/DashboardView.vue`
- `frontend/src/views/procurement/MaterialBatchList.vue`
- `frontend/src/views/inspection/InspectionReview.vue`
- `frontend/src/views/production/WorkOrderList.vue`
- `frontend/src/views/warehouse/InboundManage.vue`
- `frontend/src/views/sales/SalesOrderList.vue`
- `frontend/src/views/sales/AfterSalesManage.vue`

### 数据库与接口变更

- 无数据库变更。
- 新增 `GET /api/statistics/todos`。
- 销售订单、售后列表仍使用原 `status` 参数，但支持逗号分隔多状态，单状态兼容。

### 实际执行的测试

| 测试 | 结果 |
|---|---|
| `mvn -DskipTests compile` | 通过 |
| `npm run build` | 通过 |
| `admin` 待办 | 6 类：待检 0、待复核 3、待质检 3、待入库 2、待发货 1、待售后 0 |
| `purchaser` 待办 | 空 |
| `qc` 待办 | 待检 0、待复核 3、待质检 3 |
| `warehouse` 待办 | 待入库 2、待发货 1、待售后 0 |
| 待办数量 vs 列表 total | 全部一致 |
| 销售订单多状态筛选 | `PENDING_SHIPMENT,PARTIAL_SHIPPED` 返回 1 条 |
| 售后多状态筛选 | `PENDING,PROCESSING,PENDING_ACCEPTANCE` 返回 0 条，与待办一致 |
| 单状态筛选兼容 | `status=PENDING_SHIPMENT` 仍返回 1 条 |
| 浏览器快捷入口/卡片下钻 | **未执行** |

### 遗留

- 四角色快捷入口展示、待办卡片点击下钻、列表自动筛选尚未在浏览器中人工验收。
- 当前测试数据中待检批次和待处理售后为 0，演示前可按需准备对应状态数据。
- 后端自动化测试仍为空。

---

## 十九、2026-11-26 P1-1 售后闭环

对应 `docs/FIX_PLAN.md` 的 P1-1。

### 修改内容

- 数据库：
  - `after_sales_record` 增加 `return_quantity`、`warehouse_id`、`accepted_quantity`、`created_by`。
  - 新增 `after_sales_item`（售后明细，唯一键 `after_sales_id + finished_batch_id`）。
- 后端：
  - 创建售后必须选择 `SHIPPED` 发货单；退货批次必须在发货明细中；
    退货数量不得超过“已发数量 - 已退数量”；已撤销发货单拒绝创建。
  - 状态机：`PENDING → PROCESSING → PENDING_ACCEPTANCE → COMPLETED / CLOSED`；
    禁止 `COMPLETED/CLOSED` 回退；最终状态必须填写验收结果，并为每条明细选择处置方式。
  - `RESTOCK` 调用售后退货入库，写 `SALES_RETURN_IN` 流水并恢复可用库存；
    `REPAIR` / `QUARANTINE` / `SCRAP` 写 `QUARANTINE` 审计流水，不恢复可用库存。
  - 创建、处理、撤销均使用 `@Transactional`。
  - 发货单明细返回 `returnedQuantity`、`returnableQuantity`，供售后创建页展示。
- 前端：
  - 新增售后：订单 → 已发货发货单 → 退货明细，显示已发/已退/可退数量并录入本次退货数量。
  - 处理售后：只展示状态机允许的下一状态；最终状态填写验收结果和逐批次处置方式。
  - 详情抽屉展示退货明细，可跳转发货单、成品批次（需 `production:qc` 权限）和反向追溯。

### 涉及文件

- `database/migrations/2026-11-26_aftersales-closed-loop.sql`（新增）
- `database/schema.sql`
- `backend/src/main/java/org/example/graduation/common/SalesStatus.java`
- `backend/src/main/java/org/example/graduation/common/InventoryConstants.java`
- `backend/src/main/java/org/example/graduation/entity/AfterSalesRecord.java`
- `backend/src/main/java/org/example/graduation/entity/AfterSalesItem.java`（新增）
- `backend/src/main/java/org/example/graduation/mapper/AfterSalesItemMapper.java`（新增）
- `backend/src/main/java/org/example/graduation/dto/AfterSalesCreateDTO.java`
- `backend/src/main/java/org/example/graduation/dto/AfterSalesProcessDTO.java`
- `backend/src/main/java/org/example/graduation/dto/AfterSalesItemDTO.java`（新增）
- `backend/src/main/java/org/example/graduation/dto/AfterSalesDispositionDTO.java`（新增）
- `backend/src/main/java/org/example/graduation/vo/AfterSalesVO.java`
- `backend/src/main/java/org/example/graduation/vo/AfterSalesItemVO.java`（新增）
- `backend/src/main/java/org/example/graduation/vo/ShipmentItemVO.java`
- `backend/src/main/java/org/example/graduation/service/InventoryService.java`
- `backend/src/main/java/org/example/graduation/service/impl/InventoryServiceImpl.java`
- `backend/src/main/java/org/example/graduation/service/impl/SalesServiceImpl.java`
- `frontend/src/views/sales/AfterSalesManage.vue`
- `frontend/src/views/sales/ShipmentManage.vue`
- `frontend/src/views/production/FinishedInspection.vue`
- `frontend/src/utils/constants.js`
- `docs/FIX_PLAN.md`
- `docs/DEVELOPMENT_LOG.md`

### 数据库与接口变更

- 新增 `after_sales_item` 表；`after_sales_record` 增加 4 个字段；表总数 37。
- 无新增 API 路径；扩展 `AfterSalesCreateDTO`、`AfterSalesProcessDTO` 的请求字段，
  发货单明细 VO 增加 `returnedQuantity`、`returnableQuantity`。
- 新增库存业务类型 `SALES_RETURN_IN`、`QUARANTINE`。

### 实际执行的测试

| 测试 | 结果 |
|---|---|
| `mvn -DskipTests compile` | 通过 |
| `npm run build` | 通过 |
| 执行 `2026-11-26_aftersales-closed-loop.sql` | 通过 |
| 超退 6 / 可退 5 | 拒绝，400 |
| 已撤销发货单创建售后 | 拒绝，400 |
| 退货 2 件 → `COMPLETED` / `RESTOCK` | 库存 4→6；`SALES_RETURN_IN` 流水 2；`accepted_quantity=2` |
| 退货 1 件 → `COMPLETED` / `SCRAP` | 库存保持 6；`QUARANTINE` 流水 1；`accepted_quantity=0` |
| 发货单可退数量 | 退货 2 后显示已发 5、已退 2、可退 3 |
| `COMPLETED → PROCESSING` | 拒绝，400 |
| 二次超退 4 / 可退 3 | 拒绝，400 |

### 演示数据

- `AS-20261126-001`：退货 2 件，验收合格，`RESTOCK`，库存 4→6。
- `AS-20261126-002`：退货 1 件，验收不合格，`SCRAP`，库存保持 6。
- 两条记录已改为可展示的问题描述，保留用于演示售后闭环。

### 遗留

- 售后页面浏览器视觉验收未执行。
- 退回仓库由后端按成品批次原库存仓库自动填充，前端不单独选择仓库。
- 多批次退货时主记录 `finished_batch_id` 为空，详情按售后明细展示。
- 成品批次跳转需要 `production:qc` 权限；无该权限的角色可使用反向追溯查看批次。
- 后端自动化测试仍为空；本次修改未提交 Git。

---

## 二十、2026-11-26 P1-2 来料不合格处置落地

对应 `docs/FIX_PLAN.md` 的 P1-2。

### 修改内容

- 数据库：
  - `material_batch` 增加 `disposition` 摘要字段。
  - 新增 `material_disposition` 明细表（唯一键 `batch_id`，记录处置数量、日期、原因、审批人）。
  - 迁移旧处置值 `RETURN→RETURNED`、`ISOLATE→ISOLATED`、`SCRAP→SCRAPPED`、
    `CONCESSION→CONCESSION_ACCEPTED`，并回填历史批次。
- 后端：
  - 复核不合格只接受 `RETURNED` / `ISOLATED` / `SCRAPPED` / `CONCESSION_ACCEPTED`。
  - 退货/报废必须填写数量（0 < 数量 ≤ 批次数量）；隔离/让步接收按整批数量处理。
  - 处置原因必填；让步接收审批人必填。
  - 退货/隔离/报废分别将批次置为 `RETURNED` / `ISOLATED` / `SCRAPPED`，可用库存清零；
    让步接收将批次置为 `QUALIFIED`，沿用原入库接口。
  - 领料接口显式要求批次为 `STOCKED` / `DEPLETED`，不合格处置批次不能领料。
  - 批次 VO 和追溯返回处置结果、数量、日期、原因、审批人。
- 前端：
  - 复核页按处置方式显示数量/日期/审批人/原因表单；让步接收可继续去入库。
  - 批次列表新增“处置结果”列，详情显示处置信息。
  - 正向追溯显示处置结果和复核记录中的处理方式。

### 涉及文件

- `database/migrations/2026-11-26_material-disposition.sql`（新增）
- `database/schema.sql`
- `backend/src/main/java/org/example/graduation/common/ProcurementStatus.java`
- `backend/src/main/java/org/example/graduation/entity/MaterialBatch.java`
- `backend/src/main/java/org/example/graduation/entity/MaterialDisposition.java`（新增）
- `backend/src/main/java/org/example/graduation/mapper/MaterialDispositionMapper.java`（新增）
- `backend/src/main/java/org/example/graduation/dto/InspectionReviewDTO.java`
- `backend/src/main/java/org/example/graduation/vo/MaterialBatchVO.java`
- `backend/src/main/java/org/example/graduation/service/impl/MaterialBatchServiceImpl.java`
- `backend/src/main/java/org/example/graduation/service/impl/InspectionServiceImpl.java`
- `backend/src/main/java/org/example/graduation/service/impl/WorkOrderServiceImpl.java`
- `frontend/src/utils/constants.js`
- `frontend/src/views/inspection/InspectionReview.vue`
- `frontend/src/views/procurement/MaterialBatchList.vue`
- `frontend/src/views/traceability/ForwardTrace.vue`
- `docs/FIX_PLAN.md`
- `docs/DEVELOPMENT_LOG.md`

### 数据库与接口变更

- 新增 `material_disposition` 表；`material_batch` 增加 `disposition` 字段；表总数 38。
- 无新增 API 路径；扩展 `InspectionReviewDTO` 和 `MaterialBatchVO`。
- 新增批次状态 `RETURNED`、`ISOLATED`、`SCRAPPED`。

### 实际执行的测试

| 测试 | 结果 |
|---|---|
| `mvn -DskipTests compile` | 通过 |
| `npm run build` | 通过 |
| 执行 `2026-11-26_material-disposition.sql` | 通过 |
| 非法处置值 | 拒绝，400；批次保持 `PENDING_REVIEW` |
| 处置数量 9999 / 批次 400 | 拒绝，400 |
| 批次 7 退货 2000 | `RETURNED`，处置数量/原因正确 |
| 批次 8 让步接收（审批人王主管） | `QUALIFIED` → 入库后 `STOCKED`，库存 5 |
| 追溯批次 8 | 显示 `CONCESSION_ACCEPTED`、审批人、原因和复核记录 |
| 从退货批次 7 领料 | 拒绝，400 “只有已入库的合格批次可以领料” |

### 演示数据

- 批次 7 `MB-20261125-001`：`RETURNED`，处置数量 2000，原因“外观破损，不符合验收标准”。
- 批次 8 `MB-20261125-002`：`STOCKED`，处置 `CONCESSION_ACCEPTED`，审批人王主管，库存 5。
- 批次 9 `MB-20261125-003`：保持 `PENDING_REVIEW`，用于演示非法值拒绝。
- 历史批次 2/4 的处置明细原因为“历史数据迁移”。

### 遗留

- 退货/报废数量允许小于批次数量，但批次状态仍按处置结果终止；剩余数量未单独跟踪。
- 退货/报废批次未入库，库存为 0；采购到货数量保持到货事实，处置数量在处置明细中记录。
- 浏览器视觉验收未执行。
- 后端自动化测试仍为空；本次修改未提交 Git。

---

## 二十一、2026-11-26 P1-3 返工/复检闭环

对应 `docs/FIX_PLAN.md` 的 P1-3。

### 修改内容

- 数据库：
  - `finished_inspection` 增加 `inspection_type`（FIRST/RECHECK）、`parent_inspection_id`、`recheck_quantity`。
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

### 涉及文件

- `database/migrations/2026-11-26_finished-inspection-recheck.sql`（新增）
- `database/schema.sql`
- `backend/src/main/java/org/example/graduation/common/ProductionStatus.java`
- `backend/src/main/java/org/example/graduation/entity/FinishedInspection.java`
- `backend/src/main/java/org/example/graduation/dto/FinishedInspectionDTO.java`
- `backend/src/main/java/org/example/graduation/vo/FinishedInspectionVO.java`
- `backend/src/main/java/org/example/graduation/vo/WorkOrderVO.java`
- `backend/src/main/java/org/example/graduation/vo/QualityDispositionVO.java`
- `backend/src/main/java/org/example/graduation/service/WorkOrderService.java`
- `backend/src/main/java/org/example/graduation/service/impl/WorkOrderServiceImpl.java`
- `backend/src/main/java/org/example/graduation/controller/WorkOrderController.java`
- `frontend/src/api/production.js`
- `frontend/src/utils/constants.js`
- `frontend/src/views/production/FinishedInspection.vue`
- `frontend/src/views/production/WorkOrderList.vue`
- `docs/FIX_PLAN.md`
- `docs/DEVELOPMENT_LOG.md`

### 数据库与接口变更

- `finished_inspection` 增加 3 个字段；表总数仍为 38。
- 新增 `GET /api/quality-dispositions`；API 总数 100。
- 工单详情、质检记录 VO 扩展复检/处置/未结字段。

### 实际执行的测试

| 测试 | 结果 |
|---|---|
| `mvn -DskipTests compile` | 通过 |
| `npm run build` | 通过 |
| 执行复检字段迁移 | 通过 |
| `WO-20261126-101` 首次 100/90/10 | `REWORKING`，未结 10，合格 90 |
| 复检数量 11 / 未结 10 | 拒绝，400 |
| REWORK 处置 10 | 记录成功，工单仍 `REWORKING` |
| 复检 10 件合格 | `COMPLETED`，合格 100，未结 0 |
| `WO-20261126-102` 两次首次 50/45/5 | `REWORKING`，未结 10 |
| 报废 A 5（B 仍有 5 未结） | 工单仍 `REWORKING`，未结 5，未误完成 |
| 复检 B 5 件合格 | `COMPLETED`，合格 95，未结 0 |
| 处置历史查询 | 返回 REWORK/SCRAP 记录 |

### 演示数据

- `WO-20261126-101`：首次 100/90/10，REWORK 10，复检 10 合格，已完成。
- `WO-20261126-102`：两次首次 50/45/5，报废 5，复检 5 合格，已完成。
- 两条工单为测试演示数据，未关联生产计划/进度/领料。

### 遗留

- 成品质检号仍使用旧的“记录数 + 1”生成逻辑，P0-5 未覆盖该单号。
- 演示工单 101/102 为测试数据，演示前可决定保留或清理。
- 浏览器视觉验收未执行。
- 后端自动化测试仍为空；本次修改未提交 Git。

---

## 二十二、2026-11-26 P1-4 工单终止/短产与取消退料

对应 `docs/FIX_PLAN.md` 的 P1-4。

### 修改内容

- 数据库：
  - `work_order` 增加 `terminated_quantity`、`terminate_reason`、`terminated_at`；
  - 新增工单状态 `TERMINATED`。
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

### 涉及文件

- `database/migrations/2026-11-26_work-order-terminate.sql`（新增）
- `database/schema.sql`
- `backend/src/main/java/org/example/graduation/common/ProductionStatus.java`
- `backend/src/main/java/org/example/graduation/entity/WorkOrder.java`
- `backend/src/main/java/org/example/graduation/vo/WorkOrderVO.java`
- `backend/src/main/java/org/example/graduation/dto/WorkOrderTerminateDTO.java`（新增）
- `backend/src/main/java/org/example/graduation/service/WorkOrderService.java`
- `backend/src/main/java/org/example/graduation/service/impl/WorkOrderServiceImpl.java`
- `backend/src/main/java/org/example/graduation/controller/WorkOrderController.java`
- `backend/src/main/java/org/example/graduation/service/impl/ProductionPlanServiceImpl.java`
- `frontend/src/api/production.js`
- `frontend/src/utils/constants.js`
- `frontend/src/views/production/WorkOrderList.vue`
- `docs/FIX_PLAN.md`
- `docs/DEVELOPMENT_LOG.md`

### 数据库与接口变更

- `work_order` 增加 3 个字段；表总数仍为 38。
- 新增 `POST /work-orders/{id}/terminate`；API 总数 101。
- 新增工单状态 `TERMINATED`。

### 实际执行的测试

| 测试 | 结果 |
|---|---|
| `mvn -DskipTests compile` | 通过 |
| `npm run build` | 通过 |
| 执行工单终止字段迁移 | 通过 |
| `WO-20261023-001` 报工 95/100 | 完成 95，状态 `IN_PROGRESS` |
| 领料 50 米 | 净领料 50 |
| 终止工单（实际 95） | `TERMINATED`，作废 5，净领料 0 |
| 库存回补 | 批次 1 回补 24 米、批次 3 回补 26 米 |
| 库存流水 | `MATERIAL_RETURN` 24 + 26 米 |
| 计划 `PP-20261126-001` 下达两个 50 件工单 | 两个工单待生产 |
| 计划 adjust 到 120 | 状态 `RELEASED` |
| 对其中一个工单领料 10 米后取消计划 | 拒绝，提示存在净领料 |
| 退料 10 米后取消计划 | 成功，计划 `CANCELLED`，两个工单同步 `CANCELLED` |

### 演示数据

- `WO-20261023-001`：已终止，完成 95、作废 5、净领料 0。
- `PP-20261126-001`：已取消，下属 `WO-20261126-003/004` 已取消。
- 以上为 P1-4 测试演示数据，可按需清理。

### 遗留

- 终止按“净领料全部退回”处理，系统未按件跟踪实际材料消耗；
  已产生质检合格数量或成品批次时禁止终止。
- 浏览器视觉验收未执行。
- 后端自动化测试仍为空；本次修改未提交 Git。

---

## 二十三、2026-11-26 P1-5 详情页枢纽与追溯增强

对应 `docs/FIX_PLAN.md` 的 P1-5。

### 修改内容

- 后端新增追溯接口：
  - `GET /api/traceability/orders/{orderNo}`
  - `GET /api/traceability/shipments/{shipmentNo}`
  - `GET /api/traceability/after-sales/{recordNo}`
- 前端新增 `/traceability/detail` 通用追溯页，按 `type + no` 查询。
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

### 涉及文件

- `backend/src/main/java/org/example/graduation/service/TraceabilityService.java`
- `backend/src/main/java/org/example/graduation/service/impl/TraceabilityServiceImpl.java`
- `backend/src/main/java/org/example/graduation/controller/TraceabilityController.java`
- `frontend/src/api/traceability.js`
- `frontend/src/router/index.js`
- `frontend/src/views/traceability/ForwardTrace.vue`
- `frontend/src/views/traceability/ReverseTrace.vue`
- `frontend/src/views/traceability/TraceDetailView.vue`（新增）
- `frontend/src/views/procurement/MaterialBatchList.vue`
- `frontend/src/views/production/WorkOrderList.vue`
- `frontend/src/views/production/FinishedInspection.vue`
- `frontend/src/views/sales/SalesOrderList.vue`
- `frontend/src/views/sales/ShipmentManage.vue`
- `frontend/src/views/sales/AfterSalesManage.vue`
- `docs/FIX_PLAN.md`
- `docs/DEVELOPMENT_LOG.md`

### 数据库与接口变更

- 无数据库变更；表总数 38。
- 新增 3 个追溯接口；API 总数 104。

### 实际执行的测试

| 测试 | 结果 |
|---|---|
| `mvn -DskipTests compile` | 通过 |
| `npm run build` | 通过 |
| `GET /traceability/orders/SO-20261022-001` | 200，返回订单、明细、发货、成品批次、售后 |
| `GET /traceability/shipments/SH-20261022-001` | 200，返回发货单、订单、明细、成品批次、售后 |
| `GET /traceability/after-sales/AS-20261126-001` | 200，返回售后单、订单、发货单、明细、成品批次 |
| `GET /traceability/material-batches/MB-...` | 200，包含到货、领料、工单、成品/销售/售后 |
| `GET /traceability/finished-batches/FB-...` | 200，包含工单、原材料、发货/销售/售后 |

### 说明与遗留

- 未单独新建三个详情页，沿用现有详情抽屉并增加追溯入口；
  追溯节点跳转到带 `keyword` 筛选的原单据列表。
- 浏览器视觉验收未执行。
- 后端自动化测试仍为空；本次修改未提交 Git。

---

## 二十四、2026-11-26 P1-6 状态与统计统一

对应 `docs/FIX_PLAN.md` 的 P1-6。

### 修改内容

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

### 涉及文件

- `database/migrations/2026-11-26_material-batch-quality-status.sql`（新增）
- `database/schema.sql`
- `backend/src/main/java/org/example/graduation/common/SalesStatus.java`
- `backend/src/main/java/org/example/graduation/entity/MaterialBatch.java`
- `backend/src/main/java/org/example/graduation/vo/MaterialBatchVO.java`
- `backend/src/main/java/org/example/graduation/service/impl/MaterialBatchServiceImpl.java`
- `backend/src/main/java/org/example/graduation/service/impl/InspectionServiceImpl.java`
- `backend/src/main/java/org/example/graduation/service/impl/WorkOrderServiceImpl.java`
- `backend/src/main/java/org/example/graduation/service/SalesService.java`
- `backend/src/main/java/org/example/graduation/service/impl/SalesServiceImpl.java`
- `backend/src/main/java/org/example/graduation/controller/SalesController.java`
- `backend/src/main/java/org/example/graduation/service/StatisticsService.java`
- `backend/src/main/java/org/example/graduation/service/impl/StatisticsServiceImpl.java`
- `backend/src/main/java/org/example/graduation/controller/StatisticsController.java`
- `frontend/src/api/sales.js`
- `frontend/src/api/statistics.js`
- `frontend/src/utils/constants.js`
- `frontend/src/views/sales/SalesOrderList.vue`
- `frontend/src/views/sales/ShipmentManage.vue`
- `frontend/src/views/production/MaterialIssue.vue`
- `frontend/src/views/procurement/MaterialBatchList.vue`
- `frontend/src/views/traceability/ForwardTrace.vue`
- `frontend/src/views/traceability/StatisticsView.vue`
- `docs/FIX_PLAN.md`
- `docs/DEVELOPMENT_LOG.md`

### 数据库与接口变更

- `material_batch` 增加 `quality_status` 字段；表总数仍为 38。
- 新增 `POST /sales-orders/{id}/complete`；API 总数 105。
- `GET /statistics/quality` 增加 `startDate`、`endDate` 参数。

### 实际执行的测试

| 测试 | 结果 |
|---|---|
| `mvn -DskipTests compile` | 通过 |
| `npm run build` | 通过 |
| 执行质量状态迁移 | 通过，历史批次按最新复核结论回填 |
| 销售订单 1 确认完成 | `COMPLETED` |
| 已完成订单撤销发货 | 拒绝（该发货单还有售后记录；完成订单检查已实现） |
| 质量统计（全量） | 合格率 33.33%（2/6）；QUALIFIED 2、UNQUALIFIED 4 |
| 缺陷类别分布 | stain 6、cut 6 |
| 到货/工单/处置统计 | 到货 9；工单完成 6、终止 1；返工 11、报废 5 |
| 日期筛选 2026-11-26 | 0 合格 / 2 不合格，合格率 0% |
| 批次列表质量状态 | 批次 8 为 `STOCKED`，质量仍为 `UNQUALIFIED`（让步接收） |

### 遗留

- 工单完成/返工中/已终止数量未按日期过滤，为当前全量。
- 缺陷类别统计使用日期范围内所有成功检测记录，不做批次去重。
- `ON_HOLD` 当前无测试数据，仅代码路径覆盖。
- 浏览器视觉验收未执行。
- 后端自动化测试仍为空；本次修改未提交 Git。

---

## 二十五、2026-11-26 P2 未实施项与已知限制

`FIX_PLAN.md` 的 P2 属于数据一致性与模型加固，计划中明确“时间不够时可作为论文已知限制”。
截至本次收尾，P2 未实施，记录如下：

1. **并发锁与幂等**：部分关键路径已使用 `SELECT ... FOR UPDATE`（采购订单/明细、库存、工单），
   但发货、退料、撤销等尚未统一加锁和幂等键，快速重复提交仍可能产生重复单据。
2. **外键/唯一键/CHECK**：核心关联仍主要依赖应用层校验，未补数据库外键、复合唯一键和数量
   `CHECK >= 0`；非法数据仍可能绕过应用写入。
3. **仓库维度与单位**：库存余额带 `warehouse_id`，但业务流程大多按单仓推进；
   单位仍来自批次/明细的自由文本，未强制从物料/SKU 主数据继承。
4. **库存来源统一**：`inventory` 是余额来源，`material_batch.available_quantity` 仍是冗余字段；
   库存调整已有上下限校验，但未改为视图/触发器同步。
5. **检测框明细**：检测框仍保存在 `vision_detection_result.detections_json`，未拆 `detection_box`
   明细表，按类别/置信度的复杂统计需解析 JSON。
6. **审计字段**：部分单据缺少 `created_by`、`cancelled_by/cancelled_at`；
   操作日志的 `object_type/object_id` 未覆盖所有业务对象。
7. **编号生成**：仅到货号、原材料批次号使用 `sys_sequence`；
   工单、领料、成品质检、成品批次、销售订单、发货单、售后单等仍使用“记录数 + 1”。
8. **取消原因**：部分取消/撤销操作缺少独立的 `cancel_reason`、操作人和时间字段。

建议：答辩前优先补 P2-1（关键单据幂等/锁）和 P2-2（核心唯一键），其余作为已知限制说明。

---

## 二十六、2026-11-26 Playwright 浏览器自动化验收

### 工具与环境

- 使用 `playwright-core`，安装在项目外的临时目录：
  `C:\Users\18726\AppData\Local\Temp\pw-acceptance`
- 使用系统 Chrome（`C:\Program Files\Google\Chrome\Application\chrome.exe`）无头模式，未修改项目 `package.json` 或依赖。
- 后端、前端、视觉服务均为本地启动，验收结束后已停止。

### 结果

- 主验收脚本：**126 项通过 / 0 失败 / 0 页面错误**
- P0-4 证据补充：**6 项通过**
- P0-6 快捷入口/待办补充：**29 项通过**
- 合计：**161 项通过，0 失败，0 页面错误**

### 覆盖范围

- 四角色菜单分组和菜单项：
  - `admin` 全部菜单
  - `purchaser` 基础档案、采购、质检记录、追溯，不含生产/销售
  - `qc` 基础档案、采购批次、来料质检、生产、库存查询，不含销售
  - `warehouse` 基础档案、采购批次、领料、仓储、销售、追溯，不含来料质检
- `purchaser` 直接访问 `/production/plans` → `/403`
- 工作台：
  - 四角色快捷入口数量/内容
  - 待办卡片数量：admin 6、purchaser 0、qc 3、warehouse 3
  - 待复核/待发货卡片下钻 URL 和筛选
- P0-4：
  - 质检记录列表“检测图”列
  - 记录 2 显示“未关联机器视觉检测/图片”
  - 记录 4 显示检测完成、cut 缺陷和标注图
- P1 页面：
  - 原材料批次质量状态/处置结果
  - 质检复核不合格处置表单（退货数量/日期/原因）
  - 已终止工单详情（作废数量/净领料/终止原因）
  - 成品质检、销售订单、发货单、售后详情
  - 订单/发货单/售后单追溯页
  - 正向追溯（到货/领料/生产进度/售后）
  - 反向追溯（工单/领料/生产进度/原材料/售后）
  - 统计分析（合格率、质量/流转状态、缺陷类别、到货/工单/返工/报废）

### 截图与结果文件

- 截图目录：`C:\Users\18726\AppData\Local\Temp\pw-acceptance\shots\`
- 主结果：`C:\Users\18726\AppData\Local\Temp\pw-acceptance\result.json`
- P0-4 结果：`C:\Users\18726\AppData\Local\Temp\pw-acceptance\p04-result.json`

主要截图：
- `dashboard-admin.png`
- `403-purchaser.png`
- `material-batches.png`
- `inspection-review-disposition.png`
- `p04-record2.png`、`p04-record4.png`
- `work-order-detail.png`
- `finished-inspection.png`
- `sales-orders.png`、`shipments.png`、`after-sales-detail.png`
- `trace-order.png`、`trace-shipment.png`、`trace-after-sales.png`
- `forward-trace.png`、`reverse-trace.png`
- `statistics.png`

### 未覆盖

- 所有会写数据的提交操作：新增/编辑/删除、提交订单、登记到货、检测、复核、入库、领料/退料、报工、成品质检、生成批次、发货、售后处理、终止等。
- P0-2 完整“点击创建并自动带出上一步单据”的链路，仅验证页面和链接存在。
- 视觉服务停止/恢复、真实模型检测在浏览器内的完整交互（已做接口级验证）。
- 移动端/响应式布局。

---

## 二十七、2026-11-26 Playwright 写操作验收

### 工具与环境

- 继续使用临时目录中的 `playwright-core` + 系统 Chrome 无头模式。
- 后端、前端、视觉服务本地启动，验收结束后已停止。
- 验收前已备份数据库：
  `C:\Users\18726\AppData\Local\Temp\graduation_db_before_write_acceptance_20261126.sql`

### 结果

- 采购→到货→检测→复核→入库：**9 项通过 / 0 失败**
- 生产计划→工单→领料→报工→成品质检→成品批次→成品入库：**12 项通过 / 0 失败**
- 销售订单→发货→售后→追溯：**12 项通过 / 0 失败**
- 销售订单确认完成：**1 项通过**
- 合计：**34 项通过，0 失败，0 页面错误**

### 本次完整主链路

`PO-20261126-001 → ARR-20261126-001 → MB-20261126-001 → PP-20261126-002 → WO-20261126-005 → MI-20261126-003 → FB-20261126-001 → SO-20261126-001 → SH-20261126-001 → AS-20261126-003`

### 数据库核对

| 对象 | 结果 |
|---|---|
| 采购订单 | `PO-20261126-001`：`COMPLETED` |
| 原材料批次 | `MB-20261126-001`：生命周期 `DEPLETED`，质量 `QUALIFIED`，可用 0（10 米已领用） |
| 生产计划 | `PP-20261126-002`：`COMPLETED` |
| 生产工单 | `WO-20261126-005`：`COMPLETED`，完成 10，合格 10 |
| 领料单 | `MI-20261126-003`：`ISSUED`，领料 10 米 |
| 成品批次 | `FB-20261126-001`：`AVAILABLE`，数量 10 |
| 销售订单 | `SO-20261126-001`：`COMPLETED` |
| 发货单 | `SH-20261126-001`：`SHIPPED`，发货 10 |
| 售后单 | `AS-20261126-003`：`COMPLETED`，退货 1，验收 1 |
| 成品库存 | 10 发出后退回 1，可用 1 |
| 库存流水 | `MATERIAL_ISSUE 10` → `SALES_OUTBOUND 10` → `SALES_RETURN_IN 1` |

### 验收中发现并修复的问题

- 工单列表的“追加领料”操作原来排在“开始生产/报工”之前，导致有领料后主按钮变成“追加领料”，
  “开始生产/报工”被收进“更多”。
- 已将“追加领料”调整到开始生产/报工/质检之后，保证主操作顺序符合业务阶段。
- 修改文件：`frontend/src/views/production/WorkOrderList.vue`。

### 截图

- `C:\Users\18726\AppData\Local\Temp\pw-acceptance\shots\write-01-purchase-order-created.png`
- `write-02-arrival-created.png`
- `write-03-detection-result.png`
- `write-04-review-qualified.png`
- `write-05-material-inbound.png`
- `write-06-plan-created.png`、`write-07-plan-released.png`
- `write-08-material-issue.png`、`write-09-progress.png`
- `write-10-finished-inspection.png`、`write-11-finished-batch.png`、`write-12-finished-inbound.png`
- `write-13-sales-order.png`、`write-14-shipment.png`
- `write-15-aftersales-created.png`、`write-16-aftersales-completed.png`
- `write-17-trace-order.png`、`write-18-sales-completed.png`

### 未覆盖

- 原材料退料（工单退料）UI 写操作：本次做了领料和售后退货，未在 UI 中执行生产退料；
  接口级退料已在 P1-4 验证。
- 非法/重复提交的 UI 表单校验：本次走的是正常主链路；超量、撤销、状态回退已在接口级验证。
- 四种角色分别执行写操作：本次写操作使用 `admin`，角色菜单/403 已用四角色验收。
- 移动端/响应式布局。

---

## 二十八、2026-11-26 P0-2“下一步”按钮逐项校验

### 结果

- **22 项通过 / 0 失败 / 0 页面错误**
- `FIX_PLAN.md` 中 P0-2 已勾选完成。

### 校验项

| 来源 | 按钮 | 结果 |
|---|---|---|
| 采购订单 `PO-20261126-002` | 去登记到货 | URL 带 `orderId=11`，到货弹窗自动带出订单 |
| 到货成功提示 | 去检测 | URL 带 `batchId=25`，检测页自动选中 `MB-20261126-003` |
| 原材料批次 | 去检测 | URL 带批次 ID，检测页自动选中批次 |
| 原材料批次 `MB-20261125-003` | 去复核 | URL 带 `batchId=9`，复核抽屉自动打开该批次 |
| 复核成功提示（`MB-20261126-002`） | 去入库 | URL 带 `batchId=24&type=material`，入库弹窗自动带出批次 |
| 原材料批次（QUALIFIED） | 去入库 | URL 带批次 ID，入库弹窗自动带出批次 |
| 销售订单 `SO-20261126-002` | 去发货 | URL 带 `orderId=4`，发货弹窗自动带出订单 |
| 发货单 `SH-20261126-001` | 去售后 | URL 带 `shipmentId=3`，售后弹窗自动带出发货单 |
| 发货单 `SH-20261126-001` | 去追溯 | URL 带 `batchNo=FB-20261126-001`，追溯页显示成品批次 |
| 工单 `WO-20261126-006` | 追加领料 | “更多”菜单进入，URL 带 `workOrderId=18`，领料弹窗自动带出工单 |
| 成品质检生成批次 | 去入库 | 写操作验收已通过：`FB-20261126-001` → 成品入库成功 |

### 截图

- `C:/Users/18726/AppData/Local/Temp/pw-acceptance/shots/next-01-arrival-from-po.png`
- `next-02-detect-from-arrival.png`
- `next-03-review-from-batch.png`
- `next-04-inbound-from-review.png`
- `next-05-shipment-from-order.png`
- `next-06-aftersales-from-shipment.png`
- `next-07-trace-from-shipment.png`
- `next-08-issue-from-workorder.png`

### 说明

- 本轮未修改业务代码，只做浏览器校验。
- 校验新增的数据保留作演示：到货批次 `MB-20261126-003`、合格批次 `MB-20261126-002`、
  销售订单 `SO-20261126-002`、计划 `PP-20261126-003`、工单 `WO-20261126-006`、领料 `MI-20261126-004`。
- 验收结束后后端、前端、视觉服务均已停止。


---

## 二十九、2026-11-26 生产退料 UI 验收

### 结果

- 退料 UI：**7 项通过 / 0 失败 / 0 页面错误**
- 已完成工单后端退料拦截：**HTTP 400，提示“工单已结束，不能退料”**

### 验收内容

| 项目 | 结果 |
|---|---|
| 进行中工单 `WO-20261126-006` 显示“退料”按钮 | 通过 |
| 退料弹窗显示领料单号 `MI-20261126-004` 和可退数量 | 通过 |
| 填写退料 1 米并提交 | 通过，提示“退料成功，库存已回补” |
| 领料单状态变为“已退料” | 通过 |
| 全部退料后隐藏“退料”按钮 | 通过 |
| 已完成工单 `WO-20261126-005` 隐藏“退料”按钮 | 通过 |
| 直接调用已完成工单退料接口 | 400，正确拒绝 |

### 数据库核对

| 对象 | 结果 |
|---|---|
| 领料单 `MI-20261126-004` | `RETURNED` |
| 领料明细 `returned_quantity` | 1.00 |
| 原材料批次 `MB-20261022-001` 可用数量 | 23 → 24 |
| 库存 `inventory` 可用数量 | 24 |
| 库存流水 | `MATERIAL_RETURN` 1 米，业务单号 `MI-20261126-004` |
| 工单 `WO-20261126-006` | 仍为 `IN_PROGRESS` |

### 代码变更

- `MaterialIssueVO` 增加 `workOrderStatus`。
- `WorkOrderServiceImpl.returnIssue` 对 `COMPLETED` 和 `TERMINATED` 工单统一拒绝退料，
  提示“工单已结束，不能退料”。
- `MaterialIssue.vue` 增加 `canReturn`：已全部退料、工单已完成或已终止时不显示“退料”按钮。

### 构建与测试

- 后端 `mvn -DskipTests compile`：通过。
- 前端 `npm run build`：通过。
- 浏览器退料流程：7 项通过。
- 后端已完成工单退料接口：400 拒绝。

### 截图

- `C:/Users/18726/AppData/Local/Temp/pw-acceptance/shots/return-01-issue-returned.png`
- `return-02-completed-hidden.png`

### 备注

- 测试数据保留：`MI-20261126-004` 已全部退料，批次 `MB-20261022-001` 可用 24 米。
- 验收结束后后端、前端服务已停止。
- 本轮改动尚未提交到 Git。


---

## 三十、2026-11-26 P2-2 数据模型约束

### 目标

补核心唯一键、外键和数量 CHECK，防止重复关联、孤儿数据和负数库存/数量。

### 迁移

- 新增：`database/migrations/2026-11-26_p2-constraints.sql`
- `database/schema.sql` 末尾同步追加同一组约束，供全新数据库初始化。
- 应用前备份：
  `C:/Users/18726/AppData/Local/Temp/graduation_db_before_p2_constraints_20261126.sql`

### 审计结果（应用前）

- 候选唯一键重复：0
- 候选外键孤儿：0
- 负数数量：0

### 新增约束

- 复合唯一键 4 个：
  - `material_batch(arrival_id)`
  - `shipment_item(shipment_id, finished_batch_id)`
  - `material_issue_item(issue_id, material_batch_id)`
  - `finished_batch_material(finished_batch_id, material_batch_id)`
- 外键 29 个，覆盖：
  - 原材料批次 → 物料/供应商/采购订单/采购明细/到货
  - 采购明细 → 采购订单/物料
  - 发货 → 销售订单
  - 发货明细 → 发货单/成品批次/SKU
  - 领料 → 工单
  - 领料明细 → 领料单/原材料批次/物料
  - 成品批次 → 工单/产品/SKU
  - 成品批次用料 → 成品批次/原材料批次
  - 来料处置 → 原材料批次
  - 销售明细 → 销售订单/SKU
  - 售后记录 → 销售订单/发货单/成品批次
  - 售后明细 → 售后记录/发货明细/成品批次
- 数量 CHECK 17 个：
  - 原材料批次、库存、采购明细、销售明细、发货明细、领料明细、
    成品批次、成品批次用料、来料处置、售后记录/明细。

### 实测

- 约束数量：4 个唯一键、29 个外键、17 个 CHECK。
- 负库存更新：被 `chk_mb_available` 拒绝。
- 孤儿外键插入：被 `foreign key constraint fails` 拒绝。
- 数据未被修改：批次 1 可用仍为 24。
- 只读浏览器回归：**126 项通过 / 0 失败 / 0 页面错误**。
- 写操作冒烟：
  - 新领料 `MI-20261126-005` 0.1 米：200。
  - 退料 0.1 米：200，状态 `RETURNED`。
  - 批次 1 可用数量保持 24，净变化为 0。

### 说明

- 外键默认 `RESTRICT`，不级联删除；现有业务主要使用逻辑删除，不受影响。
- `schema.sql` 的约束段依赖全部建表语句，必须放在文件末尾执行。
- 本轮改动尚未提交 Git。
- 验收结束后后端、前端服务已停止。


---

## 三十一、2026-11-26 P2-1 锁与幂等

### 目标

防止并发发货超发、重复撤销回补、并发退料重复回补，并给库存流水增加幂等键。

### 数据库

- 新增迁移：`database/migrations/2026-11-26_p2-locks-idempotency.sql`
- `inventory_transaction` 增加 `idempotency_key VARCHAR(150)` 和唯一键 `uk_it_idempotency`。
- `database/schema.sql` 的 `inventory_transaction` 建表语句同步增加该字段和唯一键。

### 后端改动

- `SalesOrderMapper`：销售订单 `FOR UPDATE`。
- `SalesOrderItemMapper`：
  - 按订单锁定明细 `FOR UPDATE`；
  - `shipped_quantity` 原子增加/减少，并带数量上限/下限条件。
- `ShipmentMapper`：发货单 `FOR UPDATE`。
- `MaterialIssueMapper`：领料单 `FOR UPDATE`。
- `MaterialIssueItemMapper`：
  - 按领料单锁定明细 `FOR UPDATE`；
  - `returned_quantity` 原子增加，并带可退上限条件。
- `SalesServiceImpl`：
  - 创建发货先锁订单和订单明细，再用 SQL 原子增加已发数量；
  - 撤销发货先锁发货单、订单和订单明细，再用 SQL 原子回减已发数量。
- `WorkOrderServiceImpl`：
  - 创建领料锁工单和原材料批次；
  - 退料锁领料单和领料明细，再用 SQL 原子增加已退数量。
- `InventoryServiceImpl`：
  - 库存流水写入 `idempotency_key`；
  - 发货出库、撤销回补、领料出库、退料回补、入库、售后退货/隔离等使用业务键；
  - 重复幂等键被唯一索引拒绝，转换为“重复的库存操作，已阻止”。

### 并发测试

脚本：`C:/Users/18726/AppData/Local/Temp/pw-acceptance/p21_concurrency.py`

结果：**11 项通过 / 0 失败**

| 场景 | 结果 |
|---|---|
| 两请求同时发同一订单 1 件 | 一个 200，一个 400“当前订单状态不能发货” |
| 只生成一张发货单 | `SH-20261126-003` |
| 订单已发数量 | 1.0 |
| 两请求同时撤销同一发货单 | 一个 200，一个 400“该发货单已撤销” |
| 撤销后订单状态 | `PENDING_SHIPMENT`，已发 0 |
| 两请求同时对同一领料单退 0.6 米（可退 1 米） | 一个 200，一个 400“退料数量不能超过可退数量” |
| 并发退料实际回补 | 0.6 米 |
| 补退剩余 0.4 米 | 200，领料单最终 `RETURNED` |

### 数据核对

- 成品批次 1 可用库存：发货 1 → 撤销回补 1，最终 **6**。
- 原材料批次 1 可用库存：领料 1 → 退 0.6 + 0.4，最终 **24**。
- 销售订单已发数量：最终 **0**。
- 库存流水幂等键：**0 个重复**；历史流水 38 条为 `NULL`（迁移前数据）。
- 幂等键示例：
  - `SALES_OUTBOUND:SH-20261126-003:1:OUT`
  - `SALES_RETURN:SH-20261126-003:1:IN`
  - `MATERIAL_ISSUE:MI-20261126-006:1:OUT`
  - `MATERIAL_RETURN:MI-20261126-006:1:IN:23.6`
  - `MATERIAL_RETURN:MI-20261126-006:1:IN:24`

### 回归

- 后端编译：通过。
- 只读浏览器回归：**126 项通过 / 0 失败 / 0 页面错误**。

### 说明与遗留

- 本轮解决的是“并发超发、重复回补、重复撤销”和库存流水幂等键。
- 单据级重复提交（例如网络重试导致同一发货请求生成两张不同发货单）仍缺少客户端幂等 token；
  当前依赖前端按钮 loading 和订单剩余数量校验。后续如需彻底解决，可增加 `request_id` 唯一键。
- 测试数据保留：
  - `SO-20261126-003/004/005`
  - `SH-20261126-002/003`（均 `CANCELLED`）
  - `MI-20261126-006/007`（均 `RETURNED`）
- 本轮改动尚未提交 Git。
- 验收结束后后端、前端服务已停止。


---

## 三十二、2026-11-26 P2-4 检测框明细表

### 目标

把检测框从 `detections_json` 中拆出为可查询明细表，支持按缺陷类别、置信度统计；
历史数据同步回填。

### 数据库

- 新增迁移：`database/migrations/2026-11-26_p2-detection-box.sql`
- 新表 `detection_box`：
  - `detection_id`、`class_id`、`class_name`、`confidence`、`bbox_x1/y1/x2/y2`
  - 外键 `detection_id → vision_detection_result(id)`；
  - 索引 `detection_id`、`class_name`。
- 历史回填：使用 `JSON_TABLE` 将 SUCCESS 检测的 `detections_json` 拆入明细表。
- `database/schema.sql` 同步新增 `detection_box` 建表语句。

### 后端改动

- 新增 `DetectionBox` 实体和 `DetectionBoxMapper`。
- `InspectionServiceImpl.detect` 在检测结果落库后，按 JSON 逐框写入 `detection_box`；
  明细写入失败只记录日志，不阻断检测结果。
- `StatisticsServiceImpl` 的缺陷类别统计改为查询 `detection_box`，
  不再逐条解析 `detections_json`。

### 验证

| 项目 | 结果 |
|---|---|
| 历史回填条数 | 14 |
| 历史 `SUM(detection_count)` | 14 |
| 新检测 `DETECTION 19` | SUCCESS，1 框，`gray stitch` |
| 新检测框落库 | 1 条，置信度 0.9121，bbox 正确 |
| `detection_box` 总数 / 期望总数 | 15 / 15 |
| 缺陷类别统计 | `cut=6`、`gray stitch=3`、`stain=6` |
| 只读浏览器回归 | **126 项通过 / 0 失败 / 0 页面错误** |
| 后端编译 | 通过 |

### 说明与遗留

- `detections_json` 仍保留作为检测结果快照，`detection_box` 作为统计/查询来源。
- P2-4 的审计字段（`created_by`、`cancelled_by/cancelled_at`）和操作日志
  `object_type/object_id` 尚未补齐，仍作为后续项。
- 测试数据保留：批次 9 新增检测 `19` 及 1 条检测框。
- 本轮改动尚未提交 Git。
- 验收结束后后端、前端、视觉服务均已停止。


---

## 三十三、2026-11-26 P2-4 审计字段与操作日志对象标识

### 数据库

- 新增迁移：`database/migrations/2026-11-26_p2-audit-fields.sql`
- `finished_inspection`、`finished_batch` 增加 `created_by`。
- `shipment`、`after_sales_record` 增加 `cancelled_by`、`cancelled_at`。
- `database/schema.sql` 同步更新。

### 后端

- `OperationLogAspect` 写入 `object_type/object_id`：
  - 从请求路径识别对象类型，如 `SALES_ORDER`、`SHIPMENT`、`FINISHED_INSPECTION`、
    `FINISHED_BATCH`、`AFTER_SALES`、`MATERIAL_ISSUE`、`WORK_ORDER`；
  - 优先从响应 `Result.data.id` 取对象 ID，取不到时回退到路径中的数字段。
- 成品质检、成品批次创建时写入 `created_by`。
- 发货单、售后单撤销时写入 `cancelled_by/cancelled_at`。
- 修复售后可退数量计算：
  - 原逻辑按成品批次全局汇总退货，导致同一批次在其他发货单的退货占用本次额度；
  - 现改为按当前发货单明细 `shipment_item_id` 汇总，仅统计本发货单的退货。

### 验证

| 项目 | 结果 |
|---|---|
| 发货单 `SH-20261126-004` 撤销 | `cancelled_by=1`，`cancelled_at` 已写入 |
| 成品质检 `FI-20261126-007` | `created_by=1` |
| 成品批次 `FB-20261126-002` | `created_by=1` |
| 售后单 `AS-20261126-004` 撤销 | `cancelled_by=1`，`cancelled_at` 已写入 |
| 操作日志 `createOrder` | `SALES_ORDER / 8` |
| 操作日志 `createShipment` | `SHIPMENT / 6` |
| 操作日志 `cancelShipment` | `SHIPMENT / 6` |
| 操作日志 `addInspection` | `FINISHED_INSPECTION / 13` |
| 操作日志 `createBatch` | `FINISHED_BATCH / 8` |
| 操作日志 `createAfterSales` | `AFTER_SALES / 7` |
| 操作日志 `cancelAfterSales` | `AFTER_SALES / 7` |
| 售后可退数量修复 | 同一批次已有其他退货时，发货单 7 仍可创建退货 1 件，返回 200 |
| 只读浏览器回归 | **126 项通过 / 0 失败 / 0 页面错误** |
| 后端编译 | 通过 |

### 说明与遗留

- 已补：成品质检/成品批次创建人、发货/售后撤销人时间、操作日志对象类型/ID。
- 未补：采购订单、到货、生产计划、工单终止等撤销/终止操作的
  `cancelled_by/cancelled_at` 或 `terminated_by`；部分表的 `created_by` 仍未统一。
- 测试数据保留：
  - `SO-20261126-003` 的 `SH-20261126-005` 已发货
  - `SH-20261126-004` 已撤销
  - `FI-20261126-007`、`FB-20261126-002`
  - `AS-20261126-004` 已撤销
- 本轮改动尚未提交 Git。
- 验收结束后后端、前端服务已停止。


---

## 三十四、2026-11-26 P2-4 撤销/终止审计字段

### 数据库

- 新增迁移：`database/migrations/2026-11-26_p2-cancel-audit.sql`
- 新增字段：
  - `purchase_order.cancelled_by/cancelled_at`
  - `sales_order.cancelled_by/cancelled_at`
  - `arrival_record.cancelled_by/cancelled_at`
  - `production_plan.cancelled_by/cancelled_at`
  - `work_order.cancelled_by/cancelled_at/terminated_by`
- `database/schema.sql` 同步更新。

### 后端

- 采购订单取消、销售订单取消、到货撤销、生产计划取消、工单取消：
  写入 `cancelled_by` / `cancelled_at`。
- 工单终止：写入 `terminated_by`。
- 操作日志修正：`/production-plans/{id}/release` 记录为 `WORK_ORDER + 新工单ID`，
  避免出现 `PRODUCTION_PLAN + 工单ID` 的错位。

### 验证

| 对象 | 结果 |
|---|---|
| 采购订单 `PO-20261126-004` | `CANCELLED`，`cancelled_by=1`，时间已写入 |
| 到货单 `ARR-20261126-004` | `CANCELLED`，`cancelled_by=1`，时间已写入 |
| 生产计划 `PP-20261126-004` | `CANCELLED`，`cancelled_by=1`，时间已写入 |
| 工单 `WO-20261126-007` | `CANCELLED`，`cancelled_by=1`，时间已写入 |
| 工单 `WO-20261126-008` | `TERMINATED`，`terminated_by=1` |
| 销售订单 `SO-20261126-007` | `CANCELLED`，`cancelled_by=1`，时间已写入 |
| 计划下达日志 | `WORK_ORDER / 21` |
| 只读浏览器回归 | **126 项通过 / 0 失败 / 0 页面错误** |
| 后端编译 | 通过 |

### 说明

- 回归中曾出现 2 个失败，原因是测试数据增多后旧工单
  `WO-20261023-001` 被挤到第二页；验收脚本改为按工单号查询后通过，
  不是业务功能回归。
- 个别辅助表（如部分状态日志/关系表）的 `created_by` 尚未统一，作为已知小遗留。
- 测试数据保留：
  - `PO-20261126-004`、`ARR-20261126-004`、`PP-20261126-004`
  - `WO-20261126-007/008`、`SO-20261126-007`
- 本轮改动尚未提交 Git。
- 验收结束后后端、前端服务已停止。


---

## 三十五、2026-11-26 P2-7 全量单号序列

### 目标

所有业务单号统一使用 `sys_sequence` 原子取号，去掉“记录数 + 1”的并发重复风险。

### 实现

- 新增 `BusinessSequenceService`，统一按 `yyyyMMdd + 3位序号` 取号。
- 修正 `SysSequenceMapper.increment` 首次插入返回值：
  `VALUES (..., LAST_INSERT_ID(1))`，保证新日期/新序列第一次取号返回 1。
- 新增迁移：`database/migrations/2026-11-26_p2-number-sequences.sql`
  - 将当天各类单号的最大序号回填到 `sys_sequence`，避免切换后从 001 重新开始。
- 改为序列取号的单号：
  - 采购订单 `PO`
  - 生产计划 `PP`
  - 生产工单 `WO`
  - 领料单 `MI`
  - 成品质检 `FI`
  - 成品批次 `FB`
  - 销售订单 `SO`
  - 发货单 `SH`
  - 售后单 `AS`
  - 库存流水 `IT`
  - 到货/原材料批次继续使用 `ARR`、`MB`
- `ProductionPlanServiceImpl.create` 补充 `@Transactional`，保证取号和插入使用同一数据库连接。

### 验证

| 项目 | 结果 |
|---|---|
| 10 个并发采购订单 | 10 个全部成功，单号唯一 |
| 并发采购单号 | `PO-20261126-006` ～ `PO-20261126-015` |
| 生产计划 | `PP-20261126-008` |
| 生产工单 | `WO-20261126-103` |
| 领料单 | `MI-20261126-009` |
| 成品质检 | `FI-20261126-008` |
| 成品批次 | `FB-20261126-003` |
| 销售订单 | `SO-20261126-008` |
| 发货单 | `SH-20261126-006` |
| 售后单 | `AS-20261126-005` |
| 库存流水 | `IT-20261126-036` |
| 新序列首次插入 | `LAST_INSERT_ID()` 返回 1 |
| 采购单号重复数 | 0 |
| 只读浏览器回归 | **126 项通过 / 0 失败 / 0 页面错误** |
| 后端编译 | 通过 |

### 说明

- 工单序号从 103 开始，是因为历史测试数据里存在 `WO-20261126-101/102`；属于正常跳号。
- 序列按“业务类型 + 日期”分桶，跨天自动从 001 开始。
- P2-8 取消原因字段尚未补齐；P2-3 多仓仍是大改。
- 本轮改动尚未提交 Git。
- 验收结束后后端、前端服务已停止。


---

## 三十六、2026-11-26 P2-8 订单取消原因

### 数据库

- 新增迁移：`database/migrations/2026-11-26_p2-order-cancel-reason.sql`
- `purchase_order`、`sales_order` 增加 `cancel_reason VARCHAR(200)`。
- `database/schema.sql` 同步更新。

### 后端

- 新增 `OrderCancelDTO`：原因必填、最长 200 字。
- 采购订单取消接口、销售订单取消接口改为接收取消原因。
- `PurchaseOrderServiceImpl.cancel`、`SalesServiceImpl.cancelOrder`：
  - 校验原因非空、长度；
  - 写入 `cancel_reason`、`cancelled_by`、`cancelled_at`。

### 前端

- 采购订单、销售订单取消从“确认框”改为“输入原因弹窗”。
- 原因必填，确认后调用取消接口。

### 验证

| 项目 | 结果 |
|---|---|
| 采购取消缺少原因 | 400“请填写取消原因” |
| 销售取消缺少原因 | 400“请填写取消原因” |
| 采购取消弹窗 | 出现输入框，填写后可取消 |
| 销售取消弹窗 | 出现输入框，填写后可取消 |
| 采购订单 `PO-20261126-016` | `CANCELLED`，原因/取消人/时间均写入 |
| 销售订单 `SO-20261126-009` | `CANCELLED`，原因/取消人/时间均写入 |
| 操作日志 | `PURCHASE_ORDER / 25`、`SALES_ORDER / 11` |
| 页面验收 | 4 项通过 / 0 失败 |
| 只读浏览器回归 | **126 项通过 / 0 失败 / 0 页面错误** |
| 后端编译 / 前端构建 | 通过 |

### 说明

- P2-8 已完成。
- 剩余主要项是 P2-3 多仓/单位，属于架构级改动，建议单独立项。
- 测试数据保留：`PO-20261126-016`、`SO-20261126-009`。
- 本轮改动（P2-7 + P2-8）尚未提交 Git。
- 验收结束后后端、前端服务已停止。


---

## 三十七、2026-11-26 P2-3 单位一致性

### 目标

采购明细单位不再信任前端自由文本，统一从原材料主数据继承。

### 改动

- `PurchaseOrderServiceImpl.validateItems`：
  - 无论前端传入什么单位，一律使用 `material.unit` 覆盖。
  - 保留原材料存在、启用、数量大于 0 的校验。
- 其他环节单位来源保持不变：
  - 到货/原材料批次使用采购明细单位；
  - 领料明细使用原材料批次单位；
  - 成品相关数量使用 SKU 单位。

### 验证

| 项目 | 结果 |
|---|---|
| 采购明细传入错误单位 `kg`（原材料为 `meter`） | 保存后单位变为 `meter` |
| 采购订单号 | `PO-20261126-017` |
| 只读浏览器回归 | **126 项通过 / 0 失败 / 0 页面错误** |
| 后端编译 | 通过 |

### 说明与遗留

- 单位一致性已完成。
- 多仓维度（库存查询/扣减带 `warehouse_id`、跨仓调拨）尚未实施。
- `inventory` 与 `material_batch.available_quantity` 两个余额来源尚未统一。
- 这两项属于架构级改动，建议单独立项，避免影响当前已稳定的主流程。
- 本轮改动尚未提交 Git。
- 验收结束后后端、前端服务已停止。


---

## 三十八、2026-11-26 P2-3 库存对账

### 目标

以 `inventory` 为余额来源，修正 `material_batch.available_quantity` 缓存和成品批次状态，
不直接改动库存数量。

### 实现

- `InventoryService.reconcile()`：
  - 原材料批次：汇总该批次所有仓库的 `inventory.available_quantity`，
    回写 `material_batch.available_quantity`；
    `STOCKED` / `DEPLETED` 状态按余额修正。
  - 成品批次：按库存余额修正 `AVAILABLE` / `DEPLETED` 状态。
  - 返回检查数、修正数和逐条差异。
- 新增接口：`POST /api/inventory/reconcile`，权限 `inventory:adjust`。
- 库存查询页新增“库存对账”按钮和结果弹窗。

### 验证

| 项目 | 结果 |
|---|---|
| 构造原材料不一致 | 批次可用 20，库存余额 23 |
| 对账后 | 批次可用恢复 23 |
| 构造成品状态不一致 | 成品批次 `DEPLETED`，库存可用 4 |
| 对账后 | 成品批次恢复 `AVAILABLE` |
| 对账结果 | 原材料检查 10 / 修正 1；成品检查 9 / 修正 1 |
| 页面弹窗 | 显示 2 条差异和修正结果 |
| 只读浏览器回归 | **126 项通过 / 0 失败 / 0 页面错误** |
| 后端编译 / 前端构建 | 通过 |

### 说明与遗留

- 库存对账只修缓存和状态，不新增库存流水；库存数量本身不变。
- 多仓维度仍未实施：当前领料/发货按批次取库存，未让用户选择仓库；
  跨仓调拨也未实现。这是 P2-3 剩余的主要架构工作。
- 本轮改动（P2-7 + P2-8 + P2-3 单位/对账）尚未提交 Git。
- 验收结束后后端、前端服务已停止。


---

## 三十九、2026-11-26 P2-3 整批移库

### 目标

支持同一批次在仓库间完整转移，并保证库存流水和成品批次仓库一致。
当前仍保持“一个批次在一个仓库”的约束，不做同批次拆仓。

### 实现

- 新增 `InventoryTransferDTO`：
  - `itemType`、`batchId`、`fromWarehouseId`、`toWarehouseId`、`reason`。
- `InventoryService.transfer`：
  - 锁定原仓库库存行；
  - 检查目标仓库不存在同批次库存；
  - 写 `INVENTORY_TRANSFER_OUT` / `INVENTORY_TRANSFER_IN` 两条流水，
    带唯一幂等键；
  - 更新 `inventory.warehouse_id`；
  - 成品批次同步更新 `finished_batch.warehouse_id`。
- 新增接口：`POST /api/inventory/transfer`，权限 `inventory:adjust`。
- 库存查询页新增“移库”按钮和弹窗（目标仓库、移库原因）。

### 验证

| 项目 | 结果 |
|---|---|
| 原材料批次 `MB-20261022-001` 1→2→1 | 成功，库存行仓库往返正确 |
| 原材料批次可用数量 | 23，未变化 |
| 成品批次 `FB-20261022-001` 1→2→1 | 成功，`finished_batch.warehouse_id` 同步 |
| 库存流水 | `INVENTORY_TRANSFER_OUT/IN`，业务号 `TR-20261126-001`～`006` |
| 页面移库到 `Secondary WH` | 通过 |
| 页面移回 `Main WH` | 通过 |
| 只读浏览器回归 | **126 项通过 / 0 失败 / 0 页面错误** |
| 后端编译 / 前端构建 | 通过 |

### 说明与遗留

- 新增测试仓库：`WH-20261126-002 / Secondary WH`。
- 当前移库是整批转移，不能把同一批次拆分到多个仓库。
- 领料/发货仍按批次取库存，未让用户选择仓库；跨仓调拨的仓库选择也尚未接入。
- 这些是 P2-3 剩余的多仓拆分与选仓工作，属于后续独立阶段。
- 本轮改动尚未提交 Git。
- 验收结束后后端、前端服务已停止。
