# 文档索引

本目录存放**平台级**设计文档；子系统内部的设计与集成细节放在各自目录下。

## 平台级

| 文件 | 内容 |
| --- | --- |
| [01-platform-architecture.md](01-platform-architecture.md) | 云医院平台总体架构：微服务拓扑、模块职责、数据模型、接口约定、部署形态 |
| [02-business-flows.md](02-business-flows.md) | 门诊主流程：注册登录 → 挂号 → 就诊 → 医技检查 → 处方 → 收费结算 |
| [03-roles-and-permissions.md](03-roles-and-permissions.md) | 7 类角色（患者/门诊医生/检查医生/处置医生/药库医生/排班管理员/收费员）与权限矩阵 |
| [04-ct-data.md](04-ct-data.md) | CT 影像数据为何不入库、目录布局、CQ500 获取与导入、中文路径联接、无数据时的可用范围 |

## 子系统文档

- `ct-workbench/docs/`：CT 影像工作台的架构（01）、数据分析（02）、API（03）、数据库（04）、与医院平台的认证/后端/前端集成（05–07）、集成方案（08）、部署（09）与运维手册（10）。
- `hospital-platform/backend/*/README.md`：各 Spring 模块的服务说明与接口清单。
- `hospital-platform/frontend/README.md`：医院前端工程说明。

## 阅读顺序建议

1. 先看根目录 [README.md](../README.md) 了解项目全貌与启动方式；
2. 再看 `01-platform-architecture.md` 理解服务划分；
3. 需要改业务时读 `02` / `03`，需要改影像时进 `ct-workbench/docs/`。