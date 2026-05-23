"""
将 AOD-Net 去雾模型 (.pth) 导出为 ONNX。

用法:
    python export_dehaze_onnx.py --weights dehazeAODnet.pth --output dehaze.onnx

关键假设（请对照你的训练代码修改）:
  - 模型类名 AODNet，结构见下方定义
  - 输入: 1×3×H×W float32, 数值 [0, 1]
  - 输出: 1×3×H×W float32, 去雾图像 [0, 1]
"""

import argparse
import torch
import torch.nn as nn


# ====================================================================
# 如果你的模型类定义不同，请替换为你实际使用的 class
# ====================================================================
class AODNet(nn.Module):
    def __init__(self):
        super().__init__()
        self.conv1 = nn.Conv2d(3, 3, 1)
        self.conv2 = nn.Conv2d(3, 3, 3, padding=1)
        self.conv3 = nn.Conv2d(6, 3, 5, padding=2)
        self.conv4 = nn.Conv2d(6, 3, 7, padding=3)
        self.conv5 = nn.Conv2d(12, 3, 3, padding=1)
        self.relu = nn.ReLU(inplace=True)

    def forward(self, x):
        x1 = self.relu(self.conv1(x))
        x2 = self.relu(self.conv2(x1))
        cat1 = torch.cat([x1, x2], dim=1)
        x3 = self.relu(self.conv3(cat1))
        cat2 = torch.cat([x2, x3], dim=1)
        x4 = self.relu(self.conv4(cat2))
        cat3 = torch.cat([x1, x2, x3, x4], dim=1)
        k = self.relu(self.conv5(cat3))
        output = k * x - k + 1
        return torch.clamp(output, 0, 1)


# ====================================================================


def main():
    parser = argparse.ArgumentParser(description="Export dehaze .pth → .onnx")
    parser.add_argument("--weights", default="dehazeAODnet.pth")
    parser.add_argument("--output", default="dehaze.onnx")
    parser.add_argument("--height", type=int, default=256,
                        help="导出时的默认高度（动态轴仍保留）")
    parser.add_argument("--width", type=int, default=256)
    args = parser.parse_args()

    model = AODNet()
    ckpt = torch.load(args.weights, map_location="cpu", weights_only=False)

    # 常见 checkpoint 嵌套键
    if isinstance(ckpt, dict):
        for key in ("state_dict", "model", "model_state_dict", "net"):
            if key in ckpt:
                ckpt = ckpt[key]
                break

    model.load_state_dict(ckpt, strict=False)
    model.eval()

    dummy = torch.randn(1, 3, args.height, args.width)
    torch.onnx.export(
        model, dummy, args.output,
        input_names=["input"],
        output_names=["output"],
        dynamic_axes={
            "input":  {2: "height", 3: "width"},
            "output": {2: "height", 3: "width"},
        },
        opset_version=12,
        do_constant_folding=True,
    )
    print(f"✓ 导出完成: {args.output}  (默认输入 1×3×{args.height}×{args.width})")
    print(f"  验证: python -c \"import onnx; m=onnx.load('{args.output}'); onnx.checker.check_model(m); print('OK')\"")
    print(f"  可视化: 用 Netron (https://netron.app) 打开确认输入输出名和形状")


if __name__ == "__main__":
    main()
