# CT Rebuild Python Imaging Service

This service keeps the original SimpleITK/VTK imaging logic in Python and exposes it through HTTP.

## Run

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/python-modules
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
export PYTHONPATH="$PWD/src"
export CT_REBUILD_DATA_ROOT=/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data
export CT_REBUILD_PROJECT_ROOT=/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
uvicorn ct_rebuild_service.main:app --host 127.0.0.1 --port 8018
```

The default frontend 3D preview uses Plotly/PyVista via `/api/render/plotly-3d.html`, so no websocket service is required.

Optional Trame 3D service:

```bash
python -m ct_rebuild_service.trame_ct_service \
  --input "/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data/CQ500/CQ500_orig/CQ500CT0 CQ500CT0/Unknown Study/CT Plain" \
  --host 127.0.0.1 \
  --port 9590 \
  --backend aiohttp \
  --idle-timeout 1800
```
