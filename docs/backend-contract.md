# Backend contract: verified vs proposed (historical)

> **Historical Phase 2 reference.** The Android app no longer contains any HTTP
> client, backend configuration, upload/health repository or network permission;
> the legacy backend layer was removed in Phase 5.3.3. This document is kept
> only as context for the separate web project and must not be read as a
> current Android runtime dependency.

Audited read-only on 2026-12-15 from `/home/vaca/proyectos/kirkify.me-main`
(Express 5.3, multer 2.5, package version 1.2.0). Paths below are relative to
that repository. This file describes the web backend contract; anything under
**Proposed** is not implemented by the backend and is not assumed by the app.

## Verified: upload endpoint

`POST /api/upload` — `src/routes/upload.js`, `src/app.js`, `src/middleware/upload.js`

- Request: `multipart/form-data`.
  - `image`: required, exactly one file. Allowed declared MIME types:
    `image/jpeg`, `image/jpg`, `image/png`, `image/webp`.
  - `effect`: optional text field. Trimmed, lower-cased; absent or empty means
    `kirk`. Must be one of the 13 IDs below, otherwise HTTP 400.
  - Multer limits: file size 10 MiB by default (`MAX_FILE_SIZE_BYTES`, min
    1024), 1 file, 4 fields, 8 parts, 1 KiB per field.
  - Multipart field order is not significant to the handler; Android sends
    `image` then `effect`.
- No authentication, no cookies, no API key, no CORS middleware (native clients
  do not need CORS).
- `Cache-Control: no-store` is set on `/api/*`.
- Request ID: `X-Request-Id` is accepted when it matches
  `^[A-Za-z0-9._-]{8,128}$`, otherwise the server generates a UUID. The final
  value is echoed in the response header `X-Request-Id` (`src/middleware/request-context.js`).
- Middleware order: rate limit → upload gate → multer → route handler. A 429 or
  503 can therefore be returned before the uploaded file is validated.
- Server-side image validation: file bytes are sniffed for JPEG (`FF D8 FF`),
  PNG signature or `RIFF....WEBP`; the declared MIME type alone is not trusted
  (`src/lib/image-type.js`). HEIC/HEIF is not accepted by the backend even
  though the web UI converts those files client-side.
- Success: HTTP 200, `Content-Type: application/json`:

  ```json
  {
    "success": true,
    "outputPath": "/uploads/output/<prefix>_<uuid>.jpg",
    "originalName": "photo.jpg"
  }
  ```

  - `outputPath` is always an absolute path beginning `/uploads/output/` and
    currently always ends `.jpg`. The per-effect filename prefix is verified
    in `upload.js` (for example `kirkified_`, `mrbeastified_`,
    `tamamesified_`, `rosaliaified_`).
  - `originalName` is the client filename reduced to a basename, control
    characters stripped, truncated to 120 characters
    (`src/lib/filename.js`).
  - Temp uploads are always deleted in `finally`; failed outputs are cleaned
    up; timed-out outputs are removed after a grace period.

### Verified effect IDs (order and spelling)

```text
kirk, beast, tamames, speed, willyrex, netanyahu, vegeta777,
vinicius, yamal, rosalia, elonmusk, rubius, listo
```

Verified in both `src/routes/upload.js` and `public/script.js`. The Android
`EffectCatalog` test asserts the same order and IDs.

### Verified error bodies and status codes

All API failures return `Content-Type: application/json` with:

```json
{ "success": false, "error": "<human-readable message>" }
```

The backend does **not** serialize its internal error codes (`NO_FILE`,
`ENGINE_TIMEOUT`, ...); only the message is public. Android therefore maps on
HTTP status, not on message text (`src/errors.js`, `src/config.js`).

| Status | Verified triggers | Example message |
|---|---|---|
| 400 | `NO_FILE`; `INVALID_EFFECT`; unexpected multipart field; non-size multer error | "No file uploaded", "Choose a valid effect.", "Upload rejected. Send one image file in the \"image\" field." |
| 404 | Unknown `/api/*` route | "Not found" |
| 413 | Multer `LIMIT_FILE_SIZE` (> 10 MiB default); worker `IMAGE_TOO_LARGE` (pixel limits) | "Image is too large (10 MB maximum).", "Image dimensions are too large. Please use a smaller photo." |
| 415 | Declared MIME not in allowed set (file filter); bytes are not JPEG/PNG/WebP; worker `INVALID_IMAGE` | "Unsupported image format. Use a JPEG, PNG, or WebP file." |
| 422 | Worker `NO_FACES_DETECTED` | "No faces detected in the image. Try a different photo." |
| 429 | Per-client fixed-window rate limit exceeded | "Too many uploads. Please wait a minute." |
| 500 | Worker `PROCESSING_FAILED`; unhandled error | "Swap failed. Please try again." |
| 503 | Worker not ready; pending queue full; worker restart/exit/stdio failure | "The kirkifier is still warming up...", "The kirkifier is busy...", "The kirkifier is restarting..." |
| 504 | Worker `ENGINE_TIMEOUT` | "Swap timed out. Please try again." |

Headers on errors:

- 429: `Retry-After` in seconds (rate-limit window); also
  `RateLimit-Limit`, `RateLimit-Remaining`, `RateLimit-Reset` on every
  rate-limited request.
- 503 busy (gate or pending-queue check): `Retry-After: 5`. 503 not-ready does
  not set `Retry-After`.
- Error messages are configurable via environment variables on the server
  (`FILE_TOO_LARGE_MESSAGE`, `NO_FACES_DETECTED_ERROR_MESSAGE`,
  `GENERIC_ERROR_MESSAGE`), so Android must not match their text.

### Verified limits and operational behaviour

- Default max upload: 10 MiB (`10 * 1024 * 1024` bytes), configurable by server
  env; Android's fixed 10 MiB client guard matches the default.
- Rate limit defaults: 10 requests per 60 s window per client (`src/config.js`,
  `src/middleware/rate-limit.js`); IPv4-mapped IPv6 is normalized to IPv4;
  IPv6 is bucketed by `/64`. State is in-memory per server instance.
- Concurrency defaults: 2 concurrent uploads per IP, 4 pending worker
  requests, 8 active uploads (`src/upload-gate.js`).
- Worker timeout: 30 s default; HTTP server request timeout: 60 s, headers 20 s,
  keep-alive 5 s (`server.js`). The web frontend aborts at 45 s.
- Result retention: `UPLOAD_RETENTION_MS` default 1 hour, cleanup job every
  10 minutes (`src/config.js`, `src/maintenance.js`). There is no API to extend
  retention.
- Retrieved results: `GET /uploads/output/<file>` serves the JPEG with
  `Cache-Control: private, max-age=3600, immutable` and
  `X-Content-Type-Options: nosniff`. The URL is unauthenticated: anyone with
  the link can fetch the result until cleanup.
- No upload history, accounts, deletion endpoint or status polling endpoint.

### Verified health endpoint

`GET /healthz` — `src/routes/health.js`

- HTTP 200 when the Python worker is ready, HTTP 503 while starting.
- Body:

  ```json
  {
    "status": "ok",
    "version": "1.2.0",
    "pendingRequests": 0,
    "activeUploads": 0,
    "uptimeSeconds": 123,
    "workerReady": true
  }
  ```

  `status` is `"ok"` or `"starting"`. Android uses only `status`, `version` and
  `workerReady`.

## Proposed: improvements for a robust mobile contract

Not implemented by the backend, not depended on by Phase 2 code:

1. **Stable machine error codes.** Return
   `{"success":false,"code":"RATE_LIMITED","error":"..."}` alongside the human
   message, with a documented enum. This removes ambiguity where several
   causes share one status (notably 413 bytes vs dimensions, and 415 MIME vs
   bytes).
2. **Versioned, documented API.** Publish an OpenAPI/contract document and a
   route prefix (for example `/api/v1/upload`) or an explicit compatibility
   promise for `/api/upload`.
3. **Result metadata.** Return result `expiresAt`/`retentionSeconds` and
   content type, and decide whether an absolute result URL should be returned.
   Retention is currently only an environment default.
4. **Consistent retry hints.** Add `Retry-After` to 504 and consider jittered
   hints for 503 not-ready; keep them in integer seconds.
5. **Idempotency key.** If mobile retries ever become automatic, accept a
   client key to avoid duplicate paid processing. Phase 2 does not retry.
6. **CORS only if a cross-origin web client is added.** Native Android needs no
   CORS headers; do not add permissive wildcard CORS for mobile's sake.
7. **Upload size/type consistency.** Document whether `MAX_FILE_SIZE_BYTES`
   differs from the 10 MiB default and expose limits in a capabilities endpoint
   if they are tuned per deployment.
8. **HEIC handling.** Either keep the documented "client converts to
   JPEG/PNG/WebP" rule or accept HEIC server-side; Phase 3 must transcode
   HEIC/HEIF on device because the verified backend rejects it.
9. **Abuse protection.** Rate limiting is in-memory per process and there is no
   authentication; a multi-instance/public deployment needs a shared limiter
   and an abuse policy. This is a backend/ops decision, not an Android change.
10. **Health route placement.** `/healthz` is unversioned and not under `/api`;
    if it moves, update the mapper and this contract together.

## Out of scope for Phase 2

Photo picker, camera, URI handling, decode/HEIC/downscale (`PhotoPreparer`),
upload progress, cancel UI, result image download/cache/save/share, retry UX
and state transitions. Those are Phase 3 and Phase 4 work; the HTTP layer
exposes seams only.
