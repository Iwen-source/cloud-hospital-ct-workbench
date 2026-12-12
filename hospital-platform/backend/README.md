# 智慧云脑诊疗 - 医院信息系统后端

## 一、项目概述

基于 Spring Cloud 微服务架构的医院信息系统，提供预约挂号、电子病历、处方管理、检查检验处置申请、药品管理等核心功能，支持多角色权限管理。

### 技术栈

| 技术 | 版本 | 说明 |
|------|------|------|
| JDK | 17 | |
| Spring Boot | 3.2.4 | |
| Spring Cloud | 2023.0.1 | |
| Spring Cloud Alibaba | 2023.0.1.0 | |
| Spring Cloud Gateway | 2023.0.x | 网关 |
| OpenFeign | 4.x | 服务间远程调用 |
| Nacos | 2.4.3 | 服务注册与发现 |
| PostgreSQL | 16 | 数据库 |
| MyBatis-Plus | 3.5.6 | ORM |
| JWT (jjwt) | 0.12.5 | 认证 |

## 二、模块架构

```
┌─────────────────────────────────────────────────────┐
│                    Gateway :8080                      │
│   JWT 全局认证 + 路径重写 /api/v1 → / + CORS        │
└──────┬──────────────┬────────────────┬───────────────┘
       │              │                │
       ▼              ▼                ▼
┌────────────┐ ┌──────────────┐ ┌──────────────────┐
│ auth-service │ │appointment- │ │ clinical-service  │
│   :8081      │ │ service :8082│ │    :8083          │
│              │ │              │ │                   │
│ 用户/角色    │ │ 排班/挂号    │ │ 病历/处方         │
│ 医生/科室    │ │ 叫号/排队    │ │ 检查/检验/处置    │
│ 结算类别     │ │ 挂号级别     │ │ 药品/疾病字典     │
└────────────┘ └──────────────┘ └──────────────────┘
       │              │                │
       └──────────────┴────────────────┘
                    │
                    ▼
              ┌──────────┐
              │  common-api │ ← 共享 Feign 接口 + DTO
              └──────────┘
```

## 三、角色体系

| 角色 | user_type | doctor_type | 核心功能 |
|------|-----------|-------------|---------|
| 患者 | PATIENT | — | 预约挂号、查病历、查报告 |
| 门诊医生 | DOCTOR | OUTPATIENT | 诊疗、开处方、开检查/检验/处置申请 |
| 检查医生 | DOCTOR | IMAGING | 查看检查申请、录入检查结果 |
| 处置医生 | DOCTOR | TREATMENT | 查看处置申请、录入处置结果 |
| 药库医生 | DOCTOR | PHARMACY | 发药、药品库存管理 |
| 排班管理员 | ADMIN | — | 排班管理、系统配置 |
| 挂号收费员 | CASHIER | — | 线下挂号、收费、查看排班 |

登录时 `user_type` 区分大类，医生类通过 `doctor_type` 进一步细分。

## 四、数据库设计

### 4.1 auth_db（认证服务）

| 表 | 说明 | 核心字段 |
|----|------|---------|
| users | 用户表 | user_id, phone, password_hash, user_type, real_name, id_card_no, status |
| doctor_info | 医生扩展信息 | doctor_id, dept_id, dept_name, title, doctor_type, intro |
| patient_info | 患者扩展信息 | patient_id, gender, birthdate, home_address, allergy_history |
| department | 科室表 | dept_id (自增), dept_name, dept_code, dept_type |
| settle_category | 结算类别 | id (自增), settle_code, settle_name |

### 4.2 appointment_db（预约服务）

| 表 | 说明 | 核心字段 |
|----|------|---------|
| schedule | 排班表 | schedule_id (雪花), doctor_id, dept_id, doctor_name, work_date, time_slot, total_quota, remain_quota, status (ACTIVE/FULL/CANCELLED/EXPIRED) |
| appointment | 挂号表 | appointment_id (雪花), patient_id, patient_name, schedule_id, doctor_name, status (WAITING/DOCTORING/FINISHED/CANCELLED), visit_number, case_number, regist_money |
| waiting_queue | 叫号队列 | queue_id (雪花), appointment_id, patient_id, queue_number, status (WAITING/CALLED/FINISHED/SKIP) |
| regist_level | 挂号级别 | id (自增), regist_code, regist_name, regist_fee, regist_quota |

### 4.3 clinical_db（临床服务）

| 表 | 说明 | 核心字段 |
|----|------|---------|
| medical_record | 病历表 | record_id (雪花), appointment_id (UNIQUE), patient_id, doctor_id, chief_complaint, diagnosis, status (DRAFT/COMPLETED) |
| medical_record_disease | 病历-疾病关联 | medical_record_id, disease_id |
| disease | 疾病字典 | id (自增), disease_code, disease_name, disease_icd |
| prescription | 处方表 | prescription_id (雪花), record_id, drug_id, drug_name, dosage, frequency, drug_state (UNDISPENSED/DISPENSED) |
| exam_order | 检查/检验/处置申请表 | exam_order_id (雪花), record_id, exam_item_id, item_name, status (ORDERED/COMPLETED) |
| exam_item | 医技项目字典 | exam_item_id (自增), exam_name, exam_type (IMAGING/LAB/TREATMENT), price |
| drug_item | 药品字典 | drug_id (自增), drug_name, specification, price, drug_stock |

### 4.4 ID 生成策略

| 策略 | 表 |
|------|----|
| 雪花算法 (ASSIGN_ID) | users, doctor_info, schedule, appointment, waiting_queue, medical_record, prescription, exam_order |
| 数据库自增 (AUTO) | department, settle_category, regist_level, disease, exam_item, drug_item |

## 五、认证与鉴权

### 5.1 登录流程

```
POST /auth-service/{角色}/login  → 返回 token + userType + doctorType
```

登录后前端将 token 存在本地，后续请求通过 Base64 解码 JWT Payload 获取用户信息。

### 5.2 网关认证

```
前端 → Gateway (:8080) → AuthGlobalFilter
  ├─ 白名单路径 → 直接放行（登录/注册）
  └─ 其他路径 → 校验 JWT → 注入 X-User-Id / X-User-Type / X-Real-Name 头 → 转发
```

- 所有请求通过 Gateway，网关统一校验 JWT
- 网关 JWT 校通过后向服务注入用户信息头
- 各微服务从请求头读取用户信息，不再解析 JWT
- JWT 密钥：`hospital-auth-service-secret-key`（32 字节，HS256）
- Token 有效期：24 小时

### 5.3 认证白名单

```
/api/v1/auth-service/patient/login
/api/v1/auth-service/patient/register
/api/v1/auth-service/doctor/login
/api/v1/auth-service/doctor/register
/api/v1/auth-service/admin/login
/api/v1/auth-service/cashier/login
```

## 六、核心业务流程

### 6.1 排班管理

```
管理员 → 选医生+科室+日期范围+出诊星期+时段+号源+挂号级别
  → POST /appointment-service/admin/schedule/create
  → 系统按日期范围+星期批量生成多条排班记录
  → 跳过已存在的重复排班
```

### 6.2 预约挂号

```
患者/收费员 → 查看可挂号排班列表（今天~今天+7天）
  → 选择排班 → POST /appointment-service/booking/book
  → 系统校验号源 → 创建挂号记录 + 叫号队列 → 扣减号源
```

### 6.3 医生问诊

```
1. 查看待诊列表 → GET /appointment-service/doctor/list
2. 叫号 → PUT /appointment-service/status/call（appointment → DOCTORING）
3. 创建/编辑病历 → POST /clinical-service/record/save（幂等）
4. 添加处方 → POST /clinical-service/prescription/add
5. 开具检查申请 → POST /clinical-service/exam-order/add
6. 完成问诊 → PUT /appointment-service/status/finish（appointment → FINISHED）
```

### 6.4 检查/检验/处置

```
门诊医生开立申请 → exam_order (status=ORDERED)
  → 检查/检验/处置医生查看待处理列表
  → 录入结果 → PUT /clinical-service/exam-order/result → status=COMPLETED
```

### 6.5 发药

```
门诊医生开处方 → prescription (drug_state=UNDISPENSED)
  → 药库医生查看待发药列表
  → 发药 → PUT /clinical-service/prescription/dispense → drug_state=DISPENSED
```

## 七、服务间通信

### 7.1 Feign 客户端

| Feign 接口 | 调用方 | 提供方 |
|-----------|-------|--------|
| AuthServiceFeignClient | appointment-service, clinical-service | auth-service (InternalController) |
| AppointmentServiceFeignClient | clinical-service | appointment-service (InternalController) |

### 7.2 内部接口约定

- 路径前缀：`/{service-name}/internal/`
- 不走 JWT 认证（Gateway 白名单或 WebConfig 排除）
- 直接返回 DTO，不包装 `Result`，避免 Feign 泛型擦除

## 八、API 总览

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
| GET /dept/list | 科室列表 |
| GET /settle-category/list | 结算类别列表 |

### appointment-service

| 接口 | 说明 |
|------|------|
| POST /admin/schedule/create | 批量创建排班 |
| GET /admin/schedule/list | 排班列表 |
| DELETE /admin/schedule/{id} | 删除排班 |
| PUT /admin/schedule/{id} | 修改排班 |
| GET /admin/doctor/list | 医生列表（只显示门诊医生） |
| GET /admin/dept/list | 科室列表 |
| GET /booking/book | 挂号 |
| GET /booking/appointment | 挂号记录查询 |
| GET /booking/list | 可挂号排班列表 |
| PUT /booking/cancel | 取消挂号 |
| POST /booking/walk-in | 线下挂号 |
| PUT /status/call | 医生叫号 |
| PUT /status/finish | 完成问诊 |
| GET /doctor/list | 待诊列表 |
| GET /regist-level/list | 挂号级别列表 |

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
| POST /exam-order/add | 开具检查申请 |
| GET /exam-orders/{recordId} | 检查申请列表 |
| GET /exam-orders/pending?doctorType= | 待处理医技列表 |
| PUT /exam-order/result | 录入结果 |
| GET /exam-items/list | 检查项目列表 |
| GET /disease/list | 疾病列表 |

## 九、启动顺序

```
1. Nacos Server（localhost:8848）
2. auth-service（:8081）
3. appointment-service（:8082）
4. clinical-service（:8083）
5. gateway-service（:8080）
```

前端统一访问 `http://localhost:8080/api/v1/{service-name}/{path}`。

## 十、ID 类型规范

| 类型 | 范围 | 说明 |
|------|------|------|
| 雪花ID | `2070...`(19位) | 用户/排班/挂号/病历/处方/检查申请 |
| 自增ID | `1,2,3` | 科室/结算类别/挂号级别/疾病/药品/检查项目 |

前端所有雪花ID 用 **字符串** 处理，自增ID 用 **数字** 处理。
