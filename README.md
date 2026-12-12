# 云医院 + CT 影像工作台一体化项目

## 仓库总览

本仓库是云医院业务系统与 CT 影像工作台的一体化项目，包含 Spring Cloud 医院后端、Vue 医院前端、独立版 CT_rebuild 工作台，以及原始 CT_python 工作站代码。

主要目录：

```text
CT_restruct
├── hospital/                  云医院 Vue 3 前端，端口 3000
├── hospital-backend/hospital/  云医院 Spring Cloud 后端，网关端口 8080
├── CT_rebuild/                独立 CT 影像工作台，前端 5173、后端 8088、Python 8018
├── CT_python/                 原 CT 工作站源码，只保留代码，不提交样例影像数据
├── ct_data/                   本地 CT/DICOM 数据目录，不提交到 Git
└── README.md                  根项目说明
```

合并版云医院启动方式：

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/hospital-backend/hospital
docker compose up -d
mvn clean package

cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/hospital
npm install
npm run dev
```

独立 CT 工作台启动方式：

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
bash scripts/init_postgres.sh
bash scripts/start_python.sh
bash scripts/start_backend.sh
bash scripts/start_frontend.sh
```

`ct_data/`、`CT_rebuild/ct_data/` 以及 DICOM、NIfTI、NRRD、RAW 等医学影像数据不会提交到 Git。运行 CT 功能前需要在本地准备数据，并通过环境变量或配置指向本地数据路径。

# CT_rebuild 项目启动指南

## 项目简介

`CT_rebuild` 是从原 `CT_python` 重建出来的 CT 影像工作站。当前项目由 Vue 3 前端、Spring Boot 后端、FastAPI Python 医学影像服务和 PostgreSQL 数据库组成，主要用于 CQ500 头颅 CT 病例浏览、二维切片/MPR、3D 预览、阈值分割、金属伪影检测、AI 辅助分析、病历/报告工作台。

项目根目录：

```text
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
```

目录结构：

```text
CT_rebuild
├── backend          Spring Boot 3.2.4 后端，端口 8088，提供病例、工作台、AI、设置、Swagger API
├── frontend         Vue 3 + Vite 前端，端口 5173，调用后端和 Python 影像服务
├── python-modules   FastAPI + SimpleITK/VTK/PyVista 影像服务，端口 8018
├── database         PostgreSQL 初始化 SQL：schema.sql、data.sql
├── scripts          当前推荐启动脚本：start_python.sh、start_backend.sh、start_frontend.sh
├── docs             架构、接口、部署、集成说明
├── out              Python 处理输出目录，包含分割、伪影、报告图和 Trame 日志
└── README.md        CT_rebuild 子项目旧说明；本文件是 CT_restruct 总启动说明
```

## 服务组成

| 服务 | 是否必须 | 作用 | 当前依据 |
| --- | --- | --- | --- |
| PostgreSQL | 必须 | 后端默认创建 PostgreSQL 数据源；数据库工作台直接查询 `medical_record`、`exam_order`、`imaging_study`、`dicom_file` 等表 | `backend/src/main/resources/application.yml`、`WorkbenchService.java` |
| Python 医学影像服务 | 必须 | 读取 DICOM/MHD/NIfTI，提供切片、直方图、3D HTML/PNG、阈值分割、金属伪影检测、Montage 导出、Trame 启停 API | `python-modules/src/ct_rebuild_service/main.py` |
| Spring Boot 后端 | 必须 | 提供 `/api/cases`、`/api/workbench`、`/api/ai`、`/api/settings`、`/api/config`、Swagger；连接 PostgreSQL 和 CQ500 文件系统 | `backend/pom.xml`、后端 Controller/Service |
| Vue 前端 | 必须 | 工作站 UI，访问后端 `8088` 和 Python `8018` | `frontend/package.json`、`frontend/src/api/client.js` |
| Redis | 不需要 | 当前代码没有 Redis 依赖或 Redis 调用；`.env.example` 中有 Redis 变量但未被当前源码使用 | 全文搜索源码、`pom.xml` |
| Trame 3D Viewer | 可选 | Python 服务可按需启动 `ct_rebuild_service.trame_ct_service`，默认端口 9590；当前默认 3D 预览使用 Plotly/PyVista HTML，不需要单独常驻启动 | `python-modules/README.md`、`main.py` |

## 环境要求

根据当前源码和配置，建议环境如下：

- Ubuntu/Linux 桌面环境
- JDK 17：后端 `pom.xml` 指定 `<java.version>17</java.version>`
- Maven 3.8+：后端启动脚本执行 `mvn spring-boot:run`
- Node.js 18+、npm：前端 Vite 5 / Vue 3
- Python 3.10+：Python 服务使用 FastAPI、SimpleITK、VTK、PyVista、Trame
- pip、venv：`scripts/start_python.sh` 会自动创建 `python-modules/.venv`
- PostgreSQL 14+：当前后端默认连接 `hospital_ct`

当前项目没有 Docker/Docker Compose 启动文件，也没有 `pyproject.toml`。

## 第一次运行

### 1. 初始化 PostgreSQL

后端默认数据库配置来自 `backend/src/main/resources/application.yml`：

```text
host: localhost
port: 5432
database: hospital_ct
username: user
password: root
```

如果本机还没有这个数据库和用户，先执行：

```bash
sudo systemctl start postgresql
sudo -u postgres psql -tc "SELECT 1 FROM pg_roles WHERE rolname='user'" | grep -q 1 || sudo -u postgres psql -c "CREATE ROLE \"user\" LOGIN PASSWORD 'root';"
sudo -u postgres psql -tc "SELECT 1 FROM pg_database WHERE datname='hospital_ct'" | grep -q 1 || sudo -u postgres createdb -O "user" hospital_ct
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
PGPASSWORD=root psql -h localhost -p 5432 -U user -d hospital_ct -f database/schema.sql
PGPASSWORD=root psql -h localhost -p 5432 -U user -d hospital_ct -f database/data.sql
```

`database/data.sql` 会创建一个本地样例工作流，`record_id = 100001`，并把影像路径指向 CQ500 文件系统样例。

### 2. Python 医学影像服务依赖

可以手动安装，也可以直接跳到“每次启动项目”使用脚本。脚本会自动创建虚拟环境并安装依赖。

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/python-modules
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
```

### 3. Backend 依赖

Maven 会在第一次启动或构建时下载依赖：

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/backend
mvn clean package
```

### 4. Frontend 依赖

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/frontend
npm install
```

## 每次启动项目

推荐使用 `scripts` 目录中的脚本启动。这是当前项目里维护的开发启动方式，命令短，并且 Python/前端脚本会自动补齐依赖。

### Terminal 1（PostgreSQL）

用途：启动后端依赖的 PostgreSQL 数据库。

```bash
sudo systemctl start postgresql
sudo systemctl status postgresql --no-pager
```

如果数据库已经在运行，这个终端可以关闭。

### Terminal 2（Python 医学影像服务）

用途：提供 CT 图像读取、切片、直方图、3D 预览、分割、伪影检测、导出等接口。

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
bash scripts/start_python.sh
```

脚本实际执行逻辑：

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/python-modules
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
export PYTHONPATH="$PWD/src"
export CT_REBUILD_DATA_ROOT="${CT_REBUILD_DATA_ROOT:-/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data}"
export CT_REBUILD_PROJECT_ROOT="${CT_REBUILD_PROJECT_ROOT:-/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild}"
uvicorn ct_rebuild_service.main:app --host "${CT_REBUILD_HOST:-127.0.0.1}" --port "${CT_REBUILD_PYTHON_PORT:-8018}"
```

### Terminal 3（Spring Boot 后端）

用途：提供业务 API、数据库工作台、CQ500 文件系统病例扫描、AI Provider 设置、Swagger。

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
export SERVER_PORT=8088
export POSTGRES_HOST=localhost
export POSTGRES_PORT=5432
export POSTGRES_DB=hospital_ct
export POSTGRES_USER=user
export POSTGRES_PASSWORD=root
export CT_DATA_PATH=/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data
export CT_PYTHON_SERVICE_URL=http://127.0.0.1:8018
export CT_FRONTEND_DEV_URL=http://127.0.0.1:5173
export CT_AUTH_ENABLED=false
export CT_AI_PROVIDER_SECRET=change_this_32_char_local_secret
bash scripts/start_backend.sh
```

`start_backend.sh` 本身只执行：

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/backend
mvn spring-boot:run
```

说明：Spring Boot 不会自动读取 `.env.example`。上面的 `export` 和 `application.yml` 默认值一致，便于复制启动；如果不使用设置页保存 AI Key，`CT_AI_PROVIDER_SECRET` 可以不配置。

### Terminal 4（Vue 前端）

用途：启动工作站 Web UI。

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
bash scripts/start_frontend.sh
```

脚本实际执行：

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/frontend
npm install
npm run dev
```

`frontend/package.json` 中的开发服务命令是：

```bash
vite --host 127.0.0.1 --port 5173
```

## 推荐启动顺序

```text
1. PostgreSQL
   ↓
2. Python 医学影像服务（127.0.0.1:8018）
   ↓
3. Spring Boot Backend（127.0.0.1:8088）
   ↓
4. Vue Frontend（127.0.0.1:5173）
   ↓
5. 浏览器访问前端
```

原因：后端启动时会初始化 PostgreSQL DataSource；前端启动后会请求后端 `/api/config`，再根据后端返回的 Python 服务地址请求 Python `/api/health`。

## 浏览器访问

```text
前端：
http://127.0.0.1:5173

Spring Boot Backend：
http://127.0.0.1:8088

后端健康检查：
http://127.0.0.1:8088/api/health

Swagger UI：
http://127.0.0.1:8088/swagger-ui.html
http://127.0.0.1:8088/swagger-ui/index.html

OpenAPI JSON：
http://127.0.0.1:8088/v3/api-docs

Python 医学影像服务：
http://127.0.0.1:8018

Python Health：
http://127.0.0.1:8018/api/health

可选 Trame Viewer：
http://127.0.0.1:9590/index.html
```

## AI 配置

当前 AI 支持两种配置来源。

### 方式 1：前端设置页配置（推荐）

入口：前端页面右上角“设置” → AI Provider。

当前设置页支持：

- Xiaomi MiMo 模板：`https://api.xiaomimimo.com/v1`、`mimo-v2.5-pro-ultraspeed`
- Ollama Local 模板：`http://127.0.0.1:11434/v1`、`qwen2.5`
- Custom OpenAI Compatible：任意 OpenAI-compatible 服务
- 类型下拉还包含 OpenAI、Other

IKunCode 当前源码里没有专用模板或特殊分支；如果它提供 OpenAI-compatible API，请选择 `Custom OpenAI Compatible`，填写对应 `baseUrl`、`model`、`apiKey`。

保存位置：

```text
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/backend/config/ai-providers.local.json
```

这个文件是本地配置文件，`scripts/package_source.sh` 会排除它，`scripts/clean.sh` 会删除它。

保存 API Key 时，后端要求设置：

```bash
export CT_AI_PROVIDER_SECRET=change_this_32_char_local_secret
```

`CT_AI_PROVIDER_SECRET` 至少 16 个字符，用于 AES/GCM 加密保存 API Key。没有这个变量时，设置页保存 Key 会失败或无法解密已有 Key。

AI 用途范围：

```text
diagnosis：AI诊疗 / 影像辅助
record：病历书写
report：报告生成
chat：问答助手
```

启用某个 Provider 后，它会成为所选用途的默认 Provider；如果其他 Provider 已启用相同用途，后端会自动移除旧 Provider 的重叠用途。

### 方式 2：后端环境变量配置

如果不使用设置页，可以在启动 Backend 前设置：

```bash
export AI_ENABLED=true
export OPENAI_BASE_URL=https://api.example.com/v1
export OPENAI_API_KEY=your_key
export OPENAI_MODEL=your_model
export OPENAI_TEMPERATURE=0.2
export AI_TIMEOUT_SECONDS=120
```

`application.yml` 默认 `AI_ENABLED=false`，所以不配置时 AI 调用会返回本地 mock/结构化辅助结果，不会调用外部模型。

## 数据源

默认 CT 数据根目录：

```text
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data
```

当前代码实际使用的主要路径：

```text
CQ500 原始病例：
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data/CQ500/CQ500_orig

CQ500 标签文件：
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data/CQ500/CQ500_orig/reads.csv
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data/CQ500/CQ500_orig/prediction_probabilities.csv

伪影标注输出：
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data/CT artifact annotation/output

Python 处理输出：
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/out
```

后端 CQ500 病例列表不是从数据库缓存读取，而是每次调用 `/api/cases` 时扫描：

```text
CT_DATA_PATH/CQ500/CQ500_orig/CQ500CT*/*
```

如何新增病例：

1. 把病例目录放入：

```text
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data/CQ500/CQ500_orig
```

2. 目录名需要包含 `CQ500CT数字`，例如：

```text
CQ500CT999 CQ500CT999
```

3. 病例内建议保持当前结构：

```text
CQ500CT999 CQ500CT999/Unknown Study/CT Plain
```

4. 如需标签/概率显示，更新同目录下的 `reads.csv` 和 `prediction_probabilities.csv`。

如何刷新/重新扫描：

- 前端刷新病例列表或刷新浏览器即可触发后端重新请求 `/api/cases`。
- 后端 `Cq500CatalogService` 没有持久缓存和手动重建索引命令。
- 如果新增数据后 Python 无法访问，确认路径在允许范围内：`CT_REBUILD_DATA_ROOT` 或项目 `out` 目录。

## 数据库

当前项目真正依赖 PostgreSQL。

后端默认连接信息：

```text
数据库：hospital_ct
用户：user
密码：root
端口：5432
JDBC：jdbc:postgresql://localhost:5432/hospital_ct
```

初始化 SQL：

```text
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/database/schema.sql
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/database/data.sql
```

初始化命令：

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
PGPASSWORD=root psql -h localhost -p 5432 -U user -d hospital_ct -f database/schema.sql
PGPASSWORD=root psql -h localhost -p 5432 -U user -d hospital_ct -f database/data.sql
```

数据库表包括两类：

- `ct_*` 表：为后续医院集成预留的 CT 患者、检查、序列、图像、AI 分析、报告、测量、标注等表。
- 单体工作台兼容表：`medical_record`、`exam_order`、`imaging_study`、`dicom_file`、`ai_report`、`ai_session`、`ai_message`。当前 `WorkbenchService` 实际查询这些表。

注意：病例浏览 `/api/cases` 仍主要使用文件系统 CQ500 数据；数据库工作台 `/api/workbench` 使用 PostgreSQL。

## 常见问题

### 端口占用

```bash
lsof -i:5173
lsof -i:8088
lsof -i:8018
lsof -i:9590
```

结束进程：

```bash
kill -9 PID
```

### PostgreSQL 连接失败

确认服务启动：

```bash
sudo systemctl status postgresql --no-pager
```

确认数据库可登录：

```bash
PGPASSWORD=root psql -h localhost -p 5432 -U user -d hospital_ct -c 'select 1;'
```

重新初始化表：

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
PGPASSWORD=root psql -h localhost -p 5432 -U user -d hospital_ct -f database/schema.sql
PGPASSWORD=root psql -h localhost -p 5432 -U user -d hospital_ct -f database/data.sql
```

### Python 依赖异常

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/python-modules
source .venv/bin/activate
pip install -r requirements.txt
```

完全重建虚拟环境：

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/python-modules
rm -rf .venv
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
```

### 前端依赖异常

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/frontend
npm install
npm run dev
```

### 后端重新编译

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/backend
mvn clean package
```

### 检查服务健康

```bash
curl http://127.0.0.1:8088/api/health
curl 'http://127.0.0.1:8088/api/cases?page=1&size=3'
curl http://127.0.0.1:8018/api/health
curl 'http://127.0.0.1:8088/api/workbench/records/search?recordId=100001'
```

### AI Key 保存失败

启动 Backend 前设置：

```bash
export CT_AI_PROVIDER_SECRET=change_this_32_char_local_secret
```

然后重新启动后端。已经保存过的 `backend/config/ai-providers.local.json` 需要用同一个 secret 才能解密。

### 清理生成文件和本地密钥

项目自带清理脚本会删除 `target`、`node_modules`、`.venv`、`__pycache__`、`frontend/dist`、`out` 内容、日志、pyc，以及 `backend/config/ai-providers.local.json`：

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
bash scripts/clean.sh
```

## 快速启动

### Terminal 1（PostgreSQL）

```bash
sudo systemctl start postgresql
```

### Terminal 2（Python 医学影像服务）

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
bash scripts/start_python.sh
```

### Terminal 3（Spring Boot 后端）

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
export SERVER_PORT=8088
export POSTGRES_HOST=localhost
export POSTGRES_PORT=5432
export POSTGRES_DB=hospital_ct
export POSTGRES_USER=user
export POSTGRES_PASSWORD=root
export CT_DATA_PATH=/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data
export CT_PYTHON_SERVICE_URL=http://127.0.0.1:8018
export CT_FRONTEND_DEV_URL=http://127.0.0.1:5173
export CT_AUTH_ENABLED=false
export CT_AI_PROVIDER_SECRET=change_this_32_char_local_secret
bash scripts/start_backend.sh
```

### Terminal 4（Vue 前端）

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild
bash scripts/start_frontend.sh
```

浏览器打开：

```text
http://127.0.0.1:5173
```

服务检查：

```bash
curl http://127.0.0.1:8088/api/health
curl http://127.0.0.1:8018/api/health
```
