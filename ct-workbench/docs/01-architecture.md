# Architecture

The rebuilt project uses a pragmatic three-part architecture:

```text
Vue3 frontend -> Spring Boot metadata API -> CQ500 filesystem/CSV
Vue3 frontend -> Python imaging API       -> SimpleITK/VTK processing
```

## Technology Choices

Used:

- Spring Boot 3.2.4 and OpenAPI for metadata APIs.
- Vue 3, Pinia, Element Plus, Axios and ECharts for the workstation UI.
- Python FastAPI, SimpleITK, Matplotlib, PyVista, Plotly and VTK for imaging algorithms and interactive 3D preview.
- PostgreSQL SQL scripts for optional future metadata persistence.

Not used:

- JWT/MD5: the original project has no login or permission model.
- Redis: no session/cache requirement is present in the original workflow.
- Spring Cloud: there is no microservice boundary requiring registry, gateway or RPC.
- MyBatis/MyBatis-Plus: default runtime does not need a database.
- Spring AI: no model inference or AI prompt workflow exists in the original code.

## Modules

- `backend`: CQ500 case index, CSV label parsing, configuration and Swagger.
- `python-service`: CT reading, slice rendering, filtering, edge detection, segmentation, artifact detection, Plotly/PyVista 3D rendering and exports.
- `frontend`: browser workstation replacing Streamlit.
- `database`: optional PostgreSQL schema.
- `docs`: analysis, API and runbook.
