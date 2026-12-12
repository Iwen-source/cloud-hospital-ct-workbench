# Frontend Integration

## Recommended Mount

- Route: `/doctor/ct-workbench`
- Menu name: `CT影像工作台`
- Role: `DOCTOR`
- Best location: doctor layout sidebar near `问诊` and `AI辅助诊断`.

## Option 1: iframe

Run CT independently and embed it from the doctor route:

```vue
<iframe src="http://ct-host:5173/ct-workbench" class="ct-frame" />
```

Pass the token through same-origin `localStorage` where possible. If cross-origin, pass it through a short-lived signed URL or `postMessage`, then store it as `localStorage.token` inside the CT app.

## Option 2: Micro Frontend

Build CT with:

```bash
VITE_PUBLIC_BASE=/doctor/ct-workbench/
npm run build
```

Serve the built assets under the hospital frontend domain. Keep API calls pointed at the hospital gateway:

```bash
VITE_API_BASE_URL=http://localhost:8080
VITE_API_PREFIX=/api/v1/ct-service/api
VITE_CT_API_PREFIX=/api/ct
```

## Option 3: Direct Vue Migration

Move CT views/components into `hospital-frontend/src/views/doctor/ct-workbench`. Reuse the hospital `request.ts` Axios wrapper and Pinia store pattern. Keep the CT image viewport styles and Python service calls isolated because medical image contrast is more important than ordinary admin visual consistency.

## Theme Alignment

`frontend/src/styles/hospital-theme.css` maps CT variables to the hospital frontend palette:

- Primary: `#0096c7`
- Hover: `#00b4d8`
- Background: `#f5f9fb`
- Cards: white, light border, 6-10px radius

The dark CT viewport is intentionally preserved.
