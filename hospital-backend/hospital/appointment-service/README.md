# 预约服务 (appointment-service)

## 项目概述
基于Spring Boot 3.2.4 + MyBatis-Plus 3.5.x + PostgreSQL 16.14的医院预约挂号服务模块。

## 技术栈
- **JDK**: 17
- **Spring Boot**: 3.2.4
- **MyBatis-Plus**: 3.5.6
- **PostgreSQL**: 16.14
- **JWT**: jjwt 0.12.5

## 功能模块

### 1. 管理员排班管理
- **POST** `/appointment-service/admin/schedule/create` - 创建排班
- **GET** `/appointment-service/admin/schedule/list` - 查询排班列表
- **DELETE** `/appointment-service/admin/schedule/{scheduleId}` - 删除排班
- **PUT** `/appointment-service/admin/schedule/{scheduleId}` - 修改排班

### 2. 患者挂号
- **POST** `/appointment-service/booking/book` - 患者挂号
- **GET** `/appointment-service/booking/appointment?patientId={id}` - 查询挂号记录
- **GET** `/appointment-service/booking/list` - 查询可挂号的科室和医生
- **PUT** `/appointment-service/booking/cancel` - 取消挂号

### 3. 医生叫号
- **PUT** `/appointment-service/status/call` - 医生叫号
- **PUT** `/appointment-service/status/finish?appointmentId={id}` - 完成问诊
- **GET** `/appointment-service/doctor/list?doctorId={id}` - 查看待诊列表
- **POST** `/appointment-service/walk-in` - 医生线下挂号(暂未实现)

## 快速开始

### 1. 数据库初始化
```bash
psql -U user -h localhost
\i D:/JAVAproject/hospital/backend/appointment-service/src/main/resources/sql/appointment.sql
```

### 2. 修改配置
编辑 `src/main/resources/application.yml`:
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/appointment_db
    username: your_username
    password: your_password
```

### 3. 启动服务
```bash
cd appointment-service
mvn clean package
java -jar target/appointment-service-1.0-SNAPSHOT.jar
```

## 注意事项

1. **Token认证**: 所有接口都需要在Header中携带有效的JWT Token
2. **事务管理**: 挂号、取消等操作使用了@Transactional保证数据一致性
3. **号源管理**: 剩余号源以数据库为准，后续可集成Redis提升性能
4. **TODO标记**: 部分需要调用auth-service获取用户信息的地方已标记TODO

## 项目结构
```
appointment-service/
├── src/main/java/com/neusoft/
│   ├── AppointmentServiceApplication.java  # 启动类
│   ├── common/                              # 公共类
│   │   └── Result.java
│   ├── config/                              # 配置类
│   │   ├── GlobalExceptionHandler.java
│   │   ├── MyMetaObjectHandler.java
│   │   └── WebConfig.java
│   ├── controller/                          # 控制器
│   │   ├── AdminScheduleController.java     # 管理员排班
│   │   ├── BookingController.java           # 患者挂号
│   │   └── DoctorController.java            # 医生叫号
│   ├── dto/                                 # 数据传输对象
│   │   ├── ScheduleCreateRequest.java
│   │   ├── ScheduleUpdateRequest.java
│   │   ├── BookingRequest.java
│   │   ├── CancelRequest.java
│   │   └── CallRequest.java
│   ├── entity/                              # 实体类
│   │   ├── Schedule.java
│   │   ├── Appointment.java
│   │   └── WaitingQueue.java
│   ├── interceptor/                         # 拦截器
│   │   └── AuthInterceptor.java
│   ├── mapper/                              # Mapper接口
│   │   ├── ScheduleMapper.java
│   │   ├── AppointmentMapper.java
│   │   └── WaitingQueueMapper.java
│   ├── service/                             # 服务层
│   │   ├── ScheduleService.java
│   │   ├── AppointmentService.java
│   │   └── WaitingQueueService.java
│   └── util/                                # 工具类
│       └── JwtUtil.java
└── src/main/resources/
    ├── sql/appointment.sql                  # 数据库脚本
    └── application.yml                      # 配置文件
```

## 开发者
Neusoft - Hospital Management System Team
