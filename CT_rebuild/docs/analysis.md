# Original Project Analysis

## Structure

```text
CT_python
├── README.md
├── pyproject.toml
├── requirements.txt
├── scripts
│   ├── check_env.sh
│   └── run_workstation.sh
└── src/ct_workstation
    ├── app.py
    ├── paths.py
    ├── tools/read_ct_with_simpleitk.py
    └── viewers
        ├── head_ct_vtk_viewer.py
        └── trame_ct_service.py
```

## Entry Points

- `src/ct_workstation/app.py`: Streamlit workstation.
- `src/ct_workstation/tools/read_ct_with_simpleitk.py`: command line SimpleITK read/process/export demo.
- `src/ct_workstation/viewers/head_ct_vtk_viewer.py`: local VTK 3D viewer.
- `src/ct_workstation/viewers/trame_ct_service.py`: optional Trame/Vue3 remote VTK viewer.

## Core Functions

- CT input discovery for MHD, NIfTI and DICOM series.
- CQ500 case discovery from `CQ500_orig/CQ500CT*`.
- CSV label loading from `reads.csv` and `prediction_probabilities.csv`.
- Window width/window level display.
- Gaussian and median filtering.
- Sobel, Canny and Laplacian edge detection.
- Threshold segmentation and 3D morphology.
- Metal artifact detection by HU range plus gradient magnitude.
- MPR axial/coronal/sagittal viewing.
- PNG/NIfTI/report export.
- Plotly/PyVista/VTK/Trame 3D display.

## Dependencies

Python dependencies are `matplotlib`, `numpy`, `plotly`, `pyvista`, `SimpleITK`, `streamlit`, `trame`, and `vtk`.

## Data Flow

Input data comes from:

```text
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data
```

Important subpaths:

- `CQ500/CQ500_orig`: 490 CQ500 case directories plus `reads.csv` and `prediction_probabilities.csv`.
- `CT artifact annotation/output`: per-case `artifact_mask.nii.gz` files.

Outputs are written under the project `out` directory as PNG and NIfTI files.

## Keep Python

SimpleITK, VTK, PyVista and medical volume operations should remain in Python. Rewriting those algorithms in Java would increase risk and reduce parity with the original project.

## Move to Services/UI

- Case discovery, CSV label parsing and OpenAPI documentation fit Spring Boot.
- The Streamlit UI can be rebuilt as Vue3 for a maintainable browser workstation.
- Image processing is exposed as a Python HTTP service instead of being embedded in Streamlit callbacks.
