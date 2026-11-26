"""
将 Ultralytics DFL 解码中的 matmul 替换为等价的逐元素乘加。

背景：本机（AMD Ryzen 9 7940H + RTX 4060）上 cuBLASLt 执行矩阵乘法会触发
Windows 异常 0xC000001D (Illegal instruction)。YOLO 检测损失中的 DFL 计算
`(b, a, 4, reg_max) @ (reg_max,)` 只是一个加权求和，可以无损改写为：
`(softmax * proj).sum(-1)`，从而绕开 cuBLASLt。

该脚本修改当前虚拟环境中的 ultralytics/utils/loss.py，可重复执行。

用法：
    venv/Scripts/python.exe scripts/patch_dfl_matmul.py

如果重新安装 ultralytics，需要再次执行。
"""
from pathlib import Path

import ultralytics

OLD = "pred_dist = pred_dist.view(b, a, 4, c // 4).softmax(3).matmul(self.proj.type(pred_dist.dtype))"
NEW = (
    "pred_dist = (pred_dist.view(b, a, 4, c // 4).softmax(3) "
    "* self.proj.type(pred_dist.dtype).view(1, 1, 1, -1)).sum(3)"
)


def main():
    loss_file = Path(ultralytics.__file__).resolve().parent / "utils" / "loss.py"
    text = loss_file.read_text(encoding="utf-8")
    count = text.count(OLD)
    if count == 0:
        print(f"未找到待替换代码，可能已修补或版本不同: {loss_file}")
        return
    loss_file.write_text(text.replace(OLD, NEW), encoding="utf-8")
    print(f"已替换 {count} 处 DFL matmul: {loss_file}")


if __name__ == "__main__":
    main()