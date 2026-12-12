from __future__ import annotations

from functools import lru_cache
from io import BytesIO
import json
import logging
import os
from pathlib import Path
import threading
import time
from typing import Literal

import matplotlib

matplotlib.use("Agg")

import matplotlib.pyplot as plt
import numpy as np
import SimpleITK as sitk
import plotly.graph_objects as go
from PIL import Image

from .paths import safe_resolve_path

logger = logging.getLogger("ct_rebuild_service.imaging")

try:
    import pyvista as pv

    HAS_PYVISTA = True
except Exception:
    HAS_PYVISTA = False

CT_BACKGROUND_THRESHOLD = -2000.0
LABEL_DIR_HINTS = ("label", "labels", "labelstr", "segmentations", "segmentation", "mask", "masks", "derivatives", "prediction", "predictions")
IMAGE_DIR_HINTS = ("image", "images", "imagestr", "imagests", "rawdata")
LABEL_NAME_HINTS = ("_seg", "-seg", "seg-", "_msk", "-msk", "mask", "label", "labels", "annotation", "prediction", "pred", "vertebra", "vert_msk")
IMAGE_NAME_HINTS = ("_ct", "-ct", "ct_", "ct.nii", "dir-ax_ct", "image", "scan", "volume")
CANONICAL_ORIENTATION = ("R", "A", "S")
SPINE_KEYWORDS = (
    "脊柱",
    "腰椎",
    "胸椎",
    "颈椎",
    "骶椎",
    "椎体",
    "椎间盘",
    "椎管",
    "spine",
    "lumbar",
    "thoracic",
    "cervical",
    "vertebra",
    "vertebral",
    "verse",
    "sub-gl",
)
LUNG_KEYWORDS = ("肺", "胸", "lung", "chest", "thorax", "pulmonary")
BRAIN_KEYWORDS = ("脑", "头颅", "颅脑", "head", "brain", "skull", "cq500")
RENDER_MODE_ALIASES = {
    "auto": "auto",
    "bone": "bone",
    "skeleton": "bone",
    "lung": "lung",
    "soft": "soft",
    "soft_tissue": "soft",
    "skull": "skull",
    "volume": "volume",
    "mip": "volume",
}
RENDER_QUALITY = {
    "preview": {"max_faces": 60_000, "extra_step": 1, "max_dim": 210},
    "standard": {"max_faces": 120_000, "extra_step": 0, "max_dim": 300},
    "high": {"max_faces": 220_000, "extra_step": 0, "max_dim": 420},
}
PLOTLY_RENDER_QUALITY = {
    "preview": {"max_faces": 22_000, "max_points": 18_000},
    "standard": {"max_faces": 45_000, "max_points": 34_000},
    "high": {"max_faces": 80_000, "max_points": 58_000},
}

SLICE_CACHE_SIZE = max(8, int(os.getenv("CT_REBUILD_SLICE_CACHE_SIZE", "48")))
RAW_VOLUME_CACHE_SIZE = max(1, int(os.getenv("CT_REBUILD_RAW_VOLUME_CACHE_SIZE", "2")))
CT_VOLUME_CACHE_SIZE = max(1, int(os.getenv("CT_REBUILD_CT_VOLUME_CACHE_SIZE", "1")))
MAX_VOLUME_BYTES = max(128 * 1024 * 1024, int(os.getenv("CT_REBUILD_MAX_VOLUME_BYTES", str(2800 * 1024 * 1024))))
MAX_VOLUME_VOXELS = max(1_000_000, int(os.getenv("CT_REBUILD_MAX_VOLUME_VOXELS", "350000000")))
STATS_SAMPLE_SIZE = max(100_000, int(os.getenv("CT_REBUILD_STATS_SAMPLE_SIZE", "2000000")))
_RAW_LOAD_LOCKS: dict[str, threading.Lock] = {}
_CT_LOAD_LOCKS: dict[str, threading.Lock] = {}
_SLICE_RENDER_LOCKS: dict[tuple, threading.Lock] = {}
_LOCKS_GUARD = threading.Lock()


def _key_lock(lock_map: dict, key) -> threading.Lock:
    with _LOCKS_GUARD:
        lock = lock_map.get(key)
        if lock is None:
            lock = threading.Lock()
            lock_map[key] = lock
        return lock


def _norm_float(value: float | None, digits: int = 4) -> float | None:
    if value is None:
        return None
    return round(float(value), digits)


class OriginalCtNotFoundError(RuntimeError):
    code = "ORIGINAL_CT_NOT_FOUND"

    def __init__(self, requested_path: Path, requested_role: str = "label_map"):
        self.requested_path = requested_path
        self.requested_role = requested_role
        super().__init__("当前文件为椎体分割标签图，但未找到对应的原始 CT，不能作为医学影像底图显示。")


def is_nifti_path(path: Path) -> bool:
    name = path.name.lower()
    return name.endswith(".nii") or name.endswith(".nii.gz")


def read_dicom_series(dicom_folder: Path) -> sitk.Image:
    reader = sitk.ImageSeriesReader()
    names = reader.GetGDCMSeriesFileNames(str(dicom_folder))
    if not names:
        raise FileNotFoundError(f"No readable DICOM series found: {dicom_folder}")
    reader.SetFileNames(names)
    return reader.Execute()


def orient_nifti_canonical(img: sitk.Image) -> sitk.Image:
    try:
        return sitk.DICOMOrient(img, "RAS")
    except Exception:
        return img


def path_role_hint(path: Path) -> str:
    parts = [part.lower() for part in path.parts]
    name = path.name.lower()
    if any(part in LABEL_DIR_HINTS for part in parts) or any(token in name for token in LABEL_NAME_HINTS):
        return "label_map"
    if any(part in IMAGE_DIR_HINTS for part in parts) or any(token in name for token in IMAGE_NAME_HINTS):
        return "image"
    return "unknown"


def candidate_image_paths_for_label(label_path: Path) -> list[Path]:
    candidates: list[Path] = []
    name = label_path.name
    lower_name = name.lower()
    subject = next((part for part in reversed(label_path.parts) if part.lower().startswith("sub-")), label_path.parent.name)

    for parent in [label_path.parent, *label_path.parents]:
        rawdata = parent / "rawdata"
        if rawdata.is_dir():
            break
    else:
        rawdata = None

    if rawdata is not None:
        subject_dir = rawdata / subject
        if subject_dir.is_dir():
            candidates.extend(sorted(subject_dir.glob("*_ct.nii.gz")))
            candidates.extend(sorted(subject_dir.glob("*-ct.nii.gz")))
            candidates.extend(sorted(subject_dir.glob("*.nii.gz")))

    text = str(label_path)
    replacements = [
        ("/derivatives/", "/rawdata/"),
        ("/labelsTr/", "/imagesTr/"),
        ("/labelsTr/", "/imagesTs/"),
        ("/segmentations/", "/imagesTr/"),
        ("/mask/", "/imagesTr/"),
        ("/seg/", "/imagesTr/"),
    ]
    for old, new in replacements:
        if old in text:
            base = Path(text.replace(old, new))
            candidates.append(base)
            candidates.append(base.with_name(base.name.replace("_seg-vert_msk", "_ct")))
            candidates.append(base.with_name(base.name.replace("_seg-subreg", "_ct")))
            candidates.append(base.with_name(base.name.replace("_seg", "_ct")))
            candidates.append(base.with_name(base.name.replace("_msk", "_ct")))

    if "seg" in lower_name or "msk" in lower_name or "label" in lower_name:
        cleaned = name
        for token in ("_seg-vert_msk", "_seg-subreg", "_seg", "_msk", "_mask", "_label", "_labels", "_prediction", "_pred"):
            cleaned = cleaned.replace(token, "_ct")
        candidates.append(label_path.with_name(cleaned))

    search_roots: list[Path] = []
    for base in [label_path.parent, *label_path.parents[:6]]:
        for sibling_name in ("rawdata", "imagesTr", "imagesTs", "images", "image", "derivatives"):
            sibling = base / sibling_name
            if sibling.is_dir():
                search_roots.append(sibling)
        search_roots.append(base)
    stems = {
        label_path.name
        .replace(".nii.gz", "")
        .replace(".nii", "")
        .replace("_seg-vert_msk", "")
        .replace("_seg-subreg", "")
        .replace("_seg", "")
        .replace("_msk", "")
        .replace("_mask", "")
        .replace("_label", "")
        .replace("_prediction", "")
        .replace("_pred", "")
    }
    for root in search_roots:
        subject_dir = root / subject
        glob_roots = [subject_dir] if subject_dir.is_dir() else []
        if root.is_dir():
            glob_roots.append(root)
        for glob_root in glob_roots:
            for stem in stems:
                candidates.extend(glob_root.glob(f"{stem}*_ct.nii.gz"))
                candidates.extend(glob_root.glob(f"{stem}*ct.nii"))
            if subject:
                candidates.extend(glob_root.glob(f"{subject}*_ct.nii.gz"))

    seen: set[str] = set()
    unique: list[Path] = []
    for candidate in candidates:
        key = str(candidate)
        if key in seen:
            continue
        seen.add(key)
        if candidate.exists() and candidate.is_file() and is_nifti_path(candidate) and path_role_hint(candidate) != "label_map" and candidate.resolve() != label_path.resolve():
            unique.append(candidate)
    return unique


def spine_asset_candidates(ct_path: Path, suffix: str) -> list[Path]:
    candidates: list[Path] = []
    name = ct_path.name
    replacements = {
        "_dir-ax_ct.nii.gz": f"_dir-ax_{suffix}",
        "_ct.nii.gz": f"_{suffix}",
        "-ct.nii.gz": f"-{suffix}",
        ".nii.gz": f"_{suffix}",
        ".nii": f"_{suffix}",
    }
    for old, new in replacements.items():
        if name.endswith(old):
            candidates.append(ct_path.with_name(name[: -len(old)] + new))
            break
    else:
        candidates.append(ct_path.with_name(f"{ct_path.stem}_{suffix}"))

    text = str(ct_path)
    if "/rawdata/" in text:
        derivative_text = text.replace("/rawdata/", "/derivatives/")
        derivative_path = Path(derivative_text)
        derivative_name = derivative_path.name
        for old, new in replacements.items():
            if derivative_name.endswith(old):
                candidates.append(derivative_path.with_name(derivative_name[: -len(old)] + new))
                break
    subject = next((part for part in reversed(ct_path.parts) if part.lower().startswith("sub-")), "")
    for parent in [ct_path.parent, *ct_path.parents[:6]]:
        for root_name in ("derivatives", "labels", "labelsTr", "segmentations"):
            root = parent / root_name
            if root.is_dir():
                roots = [root / subject] if subject and (root / subject).is_dir() else []
                roots.append(root)
                for root_dir in roots:
                    candidates.extend(root_dir.glob(f"{subject}*{suffix}")) if subject else None
                    candidates.extend(root_dir.glob(f"*{suffix}"))
    seen: set[str] = set()
    unique: list[Path] = []
    for candidate in candidates:
        key = str(candidate)
        if key in seen:
            continue
        seen.add(key)
        if candidate.exists() and candidate.is_file():
            unique.append(candidate)
    return unique


def find_spine_asset(ct_path: Path, suffix: str) -> Path | None:
    candidates = spine_asset_candidates(ct_path, suffix)
    return candidates[0] if candidates else None


def detect_volume_type(volume: np.ndarray, path: Path | None = None, img: sitk.Image | None = None) -> dict:
    finite_values = _finite_values(volume)
    if finite_values.size == 0:
        return {"volumeType": "unknown", "labelLike": False, "uniqueCount": 0, "integerCategoryRatio": 0.0}
    sample = finite_values if finite_values.size <= 200_000 else finite_values[:: max(1, finite_values.size // 200_000)]
    unique_values = np.unique(sample)
    vmin = float(np.min(finite_values))
    vmax = float(np.max(finite_values))
    rounded = np.round(sample)
    integer_ratio = float(np.mean(np.isclose(sample, rounded, atol=1e-4)))
    role = path_role_hint(path) if path else "unknown"
    dtype = np.asarray(volume).dtype
    pixel_text = img.GetPixelIDTypeAsString().lower() if img is not None else ""
    small_discrete = unique_values.size <= 64 and vmin >= 0 and vmax <= 255 and integer_ratio > 0.995
    label_like = (
        small_discrete
        or (role == "label_map" and unique_values.size <= 256 and integer_ratio > 0.98 and vmin >= 0 and vmax <= 255)
        or (np.issubdtype(dtype, np.unsignedinteger) and unique_values.size <= 128 and vmax <= 255 and role != "image")
    )
    if label_like:
        volume_type = "label_map"
    elif vmin < -300 and vmax > 500 and unique_values.size > 256 and vmax <= 5000:
        volume_type = "ct_hu"
    elif "signed" in pixel_text and vmin < -300 and vmax > 300:
        volume_type = "ct_hu"
    else:
        volume_type = "normalized_image"
    return {
        "volumeType": volume_type,
        "labelLike": volume_type == "label_map",
        "uniqueCount": int(unique_values.size),
        "integerCategoryRatio": integer_ratio,
        "pathRoleHint": role,
    }


def nifti_scaling(img: sitk.Image) -> dict:
    def value_for(*keys: str) -> str:
        for key in keys:
            if img.HasMetaDataKey(key):
                return img.GetMetaData(key)
        return ""

    return {
        "scl_slope": value_for("scl_slope", "scl_slope "),
        "scl_inter": value_for("scl_inter", "scl_inter "),
        "rescaleSlope": value_for("0028|1053"),
        "rescaleIntercept": value_for("0028|1052"),
    }


def value_diagnostics(volume: np.ndarray, img: sitk.Image | None = None) -> dict:
    finite_values = _finite_values(volume)
    if finite_values.size == 0:
        return {
            "rawRange": [0.0, 0.0],
            "validRange": [0.0, 0.0],
            "rawPercentiles": {},
            "validPercentiles": {},
            "uniqueSample": [],
            "slopeIntercept": nifti_scaling(img) if img is not None else {},
        }
    valid = finite_values[finite_values > CT_BACKGROUND_THRESHOLD]
    if valid.size == 0:
        valid = finite_values
    sample = finite_values if finite_values.size <= STATS_SAMPLE_SIZE else finite_values[:: max(1, finite_values.size // STATS_SAMPLE_SIZE)]
    unique = np.unique(sample)
    percentiles = [1, 5, 50, 95, 99]
    raw_percentiles = {f"p{p}": float(np.percentile(finite_values, p)) for p in percentiles}
    valid_percentiles = {f"p{p}": float(np.percentile(valid, p)) for p in percentiles}
    return {
        "rawRange": [float(np.min(finite_values)), float(np.max(finite_values))],
        "validRange": [float(np.min(valid)), float(np.max(valid))],
        "rawPercentiles": raw_percentiles,
        "validPercentiles": valid_percentiles,
        "uniqueSample": [float(v) for v in unique[:32]],
        "uniqueSampleCount": int(unique.size),
        "slopeIntercept": nifti_scaling(img) if img is not None else {},
    }


@lru_cache(maxsize=RAW_VOLUME_CACHE_SIZE)
def _load_raw_cached_inner(input_path: str) -> tuple[sitk.Image, np.ndarray, str]:
    root = safe_resolve_path(input_path)
    started = time_monotonic_ms()
    img = read_image_from_path(root)
    volume = sitk.GetArrayFromImage(img)
    guard_volume_size(root, volume)
    logger.info(
        "[VOLUME_LOAD] raw path=%s shape=%s dtype=%s bytes=%s elapsedMs=%s",
        root,
        list(volume.shape),
        str(volume.dtype),
        int(volume.nbytes),
        time_monotonic_ms() - started,
    )
    return img, volume, str(root)


def guard_volume_size(path: Path, volume: np.ndarray) -> None:
    if volume.ndim < 3:
        raise ValueError(f"Unsupported CT volume dimensions for {path}: {volume.shape}")
    if int(volume.size) > MAX_VOLUME_VOXELS or int(volume.nbytes) > MAX_VOLUME_BYTES:
        raise MemoryError(
            "影像体积超过服务保护限制: "
            f"path={path}, shape={list(volume.shape)}, dtype={volume.dtype}, bytes={int(volume.nbytes)}, "
            f"maxBytes={MAX_VOLUME_BYTES}, maxVoxels={MAX_VOLUME_VOXELS}"
        )


def time_monotonic_ms() -> int:
    return int(time.monotonic() * 1000)


def load_raw_cached(input_path: str) -> tuple[sitk.Image, np.ndarray, str]:
    resolved = str(safe_resolve_path(input_path))
    with _key_lock(_RAW_LOAD_LOCKS, resolved):
        return _load_raw_cached_inner(resolved)


def read_image_from_path(root: Path) -> sitk.Image:
    source_nifti = False
    if root.is_file():
        if not is_nifti_path(root) and root.name.startswith("._"):
            raise FileNotFoundError(f"Unsupported hidden metadata file: {root}")
        source_nifti = is_nifti_path(root)
        img = sitk.ReadImage(str(root))
    elif any(root.glob("*.dcm")):
        img = read_dicom_series(root)
    else:
        mhd = root / "1.mhd"
        nii = root / "result.nii.gz"
        dcm = root / "CT Plain"
        if mhd.exists():
            img = sitk.ReadImage(str(mhd))
        elif nii.exists():
            source_nifti = True
            img = sitk.ReadImage(str(nii))
        elif dcm.exists():
            img = read_dicom_series(dcm)
        else:
            raise FileNotFoundError(f"No CT input found under {root}")
    if source_nifti:
        img = orient_nifti_canonical(img)
    return img


def resolve_primary_volume(input_path: str) -> dict:
    img, volume, resolved_text = load_raw_cached(input_path)
    resolved = Path(resolved_text)
    detection = detect_volume_type(volume, resolved, img)
    if detection["volumeType"] != "label_map":
        return {
            "img": img,
            "volume": volume,
            "resolvedPath": resolved,
            "requestedPath": safe_resolve_path(input_path),
            "requestedRole": detection["volumeType"],
            "labelOverlayPath": "",
            "inputWasLabel": False,
            "missingOriginalCt": False,
            "detection": detection,
            "labelDiagnostics": {},
        }
    for candidate in candidate_image_paths_for_label(resolved):
        try:
            ct_img, ct_volume, ct_resolved_text = load_raw_cached(str(candidate))
            ct_detection = detect_volume_type(ct_volume, Path(ct_resolved_text), ct_img)
            if ct_detection["volumeType"] != "label_map":
                return {
                    "img": ct_img,
                    "volume": ct_volume,
                    "resolvedPath": Path(ct_resolved_text),
                    "requestedPath": resolved,
                    "requestedRole": "label_map",
                    "labelOverlayPath": str(resolved),
                    "inputWasLabel": True,
                    "missingOriginalCt": False,
                    "detection": ct_detection,
                    "labelDiagnostics": value_diagnostics(volume, img),
                }
        except Exception:
            continue
    raise OriginalCtNotFoundError(resolved)


@lru_cache(maxsize=CT_VOLUME_CACHE_SIZE)
def _load_ct_cached_inner(input_path: str) -> tuple[sitk.Image, np.ndarray]:
    resolved = resolve_primary_volume(input_path)
    return resolved["img"], resolved["volume"]


def load_ct_cached(input_path: str) -> tuple[sitk.Image, np.ndarray]:
    resolved = str(safe_resolve_path(input_path))
    with _key_lock(_CT_LOAD_LOCKS, resolved):
        return _load_ct_cached_inner(resolved)


@lru_cache(maxsize=16)
def image_info(input_path: str) -> dict:
    requested_path = safe_resolve_path(input_path)
    try:
        requested_img, requested_volume, requested_text = load_raw_cached(str(requested_path))
        requested_detection = detect_volume_type(requested_volume, Path(requested_text), requested_img)
    except Exception:
        requested_detection = {"volumeType": "unknown"}
    logger.info("[IMAGE_REQUEST] caseId: -")
    logger.info("[IMAGE_REQUEST] seriesId: -")
    logger.info("[IMAGE_REQUEST] requestedPath: %s", requested_path)
    resolved_input = resolve_primary_volume(input_path)
    img = resolved_input["img"]
    volume = resolved_input["volume"]
    resolved = resolved_input["resolvedPath"]
    source_type = "nifti" if is_nifti_path(resolved) or (resolved.is_dir() and (resolved / "result.nii.gz").exists()) else "dicom"
    spacing = list(img.GetSpacing())
    direction = list(img.GetDirection())
    origin = list(img.GetOrigin())
    size = list(img.GetSize())
    intensity = intensity_info(volume, resolved, img)
    diagnostics = value_diagnostics(volume, img)
    label_diagnostics = resolved_input.get("labelDiagnostics") or {}
    spine = spine_metadata_for_volume(resolved, volume.shape)
    crop = auto_crop_bbox(volume, intensity)
    if spine.get("autoCrop", {}).get("enabled"):
        crop = spine["autoCrop"]
    label_overlay_path = resolved_input["labelOverlayPath"] or spine.get("maskPath", "")
    logger.info(
        "[IMAGE_RESOLVE] requestedRole: %s",
        resolved_input.get("requestedRole") or requested_detection.get("volumeType", "unknown"),
    )
    logger.info("[IMAGE_RESOLVE] resolvedCtPath: %s", resolved)
    logger.info("[IMAGE_RESOLVE] labelOverlayPath: %s", label_overlay_path)
    logger.info(
        "[NIFTI] selected file=%s requested=%s classified role=%s volumeType=%s shape=%s dtype=%s rawRange=%s validRange=%s percentiles=%s uniqueSample=%s slopeIntercept=%s",
        resolved,
        resolved_input["requestedPath"],
        intensity.get("pathRoleHint", ""),
        intensity["volumeType"],
        list(volume.shape),
        str(volume.dtype),
        diagnostics["rawRange"],
        diagnostics["validRange"],
        diagnostics["validPercentiles"],
        diagnostics["uniqueSample"],
        diagnostics["slopeIntercept"],
    )
    return {
        "size": size,
        "spacing": spacing,
        "origin": origin,
        "direction": direction,
        "pixelType": img.GetPixelIDTypeAsString(),
        "shape": list(volume.shape),
        "dtype": str(volume.dtype),
        "min": float(np.min(volume)),
        "max": float(np.max(volume)),
        "sourceType": source_type,
        "dataRole": "labelMap" if intensity["volumeType"] == "label_map" else ("ct" if intensity["volumeType"] == "ct_hu" else "image"),
        "isLabelMap": intensity["volumeType"] == "label_map",
        "isHU": intensity["volumeType"] == "ct_hu",
        "minValue": float(np.min(volume)),
        "maxValue": float(np.max(volume)),
        "validMin": diagnostics["validRange"][0],
        "validMax": diagnostics["validRange"][1],
        "diagnostics": diagnostics,
        "filePath": str(resolved),
        "requestedPath": str(resolved_input["requestedPath"]),
        "resolvedImagePath": str(resolved),
        "resolvedCtPath": str(resolved),
        "renderBaseImage": str(resolved),
        "requestedRole": resolved_input.get("requestedRole") or requested_detection.get("volumeType", "unknown"),
        "resolvedVolumeType": intensity["volumeType"],
        "labelOverlayPath": label_overlay_path,
        "hasLabelMap": bool(label_overlay_path),
        "inputWasLabel": resolved_input["inputWasLabel"],
        "missingOriginalCt": False,
        "loadableAsPrimary": intensity["volumeType"] != "label_map",
        "volumeType": intensity["volumeType"],
        "baseImageRole": intensity["volumeType"],
        "dataStatusMessage": "",
        "intensity": intensity,
        "intensityMin": intensity["min"],
        "intensityMax": intensity["max"],
        "isHu": intensity["isHu"],
        "windowSuggestion": intensity["window"],
        "windowSource": intensity["windowSource"],
        "labelLike": intensity["labelLike"],
        "warnings": intensity["warnings"],
        "rangeKind": intensity["rangeKind"],
        "bodyPartHint": infer_body_part_hint(resolved),
        "spineMode": spine.get("enabled", False),
        "spine": spine,
        "orientation": {
            "canonical": "".join(CANONICAL_ORIENTATION),
            "labels": list(CANONICAL_ORIENTATION),
            "direction": direction,
            "origin": origin,
        },
        "sourceVersion": f"{resolved.name}:{int(resolved.stat().st_mtime) if resolved.exists() else 0}",
        "labelRange": label_diagnostics.get("rawRange"),
        "labelDiagnostics": label_diagnostics,
        "spacingAwareMpr": True,
        "backgroundThreshold": CT_BACKGROUND_THRESHOLD,
        "autoCrop": crop,
        "affineFallback": {
            "spacing": spacing,
            "origin": origin,
            "direction": direction,
            "size": size,
        },
    }


def _finite_values(volume: np.ndarray) -> np.ndarray:
    arr = np.asarray(volume)
    flat = arr.ravel()
    if flat.size > STATS_SAMPLE_SIZE:
        flat = flat[:: max(1, flat.size // STATS_SAMPLE_SIZE)]
    values = flat.astype(np.float32, copy=False)
    return values[np.isfinite(values)]


def get_valid_ct_voxels(volume: np.ndarray) -> np.ndarray:
    valid = _finite_values(volume)
    return valid[valid > CT_BACKGROUND_THRESHOLD]


def infer_body_part_hint(path: Path) -> str:
    text = str(path).lower()
    if any(keyword.lower() in text for keyword in SPINE_KEYWORDS):
        return "spine"
    if any(keyword in text for keyword in ("lung", "chest", "thorax", "pulmonary", "肺", "胸")):
        return "lung"
    if any(keyword in text for keyword in ("brain", "head", "cq500", "脑", "头", "颅")):
        return "brain"
    return ""


def intensity_info(volume: np.ndarray, path: Path | None = None, img: sitk.Image | None = None) -> dict:
    finite_values = _finite_values(volume)
    values = get_valid_ct_voxels(volume)
    if values.size == 0:
        values = finite_values
    if values.size == 0:
        return {
            "min": 0.0,
            "max": 0.0,
            "p1": 0.0,
            "p99": 1.0,
            "isHu": False,
            "labelLike": False,
            "volumeType": "normalized_image",
            "uniqueCount": 0,
            "integerCategoryRatio": 0.0,
            "window": {"ww": 1.0, "wl": 0.5},
            "windowSource": "fallback",
            "rangeKind": "empty",
            "warnings": ["图像无有效强度值。"],
        }

    raw_min = float(np.min(finite_values)) if finite_values.size else float(np.min(values))
    raw_max = float(np.max(finite_values)) if finite_values.size else float(np.max(values))
    vmin = float(np.min(values))
    vmax = float(np.max(values))
    p1 = float(np.percentile(values, 1))
    p99 = float(np.percentile(values, 99))
    p995 = float(np.percentile(values, 99.5))
    sample = values if values.size <= 2_000_000 else values[:: max(1, values.size // 2_000_000)]
    unique_values = np.unique(sample)
    detection = detect_volume_type(volume, path, img)
    label_like = detection["volumeType"] == "label_map"
    has_hu_padding = raw_min >= -4096 and p99 > 1000
    has_hu_air_to_bone_range = vmin >= -1200 and p1 < 200 and p99 > 250
    is_hu = detection["volumeType"] == "ct_hu" or (raw_max <= 4000 and (vmax - vmin) > 500 and (has_hu_air_to_bone_range or has_hu_padding) and not label_like)
    if is_hu:
        range_kind = "ct_hu"
    elif vmin >= -0.05 and vmax <= 1.05:
        range_kind = "normalized_0_1"
    elif vmin >= -1 and vmax <= 255:
        range_kind = "normalized_0_255"
    elif vmin >= -10 and vmax <= 4095:
        range_kind = "normalized_0_4095"
    else:
        range_kind = "non_hu_float"
    warnings: list[str] = []
    if label_like:
        warnings.append("图像强度值离散且数量很少，可能是 mask/label，不建议按普通 CT 原图渲染。")
    elif not is_hu:
        warnings.append("图像强度范围不像标准 CT HU，建议使用 p1/p99 自动窗宽窗位。")
    if p995 <= p1:
        p1, p995 = vmin, vmax if vmax > vmin else vmin + 1.0
    auto_ww = max(float(p995 - p1), 1.0)
    auto_wl = float((p1 + p995) / 2.0)
    window_source = "hu_standard_range" if is_hu else "percentile_p1_p99_5"
    return {
        "min": vmin,
        "max": vmax,
        "rawMin": raw_min,
        "rawMax": raw_max,
        "p1": p1,
        "p99": p99,
        "p995": p995,
        "isHu": is_hu,
        "labelLike": label_like,
        "uniqueCount": int(detection.get("uniqueCount", unique_values.size)),
        "integerCategoryRatio": detection.get("integerCategoryRatio", 0.0),
        "pathRoleHint": detection.get("pathRoleHint", "unknown"),
        "volumeType": detection["volumeType"],
        "rangeKind": range_kind,
        "window": {"ww": auto_ww, "wl": auto_wl},
        "windowSource": window_source,
        "warnings": warnings,
    }


def apply_window(slice_2d: np.ndarray, ww: float, wl: float) -> np.ndarray:
    ww = max(float(ww), 1.0)
    wl = float(wl)
    vmin = wl - ww / 2.0
    vmax = wl + ww / 2.0
    image = np.nan_to_num(slice_2d.astype(np.float32, copy=False), nan=vmin, posinf=vmax, neginf=vmin)
    out = np.clip(image, vmin, vmax)
    return (out - vmin) / max(vmax - vmin, 1e-8)


def filter_slice(slice_2d: np.ndarray, mode: str, variance: float) -> np.ndarray:
    itk_2d = sitk.GetImageFromArray(slice_2d.astype(np.float32))
    if mode == "gaussian":
        out = sitk.DiscreteGaussian(itk_2d, variance=float(variance))
    elif mode == "median":
        k = max(1, int(round(float(variance) * 2)))
        out = sitk.Median(itk_2d, [k, k])
    else:
        out = itk_2d
    return sitk.GetArrayFromImage(out)


def edge_slice(slice_2d: np.ndarray, method: str, threshold: float) -> np.ndarray:
    itk_2d = sitk.GetImageFromArray(slice_2d.astype(np.float32))
    if method == "canny":
        edge = sitk.CannyEdgeDetection(
            itk_2d,
            lowerThreshold=max(0.0, float(threshold) * 0.5),
            upperThreshold=max(0.0, float(threshold)),
            variance=1.0,
        )
    elif method == "laplacian":
        edge = sitk.Laplacian(itk_2d)
    else:
        edge = sitk.SobelEdgeDetection(itk_2d)
    return sitk.GetArrayFromImage(edge)


def threshold_slice(slice_2d: np.ndarray, low: float, high: float) -> np.ndarray:
    return ((slice_2d >= low) & (slice_2d <= high)).astype(np.float32)


def view_plane(volume: np.ndarray, plane: Literal["axial", "coronal", "sagittal"], index: int) -> np.ndarray:
    if plane == "coronal":
        i = max(0, min(int(index), volume.shape[1] - 1))
        return np.flipud(volume[:, i, :])
    if plane == "sagittal":
        i = max(0, min(int(index), volume.shape[2] - 1))
        return np.flipud(volume[:, :, i])
    i = max(0, min(int(index), volume.shape[0] - 1))
    return volume[i, :, :]


def auto_crop_slice(slice_2d: np.ndarray, margin_ratio: float = 0.12) -> np.ndarray:
    arr = np.asarray(slice_2d)
    finite = arr[np.isfinite(arr) & (arr > CT_BACKGROUND_THRESHOLD)]
    if finite.size == 0:
        return slice_2d
    vmin = float(np.min(finite))
    vmax = float(np.max(finite))
    if vmax <= vmin:
        return slice_2d
    p1 = float(np.percentile(finite, 1))
    p99 = float(np.percentile(finite, 99))
    if vmin <= -900 and vmax >= 300:
        threshold = -700.0
    else:
        threshold = p1 + max((p99 - p1) * 0.04, (vmax - vmin) * 0.01)
    mask = arr > threshold
    if int(mask.sum()) < max(32, arr.size * 0.002):
        mask = arr > (vmin + (vmax - vmin) * 0.02)
    coords = np.argwhere(mask)
    if coords.size == 0:
        return slice_2d
    y0, x0 = coords.min(axis=0)
    y1, x1 = coords.max(axis=0) + 1
    height, width = arr.shape[:2]
    margin_y = max(8, int(round((y1 - y0) * margin_ratio)))
    margin_x = max(8, int(round((x1 - x0) * margin_ratio)))
    y0 = max(0, int(y0) - margin_y)
    y1 = min(height, int(y1) + margin_y)
    x0 = max(0, int(x0) - margin_x)
    x1 = min(width, int(x1) + margin_x)
    if (y1 - y0) >= height * 0.92 and (x1 - x0) >= width * 0.92:
        return slice_2d
    if (y1 - y0) < 16 or (x1 - x0) < 16:
        return slice_2d
    return slice_2d[y0:y1, x0:x1]


def auto_crop_bbox(volume: np.ndarray, intensity: dict, margin_ratio: float = 0.12) -> dict:
    arr = np.asarray(volume)
    finite_mask = np.isfinite(arr)
    body_mask = finite_mask & (arr > CT_BACKGROUND_THRESHOLD)
    if not finite_mask.any():
        return {"enabled": False, "bbox": None, "marginRatio": margin_ratio, "reason": "empty"}
    if not body_mask.any():
        return {"enabled": False, "bbox": None, "marginRatio": margin_ratio, "reason": "no_valid_ct_voxels"}
    if intensity.get("labelLike"):
        return {"enabled": False, "bbox": None, "marginRatio": margin_ratio, "reason": "label_like"}
    values = arr[body_mask]
    vmin = float(np.min(values))
    vmax = float(np.max(values))
    if vmax <= vmin:
        return {"enabled": False, "bbox": None, "marginRatio": margin_ratio, "reason": "flat"}
    p1 = float(intensity.get("p1", np.percentile(values, 1)))
    p99 = float(intensity.get("p99", np.percentile(values, 99)))
    threshold = -700.0 if intensity.get("isHu") else p1 + max((p99 - p1) * 0.04, (vmax - vmin) * 0.01)
    mask = body_mask & (arr > threshold)
    if int(mask.sum()) < max(256, arr.size * 0.001):
        mask = body_mask & (arr > (vmin + (vmax - vmin) * 0.02))
    coords = np.argwhere(mask)
    if coords.size == 0:
        return {"enabled": False, "bbox": None, "marginRatio": margin_ratio, "reason": "no_foreground"}
    starts = coords.min(axis=0)
    ends = coords.max(axis=0) + 1
    shape = np.array(arr.shape)
    margins = np.maximum(2, np.round((ends - starts) * margin_ratio).astype(int))
    starts = np.maximum(0, starts - margins)
    ends = np.minimum(shape, ends + margins)
    bbox = {
        "z": [int(starts[0]), int(ends[0])],
        "y": [int(starts[1]), int(ends[1])],
        "x": [int(starts[2]), int(ends[2])],
    }
    cropped_shape = [int(ends[i] - starts[i]) for i in range(3)]
    return {"enabled": True, "bbox": bbox, "shape": cropped_shape, "marginRatio": margin_ratio, "threshold": float(threshold)}


def expand_bbox_from_coords(coords: np.ndarray, shape: tuple[int, ...], margin_ratio: float = 0.18, min_margin: int = 10) -> dict:
    starts = coords.min(axis=0)
    ends = coords.max(axis=0) + 1
    shape_arr = np.array(shape)
    margins = np.maximum(min_margin, np.round((ends - starts) * margin_ratio).astype(int))
    starts = np.maximum(0, starts - margins)
    ends = np.minimum(shape_arr, ends + margins)
    bbox = {
        "z": [int(starts[0]), int(ends[0])],
        "y": [int(starts[1]), int(ends[1])],
        "x": [int(starts[2]), int(ends[2])],
    }
    return {
        "enabled": True,
        "bbox": bbox,
        "shape": [int(ends[i] - starts[i]) for i in range(3)],
        "marginRatio": margin_ratio,
    }


def bbox_from_mask(mask_path: Path | None, shape: tuple[int, ...]) -> dict | None:
    if mask_path is None:
        return None
    try:
        _mask_img, mask, _resolved = load_raw_cached(str(mask_path))
    except Exception as exc:
        logger.warning("[SPINE] mask bbox load failed path=%s error=%s", mask_path, exc)
        return None
    if mask.shape != shape:
        logger.warning("[SPINE] mask shape mismatch path=%s mask=%s ct=%s", mask_path, list(mask.shape), list(shape))
        return None
    coords = np.argwhere(np.asarray(mask) > 0)
    if coords.size == 0:
        return None
    bbox = expand_bbox_from_coords(coords, shape, margin_ratio=0.16, min_margin=12)
    bbox["source"] = "vertebra-mask"
    bbox["labelVoxelCount"] = int(coords.shape[0])
    return bbox


def canonical_index(value: float, size: int, source_direction: str, target_direction: str) -> int:
    idx = int(round(float(value)))
    source = (source_direction or target_direction).upper()
    target = target_direction.upper()
    if source != target:
        idx = size - 1 - idx
    return max(0, min(size - 1, idx))


def load_vertebra_centers(ctd_path: Path | None, shape: tuple[int, ...]) -> dict:
    if ctd_path is None:
        return {"path": "", "direction": list(CANONICAL_ORIENTATION), "centers": []}
    try:
        with ctd_path.open("r", encoding="utf-8") as handle:
            raw = json.load(handle)
    except Exception as exc:
        logger.warning("[SPINE] ctd load failed path=%s error=%s", ctd_path, exc)
        return {"path": str(ctd_path), "direction": list(CANONICAL_ORIENTATION), "centers": []}
    direction = list(CANONICAL_ORIENTATION)
    rows = raw if isinstance(raw, list) else raw.get("centroids", [])
    if rows and isinstance(rows[0], dict) and rows[0].get("direction"):
        direction = [str(v).upper() for v in rows[0].get("direction", CANONICAL_ORIENTATION)[:3]]
        rows = rows[1:]
    centers: list[dict] = []
    for row in rows:
        try:
            if isinstance(row, dict):
                label = int(row.get("label", row.get("id", row.get("vertebra", 0))))
                x = float(row.get("x", row.get("X")))
                y = float(row.get("y", row.get("Y")))
                z = float(row.get("z", row.get("Z")))
            elif isinstance(row, (list, tuple)) and len(row) >= 4:
                label = int(row[0])
                x, y, z = float(row[1]), float(row[2]), float(row[3])
            else:
                continue
        except Exception:
            continue
        ix = canonical_index(x, shape[2], direction[0] if len(direction) > 0 else "R", "R")
        iy = canonical_index(y, shape[1], direction[1] if len(direction) > 1 else "A", "A")
        iz = canonical_index(z, shape[0], direction[2] if len(direction) > 2 else "S", "S")
        centers.append(
            {
                "label": label,
                "name": f"椎体标签{label}",
                "sourceVoxel": {"x": x, "y": y, "z": z},
                "index": {"x": ix, "y": iy, "z": iz},
                "planes": {"sagittal": ix, "coronal": iy, "axial": iz},
            }
        )
    centers.sort(key=lambda item: item["index"]["z"])
    return {"path": str(ctd_path), "direction": direction, "centers": centers}


def bbox_from_centers(centers: list[dict], shape: tuple[int, ...]) -> dict | None:
    if not centers:
        return None
    coords = np.array([[item["index"]["z"], item["index"]["y"], item["index"]["x"]] for item in centers], dtype=np.int32)
    bbox = expand_bbox_from_coords(coords, shape, margin_ratio=0.34, min_margin=32)
    bbox["source"] = "vertebra-centers"
    return bbox


def infer_spine_anatomy(path: Path, ctd: dict, mask_path: Path | None) -> str:
    text = str(path).lower()
    if "lumbar" in text or "l-spine" in text or "lumbosacral" in text or "腰" in text:
        return "lumbar"
    labels = [int(item.get("label", 0)) for item in ctd.get("centers", [])]
    if labels and min(labels) >= 20 and max(labels) <= 24:
        return "lumbar"
    if labels and len(labels) >= 8:
        return "whole-spine"
    if mask_path is not None or "verse" in text or "sub-gl" in text:
        return "unknown-spine"
    return ""


def spine_metadata_for_volume(resolved: Path, shape: tuple[int, ...]) -> dict:
    mask_path = find_spine_asset(resolved, "seg-vert_msk.nii.gz")
    ctd_path = find_spine_asset(resolved, "seg-subreg_ctd.json")
    snapshot_path = find_spine_asset(resolved, "seg-vert_snp.png")
    ctd = load_vertebra_centers(ctd_path, shape)
    bbox = bbox_from_mask(mask_path, shape) or bbox_from_centers(ctd["centers"], shape)
    anatomy = infer_spine_anatomy(resolved, ctd, mask_path)
    enabled = bool(anatomy or bbox or ctd["centers"])
    return {
        "enabled": enabled,
        "anatomy": anatomy or "unknown-spine",
        "canonicalOrientation": list(CANONICAL_ORIENTATION),
        "maskPath": str(mask_path) if mask_path else "",
        "ctdPath": str(ctd_path) if ctd_path else "",
        "snapshotPath": str(snapshot_path) if snapshot_path else "",
        "centroidDirection": ctd["direction"],
        "centers": ctd["centers"],
        "centerCount": len(ctd["centers"]),
        "autoCrop": bbox or {"enabled": False, "bbox": None, "source": "none"},
        "focusModes": ["full", "spine", "vertebra"] if enabled else ["full"],
    }


def view_plane_cropped(volume: np.ndarray, plane: Literal["axial", "coronal", "sagittal"], index: int, bbox: dict | None = None) -> np.ndarray:
    if not bbox:
        return view_plane(volume, plane, index)
    z0, z1 = bbox["z"]
    y0, y1 = bbox["y"]
    x0, x1 = bbox["x"]
    if plane == "coronal":
        i = max(0, min(int(index), volume.shape[1] - 1))
        return np.flipud(volume[z0:z1, i, x0:x1])
    if plane == "sagittal":
        i = max(0, min(int(index), volume.shape[2] - 1))
        return np.flipud(volume[z0:z1, y0:y1, i])
    i = max(0, min(int(index), volume.shape[0] - 1))
    return volume[i, y0:y1, x0:x1]


def plane_spacing(spacing: tuple[float, ...] | list[float], plane: str) -> tuple[float, float]:
    x = float(spacing[0]) if len(spacing) > 0 else 1.0
    y = float(spacing[1]) if len(spacing) > 1 else 1.0
    z = float(spacing[2]) if len(spacing) > 2 else 1.0
    if plane == "coronal":
        return x, z
    if plane == "sagittal":
        return y, z
    return x, y


def resample_display_aspect(img: np.ndarray, spacing: tuple[float, float], nearest: bool = False, max_dim: int = 1800) -> np.ndarray:
    if img.size == 0:
        return img
    height, width = img.shape[:2]
    sx, sy = spacing
    target_w = max(1, int(round(width * max(sx, 1e-6))))
    target_h = max(1, int(round(height * max(sy, 1e-6))))
    scale = min(float(max_dim) / max(target_w, target_h, 1), 1.0)
    target_w = max(1, int(round(target_w * scale)))
    target_h = max(1, int(round(target_h * scale)))
    if abs(target_w - width) < 2 and abs(target_h - height) < 2:
        return img
    mode = "RGB" if img.ndim == 3 else "L"
    arr = np.clip(img, 0.0, 1.0)
    pil = Image.fromarray((arr * 255).astype(np.uint8), mode=mode)
    resample = Image.Resampling.NEAREST if nearest else Image.Resampling.BILINEAR
    resized = pil.resize((target_w, target_h), resample=resample)
    out = np.asarray(resized).astype(np.float32) / 255.0
    return out


def resample_label_aspect(mask: np.ndarray, spacing: tuple[float, float], max_dim: int = 1800) -> np.ndarray:
    if mask.size == 0:
        return mask
    height, width = mask.shape[:2]
    sx, sy = spacing
    target_w = max(1, int(round(width * max(float(sx), 1e-6))))
    target_h = max(1, int(round(height * max(float(sy), 1e-6))))
    scale = min(float(max_dim) / max(target_w, target_h, 1), 1.0)
    target_w = max(1, int(round(target_w * scale)))
    target_h = max(1, int(round(target_h * scale)))
    if abs(target_w - width) < 2 and abs(target_h - height) < 2:
        return mask
    labels = np.asarray(mask)
    image = Image.fromarray(labels.astype(np.uint16), mode="I;16")
    resized = image.resize((target_w, target_h), resample=Image.Resampling.NEAREST)
    return np.asarray(resized)


def overlay_mask(gray: np.ndarray, mask: np.ndarray | None) -> np.ndarray:
    if mask is None:
        return gray
    rgb = np.stack([gray, gray, gray], axis=-1)
    palette = np.array(
        [
            [0.0, 0.0, 0.0],
            [0.95, 0.18, 0.22],
            [0.16, 0.65, 0.98],
            [0.12, 0.78, 0.42],
            [0.98, 0.68, 0.12],
            [0.62, 0.35, 0.95],
            [0.95, 0.36, 0.75],
            [0.2, 0.82, 0.78],
            [0.9, 0.5, 0.2],
            [0.55, 0.78, 0.18],
            [0.35, 0.48, 0.98],
            [0.86, 0.28, 0.4],
            [0.2, 0.72, 0.55],
        ],
        dtype=np.float32,
    )
    labels = np.asarray(mask)
    m = labels > 0
    if not np.any(m):
        return rgb
    colors = palette[np.mod(labels.astype(np.int32), len(palette))]
    alpha = 0.38
    rgb[m] = rgb[m] * (1.0 - alpha) + colors[m] * alpha
    return rgb


def load_mask_slice(mask_path: str | None, plane: str, index: int, target_shape: tuple[int, ...], bbox: dict | None = None) -> np.ndarray | None:
    if not mask_path:
        return None
    path = safe_resolve_path(mask_path)
    if not path.exists():
        return None
    try:
        _mask_img, mask, _resolved = load_raw_cached(str(path))
    except Exception:
        return None
    if mask.shape != target_shape:
        return None
    return view_plane_cropped(mask, plane, index, bbox)


def render_array_png(img: np.ndarray, title: str = "", cmap: str = "gray") -> bytes:
    if not title and cmap == "gray":
        arr = np.clip(img, 0.0, 1.0)
        if arr.ndim == 3:
            encoded = np.rint(arr * 255.0).astype(np.uint8)
            image = Image.fromarray(encoded, mode="RGB")
        else:
            encoded = np.rint(arr * 255.0).astype(np.uint8)
            image = Image.fromarray(encoded, mode="L")
        buffer = BytesIO()
        image.save(buffer, format="PNG", optimize=True)
        return buffer.getvalue()
    fig, ax = plt.subplots(figsize=(6.5, 6.5), facecolor="white")
    if img.ndim == 3:
        ax.imshow(np.clip(img, 0.0, 1.0))
    else:
        ax.imshow(img, cmap=cmap, vmin=0.0, vmax=1.0)
    if title:
        ax.set_title(title)
    ax.axis("off")
    fig.tight_layout(pad=0)
    buffer = BytesIO()
    fig.savefig(buffer, format="png", dpi=150, bbox_inches="tight", pad_inches=0)
    plt.close(fig)
    return buffer.getvalue()


def slice_png(
    input_path: str,
    plane: str,
    index: int,
    ww: float,
    wl: float,
    filter_mode: str,
    variance: float,
    result_mode: str,
    edge_method: str,
    edge_threshold: float,
    threshold_low: float | None,
    threshold_high: float | None,
    overlay_mask_path: str | None,
    auto_window: bool = False,
    auto_crop: bool = False,
) -> bytes:
    started = time_monotonic_ms()
    itk_img, volume = load_ct_cached(input_path)
    info = image_info(input_path)
    intensity = info.get("intensity") or intensity_info(volume)
    bbox = info.get("autoCrop", {}).get("bbox") if auto_crop and result_mode == "normal" else None
    base = view_plane_cropped(volume, plane, index, bbox).astype(np.float32, copy=False)
    if auto_crop and result_mode == "normal":
        if bbox is None:
            base = auto_crop_slice(base)
    if auto_window:
        suggested = intensity["window"]
        ww = float(suggested["ww"])
        wl = float(suggested["wl"])
    lower = float(wl) - float(ww) / 2.0
    upper = float(wl) + float(ww) / 2.0
    logger.debug(
        "[WINDOW] input=%s plane=%s index=%s WW/WL=%s/%s lower/upper=%s/%s inputRange=%s/%s volumeType=%s autoWindow=%s autoCrop=%s",
        input_path,
        plane,
        index,
        ww,
        wl,
        lower,
        upper,
        float(np.nanmin(base)) if base.size else 0.0,
        float(np.nanmax(base)) if base.size else 0.0,
        intensity.get("volumeType"),
        auto_window,
        auto_crop,
    )
    filtered = filter_slice(base, filter_mode, variance)
    if result_mode == "edge":
        shown = apply_window(edge_slice(filtered, edge_method, edge_threshold), 1.0, 0.2)
    elif result_mode == "threshold":
        low = wl - ww / 4 if threshold_low is None else threshold_low
        high = wl + ww / 4 if threshold_high is None else threshold_high
        shown = threshold_slice(filtered, low, high)
    else:
        shown = apply_window(filtered, ww, wl)
    spacing = plane_spacing(itk_img.GetSpacing(), plane)
    shown = resample_display_aspect(shown, spacing, nearest=False)
    mask = load_mask_slice(overlay_mask_path, plane, index, volume.shape, bbox)
    if mask is not None and mask.shape[:2] == base.shape[:2]:
        mask = resample_label_aspect(mask, spacing)
    display = overlay_mask(shown, mask)
    content = render_array_png(display)
    logger.debug(
        "[SLICE_RENDER] input=%s plane=%s index=%s shape=%s dtype=%s bytes=%s elapsedMs=%s cacheRaw=%s cacheCt=%s",
        input_path,
        plane,
        index,
        list(volume.shape),
        str(volume.dtype),
        int(volume.nbytes),
        time_monotonic_ms() - started,
        _load_raw_cached_inner.cache_info(),
        _load_ct_cached_inner.cache_info(),
    )
    return content


@lru_cache(maxsize=SLICE_CACHE_SIZE)
def _cached_slice_png_inner(
    input_path: str,
    plane: str,
    index: int,
    ww: float,
    wl: float,
    filter_mode: str,
    variance: float,
    result_mode: str,
    edge_method: str,
    edge_threshold: float,
    threshold_low: float | None,
    threshold_high: float | None,
    overlay_mask_path: str,
    auto_window: bool,
    auto_crop: bool,
) -> bytes:
    return slice_png(
        input_path,
        plane,
        index,
        ww,
        wl,
        filter_mode,
        variance,
        result_mode,
        edge_method,
        edge_threshold,
        threshold_low,
        threshold_high,
        overlay_mask_path or None,
        auto_window,
        auto_crop,
    )


def cached_slice_png(
    input_path: str,
    plane: str,
    index: int,
    ww: float,
    wl: float,
    filter_mode: str,
    variance: float,
    result_mode: str,
    edge_method: str,
    edge_threshold: float,
    threshold_low: float | None,
    threshold_high: float | None,
    overlay_mask_path: str | None,
    auto_window: bool = False,
    auto_crop: bool = False,
) -> bytes:
    key = normalized_slice_key(
        input_path,
        plane,
        index,
        ww,
        wl,
        filter_mode,
        variance,
        result_mode,
        edge_method,
        edge_threshold,
        threshold_low,
        threshold_high,
        overlay_mask_path,
        auto_window,
        auto_crop,
    )
    with _key_lock(_SLICE_RENDER_LOCKS, key):
        return _cached_slice_png_inner(*key)


def normalized_slice_key(
    input_path: str,
    plane: str,
    index: int,
    ww: float,
    wl: float,
    filter_mode: str,
    variance: float,
    result_mode: str,
    edge_method: str,
    edge_threshold: float,
    threshold_low: float | None,
    threshold_high: float | None,
    overlay_mask_path: str | None,
    auto_window: bool = False,
    auto_crop: bool = False,
) -> tuple:
    normalized_input = str(safe_resolve_path(input_path))
    normalized_overlay = str(safe_resolve_path(overlay_mask_path)) if overlay_mask_path else ""
    return (
        normalized_input,
        str(plane).lower(),
        int(index),
        _norm_float(ww),
        _norm_float(wl),
        str(filter_mode or "none").lower(),
        _norm_float(variance),
        str(result_mode or "normal").lower(),
        str(edge_method or "sobel").lower(),
        _norm_float(edge_threshold),
        _norm_float(threshold_low),
        _norm_float(threshold_high),
        normalized_overlay,
        bool(auto_window),
        bool(auto_crop),
    )


def slice_render_lock(key: tuple) -> threading.Lock:
    return _key_lock(_SLICE_RENDER_LOCKS, key)


def cached_slice_png_by_key(key: tuple) -> bytes:
    return _cached_slice_png_inner(*key)


def histogram_png(input_path: str, plane: str, index: int, filter_mode: str, variance: float) -> bytes:
    _img, volume = load_ct_cached(input_path)
    base = view_plane(volume, plane, index).astype(np.float32, copy=False)
    filtered = filter_slice(base, filter_mode, variance)
    values = filtered[np.isfinite(filtered) & (filtered > CT_BACKGROUND_THRESHOLD)]
    if values.size == 0:
        values = np.array([0.0], dtype=np.float32)
    fig, ax = plt.subplots(figsize=(7, 4.5))
    ax.hist(values.ravel(), bins=120, color="#2f80ed")
    ax.set_title("HU histogram")
    ax.set_xlabel("HU")
    ax.set_ylabel("count")
    fig.tight_layout()
    buffer = BytesIO()
    fig.savefig(buffer, format="png", dpi=150)
    plt.close(fig)
    return buffer.getvalue()


def build_3d_mask(volume: np.ndarray, low: float, high: float, opening_radius: int, closing_radius: int, min_size: int) -> np.ndarray:
    bin_mask = ((volume >= low) & (volume <= high)).astype(np.uint8)
    itk_mask = sitk.GetImageFromArray(bin_mask)
    if opening_radius > 0:
        itk_mask = sitk.BinaryMorphologicalOpening(itk_mask, [int(opening_radius)] * 3)
    if closing_radius > 0:
        itk_mask = sitk.BinaryMorphologicalClosing(itk_mask, [int(closing_radius)] * 3)
    if min_size > 0:
        cc = sitk.ConnectedComponent(itk_mask)
        cc = sitk.RelabelComponent(cc, minimumObjectSize=int(min_size))
        itk_mask = sitk.BinaryThreshold(cc, 1, 10_000_000, 1, 0)
    return sitk.GetArrayFromImage(itk_mask).astype(np.uint8)


def build_metal_artifact_mask(
    volume: np.ndarray,
    hu_low: int,
    hu_high: int,
    grad_th: float,
    opening_radius: int,
    closing_radius: int,
    min_size: int,
) -> np.ndarray:
    img = sitk.GetImageFromArray(volume.astype(np.float32))
    binary = sitk.BinaryThreshold(img, lowerThreshold=hu_low, upperThreshold=hu_high, insideValue=1, outsideValue=0)
    grad = sitk.GradientMagnitude(img)
    grad_mask = sitk.BinaryThreshold(grad, lowerThreshold=grad_th, upperThreshold=1e9, insideValue=1, outsideValue=0)
    mask = sitk.And(binary, grad_mask)
    if opening_radius > 0:
        mask = sitk.BinaryMorphologicalOpening(mask, [int(opening_radius)] * 3)
    if closing_radius > 0:
        mask = sitk.BinaryMorphologicalClosing(mask, [int(closing_radius)] * 3)
    if min_size > 0:
        cc = sitk.ConnectedComponent(mask)
        cc = sitk.RelabelComponent(cc, minimumObjectSize=int(min_size))
        mask = sitk.BinaryThreshold(cc, 1, 10_000_000, 1, 0)
    return sitk.GetArrayFromImage(mask).astype(np.uint8)


def write_mask_like(mask: np.ndarray, input_path: str, output_path: Path) -> Path:
    img, _volume = load_ct_cached(input_path)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    mask_img = sitk.GetImageFromArray(mask.astype(np.uint8))
    mask_img.SetOrigin(img.GetOrigin())
    mask_img.SetSpacing(img.GetSpacing())
    mask_img.SetDirection(img.GetDirection())
    sitk.WriteImage(mask_img, str(output_path))
    return output_path


def save_montage(input_path: str, out_path: Path, ww: float = 350, wl: float = 50) -> Path:
    _img, volume = load_ct_cached(input_path)
    z = volume.shape[0]
    indices = np.linspace(max(0, int(z * 0.1)), min(z - 1, int(z * 0.9)), 9, dtype=int)
    fig, axes = plt.subplots(3, 3, figsize=(12, 12), facecolor="#efefef")
    for ax, i in zip(axes.flatten(), indices):
        ax.imshow(apply_window(volume[i], ww, wl), cmap="gray")
        ax.set_title(f"slice {int(i)}")
        ax.axis("off")
    fig.suptitle("CT axial report", fontsize=18)
    fig.tight_layout()
    out_path.parent.mkdir(parents=True, exist_ok=True)
    fig.savefig(out_path, dpi=180)
    plt.close(fig)
    return out_path


def _sanitize_render_mode(render_mode: str | None) -> str:
    return RENDER_MODE_ALIASES.get(str(render_mode or "auto").strip().lower(), "auto")


def _sanitize_quality(quality: str | None) -> str:
    value = str(quality or "standard").strip().lower()
    return value if value in RENDER_QUALITY else "standard"


def _volume_sample(volume: np.ndarray, limit: int = 600_000) -> np.ndarray:
    finite = _finite_values(volume)
    if finite.size <= limit:
        return finite
    return finite[:: max(1, finite.size // limit)]


def _validate_reconstruction_volume(volume: np.ndarray, spacing: tuple[float, ...] | list[float], input_path: str) -> dict:
    arr = np.asarray(volume)
    if arr.ndim != 3:
        raise RuntimeError("影像数据维度异常，三维重建需要三维体数据。")
    if min(arr.shape) < 4:
        raise RuntimeError(f"影像体数据过薄或维度过小，无法重建：shape={list(arr.shape)}。")
    sample = _volume_sample(arr)
    if sample.size == 0:
        raise RuntimeError("影像体数据没有有效体素，无法进行三维重建。")
    if float(np.nanmax(sample)) <= float(np.nanmin(sample)):
        raise RuntimeError("影像强度范围为空，无法提取三维结构。")
    safe_spacing = []
    for value in list(spacing)[:3]:
        try:
            numeric = float(value)
        except Exception:
            numeric = 1.0
        safe_spacing.append(numeric if np.isfinite(numeric) and numeric > 0 else 1.0)
    while len(safe_spacing) < 3:
        safe_spacing.append(1.0)
    detection = detect_volume_type(arr, Path(input_path), None)
    if detection["volumeType"] == "label_map":
        raise RuntimeError("当前文件疑似分割标签或 mask，不能作为原始 CT 进行三维重建。")
    return {
        "shape": list(arr.shape),
        "dtype": str(arr.dtype),
        "min": float(np.nanmin(sample)),
        "max": float(np.nanmax(sample)),
        "spacing": safe_spacing,
        "detection": detection,
        "sample": sample,
    }


def _infer_render_target(input_path: str, render_mode: str, volume: np.ndarray, detection: dict) -> str:
    if render_mode != "auto":
        return render_mode
    text = str(input_path).lower()
    if any(token in text for token in SPINE_KEYWORDS):
        return "bone"
    if any(token in text for token in LUNG_KEYWORDS):
        return "lung"
    if any(token in text for token in BRAIN_KEYWORDS):
        return "skull"
    if detection.get("volumeType") == "ct_hu":
        sample = _volume_sample(volume, 250_000)
        if sample.size:
            p05, p95 = np.percentile(sample, [5, 95])
            if p05 < -700 and p95 > 300:
                return "lung"
            if p95 > 500:
                return "bone"
    return "soft"


def _render_step(shape: tuple[int, ...], quality: str) -> int:
    max_dim = int(max(shape))
    quality_cfg = RENDER_QUALITY[_sanitize_quality(quality)]
    target = int(quality_cfg["max_dim"])
    step = max(1, int(np.ceil(max_dim / float(target))))
    return min(6, step + int(quality_cfg["extra_step"]))


def _candidate_isos(volume: np.ndarray, target: str, bone_iso: float, soft_iso: float, detection: dict) -> list[dict]:
    sample = _volume_sample(volume)
    valid = sample[sample > CT_BACKGROUND_THRESHOLD]
    if valid.size == 0:
        valid = sample
    vmin = float(np.min(valid))
    vmax = float(np.max(valid))
    percentiles = {p: float(np.percentile(valid, p)) for p in (35, 50, 60, 70, 80, 85, 90, 92, 95, 98)}

    def inside(value: float) -> bool:
        return np.isfinite(value) and vmin < float(value) < vmax

    def add(items: list[dict], iso: float, name: str, color: str, opacity: float) -> None:
        if inside(iso) and all(abs(float(item["iso"]) - float(iso)) > 1e-3 for item in items):
            items.append({"iso": float(iso), "name": name, "color": color, "opacity": float(opacity)})

    items: list[dict] = []
    hu_like = detection.get("volumeType") == "ct_hu"
    if hu_like:
        if target in {"bone", "skull"}:
            for iso in (bone_iso, 350, 250, 180, 500, percentiles[90]):
                add(items, iso, "骨性结构", "rgb(242,242,238)", 0.76)
            add(items, soft_iso, "软组织参考", "rgb(216,183,168)", 0.18)
        elif target == "lung":
            for iso in (220, 320, bone_iso, 160, percentiles[92]):
                add(items, iso, "胸廓/高密度结构", "rgb(242,242,238)", 0.62)
            for iso in (-650, -550, -450, percentiles[35]):
                add(items, iso, "肺实质边界", "rgb(143,196,255)", 0.24)
            add(items, soft_iso, "软组织参考", "rgb(216,183,168)", 0.16)
        elif target == "soft":
            for iso in (soft_iso, 40, 70, percentiles[70], percentiles[80], bone_iso):
                add(items, iso, "软组织", "rgb(216,183,168)", 0.30)
            add(items, 250, "骨性参考", "rgb(242,242,238)", 0.55)
        else:
            for iso in (soft_iso, bone_iso, 250, percentiles[75], percentiles[90]):
                add(items, iso, "自适应结构", "rgb(208,220,235)", 0.45)
    else:
        for iso in (percentiles[80], percentiles[70], percentiles[90], percentiles[60], percentiles[95]):
            add(items, iso, "自适应结构", "rgb(208,220,235)", 0.52)
    return items


def _extract_surface(grid: "pv.ImageData", iso: float, max_faces: int):
    mesh = grid.contour([float(iso)], scalars="HU")
    if mesh.n_cells <= 0 or mesh.n_points <= 0:
        return None
    tri = mesh.triangulate()
    if tri.n_cells <= 0 or tri.n_points <= 0:
        return None
    if tri.n_cells > max_faces:
        ratio = max(0.02, min(1.0, max_faces / float(tri.n_cells)))
        try:
            tri = tri.decimate_pro(1.0 - ratio, preserve_topology=True)
        except TypeError:
            tri = tri.decimate_pro(1.0 - ratio)
        if tri.n_cells <= 0 or tri.n_points <= 0:
            return None
    return tri


def _pyvista_color(value: str):
    text = str(value or "").strip()
    if text.lower().startswith("rgb(") and text.endswith(")"):
        parts = [part.strip() for part in text[4:-1].split(",")]
        if len(parts) == 3:
            try:
                return tuple(max(0, min(255, int(float(part)))) for part in parts)
            except Exception:
                return "white"
    return text or "white"


def _mip_projection(volume: np.ndarray) -> np.ndarray:
    arr = np.asarray(volume, dtype=np.float32)
    finite = np.isfinite(arr)
    if not finite.any():
        raise RuntimeError("影像体数据没有有效体素，无法生成 MIP 预览。")
    arr = np.where(finite, arr, float(np.nanmin(arr[finite])))
    axial = np.max(arr, axis=0)
    coronal = np.max(arr, axis=1)
    sagittal = np.max(arr, axis=2)
    target_h = max(axial.shape[0], coronal.shape[0], sagittal.shape[0])
    panels = []
    for panel in (axial, coronal, sagittal):
        p01, p99 = np.percentile(panel, [1, 99])
        panel = np.clip((panel - p01) / max(1e-6, p99 - p01), 0, 1)
        if panel.shape[0] != target_h:
            scale = target_h / float(panel.shape[0])
            new_w = max(1, int(round(panel.shape[1] * scale)))
            panel = np.asarray(Image.fromarray((panel * 255).astype(np.uint8)).resize((new_w, target_h), Image.BILINEAR), dtype=np.float32) / 255.0
        panels.append(panel)
    gap = np.full((target_h, 8), 0.05, dtype=np.float32)
    return np.concatenate([panels[0], gap, panels[1], gap, panels[2]], axis=1)


def _mip_png(volume: np.ndarray, title: str) -> bytes:
    return render_array_png(_mip_projection(volume), title=title, cmap="gray")


def static_3d_png(
    input_path: str,
    mask_path: str | None,
    bone_iso: float,
    soft_iso: float,
    soft_opacity: float,
    bg: str,
    render_mode: str = "auto",
    quality: str = "standard",
) -> bytes:
    img, volume = load_ct_cached(input_path)
    spacing = img.GetSpacing()
    profile = _validate_reconstruction_volume(volume, spacing, input_path)
    target = _infer_render_target(input_path, _sanitize_render_mode(render_mode), volume, profile["detection"])
    quality = _sanitize_quality(quality)
    if not HAS_PYVISTA or target == "volume":
        return _mip_png(volume, f"三维体绘制/MIP 预览：{target}")

    z, y, x = volume.shape
    step = _render_step(volume.shape, quality)
    vol = volume[::step, ::step, ::step].astype(np.float32, copy=False)
    spacing_ds = (float(profile["spacing"][0]) * step, float(profile["spacing"][1]) * step, float(profile["spacing"][2]) * step)
    grid = _pyvista_grid(vol, spacing_ds)
    candidates = _candidate_isos(vol, target, bone_iso, soft_iso, profile["detection"])
    max_faces = int(RENDER_QUALITY[quality]["max_faces"])
    plotter = pv.Plotter(window_size=(1200, 720), off_screen=True)
    mesh_count = 0
    try:
        plotter.set_background(bg)
        for candidate in candidates[:8]:
            try:
                mesh = _extract_surface(grid, candidate["iso"], max_faces)
                if mesh is not None and mesh.n_points > 0:
                    plotter.add_mesh(mesh, color=_pyvista_color(candidate["color"]), opacity=candidate["opacity"], smooth_shading=True)
                    mesh_count += 1
                    if mesh_count >= 2:
                        break
            except Exception as exc:
                logger.info("static 3d iso skipped input=%s iso=%s error=%s", input_path, candidate["iso"], exc)
        if mask_path and Path(mask_path).exists():
            try:
                mask = sitk.GetArrayFromImage(sitk.ReadImage(mask_path))
                if mask.shape == (z, y, x) and mask.sum() > 0:
                    m = mask[::step, ::step, ::step].astype(np.float32, copy=False)
                    mgrid = _pyvista_grid(m, spacing_ds)
                    mesh = _extract_surface(mgrid, 0.5, max_faces // 2)
                    if mesh is not None and mesh.n_points > 0:
                        plotter.add_mesh(mesh, color="red", opacity=0.9)
                        mesh_count += 1
            except Exception as exc:
                logger.info("static 3d mask skipped input=%s error=%s", input_path, exc)
        if mesh_count == 0:
            logger.warning(
                "static 3d empty surface input=%s target=%s quality=%s shape=%s range=%s-%s",
                input_path,
                target,
                quality,
                profile["shape"],
                profile["min"],
                profile["max"],
            )
            return _mip_png(volume, "等值面为空，已切换为 MIP 预览")
        plotter.add_axes(line_width=2)
        plotter.camera_position = "iso"
        plotter.reset_camera()
        rendered = plotter.screenshot(filename=None, return_img=True, window_size=[1200, 720])
        return render_array_png(rendered.astype(np.float32) / 255.0)
    finally:
        try:
            plotter.close()
        except Exception:
            pass


def _pyvista_grid(volume: np.ndarray, spacing: tuple[float, float, float]) -> "pv.ImageData":
    z, y, x = volume.shape
    grid = pv.ImageData(dimensions=(x, y, z))
    grid.spacing = spacing
    grid["HU"] = volume.transpose(2, 1, 0).ravel(order="F")
    return grid


def _mesh_trace(
    grid: "pv.ImageData",
    iso: float,
    color: str,
    opacity: float,
    name: str,
    max_faces: int,
    center: tuple[float, float, float] = (0.0, 0.0, 0.0),
    max_points: int | None = None,
) -> go.Mesh3d | None:
    try:
        tri = _extract_surface(grid, iso, max_faces)
        if tri is None:
            return None
        faces = tri.faces.reshape(-1, 4)
        if faces.shape[0] > max_faces:
            stride = int(np.ceil(faces.shape[0] / max_faces))
            faces = faces[::stride]
        max_points = int(max_points or max(max_faces, 1))
        used = np.unique(faces[:, 1:4].reshape(-1))
        while used.size > max_points and faces.shape[0] > 128:
            faces = faces[::2]
            used = np.unique(faces[:, 1:4].reshape(-1))
        if faces.shape[0] <= 0 or used.size <= 0:
            return None
        remap = {int(old): idx for idx, old in enumerate(used.tolist())}
        compact_faces = np.vectorize(remap.__getitem__, otypes=[np.int32])(faces[:, 1:4])
        points = tri.points[used].astype(np.float32, copy=False)
        return go.Mesh3d(
            x=points[:, 0] - center[0],
            y=points[:, 1] - center[1],
            z=points[:, 2] - center[2],
            i=compact_faces[:, 0],
            j=compact_faces[:, 1],
            k=compact_faces[:, 2],
            color=color,
            opacity=opacity,
            name=name,
            flatshading=False,
            lighting=dict(ambient=0.30, diffuse=0.75, specular=0.25, roughness=0.50),
            lightposition=dict(x=120, y=120, z=240),
        )
    except Exception as exc:
        logger.info("plotly mesh trace skipped iso=%s name=%s error=%s", iso, name, exc)
        return None


def _plotly_mip_traces(volume: np.ndarray, spacing: tuple[float, float, float], center: tuple[float, float, float]) -> list:
    arr = np.asarray(volume, dtype=np.float32)
    max_dim = max(arr.shape)
    step = max(1, int(np.ceil(max_dim / 160.0)))
    v = arr[::step, ::step, ::step]
    sx, sy, sz = spacing[0] * step, spacing[1] * step, spacing[2] * step
    axial = np.max(v, axis=0)
    coronal = np.max(v, axis=1)
    sagittal = np.max(v, axis=2)

    def norm(panel: np.ndarray) -> np.ndarray:
        p01, p99 = np.percentile(panel, [1, 99])
        return np.clip((panel - p01) / max(1e-6, p99 - p01), 0, 1)

    z, y, x = v.shape
    x_coords = np.arange(x, dtype=np.float32) * sx - center[0]
    y_coords = np.arange(y, dtype=np.float32) * sy - center[1]
    z_coords = np.arange(z, dtype=np.float32) * sz - center[2]
    traces = [
        go.Surface(
            x=np.tile(x_coords, (y, 1)),
            y=np.tile(y_coords[:, None], (1, x)),
            z=np.full((y, x), z_coords[z // 2]),
            surfacecolor=norm(axial),
            colorscale="Gray",
            showscale=False,
            opacity=0.9,
            name="Axial MIP",
        ),
        go.Surface(
            x=np.tile(x_coords, (z, 1)),
            y=np.full((z, x), y_coords[y // 2]),
            z=np.tile(z_coords[:, None], (1, x)),
            surfacecolor=norm(coronal),
            colorscale="Gray",
            showscale=False,
            opacity=0.82,
            name="Coronal MIP",
        ),
        go.Surface(
            x=np.full((z, y), x_coords[x // 2]),
            y=np.tile(y_coords, (z, 1)),
            z=np.tile(z_coords[:, None], (1, y)),
            surfacecolor=norm(sagittal),
            colorscale="Gray",
            showscale=False,
            opacity=0.78,
            name="Sagittal MIP",
        ),
    ]
    return traces


def plotly_3d_html(
    input_path: str,
    mask_path: str | None,
    bone_iso: float,
    soft_iso: float,
    soft_opacity: float,
    bg: str,
    z_idx: int | None = None,
    y_idx: int | None = None,
    x_idx: int | None = None,
    render_mode: str = "auto",
    quality: str = "standard",
) -> str:
    img, volume = load_ct_cached(input_path)
    spacing = img.GetSpacing()
    profile = _validate_reconstruction_volume(volume, spacing, input_path)
    target = _infer_render_target(input_path, _sanitize_render_mode(render_mode), volume, profile["detection"])
    quality = _sanitize_quality(quality)
    step = _render_step(volume.shape, quality)
    vol = volume[::step, ::step, ::step].astype(np.float32, copy=False)
    spacing_ds = (float(profile["spacing"][0]) * step, float(profile["spacing"][1]) * step, float(profile["spacing"][2]) * step)
    center = (
        (vol.shape[2] - 1) * spacing_ds[0] / 2.0,
        (vol.shape[1] - 1) * spacing_ds[1] / 2.0,
        (vol.shape[0] - 1) * spacing_ds[2] / 2.0,
    )
    plotly_limits = PLOTLY_RENDER_QUALITY[quality]
    max_faces = int(plotly_limits["max_faces"])
    max_points = int(plotly_limits["max_points"])
    traces: list = []
    primary_trace_count = 0
    fallback_reason = ""

    if HAS_PYVISTA and target != "volume":
        grid = _pyvista_grid(vol, spacing_ds)
        candidates = _candidate_isos(vol, target, bone_iso, soft_iso, profile["detection"])
        used_isos: list[float] = []
        for candidate in candidates[:10]:
            trace = _mesh_trace(
                grid,
                candidate["iso"],
                candidate["color"],
                candidate["opacity"] if candidate["name"] != "软组织参考" else float(soft_opacity),
                f"{candidate['name']} ({candidate['iso']:.0f})",
                max_faces,
                center,
                max_points,
            )
            if trace is not None:
                traces.append(trace)
                primary_trace_count += 1
                used_isos.append(candidate["iso"])
                if len(traces) >= 2:
                    break
        logger.info(
            "plotly 3d surface input=%s target=%s quality=%s step=%s shape=%s range=%.2f-%.2f isos=%s traces=%s",
            input_path,
            target,
            quality,
            step,
            profile["shape"],
            profile["min"],
            profile["max"],
            [round(v, 2) for v in used_isos],
            len(traces),
        )
    elif not HAS_PYVISTA:
        fallback_reason = "PyVista 未安装，已切换为 MIP 体绘制预览"
    else:
        fallback_reason = "当前选择体绘制模式"

    if mask_path and Path(mask_path).exists():
        try:
            mask = sitk.GetArrayFromImage(sitk.ReadImage(mask_path))
            if mask.shape == volume.shape and mask.sum() > 0:
                mgrid = _pyvista_grid(mask[::step, ::step, ::step].astype(np.float32), spacing_ds)
                mask_trace = _mesh_trace(mgrid, 0.5, "rgb(230,55,50)", 0.95, "Mask", max_faces // 2, center, max_points // 2)
                if mask_trace is not None:
                    traces.append(mask_trace)
        except Exception:
            pass

    if z_idx is not None and y_idx is not None and x_idx is not None:
        zmax, ymax, xmax = volume.shape
        sx, sy, sz = spacing
        traces.append(
            go.Scatter3d(
                x=[np.clip(x_idx, 0, xmax - 1) * sx - center[0]],
                y=[np.clip(y_idx, 0, ymax - 1) * sy - center[1]],
                z=[np.clip(z_idx, 0, zmax - 1) * sz - center[2]],
                mode="markers",
                marker=dict(size=4, color="cyan"),
                name="MPR point",
            )
        )

    if primary_trace_count == 0:
        fallback_reason = fallback_reason or "当前阈值未提取到有效等值面，已切换为 MIP 体绘制预览"
        mip_traces = _plotly_mip_traces(vol, spacing_ds, center)
        traces = mip_traces + traces

    fig = go.Figure(data=traces)
    title = f"{target} / {quality}"
    if fallback_reason:
        title = f"{fallback_reason} · {title}"
    fig.update_layout(
        paper_bgcolor=bg,
        plot_bgcolor=bg,
        autosize=True,
        margin=dict(l=0, r=0, t=0, b=0),
        title=dict(text=title, x=0.02, y=0.98, font=dict(color="#d7e2f2", size=13)),
        scene=dict(
            bgcolor=bg,
            xaxis=dict(visible=False),
            yaxis=dict(visible=False),
            zaxis=dict(visible=False),
            aspectmode="data",
            camera=dict(eye=dict(x=1.7, y=1.7, z=1.25), center=dict(x=0, y=0, z=0)),
        ),
        legend=dict(x=0.01, y=0.99, bgcolor="rgba(0,0,0,0.25)", font=dict(color="white")),
    )
    body = fig.to_html(
        include_plotlyjs=True,
        full_html=False,
        config={"displaylogo": False, "responsive": True, "displayModeBar": True, "scrollZoom": True},
    )
    return (
        "<!doctype html><html><head><meta charset='utf-8'>"
        "<meta name='viewport' content='width=device-width,initial-scale=1'>"
        f"<style>html,body{{margin:0;padding:0;width:100%;height:100%;background:{bg};overflow:hidden;}}"
        ".plotly-graph-div,.js-plotly-plot,.plot-container,.svg-container{width:100vw!important;height:100vh!important;}"
        "</style>"
        "</head><body>"
        f"{body}"
        "<script>"
        "function fitPlot(){const plots=document.querySelectorAll('.plotly-graph-div');"
        "plots.forEach(el=>{el.style.width=window.innerWidth+'px';el.style.height=window.innerHeight+'px';"
        "if(window.Plotly){Plotly.relayout(el,{width:window.innerWidth,height:window.innerHeight,'scene.aspectmode':'data'});Plotly.Plots.resize(el);}});}"
        "window.addEventListener('load',()=>setTimeout(fitPlot,120));"
        "window.addEventListener('resize',()=>setTimeout(fitPlot,40));"
        "window.addEventListener('pagehide',()=>{document.querySelectorAll('.plotly-graph-div').forEach(el=>{if(window.Plotly)Plotly.purge(el);});});"
        "</script>"
        "</body></html>"
    )
