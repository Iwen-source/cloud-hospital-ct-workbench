# CT Rebuild Backend

Spring Boot 3.2.4 metadata API for the rebuilt CT workstation.

## Run

```bash
cd /media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/CT_rebuild/backend
mvn spring-boot:run
```

Swagger UI:

```text
http://127.0.0.1:8088/swagger-ui.html
```

The backend indexes CQ500 directories and CSV labels directly from:

```text
/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data
```
