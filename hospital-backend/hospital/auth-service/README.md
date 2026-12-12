# 认证服务 (auth-service)

## 项目概述
基于Spring Boot 3.2.4 + MyBatis-Plus 3.5.x + PostgreSQL 16.14的医院认证服务模块。

## 技术栈
- **JDK**: 17
- **Spring Boot**: 3.2.4
- **MyBatis-Plus**: 3.5.6
- **PostgreSQL**: 16.14
- **JWT**: jjwt 0.12.5
- **密码加密**: BCrypt

## 功能模块

### 1. 患者模块
- **POST** `/auth-service/patient/register` - 患者注册
- **POST** `/auth-service/patient/login` - 患者登录
- **PUT** `/auth-service/patient/update-info` - 更新患者信息(需Token)
- **GET** `/auth-service/patient/info` - 查询患者信息(需Token)

### 2. 医生模块
- **POST** `/auth-service/doctor/register` - 医生注册
- **POST** `/auth-service/doctor/login` - 医生登录
- **GET** `/auth-service/doctor/info` - 查询医生信息(需Token)

### 3. 管理员模块
- **POST** `/auth-service/admin/login` - 管理员登录
- **GET** `/auth-service/admin/info` - 查询管理员信息(需Token)

## 快速开始

### 1. 数据库初始化
```bash
# 连接PostgreSQL
psql -U user -h localhost

# 执行SQL脚本
\i D:/JAVAproject/hospital/backend/auth-service/src/main/resources/sql/db.sql
```

### 2. 修改配置
编辑 `src/main/resources/application.yml`:
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/auth_db
    username: your_username
    password: your_password
```

### 3. 启动服务
```bash
cd auth-service
mvn clean package
java -jar target/auth-service-1.0-SNAPSHOT.jar
```

或使用IDE直接运行 `AuthServiceApplication.java`

### 4. 测试接口

#### 患者注册示例
```bash
curl -X POST http://localhost:8081/auth-service/patient/register \
  -H "Content-Type: application/json" \
  -d '{
    "phone": "13800138000",
    "password": "123456",
    "realName": "张三",
    "idCardNo": "110101199001011234",
    "userType": "PATIENT"
  }'
```

#### 患者登录示例
```bash
curl -X POST http://localhost:8081/auth-service/patient/login \
  -H "Content-Type: application/json" \
  -d '{
    "phone": "13800138000",
    "password": "123456"
  }'
```

响应:
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
  }
}
```

#### 使用Token访问需要认证的接口
```bash
curl -X PUT http://localhost:8081/auth-service/patient/update-info \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..." \
  -H "Content-Type: application/json" \
  -d '{
    "emergencyContact": "13900139000",
    "birthday": "1990-01-01",
    "bloodType": "A"
  }'
```

## JWT Token说明

Token中存储的信息:
- `userId`: 用户ID
- `userType`: 用户类型(PATIENT/DOCTOR/ADMIN)
- `realName`: 真实姓名

Token有效期: 24小时

使用方式:
```bash
curl -X GET http://localhost:8081/auth-service/patient/info \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

响应示例:
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "patientId": 1234567890,
    "phone": "138****8000",
    "realName": "张三",
    "idCardNo": "1101**********1234",
    "emergencyContact": "13900139000",
    "allergyHistory": "无",
    "birthday": "1990-01-01",
    "bloodType": "A",
    "status": "ACTIVE"
  }
}
```

## 项目结构
```
auth-service/
├── src/main/java/com/neusoft/
│   ├── AuthServiceApplication.java    # 启动类
│   ├── common/                         # 公共类
│   │   └── Result.java                 # 统一返回结果
│   ├── config/                         # 配置类
│   │   ├── GlobalExceptionHandler.java # 全局异常处理
│   │   ├── MyMetaObjectHandler.java    # MyBatis-Plus自动填充
│   │   └── WebConfig.java              # Web配置(拦截器)
│   ├── controller/                     # 控制器
│   │   ├── PatientController.java      # 患者控制器
│   │   ├── DoctorController.java       # 医生控制器
│   │   └── AdminController.java        # 管理员控制器
│   ├── dto/                            # 数据传输对象
│   │   ├── PatientRegisterRequest.java
│   │   ├── PatientUpdateRequest.java
│   │   ├── PatientQueryResponse.java   # 患者查询响应DTO
│   │   ├── DoctorRegisterRequest.java
│   │   ├── DoctorQueryResponse.java    # 医生查询响应DTO
│   │   ├── LoginRequest.java
│   │   ├── LoginResponse.java
│   │   └── ...
│   ├── entity/                         # 实体类
│   │   ├── User.java
│   │   ├── PatientInfo.java
│   │   ├── DoctorInfo.java
│   │   ├── Department.java
│   │   └── Role.java
│   ├── vo/                             # 视图对象(用于前端展示)
│   │   ├── PatientInfoVO.java          # 患者信息VO
│   │   ├── DoctorInfoVO.java           # 医生信息VO
│   │   └── AdminInfoVO.java            # 管理员信息VO
│   ├── interceptor/                    # 拦截器
│   │   └── AuthInterceptor.java        # JWT认证拦截器
│   ├── mapper/                         # Mapper接口
│   │   ├── UserMapper.java
│   │   ├── PatientInfoMapper.java
│   │   └── ...
│   ├── service/                        # 服务层
│   │   ├── PatientService.java
│   │   ├── DoctorService.java
│   │   └── AdminService.java
│   └── util/                           # 工具类
│       └── JwtUtil.java                # JWT工具类
└── src/main/resources/
    ├── sql/db.sql                      # 数据库脚本
    └── application.yml                 # 配置文件
```

## 注意事项

1. **密码安全**: 所有密码使用BCrypt加密存储
2. **Token认证**: 除登录注册接口外，其他接口都需要在Header中携带Token
3. **参数校验**: 所有接口都进行了参数校验，不符合规则会返回400错误
4. **事务管理**: 注册等关键操作使用了@Transactional保证数据一致性
5. **自动填充**: createdAt和updatedAt字段由MyBatis-Plus自动填充

## 常见问题

### Q: Token如何传递?
A: 在HTTP Header中添加 `Authorization: Bearer <token>`

### Q: 如何修改Token有效期?
A: 修改 `application.yml` 中的 `jwt.expiration` (单位:毫秒)

### Q: 数据库连接失败?
A: 检查PostgreSQL是否启动，用户名密码是否正确

## 开发者
Neusoft - Hospital Management System Team
