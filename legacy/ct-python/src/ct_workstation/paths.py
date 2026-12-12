from __future__ import annotations

import os
from pathlib import Path


def project_root() -> Path:
    return Path(__file__).resolve().parents[2]


def workstation_root() -> Path:
    return project_root()


def _first_existing_path(candidates: list[Path]) -> Path:
    for candidate in candidates:
        if candidate.exists():
            return candidate
    return candidates[0]


def _has_nonempty_file(path: Path) -> bool:
    return path.exists() and path.is_file() and path.stat().st_size > 0


def _is_readable_ct_input(path: Path) -> bool:
    if path.is_file():
        return _has_nonempty_file(path)
    if not path.is_dir():
        return False
    if any(file.is_file() and file.stat().st_size > 0 for file in path.glob("*.dcm")):
        return True
    if _has_nonempty_file(path / "1.mhd") or _has_nonempty_file(path / "result.nii.gz"):
        return True
    ct_plain_dir = path / "CT Plain"
    if ct_plain_dir.is_dir() and any(file.is_file() and file.stat().st_size > 0 for file in ct_plain_dir.glob("*.dcm")):
        return True
    return False


def data_root() -> Path:
    env_value = os.environ.get("CT_WORKSTATION_DATA_ROOT") or os.environ.get("CT_JUNIOR_DATA_ROOT")
    if env_value:
        return Path(env_value).expanduser().resolve()
    return project_root() / "data"


def sibling_ct_junior_root() -> Path:
    return project_root().parent / "CT_Junior"


def cq500_root() -> Path:
    return _first_existing_path(
        [
            data_root() / "raw" / "CQ500",
            sibling_ct_junior_root() / "03_datasets" / "CQ500" / "CQ500_orig",
            sibling_ct_junior_root() / "03_datasets" / "CQ500",
        ]
    )


def sample_data_root() -> Path:
    return _first_existing_path(
        [
            data_root() / "sample" / "simpleitk",
            sibling_ct_junior_root() / "01_ct_workstation" / "visualization" / "simpleitk",
        ]
    )


def sample_vtk_nrrd_path() -> Path:
    return _first_existing_path(
        [
            data_root() / "sample" / "vtk" / "brain_ct.nrrd",
            sibling_ct_junior_root() / "01_ct_workstation" / "visualization" / "vtk" / "brain_ct.nrrd",
        ]
    )


def viewer_root() -> Path:
    return project_root() / "src" / "ct_workstation" / "viewers"


def sample_ct_plain_dir() -> Path:
    return sample_data_root() / "CT Plain"


def default_ct_input_path() -> Path:
    candidates = [
        sample_ct_plain_dir(),
        sample_data_root(),
    ]
    for candidate in candidates:
        if _is_readable_ct_input(candidate):
            return candidate

    cq500_dir = cq500_root()
    if cq500_dir.exists():
        for case_dir in sorted(path for path in cq500_dir.iterdir() if path.is_dir()):
            study_dir = case_dir / "Unknown Study"
            if not study_dir.exists():
                continue
            preferred = study_dir / "CT Plain"
            if _is_readable_ct_input(preferred):
                return preferred
            for sequence_dir in sorted(path for path in study_dir.iterdir() if path.is_dir()):
                if _is_readable_ct_input(sequence_dir):
                    return sequence_dir

    return sample_data_root()


def artifact_annotation_data_root() -> Path:
    return data_root() / "processed" / "artifact_annotation"


def artifact_annotation_output_dir(name: str = "output_refined_v2") -> Path:
    return artifact_annotation_data_root() / name


def artifact_summary_csv(name: str = "output_refined_v2") -> Path:
    return artifact_annotation_output_dir(name) / "artifact_annotation_summary.csv"


def brainct_2d_data_root() -> Path:
    return data_root() / "processed" / "brainct_2d"


def brainct_2d_ct_dir() -> Path:
    return brainct_2d_data_root() / "CT"


def brainct_2d_mask_dir() -> Path:
    return brainct_2d_data_root() / "MASK"
