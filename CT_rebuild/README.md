# CT Rebuild

This is the rebuilt CT workstation based on the original `CT_python` project.

## Original Inputs

Original project:

```text
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_python
```

Data source:

```text
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data
```

The rebuild does not overwrite `CT_python`.

## Structure

```text
CT_rebuild
├── backend
├── frontend
├── python-modules
├── database
├── docs
└── scripts
```

## Start

Create local runtime configuration once:

```bash
cp .env.example .env
```

Initialize or repair the local PostgreSQL database:

```bash
bash scripts/init_postgres.sh
bash scripts/check_postgres.sh
```

Terminal 1:

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
bash scripts/start_python.sh
```

Terminal 2:

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
bash scripts/start_backend.sh
```

Terminal 3:

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
bash scripts/start_frontend.sh
```

Open:

```text
http://127.0.0.1:5173
```

Swagger:

```text
http://127.0.0.1:8088/swagger-ui.html
```

## Functional Parity

Migrated from the original Streamlit app:

- CQ500 case discovery and CSV label/probability display.
- DICOM/MHD/NIfTI CT reading through SimpleITK.
- Window presets and custom window width/window level.
- Gaussian/median/no filtering.
- Axial/coronal/sagittal MPR display.
- Edge and threshold result modes.
- 3D threshold segmentation export.
- Metal artifact detection and mask export.
- Histogram, montage report, Plotly/PyVista interactive 3D preview and static 3D fallback.
- Optional Trame remote VTK viewer service for debugging.

## Optional PostgreSQL

The default run does not require a database. To initialize optional metadata tables:

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
createdb ct_rebuild
psql -d ct_rebuild -f database/schema.sql
```

## AI Provider Selection

AI Providers are selected by purpose, not by the first row in the settings list.

Supported purposes:

- `diagnosis`: AI diagnosis / imaging assistance.
- `record`: medical record writing.
- `report`: report drafting and polishing.
- `chat`: general Q&A.

When a provider is enabled, it becomes the default provider for its selected purposes. If another enabled provider already owns one of those purposes, that purpose is automatically removed from the older provider. This keeps each purpose mapped to at most one default provider while still allowing different providers for different purposes.

Examples:

- IKunCode can be default for `diagnosis` and `report`.
- OpenAI Compatible can be default for `chat` and `record`.
- If OpenAI Compatible is later enabled for `chat`, `chat` is removed from IKunCode automatically.

The settings page shows the effective provider for each purpose. Business AI calls always resolve the provider on the backend by purpose; the frontend never sends API keys or chooses providers from local storage.
# Security Notice

Do not commit `backend/config/ai-providers.local.json`, `.env`, generated archives, logs, `out/`, `target/`, `dist/`, `node_modules/`, or Python virtual environments. AI API keys must be configured through environment variables or a local ignored config file.

If a real AI API key was ever included in a shared source archive or committed file, rotate it in the provider console immediately. The application only displays masked keys such as `sk-****abcd`.
