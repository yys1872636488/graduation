"""
服装布料瑕疵检测服务 - YOLO 推理接口

注意：
- 本服务仅负责图像推理，不直接操作业务数据库
- 如果没有可用模型权重，/detect 接口将返回"检测服务未配置"状态
- 业务批次关联、质检结论由 Spring Boot 后端管理
"""
import base64
import io
import os
import time
import uuid
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import FastAPI, File, HTTPException, UploadFile
from fastapi.responses import JSONResponse
from PIL import Image, UnidentifiedImageError

# 禁止 Ultralytics 在运行时自动 pip 安装依赖：会导致请求阻塞和意外联网
os.environ.setdefault("YOLO_AUTOINSTALL", "false")

BASE_DIR = Path(__file__).resolve().parent.parent

# 配置（均可通过环境变量覆盖）
UPLOAD_DIR = Path(os.getenv("UPLOAD_DIR", BASE_DIR / "uploads"))
RESULT_DIR = Path(os.getenv("RESULT_DIR", BASE_DIR / "results"))
MODEL_PATH = Path(os.getenv("MODEL_PATH", BASE_DIR / "models" / "fabric-defect.pt"))
MODEL_NAME = os.getenv("MODEL_NAME", "fabric-defect-yolo")
MODEL_VERSION = os.getenv("MODEL_VERSION", "v1")
CONF_THRESHOLD = float(os.getenv("CONF_THRESHOLD", "0.25"))
IOU_THRESHOLD = float(os.getenv("IOU_THRESHOLD", "0.45"))
MAX_FILE_SIZE = 20 * 1024 * 1024
# 默认使用 CPU：本机 GPU 推理会触发 cuBLASLt 的 Illegal instruction。
# 在 GPU 推理正常的机器上可通过 DEVICE=0 启用 GPU。
DEVICE = os.getenv("DEVICE", "cpu").strip()

ALLOWED_CONTENT_TYPES = {"image/jpeg", "image/jpg", "image/png", "image/bmp", "image/webp"}

# 运行时状态：模型未加载时保持 None，并记录原因，供 /health 和 /detect 使用
model = None
model_error = ""

for directory in (UPLOAD_DIR, RESULT_DIR, MODEL_PATH.parent):
    directory.mkdir(parents=True, exist_ok=True)


def load_model():
    """启动时加载模型。加载失败不抛出，而是明确标记为未配置。"""
    global model, model_error
    if not MODEL_PATH.is_file():
        model_error = f"模型权重不存在: {MODEL_PATH}"
        return
    try:
        from ultralytics import YOLO

        model = YOLO(str(MODEL_PATH))
        model_error = ""
    except Exception as exc:  # 模型文件损坏、依赖缺失等
        model = None
        model_error = f"模型加载失败: {exc}"


@asynccontextmanager
async def lifespan(_: FastAPI):
    load_model()
    yield


app = FastAPI(title="Fabric Defect Detection Service", version="0.2.0", lifespan=lifespan)


@app.get("/health")
async def health():
    """健康检查"""
    return {
        "status": "ok",
        "model_available": model is not None,
        "model_name": MODEL_NAME if model is not None else None,
        "model_version": MODEL_VERSION if model is not None else None,
        "error": model_error,
    }


def _validate_image(contents: bytes):
    """确认图片能被真实解码，并返回宽高。"""
    try:
        with Image.open(io.BytesIO(contents)) as image:
            image.verify()
        with Image.open(io.BytesIO(contents)) as image:
            return image.size
    except (UnidentifiedImageError, OSError, ValueError) as exc:
        raise HTTPException(status_code=400, detail=f"图片无法解析: {exc}")


def _result_payload(status, message="", width=None, height=None, detections=None,
                    annotated_path=None, annotated_base64=None, inference_ms=None):
    return {
        "success": status != "failed",
        "status": status,
        "message": message,
        "model_name": MODEL_NAME if status != "model_not_configured" else None,
        "model_version": MODEL_VERSION if status != "model_not_configured" else None,
        "image_width": width,
        "image_height": height,
        "detections": detections or [],
        "annotated_image_path": annotated_path,
        "annotated_image_base64": annotated_base64,
        "inference_time_ms": inference_ms,
    }


@app.post("/api/v1/detect")
async def detect(file: UploadFile = File(...)):
    """
    布料瑕疵检测接口

    模型未配置或推理失败时返回明确状态，不伪造检测结果。
    """
    if file.content_type not in ALLOWED_CONTENT_TYPES:
        raise HTTPException(
            status_code=400,
            detail=f"不支持的文件类型: {file.content_type}。支持: JPEG, PNG, BMP, WebP",
        )

    contents = await file.read()
    if len(contents) > MAX_FILE_SIZE:
        raise HTTPException(status_code=400, detail="文件大小不能超过 20MB")

    width, height = _validate_image(contents)

    timestamp = int(time.time() * 1000)
    # 不使用用户提供的文件名拼接路径，避免目录穿越
    suffix = Path(file.filename or "").suffix.lower()
    if suffix not in {".jpg", ".jpeg", ".png", ".bmp", ".webp"}:
        suffix = ".jpg"
    image_path = UPLOAD_DIR / f"{timestamp}_{uuid.uuid4().hex}{suffix}"
    image_path.write_bytes(contents)

    if model is None:
        return JSONResponse(
            status_code=200,
            content=_result_payload(
                "model_not_configured",
                "检测服务未配置可用模型权重，当前不会产生真实检测结果。"
                + (f"（{model_error}）" if model_error else ""),
                width,
                height,
            ),
        )

    try:
        started = time.perf_counter()
        device = DEVICE
        if not device:
            import torch

            device = "0" if torch.cuda.is_available() and torch.cuda.device_count() > 0 else "cpu"
        results = model.predict(
            source=str(image_path),
            conf=CONF_THRESHOLD,
            iou=IOU_THRESHOLD,
            device=device,
            verbose=False,
        )
        elapsed_ms = round((time.perf_counter() - started) * 1000)

        result = results[0]
        names = result.names or {}
        detections = []
        boxes = result.boxes
        if boxes is not None:
            for box in boxes:
                class_id = int(box.cls[0].item())
                detections.append({
                    "class_id": class_id,
                    "class_name": str(names.get(class_id, class_id)),
                    "confidence": round(float(box.conf[0].item()), 4),
                    "bbox": [round(float(v), 1) for v in box.xyxy[0].tolist()],
                })

        annotated_path = None
        annotated_base64 = None
        try:
            import cv2

            plotted = result.plot()  # BGR numpy array
            output_path = RESULT_DIR / f"{image_path.stem}_annotated.jpg"
            cv2.imwrite(str(output_path), plotted)
            annotated_path = output_path.name
            annotated_base64 = base64.b64encode(
                cv2.imencode(".jpg", plotted, [int(cv2.IMWRITE_JPEG_QUALITY), 90])[1].tobytes()
            ).decode("ascii")
        except Exception as exc:  # 标注图生成失败不影响检测结果本身
            annotated_path = None
            annotated_base64 = None
            message = f"标注图生成失败: {exc}"
            return JSONResponse(status_code=200, content=_result_payload(
                "success", message, width, height, detections, annotated_path,
                annotated_base64, elapsed_ms))

        return JSONResponse(status_code=200, content=_result_payload(
            "success", "", width, height, detections, annotated_path,
            annotated_base64, elapsed_ms))
    except Exception as exc:
        return JSONResponse(status_code=200, content=_result_payload(
            "failed", f"推理失败: {exc}", width, height))


if __name__ == "__main__":
    import uvicorn

    uvicorn.run(app, host="0.0.0.0", port=8000)