from __future__ import annotations

import os
import hashlib
import re
from pathlib import Path


# 默认目录跟随仓库结构，不写死开发机绝对路径：
#   <ct-workbench>/                      ← DEFAULT_PROJECT_ROOT
#   <ct-workbench>/data/                 ← DEFAULT_DATA_ROOT（影像数据，不入库）
DEFAULT_PROJECT_ROOT = Path(__file__).resolve().parents[3]
DEFAULT_DATA_ROOT = DEFAULT_PROJECT_ROOT / "data"


def data_root() -> Path:
    return Path(os.environ.get("CT_REBUILD_DATA_ROOT", str(DEFAULT_DATA_ROOT))).expanduser().resolve()


def project_root() -> Path:
    return Path(os.environ.get("CT_REBUILD_PROJECT_ROOT", str(DEFAULT_PROJECT_ROOT))).expanduser().resolve()


def cq500_root() -> Path:
    return data_root() / "CQ500" / "CQ500_orig"


def artifact_root() -> Path:
    return data_root() / "CT artifact annotation" / "output"


def default_output_root() -> Path:
    return project_root() / "out"


def allowed_roots() -> list[Path]:
    return [data_root(), default_output_root()]


def safe_resolve_path(value: str | Path, allowed: list[Path] | None = None, must_exist: bool = True) -> Path:
    if value is None or str(value).strip() == "":
        raise ValueError("路径不能为空")
    resolved = Path(value).expanduser().resolve()
    roots = [root.resolve() for root in (allowed or allowed_roots())]
    if must_exist and not resolved.exists():
        raise FileNotFoundError("路径不存在或不可访问")
    for root in roots:
        try:
            resolved.relative_to(root)
            return resolved
        except ValueError:
            continue
    raise ValueError("路径超出允许访问范围")


def safe_output_root(value: str | None = None) -> Path:
    root = default_output_root() if not value else Path(value).expanduser().resolve()
    allowed = default_output_root().resolve()
    try:
        root.relative_to(allowed)
    except ValueError as exc:
        raise ValueError("输出目录只能位于项目 out 目录内") from exc
    root.mkdir(parents=True, exist_ok=True)
    return root


def safe_slug(value: str | None, fallback: str = "unknown") -> str:
    text = value or fallback
    text = re.sub(r"[^0-9A-Za-z\u4e00-\u9fa5._-]+", "_", text.strip())
    text = text.strip("._-")
    return text[:80] or fallback


def stable_path_hash(*values: object) -> str:
    joined = "|".join("" if value is None else str(value) for value in values)
    return hashlib.sha256(joined.encode("utf-8")).hexdigest()[:12]
