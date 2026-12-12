# API

## Spring Boot

- `GET /api/health`
- `GET /api/config`
- `GET /api/cases?keyword=&page=1&size=30`
- `GET /api/cases/{caseId}`
- Swagger: `http://127.0.0.1:8088/swagger-ui.html`

## Python Imaging Service

- `GET /api/health`
- `GET /api/volume/info?inputPath=...`
- `GET /api/volume/slice.png?inputPath=...&plane=axial&index=0&ww=80&wl=40`
- `GET /api/volume/histogram.png?inputPath=...`
- `GET /api/render/static-3d.png?inputPath=...`
- `POST /api/segment/threshold`
- `POST /api/artifact/metal`
- `POST /api/export/montage`
