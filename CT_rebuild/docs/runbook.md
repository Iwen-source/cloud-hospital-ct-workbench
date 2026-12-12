# Runbook

## Prerequisites

- JDK 17
- Maven
- Python 3.10+
- Node.js 18+

## Start Python Imaging Service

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

## Start Backend

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/backend
mvn spring-boot:run
```

## Start Frontend

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/frontend
npm install
npm run dev
```

Open `http://127.0.0.1:5173`.

## Validation

```bash
curl http://127.0.0.1:8088/api/health
curl http://127.0.0.1:8088/api/cases?page=1\&size=3
curl http://127.0.0.1:8018/api/health
```

## 3D Viewer

The workstation uses a Plotly/PyVista interactive 3D iframe by default. It does not require a websocket service and supports mouse drag rotation in the browser.

## Optional Trame 3D Viewer

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/python-modules
source .venv/bin/activate
export PYTHONPATH="$PWD/src"
python -m ct_rebuild_service.trame_ct_service \
  --input "/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data/CQ500/CQ500_orig/CQ500CT0 CQ500CT0/Unknown Study/CT Plain" \
  --host 127.0.0.1 \
  --port 9590 \
  --backend aiohttp \
  --idle-timeout 1800
```
