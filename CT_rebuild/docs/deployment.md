# Deployment

## Standalone Development

Backend:

```bash
cd backend
cp .env.example .env
mvn spring-boot:run
```

Frontend:

```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```

Python imaging service:

```bash
./scripts/start_python.sh
```

## Linux / ECS

1. Install JDK 17, Node.js, PostgreSQL and Python dependencies.
2. Initialize `hospital_ct` with `database/schema.sql`.
3. Store all secrets in environment variables or systemd EnvironmentFile.
4. Run backend on `SERVER_PORT=8088`.
5. Serve frontend build with Nginx.
6. Proxy `/api` to the CT backend and Python image APIs to the Python service.

## Future Hospital Deployment

Run CT behind the hospital gateway as `ct-service`. Set:

```bash
CT_AUTH_ENABLED=true
VITE_API_BASE_URL=http://hospital-gateway:8080
VITE_API_PREFIX=/api/v1/ct-service/api
VITE_HOSPITAL_INTEGRATION_MODE=true
```
