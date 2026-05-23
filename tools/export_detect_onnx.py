"""
将检测模型 (.pt) 导出为 ONNX。

支持两种路径:
  A) Ultralytics YOLOv5/v8/v11  →  使用 ultralytics 自带导出
  B) 通用 PyTorch             →  手动 torch.onnx.export

用法:
  # 路径 A (Ultralytics, 推荐)
  python export_detect_onnx.py --weights ObjecteDetection.pt --ultralytics

  # 路径 B (通用)
  python export_detect_onnx.py --weights ObjecteDetection.pt
"""

import argparse


def export_ultralytics(weights: str, imgsz: int):
    from ultralytics import YOLO
    model = YOLO(weights)
    model.export(format="onnx", imgsz=imgsz, simplify=True, opset=12)
    print("✓ Ultralytics 导出完成，ONNX 文件在 .pt 同目录下")
    print("  重命名为 detect.onnx 并放入 app/src/main/assets/models/")
    print("  用 Netron 打开确认输出形状：")
    print("    - [1, 4+nc, N]  → YOLOv8 风格, Android 端自动处理")
    print("    - [1, N, 5+nc]  → YOLOv5 风格, Android 端自动处理")


def export_generic(weights: str, output: str, imgsz: int):
    import torch

    obj = torch.load(weights, map_location="cpu", weights_only=False)

    # 如果是 dict 需要你手动实例化模型
    if isinstance(obj, dict):
        print("检测到 checkpoint 为 dict, 包含的键:")
        for k in obj.keys():
            print(f"  - {k}")
        print("\n请在此脚本中导入你的模型类，并手动加载权重:")
        print("  model = YourModelClass()")
        print("  model.load_state_dict(obj['model'])")
        print("  然后替换下方 obj = model")
        return

    model = obj
    model.eval()
    dummy = torch.randn(1, 3, imgsz, imgsz)

    torch.onnx.export(
        model, dummy, output,
        input_names=["images"],
        output_names=["output0"],
        dynamic_axes={
            "images":  {0: "batch"},
            "output0": {0: "batch"},
        },
        opset_version=12,
        do_constant_folding=True,
    )
    print(f"✓ 导出完成: {output}")
    print("  用 Netron (https://netron.app) 确认输入输出形状")


def main():
    parser = argparse.ArgumentParser(description="Export detect .pt → .onnx")
    parser.add_argument("--weights", default="ObjecteDetection.pt")
    parser.add_argument("--output", default="detect.onnx")
    parser.add_argument("--imgsz", type=int, default=640)
    parser.add_argument("--ultralytics", action="store_true",
                        help="使用 Ultralytics YOLO 导出 API")
    args = parser.parse_args()

    if args.ultralytics:
        export_ultralytics(args.weights, args.imgsz)
    else:
        export_generic(args.weights, args.output, args.imgsz)


if __name__ == "__main__":
    main()
