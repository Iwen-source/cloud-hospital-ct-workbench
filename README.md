<div align="center">

# 云脑诊疗 · Cloud Hospital &amp; CT Workbench

**云医院信息平台（HIS）+ 独立 CT 影像工作站**

Spring Cloud 微服务 · Vue 3 · Spring Boot · FastAPI / SimpleITK

![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.4-6DB33F?logo=springboot&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2023.0.1-6DB33F?logo=spring&logoColor=white)
![Vue](https://img.shields.io/badge/Vue-3.5-42B883?logo=vuedotjs&logoColor=white)
![FastAPI](https://img.shields.io/badge/FastAPI-0.116-009688?logo=fastapi&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-7-DC382D?logo=redis&logoColor=white)

![status](https://img.shields.io/badge/状态-本地全栈可运行-3DA639)
![services](https://img.shields.io/badge/微服务-6%20个-blueviolet)
![data](https://img.shields.io/badge/影像数据-CQ500%20·%20489%20例-ff69b4)

*东软集团实习项目 · 门诊全流程业务系统与医学影像工作站的一体化实现*

</div>

---

## ⚡ 30 秒上手

```powershell
# 一键启动：基础设施 → 影像服务 → 医院后端 → CT 工作台 → 两个前端
.\scripts\start.ps1

# 打开两个入口
start http://127.0.0.1:5173   # CT 智能影像工作台（免登录）
start http://127.0.0.1:3000   # 智慧医院管理系统（登录页）
```

> **演示账号（密码统一 `123456`）**：医生 `13800138001` · 管理员 `13800001001` · 收费员 `13800002001` · 患者 `13688000001`

---

## 🖼 运行效果

**① CT 智能影像工作台** — CQ500 真实病例的三视图阅片、病灶标记与右侧分析面板：

![CT 工作台](docs/images/ct-workbench.png)

**② 患者资料中心** — 以患者为主线聚合病历、检查申请、影像 Study 与 AI 导诊分析：

![患者资料中心](docs/images/ct-patient-detail.png)

**③ 智慧医院管理系统** — 管理控制台、预约挂号（含 AI 导诊），以及 Nacos 服务注册状态：

| 管理控制台 | 预约挂号 + AI 导诊 |
| :---: | :---: |
| ![管理控制台](docs/images/hospital-admin-dashboard.png) | ![预约挂号](docs/images/hospital-patient-book.png) |
| **Nacos 服务列表** | **医院端登录页** |
| ![Nacos](docs/images/architecture-nacos.png) | ![登录页](docs/images/hospital-login.png) |

![AI 导诊结果](docs/images/ai-triage-result.png)

> 截图均来自本机全栈真实运行环境：医院端 Vue 3 + Element Plus，CT 端 Vue 3 + Vite，后端 6 个微服务全部在 Nacos 注册、经网关 8080 路由，影像服务读取由 CQ500 真实 DICOM 转换成的 NIfTI 体数据。

---

## 🔑 账号密码总表

> ⚠️ 下表为本机演示环境的全部凭据，**开箱即用**；若部署到公网请务必修改。演示数据均为脱敏数据。

### 前端登录（智慧医院 · :3000）

| 角色 | 手机号 | 密码 | 姓名 | 登录后可见 |
| --- | --- | --- | --- | --- |
| 医生 | `13800138001` | `123456` | 李医生 | 今日排班、候诊队列、叫号、电子病历、开处方、检查申请 |
| 管理员 | `13800001001` | `123456` | 张管理 | 用户与科室管理、排班维护、全局数据看板 |
| 收费员 | `13800002001` | `123456` | 李收费 | 待缴费清单、缴费结算、发票 |
| 患者 | `13688000001` | `123456` | 周知夏 | 科室浏览、预约挂号、报告与费用查询 |

登录接口（`POST`，body `{"phone":"...","password":"..."}`）：

```text
POST http://127.0.0.1:8080/api/v1/auth-service/{doctor|admin|cashier|patient}/login
```

### 基础设施与中间件

| 组件 | 地址 | 账号 | 密码 | 说明 |
| --- | --- | --- | --- | --- |
| PostgreSQL | `127.0.0.1:5432` | `user` | `root` | 库：`auth_db` / `appointment_db` / `clinical_db` / `hospital_ct` |
| Redis | `127.0.0.1:6379` | — | `123456` | DB0–DB3 按服务划分 |
| Nacos 控制台 | http://127.0.0.1:7648/nacos | — | — | 鉴权关闭（`NACOS_AUTH_ENABLE=false`），直接进入 |
| Sentinel 控制台 | http://127.0.0.1:9090 | `sentinel` | `sentinel` | 限流监控，无业务配置 |
| CT 工作台后端 | `127.0.0.1:8098` | — | — | `CT_AUTH_ENABLED=false`，本地免登录 |
| 影像 Python 服务 | `127.0.0.1:8018` | — | — | 健康检查 `/api/health` |

> **Nacos 端口为什么不是默认的 8848？** 本机 8848 常被其他常驻软件占用，且 Windows 保留端口段覆盖了 9848（Nacos 2.x 的 gRPC 端口 = 主端口 + 1000），因此项目统一使用主端口 **7648**、gRPC 自动落在 **8648**。各服务 `application.yml` 的默认值已是 `localhost:7648`；若换机器可用环境变量 `SPRING_CLOUD_NACOS_DISCOVERY_SERVER_ADDR` 覆盖。
>
> **AI 分析需要 Key 吗？** 不需要。未配置模型时走本地结构化降级（返回 `STRUCTURED_FALLBACK`），功能完整可演示；要接真实大模型在 CT 工作台「设置 → AI 服务商」填入 API Key 即可。密钥只写本地 `.env`，仓库仅保留 `.env.example`。

---

## 📖 项目简介

本项目由两个可独立部署、也可组合运行的子系统构成：

| 子系统 | 定位 | 核心能力 |
| --- | --- | --- |
| **hospital-platform** | 云医院信息平台（HIS） | 预约挂号、排班叫号、电子病历、处方、医技申请、药品管理、费用结算，四类角色权限体系 |
| **ct-workbench** | CT 影像工作站 | CQ500 病例浏览、2D 切片 / MPR、3D 重建预览、阈值分割、金属伪影检测、AI 辅助分析与报告 |

两者通过 `ct-service`（医院侧）与 Python 影像服务解耦：医院平台把影像计算外包给独立的 FastAPI 服务，CT 工作台则是自洽的「前端 + Spring Boot + Python」三件套，可脱离医院平台单独演示。

`legacy/ct-python/` 保留了实习初期原始的 Python 工作站代码，用于对照演进过程。

---

## 🏗 系统架构

### 1. 双子系统微服务与跨语言影像计算架构

```mermaid
flowchart TB
    classDef client fill:#1E3A8A,stroke:#60A5FA,color:#FFFFFF,stroke-width:1.5px
    classDef gw fill:#4C1D95,stroke:#A78BFA,color:#FFFFFF,stroke-width:1.5px
    classDef svc fill:#0F766E,stroke:#5EEAD4,color:#FFFFFF,stroke-width:1.5px
    classDef py fill:#7C2D12,stroke:#FDBA74,color:#FFFFFF,stroke-width:1.5px
    classDef infra fill:#1F2937,stroke:#9CA3AF,color:#FFFFFF,stroke-width:1.5px

    Browser((用户浏览器)):::client

    subgraph HIS["子系统一：云医院信息平台 (hospital-platform)"]
        HW["医院前端 (Vue 3 · Element Plus · :3000)"]:::client
        GW["gateway-service (:8080)<br/>JWT 鉴权 · 路由转发 · 限流"]:::gw
        AUTH["auth-service<br/>:8081"]:::svc
        APPT["appointment-service<br/>:8082"]:::svc
        CLIN["clinical-service<br/>:8083"]:::svc
        CTS["ct-service<br/>:8098"]:::svc
    end

    subgraph CTW["子系统二：独立 CT 影像工作站 (ct-workbench)"]
        CW["CT 工作台前端 (Vue 3 · ECharts · :5173)"]:::client
        CTB["ct-workbench backend<br/>Spring Boot (:8098)"]:::svc
    end

    subgraph PY_LAYER["跨语言医学影像计算层"]
        PY["python-service (FastAPI · SimpleITK · :8018)<br/>2D/MPR 切片 · 3D 重建 · 阈值分割 · 金属伪影检测 · AI 降级"]:::py
    end

    subgraph INFRA["基础设施与治理层"]
        PG[("PostgreSQL 16<br/>三库隔离持久化")]:::infra
        RD[("Redis 7<br/>DB0–DB3 缓存")]:::infra
        NC["Nacos 2.x (:7648)<br/>服务注册与发现"]:::infra
        SN["Sentinel (:9090)<br/>流控与熔断监控"]:::infra
    end

    Browser --> HW & CW
    HW -->|/api| GW
    GW --> AUTH & APPT & CLIN & CTS
    CW -->|/api| CTB

    CTS & CTB -->|"HTTP / JSON"| PY
    AUTH & APPT & CLIN & CTS & CTB --> PG
    GW & AUTH & APPT & CLIN --> RD
    GW & AUTH & APPT & CLIN & CTS -.注册/发现.-> NC
    AUTH -.限流规则.-> SN
```

### 2. CT 影像处理与 AI 辅助分析降级时序

```mermaid
sequenceDiagram
    autonumber
    participant UI as CT 工作台前端 (:5173)
    participant BE as Spring Boot 后端 (:8098)
    participant PY as FastAPI / SimpleITK (:8018)
    participant AI as 外部大模型 API (可选)

    UI->>BE: 请求病例切片 / MPR / 伪影检测 / AI 辅助报告
    BE->>PY: 转发 NIfTI 病例参数与影像计算任务
    PY-->>BE: 返回 2D/MPR 切片图像、分割掩码与量化指标
    alt 已配置大模型 API Key
        BE->>AI: 结合量化指标生成结构化临床辅助报告
        AI-->>BE: 返回 AI 分析报告
    else 未配置 Key (本地演示模式)
        BE->>BE: 自动降级为 STRUCTURED_FALLBACK 结构化报告
    end
    BE-->>UI: 汇总影像结果与分析报告并持久化至 PostgreSQL
```

设计要点：

- **网关统一入口**：前端只与 `:8080` 通信，JWT 校验、CORS、限流在网关完成，业务服务不重复处理。
- **数据库按服务拆分**：`auth_db` / `appointment_db` / `clinical_db` 三库隔离，跨服务数据通过 Feign + DTO 交换，不做跨库 JOIN。
- **影像计算外置**：CT 相关的重计算（NIfTI 解析、3D 渲染、分割）全部落在 Python 服务，Java 侧只做编排、持久化与权限校验。
- **双形态 CT 接入**：既可作为医院平台的一个模块（`ct-service`），也可作为独立工作台（`ct-workbench`）单独运行。

---

## 🗂 目录结构

```text
.
├── hospital-platform/              # ① 云医院信息平台
│   ├── backend/                    #    Spring Cloud 六模块（Maven 多模块）
│   │   ├── gateway-service/        #      网关 :8080，JWT 鉴权 / 路由 / 限流
│   │   ├── auth-service/           #      认证与权限 :8081，用户/角色/科室
│   │   ├── appointment-service/    #      预约挂号与收费 :8082
│   │   ├── clinical-service/       #      临床业务 :8083，病历/处方/医技
│   │   ├── ct-service/             #      影像业务 :8098，对接 Python 服务
│   │   ├── common-api/             #      Feign 接口 + DTO + 统一响应
│   │   ├── postgres-init/          #      容器首次启动的建库建表脚本
│   │   └── docker-compose.yml      #      Postgres / Redis / Nacos / Sentinel
│   ├── frontend/                   #    Vue 3 医院端（Element Plus + Pinia）
│   └── database/                   #    跨服务数据同步 / 回滚脚本
│
├── ct-workbench/                   # ② CT 影像工作台（可独立部署）
│   ├── backend/                    #    Spring Boot 服务 :8098
│   ├── frontend/                   #    Vue 3 工作站界面 :5173
│   ├── python-service/             #    FastAPI 影像服务 :8018
│   ├── database/                   #    hospital_ct 建表、演示数据与 migrations/
│   ├── docs/                       #    工作台专题文档（编号 01–10）
│   └── scripts/                    #    工作台 Linux 启停脚本
│
├── legacy/
│   └── ct-python/                  # ③ 实习初期原始 Python 工作站（对照保留）
│
├── docs/                           # 平台级设计文档 + 运行截图
│   ├── images/                     #    README 配图
│   ├── 01-platform-architecture.md #    总体架构、模块职责、数据模型
│   ├── 02-business-flows.md        #    门诊全流程时序
│   ├── 03-roles-and-permissions.md #    角色与权限矩阵
│   └── 04-ct-data.md               #    CT 影像数据出处与 fork 后导入流程
│
├── scripts/                        # 一键启动 / 停止、数据导入与修复（Windows PowerShell）
│   ├── start.ps1                   #    infra / python / hospital / ct / web
│   ├── stop.ps1                    #    按端口回收进程
│   ├── convert-cq500.py            #    CQ500 DICOM → NIfTI
│   ├── import-cq500.ps1            #    影像导入影像根目录
│   └── seed-workbench-patients.ps1 #    从临床库补齐工作台患者
│
├── README.md
└── 作者自述.md
```

命名约定：目录一律 kebab-case，文档一律 `NN-topic.md` 编号排序，前端源码保持 `src/{api,components,views,stores}` 既有风格，后端保持 Maven 模块平铺。

---

## 🚀 快速开始

### 前置依赖

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 17+ | 全部 Spring 服务 |
| Maven | 3.9+ | 后端构建 |
| Node.js | 18+ | 两个前端 |
| Python | 3.10+ | 影像服务 |
| PostgreSQL / Redis / Nacos | 16 / 7 / 2.x | 可用本机原生进程，也可用 Docker Compose 起 |

### 方式一：一键启动（Windows，推荐）

```powershell
# 1. 构建后端（首次或改动后）
cd hospital-platform\backend   ; mvn -DskipTests package
cd ..\..\ct-workbench\backend  ; mvn -DskipTests package

# 2. 安装前端依赖（首次）
npm --prefix hospital-platform\frontend install
npm --prefix ct-workbench\frontend install

# 3. 启动全部：基础设施 → 影像服务 → 医院后端 → CT 工作台 → 两个前端
.\scripts\start.ps1

# 只启动其中一部分
.\scripts\start.ps1 -Only infra      # PostgreSQL / Redis / Nacos（+ Sentinel 控制台）
.\scripts\start.ps1 -Only python     # Python 影像服务（:8018）
.\scripts\start.ps1 -Only hospital   # 医院后端四服务 + 网关
.\scripts\start.ps1 -Only ct         # CT 工作台后端（:8098）
.\scripts\start.ps1 -Only web        # 两个前端

# 停止
.\scripts\stop.ps1
```

> 脚本优先复用本机已运行的 PostgreSQL / Redis / Nacos（默认运行时目录 `%CT_RUNTIME_DIR%`，可用环境变量覆盖），仅在缺失时回退 Docker；Sentinel 控制台固定使用容器 `hospital-sentinel`。

### 方式二：分步手动启动

```bash
# 基础设施
cd hospital-platform/backend && docker compose up -d postgres redis nacos sentinel-dashboard

# 数据库：三库建表 + 演示数据（Windows 用 scripts/start.ps1，Linux/macOS 用 backend/scripts/init-dbs.sh）
cd hospital-platform/backend/scripts && ./init-dbs.sh

# CT 工作台库结构变更（工作台接口缺列会返回 503）
psql -h 127.0.0.1 -U user -d hospital_ct -f ct-workbench/database/migrations/001_add_imaging_source_columns.sql
psql -h 127.0.0.1 -U user -d hospital_ct -f ct-workbench/database/migrations/002_add_exam_order_exam_position.sql

# 影像数据：先下载 CQ500（https://headctstudy.qure.ai/dataset），再转 NIfTI、导入（Windows，需先启动 PostgreSQL）
python scripts/convert-cq500.py --dicom-root E:\cq500-dicom --out E:\cq500-nifti
.\scripts\import-cq500.ps1 -Source E:\cq500-nifti -DataDir E:\ctdata   # 导入 CQ500 volume/mask 到 E:\ctdata
.\scripts\fix-nifti-orientation.py               # 修正 NIfTI 方向（仅首次）
.\scripts\prune-artifact-masks.py                # 清理伪影掩膜
.\scripts\seed-workbench-patients.ps1            # 从 clinical_db 补齐工作台患者/检查/影像登记

# Python 影像服务
cd ct-workbench/python-service
python -m venv .venv && source .venv/bin/activate      # Windows: .venv\Scripts\activate
pip install -r requirements.txt
export CT_REBUILD_DATA_ROOT=$PWD/../data
export PYTHONPATH=$PWD/src
uvicorn ct_rebuild_service.main:app --host 127.0.0.1 --port 8018

# 医院后端（按依赖顺序）
cd hospital-platform/backend
export CT_PYTHON_SERVICE_URL=http://127.0.0.1:8018   # 网关的影像代理需要；容器内默认 host.docker.internal
for m in auth-service appointment-service clinical-service ct-service gateway-service; do
  (cd $m && mvn spring-boot:run) &
done

# 前端
npm --prefix hospital-platform/frontend run dev     # :3000
npm --prefix ct-workbench/frontend run dev          # :5173
```

---

## 🌐 访问地址一览

| 入口 | 地址 | 账号 / 密码 |
| --- | --- | --- |
| CT 智能影像工作台 | http://127.0.0.1:5173 | 免登录（`CT_AUTH_ENABLED=false`） |
| 智慧医院管理系统 | http://127.0.0.1:3000 | 医生 `13800138001` / `123456`（见上方总表） |
| 统一网关 | http://127.0.0.1:8080 | JWT，登录接口见上文 |
| CT 工作台后端健康检查 | http://127.0.0.1:8098/api/health | — |
| 影像服务健康检查 | http://127.0.0.1:8018/api/health | — |
| Nacos 控制台 | http://127.0.0.1:7648/nacos | 无鉴权 |
| Sentinel 控制台 | http://127.0.0.1:9090 | `sentinel` / `sentinel` |

---

## ⚙️ 端口与配置

| 服务 | 端口 | 关键配置 |
| --- | --- | --- |
| gateway-service | 8080 | 路由表见 `application.yml` |
| auth-service | 8081 | `auth_db`，Redis DB0 |
| appointment-service | 8082 | `appointment_db`，Redis DB1 |
| clinical-service | 8083 | `clinical_db`，Redis DB2 |
| ct-service | 8098 | `CT_DATA_PATH`、`CT_PYTHON_SERVICE_URL` |
| ct-workbench backend | 与 ct-service 同一进程（历史版本独立部署时占用 8088） | `CT_DATA_PATH` |
| python-service | 8018 | `CT_REBUILD_DATA_ROOT` |
| 前端 | 3000 / 5173 | `/api` 由 Vite 代理到对应后端 |
| PostgreSQL | 5432 | 用户 `user` / 密码 `root` |
| Redis | 6379 | 密码 `123456` |
| Nacos | 7648（gRPC 8648） | 主端口与 +1000 的 gRPC 端口需同时空闲；默认值见各服务 `application.yml` |
| Sentinel 控制台 | 9090 | `sentinel` / `sentinel` |

影像数据体积大，**不入库**。默认读取 `<ct-workbench>/data` 或 `legacy/ct-python/data`，可通过环境变量覆盖：

```bash
# Windows PowerShell
$env:CT_DATA_PATH = "D:\ct-data"          # Java 侧
$env:CT_REBUILD_DATA_ROOT = "D:\ct-data"  # Python 侧
```

> 影像目录请使用**纯英文路径**：SimpleITK 无法读取含中文的路径，而仓库可能位于中文目录下，因此 `scripts/start.ps1` 会自动在 `E:\ctdata` 建立指向 `<ct-workbench>/data` 的目录联接并注入上述变量。

数据不在仓库里（`.gitignore` 排除，GitHub 也放不下 15 GB）。影像来自公开数据集 **CQ500**（Qure.ai 与印度新德里 CARING 中心发布，491 例 / 193,317 层，CC BY-NC-SA 4.0），官方只发 DICOM，需在 <http://headctstudy.qure.ai/dataset> 填表后下载。

fork 之后的完整路径（细节见 [docs/04-ct-data.md](docs/04-ct-data.md)）：

```powershell
python scripts/convert-cq500.py --dicom-root E:\cq500-dicom --out E:\cq500-nifti   # DICOM → NIfTI
.\scripts\import-cq500.ps1 -Source E:\cq500-nifti -DataDir E:\ctdata              # 导入病例目录
```

`-Limit 2` 只导两例也能跑通三视图与 AI 报告；金属伪影掩码是额外标注，缺失不影响主流程。

### 启动自检清单

按下面顺序逐项检查，全部通过即代表系统处于可用状态：

| # | 检查项 | 期望结果 |
| --- | --- | --- |
| 1 | `docker ps`（或本机原生进程） | sentinel 容器运行中；5432 / 6379 / 7648 端口监听 |
| 2 | `psql -h 127.0.0.1 -U user -d auth_db -c "\dt"` | 输出 `users`、`roles` 等业务表（密码 `root`） |
| 3 | `curl 127.0.0.1:8018/api/health` | `{"status":"UP","dataRootConfigured":true}` |
| 4 | 五个后端日志出现 `Started XxxApplication` | 8080 / 8081 / 8082 / 8083 / 8098 全部监听 |
| 5 | `127.0.0.1:7648/nacos` 服务列表 | 出现 auth / appointment / clinical / ct / gateway 五个服务 |
| 6 | `curl 127.0.0.1:8080/api/v1/auth-service/doctor/login` | 返回 `code=200` 与 JWT token（`13800138001` / `123456`） |
| 7 | `curl 127.0.0.1:8098/api/workbench/patients` | 返回患者列表（缺失时为 503，先跑迁移脚本） |
| 8 | 浏览器打开 3000 / 5173 | 医院前端与 CT 工作台正常渲染 |

---

## 📚 文档索引

| 文档 | 内容 |
| --- | --- |
| [docs/01-platform-architecture.md](docs/01-platform-architecture.md) | 微服务拓扑、模块职责、数据模型、接口约定 |
| [docs/02-business-flows.md](docs/02-business-flows.md) | 挂号 → 就诊 → 检查 → 结算主流程 |
| [docs/03-roles-and-permissions.md](docs/03-roles-and-permissions.md) | 角色、菜单与接口权限矩阵 |
| [作者自述.md](作者自述.md) | 实习期间做了什么、踩过的坑、技术收获 |
| [ct-workbench/docs/](ct-workbench/docs/) | 工作台架构、API、数据库、集成方案、部署与运维手册 |
| [hospital-platform/backend/README.md](hospital-platform/backend/README.md) | 医院后端构建与容器化说明 |
| [hospital-platform/frontend/README.md](hospital-platform/frontend/README.md) | 医院前端开发说明 |

---

## 🧩 技术栈总览

| 层级 | 技术选型 |
| --- | --- |
| 微服务 | Spring Cloud 2023.0.1、Spring Cloud Alibaba（Nacos）、OpenFeign、Sentinel |
| Web | Spring Boot 3.2.4、Spring Cloud Gateway、Spring Security + JWT（jjwt 0.12.5） |
| 持久化 | PostgreSQL 16、MyBatis-Plus 3.5.6、Redis 7（Lettuce） |
| 前端 | Vue 3.5、Vite、Element Plus、Pinia、ECharts、Axios |
| 影像计算 | FastAPI、SimpleITK、VTK、PyVista、NumPy、Plotly、Trame |
| 工程化 | Docker Compose、Maven 多模块、npm 独立工程（前端各自 package.json）、PowerShell / Bash 启停脚本 |

---

## 📝 说明

- 项目的来龙去脉、我在实习中具体做了什么、踩过的坑，写在 [作者自述](作者自述.md) 里，欢迎对照阅读。
- 项目为个人实习与课程实践的整合成果，业务数据均为脱敏演示数据。
- 影像样例数据不随仓库分发，需按上述配置自行指向本地数据目录。
- **AI 能力默认即可演示**：患者 AI 导诊、医生 AI 辅助诊断、影像报告草稿都不依赖付费模型。未配置任何提供方时，导诊走内置规则引擎（/ai/triage/status 返回 mode=RULE），依旧给出科室推荐、风险等级与就医时效；要接入真实大模型，在「管理后台 → AI 服务配置」里填写 OpenAI 兼容的 base_url、模型名与 Key 即可，无需重启。
- **数据库结构有更新时**：先执行 hospital-platform/backend/clinical-service/src/main/resources/sql/ 下按日期命名的迁移（如 20261212_add_drug_item_extended_columns.sql），否则处方、库存、发药接口会因 drug_item 缺列而 500。
- 所有后端端口以本文「端口与配置」为准；若某个服务起不来报 Port already in use，用 scripts/stop.ps1 按端口回收后再启动。
- 若只想体验影像工作站，可只启动 `ct-workbench`（`.\scripts\start.ps1 -Only infra; .\scripts\start.ps1 -Only python; .\scripts\start.ps1 -Only ct; .\scripts\start.ps1 -Only web`）。
- README 中的账号密码仅用于本地演示；生产部署请修改数据库、Redis、Nacos 与业务账号密码，并关闭默认免登录开关。
