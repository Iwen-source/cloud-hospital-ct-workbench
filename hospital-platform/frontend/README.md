# 智慧医院管理系统 - 前端项目文档

## 项目简介

智慧医院管理系统前端，采用 Vue 3 + TypeScript + Vite 构建，覆盖患者端、门诊医生、检查/检验医生、药房、处置医生、管理员、挂号收费员等完整业务流程。

- **项目名称**: hospital-frontend
- **仓库地址**: https://gitee.com/who-cares-your-dad/hospital-frontend

## 技术栈

| 技术 | 说明 |
|------|------|
| **Vue 3** | 前端框架 |
| **TypeScript** | 类型安全 |
| **Vite 8** | 构建工具，HMR 极速开发 |
| **Pinia** | 状态管理 |
| **Vue Router 4** | 路由管理 |
| **Element Plus** | UI 组件库 |
| **Axios** | HTTP 请求 |
| **Sass** | CSS 预处理器 |
| **@element-plus/icons-vue** | Element Plus 图标库 |

## 快速启动

### 前置要求

- Node.js >= 18
- 包管理器: npm / yarn / pnpm

### 安装与运行

```bash
# 1. 进入项目目录
cd hospitalfrontend

# 2. 安装依赖
npm install

# 3. 启动开发服务器（默认 http://localhost:3000）
npm run dev

# 4. 构建生产版本
npm run build

# 5. 预览生产构建
npm run preview
```

## 项目结构

```
hospitalfrontend/
├── public/               # 静态资源
├── src/
│   ├── api/              # API 接口层（axios 封装 + 各模块请求）
│   │   ├── request.ts    # Axios 实例 + 拦截器
│   │   ├── auth.ts       # 认证相关（登录/注册）
│   │   ├── appointment.ts# 预约挂号相关
│   │   └── clinical.ts   # 临床诊疗相关
│   ├── assets/           # 资源文件
│   ├── components/       # 公共组件
│   ├── layouts/          # 布局组件（按角色划分）
│   │   ├── PatientLayout.vue      # 患者端
│   │   ├── DoctorLayout.vue       # 门诊医生
│   │   ├── PhysicianLayout.vue    # 医生模块（旧版）
│   │   ├── CheckLayout.vue        # 检查医生
│   │   ├── InspectionLayout.vue   # 检验医生
│   │   ├── DrugstoreLayout.vue    # 药房
│   │   ├── DisposalLayout.vue     # 处置医生
│   │   ├── AdminLayout.vue        # 管理员
│   │   └── RegistrationLayout.vue # 挂号收费
│   ├── router/
│   │   └── index.ts      # 路由配置 + 路由守卫
│   ├── stores/
│   │   ├── user.ts       # 用户状态（token、角色、登录/登出）
│   │   └── physician.ts  # 医生问诊上下文
│   ├── types/
│   │   └── index.ts      # TypeScript 类型定义
│   ├── views/            # 页面组件（按角色分目录）
│   │   ├── auth/         # 登录/注册
│   │   ├── patient/      # 患者端
│   │   ├── doctor/       # 门诊医生
│   │   ├── physician/    # 医生模块
│   │   ├── admin/        # 管理端
│   │   ├── registration/ # 挂号收费
│   │   ├── check/        # 检查医生
│   │   ├── inspection/   # 检验医生
│   │   ├── drugstore/    # 药房管理
│   │   ├── disposal/     # 处置医生
│   │   └── common/       # 公共页面
│   ├── App.vue           # 根组件
│   ├── main.ts           # 入口文件
│   └── style.css         # 全局样式 + CSS 变量
├── docs/                 # 接口文档
├── index.html            # HTML 入口
├── vite.config.ts        # Vite 配置
├── tsconfig.json         # TypeScript 配置
└── package.json
```

## 角色与路由

系统包含 6 种角色，各自拥有独立页面和路由守卫：

| 角色 | 路由前缀 | 路由守卫 role |
|------|----------|---------------|
| 患者 | `/patient/*` | `PATIENT` |
| 门诊医生 | `/doctor/*`, `/physician/*` | `DOCTOR` + `doctorType: OUTPATIENT` |
| 检查医生 | `/check/*` | `DOCTOR` + `doctorType: IMAGING` |
| 检验医生 | `/inspection/*` | `DOCTOR` + `doctorType: LAB` |
| 处置医生 | `/disposal/*` | `DOCTOR` + `doctorType: TREATMENT` |
| 药房医生 | `/drugstore/*` | `DOCTOR` + `doctorType: PHARMACY` |
| 管理员 | `/admin/*` | `ADMIN` |
| 挂号收费员 | `/registration/*` | `CASHIER` |

路由守卫逻辑在 `src/router/index.ts` 中，通过 `router.beforeEach` 实现。用户信息存储在 `localStorage` 的 `token` 和 `userInfo` 中。

## 后端接口

- **baseURL**: `http://localhost:8080/api/v1`
- 通过 Vite 代理转发：`/auth-service`、`/appointment-service`、`/clinical-service`、`/imaging-service`、`/ai-gateway-service` → `http://localhost:8080`
- Axios 实例配置了请求/响应拦截器（自动携带 token、统一错误处理、401 自动跳转登录）

### API 模块

| 文件 | 说明 |
|------|------|
| `src/api/request.ts` | Axios 实例，响应拦截处理 code ≠ 200/0 的错误 |
| `src/api/auth.ts` | 登录、注册、获取科室/结算类别 |
| `src/api/appointment.ts` | 预约挂号、排班查询、获取患者信息 |
| `src/api/clinical.ts` | 病历、处方、检查/检验申请、药品 |

## 状态管理

使用 Pinia（Composition API 风格）：

- **useUserStore** (`stores/user.ts`): token、用户信息、登录/登出、角色判断
- **usePhysicianStore** (`stores/physician.ts`): 医生问诊过程中传递的 recordId、appointmentId、患者信息

## 样式说明

- 全局样式在 `src/style.css`，使用 CSS 变量定义设计系统（颜色、阴影、圆角）
- Element Plus 组件样式覆盖（表格、标签、按钮、对话框、分页等）
- 布局组件使用 `<style scoped>` 局部样式
- 支持 Sass（`node_modules` 中已安装 sass 依赖）

## 常见命令

```bash
npm run dev      # 开发服务器（端口 3000）
npm run build    # 构建生产版本
npm run preview  # 预览生产构建
```
