"""清理与病例层数不匹配的伪影掩码。

上游 MyriadHub 的 masks 目录里混着训练集重采样后的掩码（大量 256/288 层），
层数与原始体积对不上，叠到切片上会错位。这里只保留层数与
CQ500_orig 下同名病例完全一致的掩码，其余移入 _unmatched 目录备查。

用法：
    python prune-artifact-masks.py <数据根> [--dry-run]
"""
from __future__ import annotations

import argparse
import re
import shutil
import sys
from pathlib import Path

import SimpleITK as sitk


def size_of(path: Path):
    reader = sitk.ImageFileReader()
    reader.SetFileName(str(path))
    reader.ReadImageInformation()
    return reader.GetSize()


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("data_dir", help="影像数据根目录（含 CQ500/CQ500_orig 与 CT artifact annotation）")
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()

    data_dir = Path(args.data_dir)
    orig_root = data_dir / "CQ500" / "CQ500_orig"
    artifact_root = data_dir / "CT artifact annotation" / "output"
    if not orig_root.is_dir() or not artifact_root.is_dir():
        print(f"数据目录不完整: {data_dir}")
        return 2

    volumes = {}
    for volume in orig_root.glob("*/Unknown Study/*/result.nii.gz"):
        match = re.search(r"CQ500CT(\d+) CQ500CT", str(volume))
        if match:
            volumes[int(match.group(1))] = volume

    kept = pruned = 0
    unmatched_dir = artifact_root.parent / "_unmatched"
    for mask in sorted(artifact_root.glob("*/artifact_mask.nii.gz")):
        match = re.fullmatch(r"CQ500-CT-(\d+)", mask.parent.name)
        volume = volumes.get(int(match.group(1))) if match else None
        if volume is None:
            reason = "找不到对应病例"
        else:
            reason = "" if size_of(mask) == size_of(volume) else "层数不一致"
        if not reason:
            kept += 1
            continue
        pruned += 1
        print(f"[移除] {mask.parent.name}: {reason} ({'不读写' if args.dry_run else '移入 _unmatched'})")
        if not args.dry_run:
            target_dir = unmatched_dir / mask.parent.name
            target_dir.mkdir(parents=True, exist_ok=True)
            shutil.move(str(mask), str(target_dir / mask.name))

    print(f"完成：保留 {kept}，移除 {pruned}")
    return 0


if __name__ == "__main__":
    sys.exit(main())