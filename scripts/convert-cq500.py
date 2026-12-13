#!/usr/bin/env python
"""CQ500 DICOM -> NIfTI 批量转换器

官方只发布 DICOM：https://headctstudy.qure.ai/dataset
本项目的影像目录（volumes/CQ500-CT-*.nii.gz）是转换后的 NIfTI，
fork 后需要先跑这一步，再执行 scripts/import-cq500.ps1 导入。

每个病例只取用于标注的平扫序列（目录名带 Plain/plain，通常薄层另有 1.0mm）。
输出布局与 import-cq500.ps1 期望一致：

    <out>/volumes/CQ500-CT-<编号>.nii.gz

依赖：SimpleITK（pip install SimpleITK）。
用法：
    python scripts/convert-cq500.py --dicom-root E:\\cq500-dicom --out E:\\cq500-nifti
"""

import argparse
import os
import re
import shutil
import sys
import tempfile

try:
    import SimpleITK as sitk
except ImportError:
    sys.exit("缺少 SimpleITK，请先执行 pip install SimpleITK")

CASE_DIR = re.compile(r"CQ500[ -]?CT[ _-]?(\d+)", re.IGNORECASE)


def find_cases(root):
    """返回 {编号: 病例目录}；兼容 CQ500CT12 CQ500CT12 / CQ500-CT-12 两种命名"""
    cases = {}
    for current, dirs, _ in os.walk(root):
        depth = current[len(root):].count(os.sep)
        if depth > 2:
            dirs[:] = []
            continue
        match = CASE_DIR.search(os.path.basename(current))
        if match:
            cases.setdefault(int(match.group(1)), current)
            dirs[:] = []
    return cases


def pick_series(case_dir):
    """挑平扫厚层序列：路径含 plain 优先，其次取切片文件最多的一组"""
    reader = sitk.ImageSeriesReader()
    candidates = []
    for current, _, _ in os.walk(case_dir):
        try:
            files = reader.GetGDCMSeriesFileNames(current)
        except RuntimeError:
            continue
        if len(files) >= 5:
            plain = "plain" in current.lower().replace("-", " ")
            candidates.append((plain, len(files), current))
    if not candidates:
        return None
    candidates.sort(key=lambda item: (item[0], item[1]), reverse=True)
    return candidates[0][2]


def convert(series_dir, target):
    reader = sitk.ImageSeriesReader()
    reader.SetFileNames(reader.GetGDCMSeriesFileNames(series_dir))
    image = reader.Execute()

    # SimpleITK 对含中文的路径写文件不保险，先写临时目录再挪过去
    tmp_dir = tempfile.mkdtemp(prefix="cq500_")
    tmp_path = os.path.join(tmp_dir, "volume.nii.gz")
    try:
        sitk.WriteImage(image, tmp_path)
        os.makedirs(os.path.dirname(target), exist_ok=True)
        if os.path.exists(target):
            os.remove(target)
        shutil.move(tmp_path, target)
    finally:
        shutil.rmtree(tmp_dir, ignore_errors=True)
    return image.GetSize()


def main():
    parser = argparse.ArgumentParser(description="CQ500 DICOM -> NIfTI")
    parser.add_argument("--dicom-root", required=True, help="解压后的 CQ500 目录（含病例文件夹）")
    parser.add_argument("--out", required=True, help="输出目录，会生成 volumes/ 子目录")
    parser.add_argument("--limit", type=int, default=0, help="只转前 N 例，0 表示全部")
    args = parser.parse_args()

    if not os.path.isdir(args.dicom_root):
        sys.exit("找不到目录: %s" % args.dicom_root)

    cases = find_cases(args.dicom_root)
    numbers = sorted(cases)
    if args.limit > 0:
        numbers = numbers[: args.limit]
    if not numbers:
        sys.exit("没有识别到病例目录（期望名字形如 CQ500CT12 或 CQ500-CT-12）")

    print("识别到 %d 例，输出到 %s" % (len(numbers), os.path.join(args.out, "volumes")))
    done = skipped = 0
    for index in numbers:
        target = os.path.join(args.out, "volumes", "CQ500-CT-%d.nii.gz" % index)
        if os.path.exists(target) and os.path.getsize(target) > 1000:
            skipped += 1
            continue
        series = pick_series(cases[index])
        if not series:
            print("  [跳过] CT-%d 没有可用序列" % index)
            continue
        size = convert(series, target)
        done += 1
        print("  [完成] CT-%d %s -> %s" % (index, series.replace(args.dicom_root, "."), size))

    print("\n完成 %d 例，跳过已有 %d 例" % (done, skipped))
    print("下一步: .\\scripts\\import-cq500.ps1 -Source %s" % args.out)


if __name__ == "__main__":
    main()