# Phase 2 report — HTTP/backend communication layer

**Date:** 2026-12-15
**Version:** 0.1.0 (versionCode 1) — version unchanged from Phase 1
**Scope:** production HTTP/backend layer for an independent future Kirkify
backend. No photo picker, upload UI, progress, result UI or backend deployment.
**Verdict:** PASS for the Phase 2 scope (verified locally; CI runs on push).

## 1. Audit first (read-only)

The original web repository (`/home/vaca/proyectos/kirkify.me-main`) was read
only. Files inspected: `src/routes/upload.js`, `src/routes/health.js`,
`src/app.js`, `src/errors.js`, `src/config.js`, `server.js`,
`src/middleware/{upload,rate-limit,request-context,security}.js`,
`src/upload-gate.js`, `src/lib/{image-type,filename}.js`,
`src/maintenance.js`, `public/script.js`, `public/index.html`, `package.json`
and relevant tests under `test/`.

Verified contract highlights (full detail and proposals in
[`docs/backend-contract.md`](backend-contract.md)):

- `POST /api/upload`, multipart `image` (single, required) + optional `effect`
  (trimmed/lower-cased, empty → `kirk`); 13 exact IDs in catalog order.
- Success 200 `{success:true, outputPath:"/uploads/output/<prefix>_<uuid>.jpg",
  originalName}`; `outputPath` is relative to the backend origin.
- Errors `{success:false, error:"<human message>"}`; no machine-readable code
  is serialized. Statuses: 400, 413, 415, 422, 429, 500, 503, 504, 404.
- Limits: default 10 MiB, MIME + magic-byte JPEG/PNG/WebP only (HEIC rejected),
  10 requests/60 s per client, 2 concurrent/IP, 4 pending, 8 active, 30 s worker
  timeout, 60 s HTTP request timeout, results retained ~1 h.
- `X-Request-Id` honoured/echoed; `Retry-After` seconds on 429 and 503 busy.
- `GET /healthz` 200/503 `{status, version, pendingRequests, activeUploads,
  uptimeSeconds, workerReady}`.
- Results served unauthenticated at `/uploads/output/<file>` with private
  1-hour cache; no accounts, history, deletion or polling endpoint.

The audit's verified contract was implemented; backend improvements (stable
error codes, result expiry metadata, idempotency key, documented limits, etc.)
are documented as **proposed** and are not assumed by the app.

## 2. HTTP stack decision (ADR-0008)

Chosen: **OkHttp 5.5.1 + kotlinx.serialization JSON 1.13.0**, no Retrofit, no
Ktor Client. Reasons: one upload route and one health route; no dynamic proxy
or plugin graph; first-class Android compatibility and cancellation; multipart
and streaming built in; same-project MockWebServer for deterministic tests;
direct access to status/headers and safe diagnostics.

Versions verified from Maven Central metadata / project metadata on 2026-12-15:
OkHttp `5.5.1`, kotlinx.serialization-json `1.13.0`, `mockwebserver3-junit4`
`5.5.1`; alternatives evaluated: Retrofit `3.0.0`, Ktor Client `3.6.2`.
Full comparison and rationale: `docs/decisions/0008-http-stack.md`.

## 3. Implementation

- **Central client:** `core/network/HttpClientFactory.kt` — one shared
  `OkHttpClient` from `DefaultAppContainer`; connect 10 s, write 30 s, read
  75 s, call 90 s (outlives the 60 s server timeout so a backend 60 s/504
  response can be received); redirects and retries disabled; connection pool
  and dispatcher shared; no cache/cookies/auth.
- **Interceptors:** `UserAgentInterceptor` (`Kirkify-Android/<version>`);
  `SafeLoggingInterceptor` debug-only, logs method/path/status/duration/request
  id only, never headers/bodies/filenames/exception text; release uses
  `HttpLogger.None`.
- **Cancellation:** `core/network/CallAwait.kt` wraps OkHttp async call in
  `suspendCancellableCoroutine`; cancellation cancels the call/socket;
  `CancellationException` propagates.
- **API:** `data/remote/KirkifyApi.kt` — `POST api/upload` (`image` multipart
  with sanitized basename + normalized MIME, `effect` text) and `GET healthz`;
  `Accept: application/json`, generated `X-Request-Id`; response body capped at
  64 KiB via `peekBody`.
- **DTOs:** `data/remote/dto/ApiDtos.kt` (`internal @Serializable`):
  `UploadResponseDto(success, outputPath, originalName)`,
  `ApiErrorDto(success, error)`, `HealthResponseDto(status, version,
  pendingRequests, activeUploads, uptimeSeconds, workerReady)`;
  `KirkifyJson` ignores unknown keys.
- **Mappers:** `UploadResponseMapper` (verified status mapping, output path
  validation `/uploads/output/<safe>`, dot-segment rejection, same-origin URL
  resolution, bounded `originalName`), `BackendStatusMapper`,
  `NetworkFailureMapper`; `Retry-After` parsed as non-negative integer seconds.
- **Repositories:** `HttpUploadRepository`, `HttpBackendStatusRepository`,
  plus `Unconfigured*Repository` stubs. Local guards run before network: empty
  bytes → `InvalidImage`; > 10 MiB → `FileTooLarge`; unsupported MIME →
  `UnsupportedFormat`; non-catalog effect ID → `InvalidRequest`. DTOs and
  transport facts never cross into `domain` or `presentation`.
- **DI:** `DefaultAppContainer` lazily constructs the client only when a
  repository is used; unconfigured builds never touch the network.
- **UI:** unchanged behavior (still only `ProcessingState.Idle`); About now also
  states that photo processing stays unavailable until an independent backend
  is configured, and its footer reads Phase 2.

## 4. Domain error model (ADR-0009)

`UploadOutcome.Success(result)` / `UploadOutcome.Failure(UploadError)`; sealed
`UploadError`: `NetworkUnavailable`, `BackendUnavailable(retryAfterSeconds)`,
`RequestTimeout`, `InvalidImage`, `UnsupportedFormat`, `FileTooLarge`,
`RateLimited(retryAfterSeconds)`, `NoFacesDetected`, `InvalidRequest`,
`ServerError`, `ServerNotConfigured`, `UnknownError`. No raw message/exception
is carried to UI. Mapping table and proposed backend `code` field are in
`docs/decisions/0009-domain-error-model.md`.

## 5. Server configuration (ADR-0010)

- Environments `DEVELOPMENT`, `TESTING`, `PRODUCTION`; unknown strings fail
  closed to production. Invalid/absent endpoint yields `ServerNotConfigured`
  before any request.
- Debug: `development` + `http://10.0.2.2:3000/` (emulator loopback only).
- Release default: `production` + `SERVER_BASE_URL=""` (unconfigured, verified
  in generated release `BuildConfig` and javap); builds/tests pass with no URL.
- Release can be pointed at an independent backend via optional
  `-PkirkifyServerUrl=https://...` (verified generation with
  `https://api.example.invalid/`, then rebuilt default empty). Production
  rejects cleartext; all environments reject credentials, query and fragment.
- Validation rules: absolute HTTP(S), host required, loopback-only cleartext
  for non-production (`localhost`, `127.0.0.1`, `::1`, `10.0.2.2`), lower-cased
  host, trailing `/`.
- About/Privacy screen displays the honest state:
  "Not configured in this build. No production URL is bundled." plus the
  unavailable-until-configured detail and build environment.

## 6. Tests added and results

New tests (JVM, no emulator or real backend):

- `UploadResponseMapperTest` (17): verified success body, absolute result URL,
  unknown additive fields, missing/false success, path traversal/off-origin
  rejection, original-name sanitization, all mapped statuses (400/404/408/413/
  415/418/422/429/500/502/503/504/302), 415 split by declared MIME,
  Retry-After, malformed/non-JSON bodies, health mapping, wrong root type.
- `HttpUploadRepositoryTest` (21, MockWebServer): multipart shape/headers/filename sanitization,
  success URL resolution, 415/422/429/503 mapping, malformed success body,
  read timeout, refused connection, coroutine cancellation, unconfigured and
  invalid configuration (0 requests), unsupported MIME/empty/oversize/forged
  effect local guards (0 requests), health ready/starting/unreachable/
  not-configured/GET path.
- `ServerConfigTest` additions (+6, now 14): testing env, loopback-only testing
  cleartext, embedded credentials rejection, `configuredBaseUrl`, IPv6
  loopback, host lower-casing.
- `AppManifestTest` addition (+1, now 5): debug network-security XML parsed —
  base cleartext false, only `localhost`, `127.0.0.1`, `10.0.2.2` domains.

Commands and results (final run on 2026-12-15):

```text
./gradlew :app:testDebugUnitTest
  BUILD SUCCESSFUL — 84 tests, 0 failures, 0 skipped:
    AppManifestTest                    5
    ServerConfigTest                  14
    UploadResponseMapperTest          17
    HttpUploadRepositoryTest          21
    EffectCatalogTest                  6
    CastingViewModelTest               6
    AboutScreenTest                    5
    CastingScreenTest                  7
    NavigationTest                     3

./gradlew :app:lintDebug
  BUILD SUCCESSFUL — "No issues found."

./gradlew :app:assembleDebug :app:assembleRelease
  BUILD SUCCESSFUL
```

`unitTests.isReturnDefaultValues = true` was added because OkHttp's Android
platform probes `android.util.Log`; without it plain JVM tests throw.

NSC release policy is release-only resource; verified on the assembled APK with
`aapt2 dump xmltree`: `base-config cleartextTrafficPermitted=false`, system
trust anchors only. Debug APK xmltree: base false plus domain-config true only
for `localhost`, `127.0.0.1`, `10.0.2.2`.

The Phase 1 device smoke test was not rerun in Phase 2 (no emulator was left
running and no device-specific behavior changed); About changes are covered by
the Robolectric About test. This is a limitation, not a claim.

## 7. Builds and APK inspection

- Debug: `app/build/outputs/apk/debug/app-debug.apk` — 15,361,549 bytes,
  debug-signed, applicationId `com.ghostalex07.kirkify.debug`, versionName
  `0.1.0`, versionCode `1`, minSdk 26, targetSdk 37.
- Release: `app/build/outputs/apk/release/app-release-unsigned.apk` —
  1,505,435 bytes, **unsigned** (apksigner: "DOES NOT VERIFY", expected),
  applicationId `com.ghostalex07.kirkify`, same version.
- Permissions: `INTERNET` plus AndroidX's internal
  `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; no camera/storage/location/
  microphone/contacts/notifications. `allowBackup=false`.
- Release BuildConfig: `SERVER_ENVIRONMENT="production"`,
  `SERVER_BASE_URL=""`. Debug: `"development"`, `"http://10.0.2.2:3000/"`.

## 8. Documentation and ADRs

Added/updated:

- `README.md` — native Android/Kotlin/Compose/Material 3 intro, 13 effects,
  prepared backend architecture, planned remote processing, phased status.
- `docs/architecture.md` — HTTP layer, error model, config, security, seams,
  testing layers.
- `docs/building.md` — new toolchain versions, tests, backend property and
  network policy, APK inspection.
- `docs/backend-contract.md` — verified contract with source references vs
  proposed backend improvements.
- `docs/PHASE2-REPORT.md` — this report.
- `NOTICE.md` — OkHttp/Okio/kotlinx.serialization/MockWebServer/JUnit credits.
- ADRs: `0008-http-stack.md`, `0009-domain-error-model.md`,
  `0010-server-configuration.md`, `0011-simulated-backend-tests.md`.

`docs/PHASE0-REPORT.md` and `docs/PHASE1-REPORT.md` were not modified. The
original web repository was never modified.

## 9. No Fly.io / no invented URL

No Fly.io dependency, Gradle plugin, `fly.toml`, deployment workflow, token,
Fly URL or tooling exists in the Android repository. No production URL is
invented or committed; release base URL is empty. Only debug loopback
`10.0.2.2:3000` is configured.

## 10. Limitations and pending work

- Phase 2 does not wire the HTTP layer into Compose/ViewModel; the app still
  cannot select or upload a photo. No progress, cancel UI, result, save/share
  or image cache (Phases 3–5).
- No real backend integration test was run against the original service or a
  deployed server; tests use MockWebServer and verified contract fixtures.
- Backend has no stable error codes; mapping is status-based. Proposed contract
  improvements are not implemented server-side.
- Release remains unsigned; no Tink/EncryptedSharedPreferences needed (no
  persisted secrets/data in this phase).
- No certificate pinning: production endpoints are not fixed yet, and pinning
  an unknown backend would be brittle; platform trust store is used.
- Device/TLS/perf tests are not part of CI; emulator smoke test is local-only.
- Result download is not implemented; `UploadResult.resultUrl` is the seam.

## 11. What remains before Phase 3

- `PhotoPreparer` implementation: decode, EXIF orientation, downscale, HEIC/HEIF
  → JPEG conversion, ≤ 10 MiB, `PhotoUpload` construction.
- Android Photo Picker and camera integration (no storage/camera permissions
  needed with system pickers); URI handling and temp-file cleanup.
- Preview state (`ProcessingState.Preview`) and wiring the deferred CTA to the
  picker.

## 12. What remains for an independent production backend

- Choose a host and deploy the verified Express/Python service behind HTTPS
  with a stable, real URL; supply it with `-PkirkifyServerUrl` or CI secret.
- Implement proposed backend contract improvements: machine error codes,
  versioning/docs, result expiry metadata, consistent Retry-After, shared
  rate limiting/abuse policy for multi-instance deployments, HEIC policy.
- Release signing key custody, Play Console signing and production monitoring
  (owner decisions, not in this repo).
