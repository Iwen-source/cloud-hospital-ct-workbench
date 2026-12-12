"""修正 CQ500 NIfTI 的轴序（沿 z 轴切片）。

来源数据由 MyriadHub 的 cq500_convert.py 生成：它把 SimpleITK 的
(z, y, x) 数组直接写进了 NIfTI（NIfTI 语义是 (x, y, z)），导致 30 层
切片落在 x 轴上、层间距被记成 0.45mm，读出来是 (30, 512, 512)。

本脚本把这类文件转置回 (x, y, x)=(512, 512, 30)：x/y 轴 0.45mm，
z 轴 5.06mm，方向 (R, A, S)。已经是正确轴序的文件会被跳过，
可以重复执行。写入走临时文件 + 替换，避免破坏硬链接的源文件。

用法：
    python fix-nifti-orientation.py <目录> [--dry-run]
"""
from __future__ import annotations

import argparse
import os
import sys
import tempfile
from pathlib import Path

import numpy as np
import SimpleITK as sitk


def needs_fix(size) -> bool:
    # 正常体数据的 y/z 是面内两轴（512），x 是切片轴；源文件把切片轴写成了 x。
    # 判据：y == z 且 x 与它们不等，即 (切片, 512, 512) 形态。
    return size[1] == size[2] and size[0] != size[1]


def size_of(path: Path):
    reader = sitk.ImageFileReader()
    reader.SetFileName(str(path))
    reader.ReadImageInformation()
    return reader.GetSize()


def fix_image(image: sitk.Image) -> sitk.Image:
    array = sitk.GetArrayFromImage(image)  # (z, y, x) —— 源文件被写成了 (x=切片)
    # 源文件的 spacing 槽位语义仍是对的（面内、面内、层厚），只是挂到了错轴的元数据上，
    # 转置后按原样写回即可。
    spacing = image.GetSpacing()
    fixed = sitk.GetImageFromArray(np.transpose(array, (2, 1, 0)))
    fixed.SetSpacing(spacing)
    fixed.SetOrigin(image.GetOrigin())
    fixed.SetDirection(image.GetDirection())
    return fixed


def iter_nifti(root: Path):
    for path in sorted(root.rglob("*.nii.gz")):
        yield path


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("root", help="要处理的目录（递归查找 *.nii.gz）")
    parser.add_argument("--dry-run", action="store_true")
    parser.add_argument("--limit", type=int, default=0)
    args = parser.parse_args()

    root = Path(args.root)
    if not root.is_dir():
        print(f"目录不存在: {root}")
        return 2

    fixed = skipped = failed = 0
    for index, path in enumerate(iter_nifti(root), start=1):
        if args.limit and fixed + skipped >= args.limit:
            break
        try:
            size = size_of(path)
            if not needs_fix(size):
                skipped += 1
                continue
            if args.dry_run:
                print(f"[dry] {path} {size} -> transpose")
                fixed += 1
                continue
            image = sitk.ReadImage(str(path))
            fixed_image = fix_image(image)
            handle, temp_name = tempfile.mkstemp(suffix=".nii.gz", dir=str(path.parent))
            os.close(handle)
            try:
                sitk.WriteImage(fixed_image, temp_name)
                os.replace(temp_name, path)
            finally:
                if os.path.exists(temp_name):
                    os.remove(temp_name)
            fixed += 1
            if fixed % 25 == 0:
                print(f"已修正 {fixed} 个（当前 {index}）: {path.name}")
        except Exception as exc:  # noqa: BLE001 - 单个文件失败不影响整体
            failed += 1
            print(f"[失败] {path}: {exc}")

    print(f"完成：修正 {fixed}，跳过 {skipped}，失败 {failed}")
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    sys.exit(main())