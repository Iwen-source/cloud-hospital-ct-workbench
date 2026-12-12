# Auth Integration

CT remains standalone by default:

```bash
CT_AUTH_ENABLED=false
```

When embedded into the hospital system, enable:

```bash
CT_AUTH_ENABLED=true
```

The CT backend accepts:

- `Authorization: Bearer <token>`
- `X-User-Id`
- `X-User-Type`
- `X-Real-Name`
- `X-Doctor-Id`
- `X-Department-Id`
- `X-Hospital-Id`

The hospital gateway already validates JWT and injects `X-User-Id`, `X-User-Type`, `X-Real-Name`. CT stores these values in request-local `CurrentUserContext` with prepared fields:

- `currentUserId`
- `currentDoctorId`
- `currentDepartmentId`
- `currentHospitalId`

JWT signature validation can be added later if CT is exposed without the hospital gateway.
