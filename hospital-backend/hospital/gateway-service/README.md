# gateway-service 网关服务

端口: **8080**

## 作用

1. **统一入口** — 前端只需访问 `localhost:8080/api/v1`，不关心后端服务分散的端口
2. **JWT 认证** — 全局过滤器统一校验 Token，下游服务无需重复解析
3. **路径重写** — 剥离 `/api/v1` 前缀后转发给实际服务
4. **跨域处理** — Gateway 层统一配置 CORS

## 架构

```
前端 (baseURL: /api/v1)
  │
  ▼
┌─────────────────┐
│  Gateway :8080   │
│  ┌─────────────┐ │
│  │ CorsConfig   │ │  ← 跨域放行
│  └─────────────┘ │
│  ┌─────────────┐ │
│  │GlobalFilter  │ │  ← JWT 校验（白名单路径跳过）
│  │              │ │     注入 X-User-Id / X-User-Type / X-Real-Name
│  └─────────────┘ │
│  ┌─────────────┐ │
│  │ Route        │ │  ← StripPrefix=2, lb://服务名
│  └─────────────┘ │
└────────┬────────┘
         │
    ┌────┼────┬──────────┐
    ▼    ▼    ▼          ▼
  auth  appointment  clinical
  :8081   :8082      :8083
```

## 路由规则

| 前端路径 | StripPrefix | 转发到 |
|---------|-------------|--------|
| `/api/v1/auth-service/**` | 去掉 `/api/v1` | `lb://auth-service/**` |
| `/api/v1/appointment-service/**` | 去掉 `/api/v1` | `lb://appointment-service/**` |
| `/api/v1/clinical-service/**` | 去掉 `/api/v1` | `lb://clinical-service/**` |

## JWT 认证

### 白名单（跳过认证）

| 路径 | 说明 |
|------|------|
| `/api/v1/auth-service/patient/login` | 患者登录 |
| `/api/v1/auth-service/patient/register` | 患者注册 |
| `/api/v1/auth-service/doctor/login` | 医生登录 |
| `/api/v1/auth-service/doctor/register` | 医生注册 |
| `/api/v1/auth-service/admin/login` | 管理员登录 |

### 认证流程

```
1. 请求到达 → AuthGlobalFilter
2. 路径在白名单？→ 直接放行
3. 提取 Authorization: Bearer <token>
4. 校验 JWT（密钥 + 过期时间）
5. 注入请求头:
   - X-User-Id    ← userId
   - X-User-Type  ← userType
   - X-Real-Name  ← realName
6. 下游服务通过 AuthInterceptor 读这些头即可
```

## 下游服务改造

网关接管认证后，各服务的 `AuthInterceptor` 从 **解析 JWT** 改为 **读请求头**：

```java
// 之前：自己解析 JWT
jwtUtil.validateToken(token);
request.setAttribute("userId", jwtUtil.getUserIdFromToken(token));

// 现在：读网关注入的头
request.getHeader("X-User-Id");
request.getHeader("X-User-Type");
request.getHeader("X-Real-Name");
```

## 依赖

```xml
spring-cloud-starter-gateway      <!-- Gateway -->
spring-cloud-starter-loadbalancer <!-- 负载均衡 -->
spring-cloud-starter-alibaba-nacos-discovery <!-- 服务发现 -->
jjwt-api / jjwt-impl / jjwt-jackson <!-- JWT 解析 -->
lombok
```

## 启动顺序

1. Nacos Server
2. 各业务服务 (auth, appointment, clinical)
3. Gateway (:8080)
