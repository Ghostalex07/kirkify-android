# ADR-0009: Domain error model and HTTP mapping

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

The current Express backend returns a status code and
`{"success":false,"error":"<human message>"}`. It does **not** expose a stable
machine-readable error code; codes such as `NO_FILE` and `ENGINE_TIMEOUT` exist
only inside the server and are logged, not serialized. Android must not display
raw exception text, backend wording, stack traces or infrastructure detail, and
must not invent error codes the backend does not send.

## Decision

Use a sealed `UploadError` domain type; repositories return
`UploadOutcome.Success` or `UploadOutcome.Failure(UploadError)`. No raw message
is carried by the domain type.

| Verified backend behaviour | Domain error |
|---|---|
| DNS/connect/socket failure, no route | `NetworkUnavailable` |
| 503 `ENGINE_NOT_READY` / `ENGINE_BUSY` / worker restarting | `BackendUnavailable(retryAfterSeconds)` |
| Client timeout, backend 504 `ENGINE_TIMEOUT`, HTTP 408 | `RequestTimeout` |
| 415 when the declared type was supported (bytes rejected) | `InvalidImage` |
| Local unsupported MIME type; 415 with unsupported declared type | `UnsupportedFormat` |
| Local > 10 MiB; backend 413 file size or pixel dimensions | `FileTooLarge` |
| 429 with `Retry-After` | `RateLimited(retryAfterSeconds)` |
| 422 `NO_FACES_DETECTED` | `NoFacesDetected` |
| 400 `NO_FILE` / `INVALID_EFFECT` / malformed multipart | `InvalidRequest` |
| 500, other 5xx, unexpected 401/403/404 | `ServerError` |
| Missing/invalid build endpoint | `ServerNotConfigured` |
| Malformed JSON, unexpected status, TLS/protocol failure | `UnknownError` |

Rules:

- Status mapping lives in `UploadResponseMapper` and is pure/testable.
- Mapping keys on the HTTP status, not on the human `error` string.
- `Retry-After` is parsed only as non-negative integer seconds (the verified
  backend format); HTTP-date values become `null`.
- Cancellation rethrows `CancellationException`; it is never converted into an
  error result.
- Client-side validation happens before any request: empty bytes
  (`InvalidImage`), > 10 MiB (`FileTooLarge`), unsupported MIME
  (`UnsupportedFormat`), effect not in `EffectCatalog` (`InvalidRequest`).
- `415` is split into `InvalidImage` vs `UnsupportedFormat` using the
  client-declared MIME type, because the backend intentionally collapses both
  cases into one status.

## Proposed backend changes (not implemented here)

Add a stable `code` field beside `error`
(`{"success":false,"code":"RATE_LIMITED","error":"..."}`) and document all
values. Until then, the mapper remains status-based; new backend statuses fall
back to `ServerError`/`UnknownError` rather than being guessed.
