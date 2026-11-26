"""
训练布料瑕疵检测模型。

数据集：datasets/7-defect/fabricdd（Roboflow fabricDD v2，7 类，YOLOv8 格式）
预训练权重：vision-service/models/pretrained/yolov8s.pt
输出：runs/fabric-defect/weights/best.pt

用法：
    cd vision-service
    venv/Scripts/python.exe scripts/train_yolo.py
"""
from pathlib import Path

from ultralytics import YOLO

BASE_DIR = Path(__file__).resolve().parent.parent          # vision-service
PROJECT_DIR = BASE_DIR.parent                              # 项目根目录
DATA_YAML = PROJECT_DIR / "datasets" / "7-defect" / "fabricdd" / "data.local.yaml"
PRETRAINED = BASE_DIR / "models" / "pretrained" / "yolov8s.pt"
RUN_NAME = "fabric-defect"


def main():
    if not DATA_YAML.is_file():
        raise SystemExit(f"数据集配置不存在: {DATA_YAML}")
    if not PRETRAINED.is_file():
        raise SystemExit(f"预训练权重不存在: {PRETRAINED}")

    model = YOLO(str(PRETRAINED))
    model.train(
        data=str(DATA_YAML),
        epochs=100,
        imgsz=640,
        batch=16,
        device=0,
        workers=4,
        project=str(PROJECT_DIR / "runs"),
        name=RUN_NAME,
        patience=30,
        seed=42,
        amp=False,  # 避免首次训练时联网执行 AMP 检查
        exist_ok=True,
    )

    best = PROJECT_DIR / "runs" / RUN_NAME / "weights" / "best.pt"
    print(f"训练完成，最优权重: {best}")
    metrics = YOLO(str(best)).val(data=str(DATA_YAML), split="test", imgsz=640)
    print(f"测试集 mAP50: {metrics.box.map50:.4f}")
    print(f"测试集 mAP50-95: {metrics.box.map:.4f}")


if __name__ == "__main__":
    main()