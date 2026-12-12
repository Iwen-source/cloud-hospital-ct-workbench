# Backend Integration

## Current CT Backend

The CT backend is Spring Boot 3.2.4, Java 17, package `com.bababoyi.ctrebuild`. Existing standalone endpoints remain:

- `GET /api/cases`
- `GET /api/cases/{caseId}`
- `POST /api/ai/**`
- `GET|POST|PUT /api/medical-records/**`

## Hospital-Compatible API

New compatibility endpoints use the requested prefix and hospital response shape:

- `GET /api/ct/studies`
- `GET /api/ct/studies/{studyId}`
- `GET /api/ct/studies/{studyId}/series`
- `GET /api/ct/series/{seriesId}/images`
- `GET /api/ct/images/{imageId}`
- `POST /api/ct/ai/analyze`
- `POST /api/ct/ai/chat`
- `GET /api/ct/reports/{studyId}`
- `POST /api/ct/reports`
- `PUT /api/ct/reports/{reportId}`
- `GET /api/ct/medical-records/{studyId}`
- `POST /api/ct/medical-records`
- `PUT /api/ct/medical-records/{recordId}`

Response:

```json
{ "code": 200, "message": "success", "data": {} }
```

## Future Gateway Route

Add this later in `hospital/gateway-service`, not now:

```yaml
- id: ct-service
  uri: lb://ct-service
  predicates:
    - Path=/api/v1/ct-service/**
  filters:
    - StripPrefix=2
```

When deployed behind the hospital gateway, expose CT as `/api/v1/ct-service/api/ct/**` or adjust the CT service context path after the route contract is finalized.
