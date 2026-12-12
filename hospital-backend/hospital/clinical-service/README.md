# 临床服务 (clinical-service)

## 项目概述
基于Spring Boot 3.2.4 + MyBatis-Plus 3.5.x + PostgreSQL 16.14的医院临床诊疗服务模块。

## 技术栈
- **JDK**: 17
- **Spring Boot**: 3.2.4
- **MyBatis-Plus**: 3.5.6
- **PostgreSQL**: 16.14
- **JWT**: jjwt 0.12.5

## 功能模块

### 1. 电子病历管理
- **POST** `/clinical-service/record/save` - 创建电子病历
- **PUT** `/clinical-service/record/update` - 更新电子病历
- **GET** `/clinical-service/record/{patientId}` - 查询患者病历列表
- **GET** `/clinical-service/record/appointment/{appointmentId}` - 根据挂号ID查询病历

### 2. 处方管理
- **POST** `/clinical-service/prescription/add` - 添加药品处方
- **GET** `/clinical-service/prescription/list/{recordId}` - 查询处方列表

### 3. 检查申请管理
- **POST** `/clinical-service/exam-order/add` - 开具检查申请
- **GET** `/clinical-service/exam-orders/{recordId}` - 查询检查申请列表

### 4. AI辅助诊断
- **POST** `/clinical-service/ai/diagnosis-suggest` - 获取AI诊断建议

### 5. 药品库存管理（管理员）
- **GET** `/clinical-service/drug-stocks/query` - 查询药品库存
- **POST** `/clinical-service/drug-stocks/update` - 管理药品库存
- **POST** `/clinical-service/admin/drug` - 添加药品
- **DELETE** `/clinical-service/drug/{drugId}` - 删除药品

## 快速开始

### 1. 数据库初始化
```bash
psql -U user -h localhost
\i D:/JAVAproject/hospital/backend/clinical-service/src/main/resources/sql/clinical.sql
```

### 2. 修改配置
编辑 `src/main/resources/application.yml`:
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/clinical_db
    username: your_username
    password: your_password
```

### 3. 启动服务
```bash
cd clinical-service
mvn clean package
java -jar target/clinical-service-1.0-SNAPSHOT.jar
```

## TODO标记说明

以下功能需要微服务调用，已标记TODO：

1. **病历创建/更新**: 需要调用appointment-service验证挂号记录是否存在
2. **处方开具**: 需要调用auth-service验证医生权限
3. **检查申请**: 需要调用auth-service验证医生权限
4. **AI诊断**: 需要调用AI网关服务获取真实诊断建议

## 注意事项

1. **Token认证**: 所有接口都需要在Header中携带有效的JWT Token
2. **事务管理**: 处方开具、检查申请等操作使用了@Transactional保证数据一致性
3. **库存管理**: 处方开具时会自动扣减药品库存
4. **JSONB字段**: ai_suggestion字段使用PostgreSQL的JSONB类型存储结构化数据
5. **VO模块**: 所有查询接口均返回VO对象，便于前端展示和数据封装
6. **分页支持**: 使用PageResultVO统一处理分页结果

## 项目结构
```
clinical-service/
├── src/main/java/com/neusoft/
│   ├── ClinicalServiceApplication.java     # 启动类
│   ├── common/                              # 公共类
│   │   └── Result.java
│   ├── config/                              # 配置类
│   │   ├── GlobalExceptionHandler.java
│   │   ├── MyMetaObjectHandler.java
│   │   └── WebConfig.java
│   ├── controller/                          # 控制器
│   │   ├── ClinicalController.java          # 临床诊疗接口
│   │   └── AdminDrugController.java         # 药品管理接口
│   ├── dto/                                 # 数据传输对象
│   │   ├── MedicalRecordRequest.java
│   │   ├── PrescriptionRequest.java
│   │   ├── ExamOrderRequest.java
│   │   ├── DrugItemRequest.java
│   │   └── AiDiagnosisRequest.java
│   ├── entity/                              # 实体类
│   │   ├── MedicalRecord.java
│   │   ├── Prescription.java
│   │   ├── ExamOrder.java
│   │   ├── DrugItem.java
│   │   └── ExamItem.java
│   ├── interceptor/                         # 拦截器
│   │   └── AuthInterceptor.java
│   ├── mapper/                              # Mapper接口
│   │   ├── MedicalRecordMapper.java
│   │   ├── PrescriptionMapper.java
│   │   ├── ExamOrderMapper.java
│   │   ├── DrugItemMapper.java
│   │   └── ExamItemMapper.java
│   ├── service/                             # 服务层
│   │   ├── MedicalRecordService.java
│   │   ├── PrescriptionService.java
│   │   ├── ExamOrderService.java
│   │   ├── DrugItemService.java
│   │   └── AiDiagnosisService.java
│   ├── util/                                # 工具类
│   │   └── JwtUtil.java
│   └── vo/                                  # 视图对象（前端展示）
│       ├── MedicalRecordVO.java             # 病历展示对象
│       ├── PrescriptionVO.java              # 处方展示对象
│       ├── ExamOrderVO.java                 # 检查申请展示对象
│       ├── DrugStockVO.java                 # 药品库存展示对象
│       ├── DrugInfoVO.java                  # 药品信息展示对象
│       ├── AiDiagnosisVO.java               # AI诊断展示对象
│       ├── MedicalRecordDetailVO.java       # 病历详情复合对象
│       └── PageResultVO.java                # 分页结果对象
└── src/main/resources/
    ├── sql/clinical.sql                     # 数据库脚本
    └── application.yml                      # 配置文件
```

## 开发者
Neusoft - Hospital Management System Team
