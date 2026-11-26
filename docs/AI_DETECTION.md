# 布料瑕疵检测（机器视觉）实施记录

> 记录时间：2026-11-25
> 对应模块：来料质量检验中的 YOLO 布料瑕疵检测
> 说明：本文档记录数据集来源、训练环境、代码改动和验证状态，保证论文与答辩材料可如实追溯。

---

## 一、目标与边界

- 机器视觉只用于**布料来料图片**的瑕疵检测，不做工业相机实时采集。
- Python 服务只负责图像推理；批次关联、权限、质检结论和状态流转仍由 Spring Boot 负责。
- 没有可用模型权重时，服务必须明确返回 `model_not_configured`，不得伪造检测结果。
- 检测结果只作为辅助证据，最终质检结论必须由人工复核产生。

## 二、现有业务链路（本次之前已完成）

以下能力在本次模型接入前已经存在，本次不重写：

- 前端：布料检测、质检复核、质检记录三个页面。
- 后端：`InspectionServiceImpl.detect()` 完成图片校验、调用视觉服务、保存检测记录、更新批次检验状态。
- 数据库：`inspection_image`、`vision_detection_result`、`inspection_record` 表。
- Python：FastAPI 骨架、`GET /health`、`POST /api/v1/detect`，无权重时返回未配置状态。

本次真正补齐的是：**真实 YOLO 推理、模型权重、训练流程、标注图回传与展示**。

## 三、数据集

### 3.1 选用数据集

| 项目 | 内容 |
|---|---|
| 名称 | fabricDD v2（Roboflow 导出，YOLOv8 格式） |
| Roboflow 来源 | workspace `seecs-z4uae`，project `fabricdd`，version 2 |
| 下载镜像 | Kaggle `afiahafiah/7-defect-dataset` |
| Kaggle 页面许可 | Apache-2.0 |
| Roboflow 页面许可 | Private（导出文件内的元数据） |
| 下载日期 | 2026-11-25 |
| 压缩包大小 | 513,233,277 字节（约 489 MiB / 513 MB） |
| 本地路径 | `datasets/7-defect/fabricdd/`（已加入 `.gitignore`，不提交 Git） |

> 论文中应如实写明：该数据集来自 Roboflow 社区导出并经 Kaggle 镜像下载，用于学术研究；
> 不要表述为"企业自行采集"或"自行标注"。若答辩要求更严格的授权说明，应补充数据集页面的引用信息。

### 3.2 数据规模

| 划分 | 图片数 | 标注框数 | 无缺陷框图片数 |
|---|---:|---:|---:|
| train | 1950 | 2709 | 161 |
| valid | 562 | 786 | 38 |
| test | 280 | 368 | 19 |
| 合计 | 2792 | 3863 | 218 |

### 3.3 类别与分布（训练集）

| class_id | 类别名 | 训练集框数 |
|---:|---|---:|
| 0 | baekra | 245 |
| 1 | color issues | 232 |
| 2 | contamination | 169 |
| 3 | cut | 346 |
| 4 | gray stitch | 333 |
| 5 | selvet | 421 |
| 6 | stain | 963 |

已知问题：类别不均衡，`stain` 约为 `contamination` 的 5.7 倍。少数类指标可能偏低，评估时应查看**每类 mAP**，不能只看总体 mAP。

### 3.4 配置文件

Roboflow 原始 `data.yaml` 中的相对路径（`../train/images`）不适用于当前解压结构，已新增：

`datasets/7-defect/fabricdd/data.local.yaml`

内容包含绝对数据集根目录、train/valid/test 路径、7 个类别名。

### 3.5 评估过但未采用的数据集

| 数据集 | 未采用原因 |
|---|---|
| TILDA | 标注是德文自然语言描述（如"小洞在上半幅"），没有边界框；若强行推导框属于伪造标注，故放弃 |
| ZJU-Leaper（HuggingFace YOLO 版） | 标注可用但只有 `defect` 一个类别，无法支撑"缺陷类别分布"统计；仅作为备选 |
| Lusitano | 以像素级异常检测为主，需要额外做 mask→bbox 转换，且数据体积大 |

## 四、训练环境

| 项目 | 版本/配置 |
|---|---|
| 操作系统 | Windows 11 Home China 10.0.26200 |
| CPU | AMD Ryzen 9 7940H（8 核） |
| GPU | NVIDIA GeForce RTX 4060 Laptop GPU，8GB |
| NVIDIA 驱动 | 621.01 |
| Python | 3.14.8（项目内 `vision-service/venv`） |
| pip | 26.2.1 |
| PyTorch | 2.9.1+cu126（CUDA 12.6 构建） |
| torchvision | 0.24.1+cu126 |
| Ultralytics | 8.4.218 |
| NumPy | 2.5.5 |
| OpenCV | 5.1.0.95 |
| Pillow | 13.0.0 |
| FastAPI | 0.115.0 |
| Uvicorn | 0.30.6 |
| 预训练权重 | `vision-service/models/pretrained/yolov8s.pt`（22,573,363 字节，来自 Ultralytics/YOLOv8） |

### 4.1 环境问题记录

1. **PyPI 官方源大文件下载会挂起**：直接 `pip install torch` 长时间无进度。
   - 处理：用 `curl --ssl-no-revoke` 从 `download.pytorch.org` 直接下载 wheel（约 23MB/s），再 `pip install --no-deps` 本地安装。
   - 其余依赖改用清华镜像 `https://pypi.tuna.tsinghua.edu.cn/simple`。
2. **CUDA 矩阵乘法崩溃（cuBLASLt）**：CUDA 卷积、YOLO 前向和反向都正常，但 CUDA 矩阵乘法触发
   `Illegal instruction`（Windows 异常码 0xC000001D，exit 132）。
   - 诊断脚本 `scripts/diagnose_sigill.py` 定位到崩溃模块为 `cublasLt64_11.dll`（cuBLASLt）。
   - 尝试过 `torch 2.9.1+cu128`、`2.9.1+cu126`、`2.9.1+cu130`、`2.4.1+cu121`、`2.4.1+cu118`，均在同一位置崩溃；CPU 矩阵乘法和 NumPy 正常。
   - 根因范围：YOLO 检测损失中的 DFL 解码对 `(b, a, 4, reg_max) @ (reg_max,)` 调用 cuBLASLt；
     `ultralytics/utils/loss.py` 中这一处只是加权求和，并非必须使用 GEMM。
   - 处理：新增 `scripts/patch_dfl_matmul.py`，把该 matmul 改写为等价的
     `(softmax * proj).sum(-1)`，绕开 cuBLASLt。1 epoch 冒烟训练和验证均通过。
   - 该补丁修改的是当前 venv 内的 `ultralytics/utils/loss.py`，**重新安装 ultralytics 后需要再次执行补丁脚本**。
   - 排查过程中创建的 Python 3.12 环境 `venv312` 仅用于对比测试，最终未采用。
3. **TILDA 数据集不可用**：见 3.5。
4. **Ultralytics 运行时自动安装依赖**：读取某些图片时 Ultralytics 会尝试自动 `pip install pi-heif`，
   导致请求阻塞（实测损坏图片请求超时）。
   - 处理：服务启动时设置 `YOLO_AUTOINSTALL=false`，禁止运行时自动安装；损坏图片现在 0.06 秒返回 400。

## 五、训练方案

- 模型：YOLOv8s（`yolov8s.pt` 预训练权重）
- 脚本：`vision-service/scripts/train_yolo.py`
- 主要参数：

| 参数 | 值 |
|---|---|
| epochs | 100 |
| imgsz | 640 |
| batch | 16 |
| device | 0（GPU） |
| workers | 2（训练脚本默认 4，本次实际运行记录为 2） |
| patience | 30 |
| seed | 42 |
| amp | False（避免首次训练联网做 AMP 检查） |

- 输出目录：`runs/fabric-defect/`（已加入 `.gitignore`）
- 最优权重：`runs/fabric-defect/weights/best.pt`
- 部署权重：复制为 `vision-service/models/fabric-defect.pt`

启动前必须先应用 DFL 补丁（否则训练会在第一个 batch 崩溃）：

```bash
cd vision-service
venv/Scripts/python.exe scripts/patch_dfl_matmul.py
venv/Scripts/python.exe scripts/train_yolo.py
```

实测速度：首个 epoch 约 62 秒（含初始化），后续平均约 40 秒/epoch（1950 张训练图 + 562 张验证图）。
`results.csv` 两段累计纯训练约 68 分钟（首次 17 epochs 696 秒 + 恢复后 83 epochs 3365 秒），
从开始到结束的实际时间约 2 小时（含中断与环境准备）。显存占用约 7.0GB / 8GB。

### 5.1 训练结果

- 训练共完成 100 epochs（首次 17 个 + 中断后恢复 83 个），总耗时约 1.6 小时。
- 最优权重：`runs/fabric-defect/weights/best.pt`，已复制为 `vision-service/models/fabric-defect.pt`。
- 验证集（562 张、786 个实例）指标：

| 指标 | 数值 |
|---|---:|
| Precision | 0.784 |
| Recall | 0.802 |
| mAP50 | 0.833 |
| mAP50-95 | 0.539 |

> 以上为部署的 `best.pt` 在验证集上的复评结果（2026-11-26 复核）。
> 训练最后一轮（epoch 100）的验证结果为 P 0.802 / R 0.785 / mAP50 0.835 / mAP50-95 0.538；
> 部署权重按 fitness 选择，与最后一轮不完全相同。

- 测试集指标：由 CPU 评估生成，结果见下节。

### 5.2 测试集结果

测试集：280 张图片、368 个实例，使用 `best.pt` 在 CPU 上评估。

| 类别 | Precision | Recall | AP50 | AP50-95 |
|---|---:|---:|---:|---:|
| baekra | 0.914 | 1.000 | 0.950 | 0.687 |
| color issues | 0.820 | 0.762 | 0.786 | 0.438 |
| contamination | 0.919 | 1.000 | 0.976 | 0.586 |
| cut | 0.670 | 0.736 | 0.722 | 0.492 |
| gray stitch | 0.724 | 0.710 | 0.790 | 0.550 |
| selvet | 0.838 | 0.828 | 0.893 | 0.640 |
| stain | 0.899 | 0.922 | 0.928 | 0.557 |
| **总体** | **0.826** | **0.851** | **0.864** | **0.564** |

结论：模型在测试集上可正常用于辅助检测，其中 `cut` 和 `color issues` 相对较弱，
与训练集中类别样本量较少、标注边界不完全一致有关；论文中应如实报告每类指标，
不能只写总体 mAP。

## 六、代码改动

### 6.1 Python 视觉服务

文件：`vision-service/app/main.py`

- 启动时从 `MODEL_PATH`（默认 `models/fabric-defect.pt`）加载 YOLO 模型。
- 模型不存在或加载失败时：`model_available=false`，`/detect` 返回 `model_not_configured`，不产生假结果。
- 图片校验：MIME 类型、20MB 限制、PIL 真实解码校验。
- 设备选择：`DEVICE` 环境变量可设为 `0` 或 `cpu`，**默认 `cpu`**。本机 GPU 推理会触发
  cuBLASLt 的 Illegal instruction（训练不受影响），CPU 单张推理多数约 70–110ms，
  首次或较大图片约 2.3 秒，满足演示需求。
- 推理：返回 `class_id`、`class_name`、`confidence`、`bbox`（xyxy）。
- 标注图：使用 `result.plot()` 生成，写入 `results/`，同时返回 `annotated_image_base64` 供后端保存。
- 推理失败返回 `status=failed` 和明确错误信息；无检测框时返回空数组，不自动判定合格。

### 6.2 后端

- `VisionDetectionResultVO` 新增 `annotatedImageUrl`。
- `InspectionServiceImpl`：
  - 读取 Python 返回的 `annotated_image_base64`；
  - 解码保存到 `backend/uploads/inspection/annotated/{batchId}/`；
  - 数据库保存相对路径，VO 输出 `/uploads/...` 地址；
  - 标注图保存失败不影响检测结果本身。
- 未修改数据库表结构。

### 6.3 前端

- `InspectionUpload.vue`：检测结果区域展示模型标注图，支持点击放大。
- `InspectionReview.vue`：复核抽屉中展示标注图，便于人工对照复核。
- `InspectionRecordList.vue`：质检记录列表新增"检测图"缩略图列；详情抽屉按记录关联的
  `detectionId` 展示对应的标注图（不是简单取最新检测），并保留原检测表格。
  当前代码在 `detectionId` 为空或匹配不到时仍会回退到最新检测，存在旧记录证据错配风险，
  已列入 `docs/FIX_PLAN.md` P0-4，修复后应改为不回退。
- 标注图加载失败或不存在时不显示，不影响原检测表格。

### 6.4 其他

- `.gitignore` 新增 `datasets/`、`runs/`、`vision-service/models/pretrained/`、`vision-service/results/`。

## 七、接口约定

`POST /api/v1/detect`（multipart/form-data，字段 `file`）

成功响应字段：

```json
{
  "success": true,
  "status": "success",
  "message": "",
  "model_name": "fabric-defect-yolo",
  "model_version": "v1",
  "image_width": 640,
  "image_height": 480,
  "detections": [
    {
      "class_id": 6,
      "class_name": "stain",
      "confidence": 0.87,
      "bbox": [120.0, 85.0, 240.0, 190.0]
    }
  ],
  "annotated_image_path": "xxx_annotated.jpg",
  "annotated_image_base64": "...",
  "inference_time_ms": 35
}
```

状态说明：

| status | 含义 | 后端映射 |
|---|---|---|
| `model_not_configured` | 无可用模型权重 | `MODEL_NOT_CONFIGURED` |
| `success` | 真实推理完成（`success=true`） | `SUCCESS` |
| `failed` | 推理过程异常 | `FAILED` |
| HTTP 连接失败 | 视觉服务未启动 | `SERVICE_UNAVAILABLE` |

> 注意：`model_not_configured` 响应中的 `success` 也是 `true`，后端按 `status` 字段映射，
> 不能只依赖 `success` 判断是否发生了真实推理。

质检记录列表接口 `GET /api/inspection-records` 额外返回：

- `annotatedImageUrl`：该记录关联检测结果的标注图地址（旧记录可能为空）；
- `imageUrl`：该记录关联的原图地址；
- `detectionStatus`、`detectionCount`：检测状态和缺陷框数量。

## 八、验证状态

| 项目 | 状态 | 说明 |
|---|---|---|
| 数据集下载与解压 | ✅ 完成 | 2792 张，7 类，路径已核对 |
| 类别分布统计 | ✅ 完成 | 见 3.3 |
| 训练环境安装 | ✅ 完成 | Python 3.14.8 + torch 2.9.1+cu126 + ultralytics 8.4.218 |
| CUDA 可用性 | ✅ 完成 | 卷积/前向/反向正常；矩阵乘法经 DFL 补丁绕开 |
| DFL matmul 补丁 | ✅ 完成 | `scripts/patch_dfl_matmul.py`，已替换 2 处 |
| 冒烟训练 | ✅ 通过 | 1 epoch 训练 + 验证完成，无崩溃 |
| 正式训练 | ✅ 完成 | 100 epochs，`best.pt` 已生成并部署 |
| 验证集评估 | ✅ 完成 | 部署 `best.pt`：P 0.784 / R 0.802 / mAP50 0.833 / mAP50-95 0.539 |
| 测试集评估 | ✅ 完成 | P 0.826 / R 0.851 / mAP50 0.864 / mAP50-95 0.564 |
| Python 服务真实推理 | ✅ 通过 | 最终模型 CPU 推理，单张约 72–2294ms（多数 70–110ms），标注图正常生成 |
| 异常图片处理 | ✅ 通过 | 损坏图片返回 400，0.06 秒响应；无模型时返回 `model_not_configured` |
| 后端编译 | ✅ 通过 | `mvn -DskipTests compile` |
| 前端构建 | ✅ 通过 | `npm run build` |
| 前后端完整联调 | ✅ 通过 | 批次 4：上传 → 检测 → `SUCCESS` → 批次转 `PENDING_REVIEW` → 标注图可访问（2026-11-25 21:10 已提交复核结论 UNQUALIFIED / SCRAP） |

## 九、后续步骤

已完成：

1. 验证 CUDA 训练链路并完成 100 epochs 训练。
2. 记录验证集和测试集指标（含每类指标）。
3. 将 `best.pt` 复制为 `vision-service/models/fabric-defect.pt`。
4. 验证 Python 服务返回真实检测框和标注图。
5. 完成后端接口联调：上传 → 检测 → 批次状态 `PENDING_REVIEW` → 标注图可访问。
6. 验证异常场景：损坏图片、无模型权重。

剩余：

1. 在浏览器中人工验收页面展示效果（登录 → 布料检测 → 选择批次 4 → 查看标注图）。
2. 批次 4 已于 2026-11-25 提交复核结论（UNQUALIFIED / SCRAP）；如需演示合格路径，
   另选批次完成一次合格复核。
3. 根据答辩要求补充论文中的数据集引用、训练曲线和每类指标截图，并把训练指标、模型版本
   和数据集引用补充进论文与 `README`。

## 十、已知限制

- 数据集规模较小且类别不均衡，模型不适合直接用于生产。
- 数据集许可信息存在不一致（Kaggle 标 Apache-2.0，Roboflow 标 Private），论文中需谨慎表述。
- 标注类别名为英文，系统页面直接展示英文类别；如论文需要中文名称，应在确认语义后统一映射，不能凭猜测翻译。
- 训练和推理依赖本地 GPU 环境，部署到无 GPU 机器时需要改用 CPU 版 PyTorch 或 ONNX Runtime。
- 本机 GPU **推理**会触发 cuBLASLt 的 Illegal instruction（训练在 DFL 补丁后可正常使用 GPU），
  因此视觉服务默认 `DEVICE=cpu`；单张推理多数约 70–110ms，首次或较大图片约 2.3 秒，满足演示需求。
  在其他 GPU 正常的机器上可设 `DEVICE=0`。
- 若重新安装或升级 Ultralytics，需要重新执行 `scripts/patch_dfl_matmul.py`，否则训练会再次崩溃。