# 布料瑕疵检测服务 (Vision Service)

基于 YOLO 的布料来料瑕疵检测服务。只负责图像推理，不直接操作业务数据库。

## 环境准备

```bash
python -m venv venv
# Windows
venv\Scripts\activate
# Linux/Mac
source venv/bin/activate
```

先安装与显卡匹配的 PyTorch，再安装其余依赖：

```bash
# 示例：Windows + Python 3.14 + CUDA 12.6
pip install torch==2.9.1 torchvision==0.24.1 --index-url https://download.pytorch.org/whl/cu126
pip install -r requirements.txt
```

如果 PyPI 下载缓慢，可使用国内镜像，例如：

```bash
pip install -r requirements.txt -i https://pypi.tuna.tsinghua.edu.cn/simple
```

验证 GPU：

```bash
python -c "import torch; print(torch.__version__, torch.cuda.is_available())"
```

> 已知问题：本机 CUDA 矩阵乘法会触发 `Illegal instruction`，`cu128`、`cu126` 等多个构建
> 均可复现，换 CUDA 版本不能解决。当前 venv 使用 `cu126` 构建；训练前需执行 DFL 补丁，
> 推理默认使用 CPU（`DEVICE=cpu`）。其他 GPU 正常的机器可设 `DEVICE=0`。

## 模型权重

默认从 `models/fabric-defect.pt` 加载。可通过环境变量覆盖：

| 变量 | 默认值 | 说明 |
|---|---|---|
| `MODEL_PATH` | `models/fabric-defect.pt` | 模型权重路径 |
| `MODEL_NAME` | `fabric-defect-yolo` | 返回给业务系统的模型名称 |
| `MODEL_VERSION` | `v1` | 模型版本 |
| `CONF_THRESHOLD` | `0.25` | 置信度阈值 |
| `IOU_THRESHOLD` | `0.45` | NMS IoU 阈值 |
| `DEVICE` | `cpu` | 默认 CPU；GPU 推理正常的机器可设为 `0` |
| `UPLOAD_DIR` | `uploads/` | 原始图片保存目录 |
| `RESULT_DIR` | `results/` | 标注图保存目录 |

模型权重不存在或加载失败时，服务**不会**返回伪造结果，
而是返回 `status=model_not_configured` 并在 `message` 中说明原因。

## 训练模型

训练数据不提交到 Git，默认路径为：

```
datasets/7-defect/fabricdd/     # Roboflow fabricDD v2，7 类，YOLOv8 格式
```

训练脚本：

> 本机 cuBLASLt 执行矩阵乘法会触发 `Illegal instruction`。训练前必须先运行 DFL 补丁，
> 把 YOLO 损失中的 DFL matmul 改写为等价的逐元素乘加：

```bash
cd vision-service
venv/Scripts/python.exe scripts/patch_dfl_matmul.py
venv/Scripts/python.exe scripts/train_yolo.py
```

重新安装 ultralytics 后需要再次执行补丁脚本。

训练参数：YOLOv8s、100 epochs、imgsz 640、batch 16、GPU、patience 30、seed 42。
输出在 `runs/fabric-defect/`，最优权重为 `runs/fabric-defect/weights/best.pt`。
将其复制为 `models/fabric-defect.pt` 后重启服务即可使用。

数据集来源、类别分布、环境版本和验证记录见 `docs/AI_DETECTION.md`。

## 启动服务

```bash
uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

## 接口

### 健康检查

```
GET /health
```

返回模型是否可用、模型名称/版本及加载失败原因。

### 布料瑕疵检测

```
POST /api/v1/detect
Content-Type: multipart/form-data

参数:
- file: 布料图片 (JPEG/PNG/BMP/WebP, ≤20MB)
```

返回主要字段：

- `success`：是否成功
- `status`：`success` / `model_not_configured` / `failed`
- `model_name`、`model_version`
- `image_width`、`image_height`
- `detections`：`class_id`、`class_name`、`confidence`、`bbox`（xyxy）
- `annotated_image_path`：标注图文件名
- `annotated_image_base64`：标注图 base64，后端解码保存后供前端展示
- `inference_time_ms`：推理耗时

## 注意事项

- 此服务仅负责图像推理，不直接操作业务数据库。
- 没有可用模型权重时，明确返回"未配置"状态，不伪造检测结果。
- 没有检测框不代表质检合格，必须由人员复核。
- 业务批次关联、权限和最终质检结论由 Spring Boot 后端管理。