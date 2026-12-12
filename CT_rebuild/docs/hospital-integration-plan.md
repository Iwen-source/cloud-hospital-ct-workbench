# Cloud Hospital Integration Plan

## Main Project Findings

Backend `hospital` is a Java 17 Spring Boot 3.2.4 multi-module project with `auth-service`, `appointment-service`, `clinical-service`, `gateway-service` and `common-api`. It uses Spring Cloud Gateway, Nacos discovery, MyBatis-Plus 3.5.6, PostgreSQL, Lombok, OpenFeign and JWT. Service packages are under `com.neusoft` with `controller`, `service`, `mapper`, `entity`, `dto`, `vo`, `config`, `common`.

The backend response shape is:

```json
{ "code": 200, "message": "success", "data": {} }
```

Gateway external routes use `/api/v1/{service-name}/**`, then strip `/api/v1`. Internal service controllers often use service prefixes such as `/clinical-service`. Gateway validates JWT and injects `X-User-Id`, `X-User-Type`, `X-Real-Name`; downstream services read those headers.

Frontend `hospital-frontend` is Vite + Vue 3 + TypeScript + Pinia + Vue Router + Element Plus. It stores `token` and `userInfo` in `localStorage`, sends `Authorization: Bearer <token>`, and uses role-based route groups `/patient`, `/doctor`, `/admin`. The visual system uses `#0096c7` primary color, light blue backgrounds, white cards, 6-10px radii and Element Plus tables/forms/buttons.

## Recommended CT Integration Point

Mount CT as a doctor-side imaging function:

- Route: `/doctor/ct-workbench`
- Menu: `CT影像工作台`
- Backend gateway route: `/api/v1/ct-service/**`
- CT internal compatible API: `/api/ct/**`

## Completed in CT Rebuild

- PostgreSQL schema prepared in `database/schema.sql`.
- Environment-driven backend and frontend configuration.
- Default dataset path remains `/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data`.
- Added auth context support for `Authorization` and `X-User-*` headers.
- Added hospital-style `HospitalResult<T>` and `/api/ct/**` compatibility endpoints.
- Added hospital theme CSS overlay while preserving image viewport contrast.
- Added integration docs for backend, frontend, database, auth and deployment.

## Still Requires Main Project Changes Later

- Add gateway route for `ct-service`.
- Add doctor menu and route entry in `hospital-frontend`.
- Decide whether CT runs as iframe, micro frontend, or migrated Vue pages.
- Define final report synchronization target if the hospital project adds a report table.
- Decide whether CT metadata lives in `hospital_ct` or a shared clinical database.
