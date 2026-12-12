# 智慧云脑诊疗 - 医院信息系统架构设计文档

## 一、项目概述

本项目是一套基于 Spring Cloud 微服务架构的医院信息系统（HIS），核心业务涵盖**预约挂号、电子病历、处方管理、医技申请（检查/检验/处置）、药品管理、费用结算**等门诊全流程。系统采用多角色权限体系，支持患者、门诊医生、检查/处置/药库医生、排班管理员、挂号收费员等 7 类角色协同工作。

---

## 二、技术栈

| 层级 | 技术 | 版本 | 用途 |
|------|------|------|------|
| 语言 | JDK | 17 | - |
| 框架 | Spring Boot | 3.2.4 | 基础应用框架 |
| 微服务 | Spring Cloud | 2023.0.1 | 微服务治理 |
| 微服务 | Spring Cloud Alibaba | 2023.0.1.0 | Nacos / LoadBalancer |
| 网关 | Spring Cloud Gateway | 2023.0.x | 统一入口、路由、鉴权 |
| 注册中心 | Nacos | 2.4.3 | 服务注册与发现 |
| 远程调用 | OpenFeign | 4.x + LoadBalancer | 服务间 HTTP 调用 |
| 数据库 | PostgreSQL | 16 | 关系型数据存储 |
| ORM | MyBatis-Plus | 3.5.6 | 数据访问层 |
| 缓存 | Redis (Lettuce) | - | 分布式缓存、分布式锁、限流 |
| 认证 | JWT (jjwt) | 0.12.5 | 无状态令牌认证 |
| 加密 | BCrypt (Spring Security) | - | 密码哈希 |
| 序列化 | Jackson | - | JSON 序列化（Long→String） |
| 工具 | Lombok | 1.18.30 | 减少样板代码 |

---

## 三、系统架构

### 3.1 整体拓扑

```
                          ┌─────────────────────┐
                          │     前端应用 (Vue)    │
                          └──────────┬──────────┘
                                     │ HTTP
                          ┌──────────▼──────────┐
                          │  Gateway Service:8080 │
                          │  JWT 校验 / 限流 / CORS │
                          └──┬───────┬───────┬───┘
                  ┌──────────┘       │       └──────────┐
                  ▼                  ▼                   ▼
        ┌─────────────────┐ ┌──────────────────┐ ┌──────────────────┐
        │  Auth Service    │ │ Appointment Svc  │ │  Clinical Svc    │
        │     :8089        │ │     :8082        │ │     :8083        │
        │                  │ │                  │ │                  │
        │ · 用户注册/登录   │ │ · 排班管理       │ │ · 电子病历       │
        │ · 角色/科室管理   │ │ · 预约挂号       │ │ · 处方管理       │
        │ · JWT 令牌签发   │ │ · 叫号排队       │ │ · 医技申请       │
        │ · 结算类别       │ │ · 费用结算       │ │ · 药品管理       │
        └────────┬────────┘ └────────┬─────────┘ └────────┬─────────┘
                 │                   │                     │
                 │    ┌──────────────┼─────────────────────┤
                 │    │              │                     │
                 ▼    ▼              ▼                     ▼
        ┌────────────────────────────────────────────────────────┐
        │                      common-api (JAR)                  │
        │             Feign 接口定义 + DTO + Result<T>            │
        └────────────────────────────────────────────────────────┘
                 │              │                     │
                 ▼              ▼                     ▼
        ┌────────────┐ ┌──────────────┐ ┌──────────────────┐
        │  auth_db   │ │appointment_db│ │   clinical_db    │
        │ PostgreSQL │ │ PostgreSQL   │ │ PostgreSQL       │
        └────────────┘ └──────────────┘ └──────────────────┘

        ┌──────────────────────────────────────────┐
        │           Nacos (localhost:8848)           │
        │        服务注册/发现 + 配置管理              │
        └──────────────────────────────────────────┘

        ┌──────────────────────────────────────────┐
        │           Redis (localhost:6379)           │
        │   DB0: 黑名单/缓存  DB1: 号源  DB2: 临床    │
        └──────────────────────────────────────────┘
```

### 3.2 模块职责

| 模块 | 端口 | 数据库 | 核心职责 |
|------|------|--------|---------|
| `gateway-service` | 8080 | — | 统一入口、JWT 全局鉴权、路由转发、CORS、限流 |
| `auth-service` | 8089 | `auth_db` | 用户注册/登录、角色管理、科室/结算类别字典 |
| `appointment-service` | 8082 | `appointment_db` | 排班管理、预约挂号、叫号排队、挂号费结算 |
| `clinical-service` | 8083 | `clinical_db` | 电子病历、处方、医技申请、药品字典、AI 辅助诊断 |
| `common-api` | — | — | Feign 客户端接口、共享 DTO、统一响应封装 |

---

## 四、数据库设计

### 4.1 auth_db（认证服务库）

```
┌──────────────────────────────────────────────────────────┐
│                        auth_db                            │
├──────────────────────────────────────────────────────────┤
│  users (用户表)           PK: user_id (雪花)               │
│  ├── patient_info (患者扩展)  FK→users.user_id             │
│  ├── doctor_info (医生扩展)   FK→users.user_id             │
│  ├── user_roles (用户角色关联) FK→users / roles             │
│  └── roles (角色表)          PK: role_id                   │
│                                                          │
│  department (科室表)         PK: dept_id (自增)             │
│  settle_category (结算类别)   PK: id (自增)                 │
└──────────────────────────────────────────────────────────┘
```

**users 用户表**

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| user_id | BIGINT | PK | 雪花算法生成 |
| phone | VARCHAR(11) | UNIQUE, NOT NULL | 手机号（登录账号） |
| password_hash | VARCHAR(255) | NOT NULL | BCrypt 密码哈希 |
| user_type | VARCHAR(20) | NOT NULL | PATIENT / DOCTOR / ADMIN / CASHIER |
| real_name | VARCHAR(50) | | 真实姓名 |
| id_card_no | VARCHAR(18) | UNIQUE | 身份证号（患者必填） |
| status | VARCHAR(20) | DEFAULT 'ACTIVE' | ACTIVE / LOCKED |
| created_at | TIMESTAMP | DEFAULT NOW | 创建时间 |
| updated_at | TIMESTAMP | DEFAULT NOW | 更新时间 |

**doctor_info 医生扩展表**

| 字段 | 类型 | 说明 |
|------|------|------|
| doctor_id | BIGINT | PK, FK→users.user_id |
| doctor_name | VARCHAR(50) | 医生姓名 |
| doctor_type | VARCHAR(20) | OUTPATIENT / IMAGING / TREATMENT / PHARMACY |
| dept_id | BIGINT | 科室 ID |
| dept_name | VARCHAR(50) | 科室名称（冗余） |
| title | VARCHAR(50) | 职称：住院/主治/副主任/主任医师 |
| intro | TEXT | 医生简介 |
| avatar_url | VARCHAR(255) | 头像 URL |
| certificate_no | VARCHAR(50) | UNIQUE, 医师资格证号 |

**patient_info 患者扩展表**

| 字段 | 类型 | 说明 |
|------|------|------|
| patient_id | BIGINT | PK, FK→users.user_id |
| patient_name | VARCHAR(50) | 患者姓名 |
| emergency_contact | VARCHAR(20) | 紧急联系人电话 |
| allergy_history | TEXT | 过敏史 |
| birthday | DATE | 出生日期 |
| gender | VARCHAR(10) | 男 / 女 |
| home_address | VARCHAR(255) | 家庭住址 |
| blood_type | VARCHAR(5) | A / B / AB / O / RH+ / RH- |

**department 科室表**

| 字段 | 类型 | 说明 |
|------|------|------|
| dept_id | BIGINT | PK（自增） |
| dept_code | VARCHAR(10) | 科室编码 |
| dept_name | VARCHAR(50) | UNIQUE, 科室名称 |
| dept_type | VARCHAR(20) | 科室类型 |
| description | TEXT | 科室简介 |

**settle_category 结算类别表**

| 字段 | 类型 | 说明 |
|------|------|------|
| id | INT | PK（自增） |
| settle_code | VARCHAR(64) | 类别编码 |
| settle_name | VARCHAR(64) | 自费 / 医保 / 新农合 / 公费 |
| sequence_no | INT | 显示顺序 |
| delmark | INT | 1=正常 0=已删除 |

---

### 4.2 appointment_db（预约服务库）

```
┌──────────────────────────────────────────────────────────┐
│                    appointment_db                         │
├──────────────────────────────────────────────────────────┤
│  schedule (排班表)          PK: schedule_id (雪花)         │
│  ├── appointment (挂号表)    FK→schedule.schedule_id       │
│  │   └── waiting_queue (叫号队列) FK→appointment           │
│  └── settlement (结算记录)   FK→appointment.appointment_id │
│                                                          │
│  regist_level (挂号级别)     PK: id (自增)                 │
└──────────────────────────────────────────────────────────┘
```

**schedule 排班表**

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| schedule_id | BIGINT | PK | 雪花算法生成 |
| regist_level_id | INT | FK→regist_level | 挂号级别 |
| doctor_id | BIGINT | NOT NULL | 医生 ID |
| dept_id | BIGINT | NOT NULL | 科室 ID |
| doctor_name | VARCHAR(50) | NOT NULL | 医生姓名（冗余） |
| dept_name | VARCHAR(50) | NOT NULL | 科室名称（冗余） |
| work_date | DATE | NOT NULL | 出诊日期 |
| time_slot | VARCHAR(20) | NOT NULL | MORNING / AFTERNOON / EVENING |
| total_quota | INT | NOT NULL | 总号源数 |
| remain_quota | INT | NOT NULL | 剩余号源数（Redis 为准） |
| status | VARCHAR(20) | DEFAULT 'ACTIVE' | ACTIVE / FULL / CANCELLED |

**appointment 挂号表**

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| appointment_id | BIGINT | PK | 雪花算法生成 |
| patient_id | BIGINT | NOT NULL | 患者 ID |
| patient_name | VARCHAR(30) | NOT NULL | 患者姓名 |
| schedule_id | BIGINT | FK→schedule | 排班 ID |
| work_date | DATE | | 出诊日期（冗余） |
| doctor_name | VARCHAR(50) | | 医生姓名（冗余） |
| dept_name | VARCHAR(50) | | 科室名称（冗余） |
| appointment_no | VARCHAR(30) | UNIQUE | 挂号单号 |
| visit_number | INT | | 就诊序号 |
| status | VARCHAR(20) | NOT NULL | WAITING / DOCTORING / FINISHED / CANCELLED |
| source_type | VARCHAR(20) | DEFAULT 'ONLINE' | ONLINE / WALK_IN |
| regist_level_id | INT | | 挂号级别 |
| settle_category_id | INT | | 结算类别 |
| regist_money | DECIMAL(8,2) | | 挂号金额 |
| booked_at | TIMESTAMP | DEFAULT NOW | 挂号时间 |

**waiting_queue 叫号队列表**

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| queue_id | BIGINT | PK | 雪花算法生成 |
| appointment_id | BIGINT | UNIQUE, FK→appointment | 挂号记录 ID |
| patient_id | BIGINT | NOT NULL | 患者 ID |
| patient_name | VARCHAR(30) | | 患者姓名（冗余） |
| queue_number | INT | NOT NULL | 排队号码 |
| status | VARCHAR(20) | DEFAULT 'WAITING' | WAITING / CALLED / FINISHED / SKIP |
| call_time | TIMESTAMP | | 叫号时间 |
| finish_time | TIMESTAMP | | 完成时间 |

**settlement 结算记录表**

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| settlement_id | BIGINT | PK | 雪花算法生成 |
| appointment_id | BIGINT | NOT NULL | 挂号记录 ID |
| patient_id | BIGINT | NOT NULL | 患者 ID |
| settlement_type | VARCHAR(20) | NOT NULL | REGISTRATION / EXAMINATION / DRUG |
| amount | DECIMAL(10,2) | NOT NULL | 金额（正=收费，负=退费） |
| settlement_method | VARCHAR(20) | | CASH / CARD / WECHAT / ALIPAY / MEDICAL |
| status | VARCHAR(20) | DEFAULT 'PAID' | PAID / REFUNDED |
| operator_id | BIGINT | | 收费员 ID |

**regist_level 挂号级别表**

| 字段 | 类型 | 说明 |
|------|------|------|
| id | INT | PK（自增） |
| regist_code | VARCHAR(64) | PT / ZJ / ZZYS |
| regist_name | VARCHAR(64) | 普通号 / 专家号 / 主任医师号 |
| regist_fee | DECIMAL(8,2) | 挂号费 |
| regist_quota | INT | 每日限额 |
| title | VARCHAR(50) | 对应职称 |

---

### 4.3 clinical_db（临床服务库）

```
┌──────────────────────────────────────────────────────────┐
│                     clinical_db                           │
├──────────────────────────────────────────────────────────┤
│  medical_record (电子病历)    PK: record_id (雪花)         │
│  ├── prescription (处方明细)   FK→record_id                │
│  ├── exam_order (医技申请单)   FK→record_id                │
│  └── medical_record_disease   FK→record_id / disease.id   │
│                                                          │
│  disease (疾病字典)            PK: id (自增)               │
│  drug_item (药品字典)          PK: drug_id (自增)          │
│  exam_item (医技项目字典)      PK: exam_item_id (自增)      │
└──────────────────────────────────────────────────────────┘
```

**medical_record 电子病历表**

| 字段 | 类型 | 说明 |
|------|------|------|
| record_id | BIGINT | PK, 雪花算法 |
| appointment_id | BIGINT | UNIQUE, 关联挂号记录 |
| patient_id / patient_name | BIGINT / VARCHAR(20) | 患者信息（冗余） |
| doctor_id / doctor_name | BIGINT / VARCHAR(20) | 医生信息（冗余） |
| chief_complaint | TEXT | 主诉 |
| present_illness | TEXT | 现病史 |
| past_history | TEXT | 既往史 |
| allergy | VARCHAR(512) | 过敏史 |
| physique | VARCHAR(512) | 体格检查 |
| present_treat | VARCHAR(512) | 现病治疗情况 |
| diagnosis | TEXT | 诊断结果 |
| ai_suggestion | JSONB | AI 辅助诊断建议 |
| proposal | VARCHAR(512) | 检查/检验建议 |
| cure | VARCHAR(512) | 处理意见/治疗方案 |
| careful | VARCHAR(512) | 注意事项/医嘱 |
| status | VARCHAR(20) | DRAFT / DIAGNOSED / COMPLETED |

**prescription 处方明细表**

| 字段 | 类型 | 说明 |
|------|------|------|
| prescription_id | BIGSERIAL | PK |
| record_id | BIGINT | FK→medical_record |
| drug_id | BIGINT | 药品字典 ID |
| drug_name | VARCHAR(100) | 药品名称快照 |
| dosage | VARCHAR(50) | 单次剂量 |
| frequency | VARCHAR(50) | 用药频率 |
| usage_instruction | VARCHAR(200) | 用法说明 |
| days_supply | INT | 开药天数 |
| quantity | INT | 总数量 |
| drug_state | VARCHAR(20) | UNDISPENSED / DISPENSED / CANCELLED |
| dispensed_at | TIMESTAMP | 发药时间 |
| dispensed_by | BIGINT | 发药人员 ID |

**exam_order 医技申请单表**

| 字段 | 类型 | 说明 |
|------|------|------|
| exam_order_id | BIGSERIAL | PK |
| record_id | BIGINT | FK→medical_record |
| exam_item_id | BIGINT | 医技项目字典 ID |
| item_name | VARCHAR(100) | 项目名称快照 |
| exam_position | VARCHAR(255) | 检查部位 |
| exam_notes | TEXT | 特殊要求 |
| request_employee_id | BIGINT | 开立人员 ID |
| result_employee_id | BIGINT | 结果录入人员 ID |
| status | VARCHAR(20) | ORDERED / IN_PROGRESS / COMPLETED / CANCELLED |
| result_summary | TEXT | 结果摘要 |

**drug_item 药品字典表**

| 字段 | 类型 | 说明 |
|------|------|------|
| drug_id | BIGINT | PK（自增） |
| drug_code | VARCHAR(255) | 药品编码 |
| drug_name | VARCHAR(100) | UNIQUE, 药品通用名 |
| drug_type | VARCHAR(64) | 西药 / 中成药 / 中药饮片 |
| drug_dosage | VARCHAR(64) | 剂型 |
| specification | VARCHAR(100) | 规格 |
| unit | VARCHAR(10) | 发药单位 |
| price | DECIMAL(10,2) | 单价 |
| drug_stock | BIGINT | 库存数量 |
| is_prescription | BOOLEAN | 是否处方药 |

**exam_item 医技项目字典表**

| 字段 | 类型 | 说明 |
|------|------|------|
| exam_item_id | BIGSERIAL | PK |
| tech_code | VARCHAR(64) | 项目编码 |
| exam_name | VARCHAR(100) | UNIQUE, 项目名称 |
| exam_type | VARCHAR(20) | IMAGING / LAB / TREATMENT |
| price | DECIMAL(10,2) | 价格 |
| deptment_id | INT | 执行科室 ID |
| preparation | TEXT | 检查前准备说明 |

**disease 疾病字典表**

| 字段 | 类型 | 说明 |
|------|------|------|
| id | INT | PK（自增） |
| disease_code | VARCHAR(64) | 疾病助记编码 |
| disease_name | VARCHAR(255) | 疾病名称 |
| disease_icd | VARCHAR(64) | 国际 ICD 编码 |
| disease_category | VARCHAR(64) | 疾病分类 |

### 4.4 ID 生成策略总览

| 策略 | 适用表 | 说明 |
|------|--------|------|
| 雪花算法 (ASSIGN_ID) | users, doctor_info, schedule, appointment, waiting_queue, medical_record, settlement | 19 位分布式 ID |
| 数据库自增 (AUTO) | department, settle_category, regist_level, disease, exam_item, drug_item | 业务小表 |

---

## 五、认证与鉴权

### 5.1 认证架构

系统采用 **JWT + 网关统一鉴权** 的无状态认证方案：

```
┌──────┐   POST /auth-service/{角色}/login    ┌──────────────┐
│ 前端  │ ──────────────────────────────────►  │ auth-service │
│      │ ◄────────────────────────────────── │   签发 JWT    │
│      │         token + userType              └──────────────┘
│      │
│      │   GET /api/v1/...   + Authorization: Bearer xxx
│      │ ──────────────────────────────────►  ┌──────────────┐
│      │                                       │   Gateway    │
│      │ ◄────────────────────────────────── │  JWT 校验     │
│      │         Response                      │  注入用户头   │
└──────┘                                       └──────┬───────┘
                                                      │
                                            X-User-Id / X-User-Type / X-Real-Name
                                                      │
                                                      ▼
                                              ┌──────────────┐
                                              │  微服务       │
                                              │ AuthInterceptor│
                                              │ 读取请求头     │
                                              └──────────────┘
```

### 5.2 Gateway 认证过滤器 (AuthGlobalFilter)

- **Order**: -100（最高优先级）
- **流程**：
  1. 检查路径是否在白名单中 → 是则放行
  2. 从 `Authorization` 头提取 `Bearer` Token
  3. 检查 Redis 黑名单（`token:blacklist:{token}`）→ 已注销则拒绝
  4. 使用 HS256 验证 JWT 签名 → 通过则提取 `userId`, `userType`, `realName`
  5. 向下游请求注入 `X-User-Id`, `X-User-Type`, `X-Real-Name` 头
  6. 返回 401 / 403 错误

### 5.3 认证白名单

```
/api/v1/auth-service/patient/login
/api/v1/auth-service/patient/register
/api/v1/auth-service/doctor/login
/api/v1/auth-service/doctor/register
/api/v1/auth-service/admin/login
/api/v1/auth-service/cashier/login
/api/v1/auth-service/dept/list
/api/v1/auth-service/settle-category/list
/api/v1/appointment-service/booking/list
/api/v1/appointment-service/regist-level/list
```

### 5.4 登录接口与角色体系

| 登录接口 | 用户类型 | doctor_type 细分 |
|---------|---------|-----------------|
| `POST /patient/login` | PATIENT | — |
| `POST /doctor/login` | DOCTOR | OUTPATIENT（门诊）/ IMAGING（检查）/ TREATMENT（处置）/ PHARMACY（药库） |
| `POST /admin/login` | ADMIN | — |
| `POST /cashier/login` | CASHIER | — |

### 5.5 令牌管理

| 功能 | 实现 |
|------|------|
| 签发 | JWT HS256, 密钥 32 字节, 有效期 24h |
| 校验 | Gateway `AuthGlobalFilter` 统一校验 |
| 注销 | 写入 Redis 黑名单 `token:blacklist:{token}` |
| 黑名单过期 | 与 Token 剩余有效期同步 |

---

## 六、服务间通信

### 6.1 Feign 调用链路

```
appointment-service ──Feign──► auth-service
     │                          ├─ /internal/doctor/{doctorId}
     │                          ├─ /internal/patient/{patientId}
     │                          ├─ /internal/department/{deptId}
     │                          ├─ /internal/doctor/batch/{ids}
     │                          ├─ /internal/doctor/list
     │                          └─ /internal/doctor/list/{type}

clinical-service ──Feign──► appointment-service
     │                       └─ /internal/appointment/{appointmentId}
     │
     └──Feign──► auth-service (同上)
```

### 6.2 内部接口约定

| 规则 | 说明 |
|------|------|
| 路径前缀 | `/{service-name}/internal/` |
| JWT 认证 | 不需要（Gateway 白名单 或 WebConfig 排除） |
| 响应格式 | 直接返回 DTO，**不包装** `Result<T>`，避免 Feign 泛型擦除 |
| 用户身份 | 不读取请求头（内部调用无需鉴权） |

### 6.3 共享 DTO (common-api)

| DTO | 用途 |
|-----|------|
| `PatientDTO` | 患者基础信息 |
| `DoctorDTO` | 医生基础信息（含科室、职称、类型） |
| `DepartmentDTO` | 科室信息 |
| `AppointmentDTO` | 挂号记录基础信息 |
| `Result<T>` | 统一响应封装（code + message + data） |

---

## 七、Redis 使用设计

| 服务 | DB | 用途 | Key 格式 |
|------|-----|------|---------|
| gateway-service | 0 | Token 黑名单 | `token:blacklist:{token}` |
| gateway-service | 0 | 滑动窗口限流 | `rate:limit:{clientKey}` |
| auth-service | 0 | 科室列表缓存（30min TTL） | `cache:dept:list` |
| auth-service | 0 | 结算类别缓存（30min TTL） | `cache:settle:list` |
| auth-service | 0 | Token 黑名单（登出） | `token:blacklist:{token}` |
| appointment-service | 1 | 号源原子操作 | `schedule:quota:{scheduleId}` |

### 7.1 号源管理（Redis 原子操作）

```
预约挂号: DECR schedule:quota:{scheduleId}  → 返回值 < 0 则回滚 (INCR)
取消挂号: INCR schedule:quota:{scheduleId}
```

### 7.2 限流设计（Gateway）

- 算法：**滑动窗口**（Redis + Lua 脚本）
- 阈值：每客户端 **100 次 / 60 秒**
- 客户端标识：`X-User-Id` 或 IP 地址
- 豁免：`/internal/` 路径不计数

---

## 八、网关设计

### 8.1 路由规则

```yaml
routes:
  - id: auth-service
    uri: lb://auth-service
    predicates: Path=/api/v1/auth-service/**
    filters: StripPrefix=2

  - id: appointment-service
    uri: lb://appointment-service
    predicates: Path=/api/v1/appointment-service/**
    filters: StripPrefix=2

  - id: clinical-service
    uri: lb://clinical-service
    predicates: Path=/api/v1/clinical-service/**
    filters: StripPrefix=2
```

前端统一访问 `http://localhost:8080/api/v1/{service-name}/{path}`，Gateway 剥离 `/api/v1/{service-name}` 前缀后转发。

### 8.2 过滤器链

| 过滤器 | Order | 职责 |
|--------|-------|------|
| `RateLimitFilter` | -200 | 滑动窗口限流（Lua 脚本 + Redis） |
| `AuthGlobalFilter` | -100 | JWT 校验 + 用户信息注入 |

### 8.3 CORS 配置

允许所有来源、方法、头信息，支持 Credentials。

### 8.4 Jackson 配置

全局序列化器将 `Long` / `long` 序列化为 `String`，防止前端 JavaScript 精度丢失。

---

## 九、核心业务流程

### 9.1 排班管理

```
管理员
  │  选择医生 + 科室 + 日期范围 + 出诊星期 + 时段 + 号源 + 挂号级别
  ▼
POST /appointment-service/admin/schedule/create
  │  按日期范围 + 星期批量生成排班记录
  │  跳过已存在的重复排班
  │  同步写入 Redis 号源: schedule:quota:{id} = total_quota
  ▼
排班生效，患者可挂号
```

### 9.2 预约挂号

```
患者 / 收费员
  │  查看可挂号排班列表 (今天 ~ 今天+7天)
  ▼
GET /appointment-service/booking/list
  │  返回排班信息 + 剩余号源 (Redis 读取)
  ▼
POST /appointment-service/booking/book
  │  1. Redis DECR 扣减号源 (原子操作)
  │  2. 扣减成功 → 创建 appointment 记录
  │  3. 创建 waiting_queue 记录
  │  4. 生成 appointment_no (业务单号)
  │  5. 扣减失败 → 回滚，提示号源已满
  ▼
挂号成功，进入候诊队列
```

### 9.3 医生问诊

```
1. 查看待诊列表
   GET /appointment-service/doctor/list?doctorId=
   → 返回 WAITING 状态的挂号记录

2. 叫号
   PUT /appointment-service/status/call
   → appointment.status: WAITING → DOCTORING
   → waiting_queue.status: WAITING → CALLED

3. 创建 / 编辑病历 (幂等)
   POST /clinical-service/record/save
   → appointment_id 唯一约束保证幂等
   → status: DRAFT → DIAGNOSED → COMPLETED

4. 添加处方
   POST /clinical-service/prescription/add
   → 校验药品库存
   → 创建 prescription 记录 (drug_state=UNDISPENSED)

5. 开具医技申请
   POST /clinical-service/exam-order/add
   → 创建 exam_order 记录 (status=ORDERED)

6. 完成问诊
   PUT /appointment-service/status/finish
   → appointment.status: DOCTORING → FINISHED
```

### 9.4 医技检查/检验/处置

```
门诊医生开立申请
  → exam_order (status=ORDERED)
  ▼
检查/检验/处置医生
  │  GET /clinical-service/exam-orders/pending?doctorType=
  │  → 查看待处理列表
  ▼
录入结果
  PUT /clinical-service/exam-order/result
  → status: ORDERED → IN_PROGRESS → COMPLETED
  → 写入 result_summary + result_employee_id
```

### 9.5 药品发药

```
门诊医生开处方
  → prescription (drug_state=UNDISPENSED)
  ▼
药库医生
  │  GET /clinical-service/prescription/pending-dispense
  │  → 查看待发药列表
  ▼
发药
  PUT /clinical-service/prescription/dispense
  → drug_state: UNDISPENSED → DISPENSED
  → 记录 dispensed_at + dispensed_by
  → 扣减 drug_item.drug_stock
```

### 9.6 费用结算

```
挂号费结算
  POST /appointment-service/settlement/pay
  → settlement_type=REGISTRATION, status=PAID

退费
  POST /appointment-service/settlement/refund
  → status: PAID → REFUNDED
  → amount 写为负数
```

---

## 十、角色权限体系

| 角色 | user_type | doctor_type | 核心功能 |
|------|-----------|-------------|---------|
| 患者 | PATIENT | — | 预约挂号、查看病历、查看报告 |
| 门诊医生 | DOCTOR | OUTPATIENT | 诊疗、开处方、开检查/检验/处置申请 |
| 检查医生 | DOCTOR | IMAGING | 查看检查申请、录入检查结果 |
| 处置医生 | DOCTOR | TREATMENT | 查看处置申请、录入处置结果 |
| 药库医生 | DOCTOR | PHARMACY | 发药、药品库存管理 |
| 排班管理员 | ADMIN | — | 排班管理、系统配置 |
| 挂号收费员 | CASHIER | — | 线下挂号、收费、查看排班 |

登录时 `user_type` 区分大类，医生类通过 `doctor_type` 进一步细分。

---

## 十一、API 总览

### auth-service

| 接口 | 说明 |
|------|------|
| POST /patient/register | 患者注册 |
| POST /patient/login | 患者登录 |
| PUT /patient/update-info | 患者更新信息 |
| GET /patient/info | 患者信息 |
| POST /doctor/register | 医生注册 |
| POST /doctor/login | 医生登录 |
| GET /doctor/info | 医生信息 |
| POST /admin/login | 管理员登录 |
| GET /admin/info | 管理员信息 |
| POST /cashier/login | 挂号收费员登录 |
| POST /logout | 注销（Token 加入黑名单） |
| GET /dept/list | 科室列表（Redis 缓存 30min） |
| GET /settle-category/list | 结算类别列表（Redis 缓存 30min） |

### appointment-service

| 接口 | 说明 |
|------|------|
| POST /admin/schedule/create | 批量创建排班 |
| GET /admin/schedule/list | 排班列表 |
| DELETE /admin/schedule/{id} | 删除排班 |
| PUT /admin/schedule/{id} | 修改排班 |
| GET /admin/doctor/list | 医生列表（只显示门诊医生） |
| GET /admin/dept/list | 科室列表 |
| POST /booking/book | 挂号（Redis 原子扣号源） |
| GET /booking/appointment | 挂号记录查询 |
| GET /booking/list | 可挂号排班列表 |
| PUT /booking/cancel | 取消挂号 |
| POST /booking/walk-in | 线下挂号（收费员） |
| PUT /status/call | 医生叫号 |
| PUT /status/finish | 完成问诊 |
| GET /doctor/list | 待诊列表 |
| GET /regist-level/list | 挂号级别列表 |
| POST /settlement/pay | 收费 |
| POST /settlement/refund | 退费 |
| GET /settlement/record/{id} | 结算记录查询 |

### clinical-service

| 接口 | 说明 |
|------|------|
| POST /record/save | 创建/更新病历（幂等） |
| PUT /record/update | 更新病历 |
| GET /record/{patientId} | 患者病历列表 |
| GET /record/appointment/{appointmentId} | 按挂号查病历 |
| POST /prescription/add | 添加处方 |
| GET /prescription/list/{recordId} | 处方列表 |
| PUT /prescription/dispense | 发药 |
| GET /prescription/pending-dispense | 待发药列表 |
| GET /prescription/total/{recordId} | 处方总费用 |
| POST /exam-order/add | 开具检查申请 |
| GET /exam-orders/{recordId} | 检查申请列表 |
| GET /exam-orders/pending | 待处理医技列表 |
| PUT /exam-order/result | 录入结果 |
| GET /exam-items/list | 检查项目列表 |
| GET /exam-items/list/by-type | 按类型查检查项目 |
| GET /disease/list | 疾病列表 |
| POST /ai/diagnosis-suggest | AI 辅助诊断建议 |
| GET /drug-stocks/query | 药品库存查询 |
| POST /drug-stocks/update | 更新药品库存 |
| POST /admin/drug | 新增药品 |
| DELETE /drug/{drugId} | 删除药品 |

---

## 十二、启动顺序

```
1. Nacos Server   (localhost:8848)
2. Redis          (localhost:6379, password: 123456)
3. auth-service   (:8089)
4. appointment-service (:8082)
5. clinical-service    (:8083)
6. gateway-service     (:8080)  ← 最后启动，依赖其他服务注册
```

前端统一通过 `http://localhost:8080/api/v1/{service-name}/{path}` 访问。

---

## 十三、关键设计决策

| 决策点 | 方案 | 原因 |
|--------|------|------|
| ID 生成 | 雪花算法 + 自增混合 | 高并发表用雪花避免冲突；字典小表用自增简化开发 |
| 认证 | JWT + 网关统一校验 | 微服务无需重复解析 Token，各服务只读请求头 |
| 号源扣减 | Redis DECR 原子操作 | 防止并发挂号超卖，性能优于数据库行锁 |
| 数据冗余 | 排班/挂号冗余医生名、科室名 | 避免跨库 JOIN 查询，减少 Feign 调用 |
| 病历幂等 | appointment_id UNIQUE 约束 | 防止重复创建病历，前端可安全重试 |
| 字段快照 | 处方/检查单保存开单时名称 | 字典修改不影响历史数据准确性 |
| 响应封装 | Result\<T> 统一格式 | 前端统一处理成功/失败逻辑 |
| Long→String | Jackson 全局序列化器 | 防止 JavaScript Number 精度丢失（>2^53） |
