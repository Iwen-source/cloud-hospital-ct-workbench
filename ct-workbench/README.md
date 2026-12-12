# CT Workbench · CT 影像工作站

面向 CQ500 数据集的 CT 影像工作站：Vue 3 前端 + Spring Boot 服务 + FastAPI 影像计算服务，可独立运行，也可作为云医院平台的影像模块接入（对应 `hospital-platform/backend/ct-service`）。

本目录是实习初期 `legacy/ct-python`（Streamlit 原型）的重构版本，保留了原型的全部影像能力并补齐了工程化结构。

## 目录结构

```text
ct-workbench
├── backend          # Spring Boot 服务（默认 8088，独立运行时建议 8098）
│   ├── src/main/java/com/bababoyi/ctrebuild
│   └── config       # AI Provider 本地配置（不入库）
├── frontend         # Vue 3 + Vite 工作站界面（5173）
├── python-service   # FastAPI + SimpleITK/VTK 影像服务（8018）
│   ├── src/ct_rebuild_service
│   └── requirements.txt
├── database         # hospital_ct 建表与演示数据
├── docs             # 专题文档 01–10（架构 / API / 集成 / 部署 / 运维）
├── scripts          # Linux 启停与打包脚本
└── .env.example     # 运行时配置样例
```

## 快速启动

### 1. 运行时配置

```bash
cp .env.example .env      # 按需修改端口、数据目录、AI Provider
```

### 2. 数据库（可选）

工作台默认以 `hospital_ct` 库驱动病历流程，缺失时回退到文件系统数据：

```bash
cd ct-workbench
createdb hospital_ct
psql -d hospital_ct -f database/schema.sql
psql -d hospital_ct -f database/data.sql
```

也可以直接用仓库根目录的一键脚本拉起全部依赖。

### 3. 启动三件套

```bash
cd ct-workbench
bash scripts/start_python.sh     # :8018
bash scripts/start_backend.sh    # :8088（脚本可用 SERVER_PORT 覆盖）
bash scripts/start_frontend.sh   # :5173
```

访问：

| 入口 | 地址 |
| --- | --- |
| 工作站界面 | http://127.0.0.1:5173 |
| 接口文档 | http://127.0.0.1:8088/swagger-ui.html |
| 影像服务健康检查 | http://127.0.0.1:8018/api/health |

Windows 用户可在仓库根目录执行 `.\scripts\start.ps1 -Only ct` 与 `-Only python`、`-Only web`。

## 影像能力

从原 Streamlit 原型迁移并保持行为一致：

- CQ500 病例发现与 CSV 标签/概率展示
- 经 SimpleITK 读取 DICOM / MHD / NIfTI
- 窗宽窗位预设与自定义
- 高斯 / 中值 / 无滤波
- 轴位 / 冠状位 / 矢状位 MPR
- 边缘与阈值结果模式
- 三维阈值分割导出
- 金属伪影检测与掩膜导出
- 直方图、蒙太奇报告、Plotly / PyVista 交互式三维预览与静态三维兜底
- 可选的 Trame 远程 VTK 调试视图

## AI Provider 选择

AI 模型按**用途**而非列表顺序生效：

| 用途 | 说明 |
| --- | --- |
| `diagnosis` | AI 诊断 / 影像辅助 |
| `record` | 病历书写 |
| `report` | 报告起草与润色 |
| `chat` | 通用问答 |

启用某个 Provider 后，它成为对应用途的默认 Provider；若另一已启用 Provider 已占用该用途，则自动从旧 Provider 上移除该用途，保证每个用途至多一个默认实现，同时允许不同用途使用不同 Provider。

示例：

- IKunCode 作为 `diagnosis` 与 `report` 的默认；
- OpenAI Compatible 作为 `chat` 与 `record` 的默认；
- 之后再把 OpenAI Compatible 用于 `chat`，`chat` 会自动从 IKunCode 摘除。

设置页展示每个用途的生效 Provider；业务侧 AI 调用始终由后端按用途解析，前端不发送 API Key，也不从本地存储选择 Provider。

## 安全约定

不要提交 `backend/config/ai-providers.local.json`、`.env`、打包产物、日志、`out/`、`target/`、`dist/`、`node_modules/` 与 Python 虚拟环境。API Key 只通过环境变量或本地被忽略的配置文件注入；界面只展示 `sk-****abcd` 形式的掩码。

若真实 Key 曾出现在共享压缩包或已提交文件中，请立即到 Provider 控制台轮换。