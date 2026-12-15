# Architecture

Kirkify is a single-module Android app. Phase 1 built the Compose UI, catalog
and state seams; Phase 2 adds the HTTP/backend communication layer behind domain
interfaces. The UI does not call the network yet — picker/photo work is Phase 3
and upload/state wiring is Phase 4.

## Runtime shape

```text
MainActivity
  └─ KirkifyTheme
      └─ KirkifyApp (Navigation Compose)
          ├─ CastingRoute ── CastingViewModel ── EffectCatalog
          │     └─ CastingScreen (contact sheet, selected card, CTA)
          └─ AboutRoute ── ServerConfig (typed, from BuildConfig)

KirkifyApplication
  └─ DefaultAppContainer (manual DI)
      ├─ ServerConfig
      ├─ OkHttpClient (one shared client, lazy)
      ├─ HttpUploadRepository ── KirkifyApi ── OkHttp + kotlinx.serialization
      └─ HttpBackendStatusRepository ── KirkifyApi /healthz
```

- `MainActivity` installs the Android 12+ splash, enables edge-to-edge and hosts
  Compose. There is no XML view layer.
- `KirkifyApplication` lazily creates `AppContainer`. No Hilt, KSP or Room.
- Navigation uses two string routes (`home`, `about`) in one `NavHost`. About
  pops back to Home; system back is handled by Navigation Compose.
- State is a `StateFlow<CastingUiState>` exposed by `CastingViewModel` and
  collected with `collectAsStateWithLifecycle`. One-shot notices use a buffered
  `Channel`.
- Phase 2 repositories are constructed by the container but are not referenced
  by presentation code. The single `OkHttpClient` is created only when a
  repository is used; unconfigured builds use no-op repositories that never
  touch the network.

## Package map

```text
com.ghostalex07.kirkify
├─ core/
│  ├─ designsystem/   Color, Type, Theme, StudioBackground, custom Canvas glyphs
│  ├─ network/        HttpClientFactory, NetworkTimeouts, Call.awaitResponse, safe logger
│  ├─ server/         ServerEnvironment, ServerEndpoint, ServerConfig validation
│  └─ di/             AppContainer (manual DI)
├─ domain/
│  ├─ model/          Effect, EffectCatalog, PhotoDraft, PhotoUpload, ResultId,
│  │                  ProcessingState, UploadError, UploadResult, BackendStatus
│  ├─ photo/          PhotoPreparer seam (Phase 3, no implementation yet)
│  └─ repository/     UploadRepository, UploadOutcome, BackendStatusRepository
├─ data/
│  ├─ remote/         KirkifyApi, HttpExchange, KirkifyJson
│  │  ├─ dto/         internal @Serializable response DTOs
│  │  └─ mapper/      UploadResponseMapper, BackendStatusMapper, NetworkFailureMapper
│  └─ repository/     HttpUploadRepository, HttpBackendStatusRepository, unconfigured stubs
└─ presentation/
   ├─ casting/        CastingScreen, CastingRoute, CastingViewModel
   ├─ about/          AboutRoute (privacy, credits, backend status)
   └─ navigation/     KirkifyApp + route constants
```

Domain types carry no OkHttp or kotlinx.serialization types. DTOs are `internal`
to the module and never cross into `presentation`.

## Effect catalog

`EffectCatalog.all` is the single source of truth for IDs, order and labels:

```text
kirk, beast, tamames, speed, willyrex, netanyahu, vegeta777,
vinicius, yamal, rosalia, elonmusk, rubius, listo
```

The order and IDs mirror the web backend contract and are covered by a test.
Labels may be human-friendly (`Lamine Yamal`, `Rosalía`, `Elon Musk`,
`El Rubius`); IDs never drift. `CastingViewModel` and `HttpUploadRepository`
canonicalise selections through `EffectCatalog.find`, so a forged ID cannot
reach an upload.

Tile artwork is generated in Compose by `FaceMark`: an abstract arch, eyes and
mouth, varied deterministically by catalog index. It is not a portrait and does
not reuse web thumbnails. See `docs/decisions/0002-effect-artwork-and-assets.md`.

## HTTP layer (Phase 2)

```
UploadRepository.upload(photo, effect)
  └─ HttpUploadRepository
       ├─ config check (ServerConfig) + local validation + catalog check
       ├─ KirkifyApi.upload ── OkHttpClient (timeouts, UA/log interceptors)
       │       └─ MultipartBody: image (bytes, safe filename, MIME) + effect
       └─ UploadResponseMapper ── UploadOutcome.Success / Failure(UploadError)
```

- **Client:** one `OkHttpClient` from `HttpClientFactory` (see
  `docs/decisions/0008-http-stack.md`). Connection pool and dispatcher are
  shared. Timeouts: connect 10 s, write 30 s, read 75 s, call 90 s.
- **Interceptors:** `UserAgentInterceptor` adds `Kirkify-Android/<version>`;
  `SafeLoggingInterceptor` logs only method, path, status, duration and request
  ID, and only when a logger is supplied (debug builds use `Log.d`; release uses
  `HttpLogger.None`). API requests set `Accept: application/json` and
  `X-Request-Id` (a UUID matching the backend's accepted pattern).
- **No redirects, no automatic retries, no cache, no cookies, no auth.**
  Redirects are disabled so a photo cannot be re-posted to another origin;
  uploads are not idempotent. TLS uses the platform trust store.
- **Serialization:** `kotlinx.serialization-json` with `ignoreUnknownKeys = true`;
  response reads are capped at 64 KiB (`peekBody`) to bound memory against a
  misbehaving endpoint. DTOs model only verified fields: `success`,
  `outputPath`, `originalName`, `error` (parsed but never shown) and the health
  fields.
- **Multipart:** `image` part with sanitized filename and normalized MIME type
  (JPEG/PNG/WebP only), plus `effect` text part. Local guards reject empty
  bytes, unsupported MIME and anything over 10 MiB before a socket is opened.
- **Cancellation:** `Call.awaitResponse()` wraps OkHttp's async callback in
  `suspendCancellableCoroutine`; coroutine cancellation calls `Call.cancel()`.
  `CancellationException` propagates unchanged. See
  `docs/decisions/0011-simulated-backend-tests.md`.
- **Result URL:** `outputPath` must match `/uploads/output/<safe name>` without
  dot segments; `resultUrl` is resolved against the same scheme/host/port as
  the configured backend. No other origin is accepted.

The verified backend contract and proposed improvements are documented in
`docs/backend-contract.md`. The built-in debug endpoint is the emulator loopback
`http://10.0.2.2:3000/`; release ships unconfigured.

## Error model

Repositories return `UploadOutcome.Success(result)` or
`UploadOutcome.Failure(UploadError)`. `UploadError` is a sealed domain type with
no raw message field:

| `UploadError` | Source |
|---|---|
| `NetworkUnavailable` | DNS/connect/socket/no-route failure |
| `BackendUnavailable(retryAfterSeconds)` | HTTP 503 (warming/busy/restarting) |
| `RequestTimeout` | client timeout, HTTP 408 or 504 |
| `InvalidImage` | HTTP 415 despite a supported declared MIME; empty bytes locally |
| `UnsupportedFormat` | unsupported MIME locally; HTTP 415 with unsupported MIME |
| `FileTooLarge` | local > 10 MiB; HTTP 413 |
| `RateLimited(retryAfterSeconds)` | HTTP 429 |
| `NoFacesDetected` | HTTP 422 |
| `InvalidRequest` | HTTP 400; unknown effect ID locally |
| `ServerError` | HTTP 500 and other 5xx/unexpected statuses |
| `ServerNotConfigured` | no valid endpoint in this build |
| `UnknownError` | malformed JSON, unexpected status, TLS/protocol failure |

Backend `error` strings are human messages and are intentionally ignored for
routing; Android must not match their text. Cancellation is never converted to
an error. Details and proposals (machine-readable `code`, etc.) are in
`docs/decisions/0009-domain-error-model.md`.

## UI state model

`ProcessingState` defines every state the product will need:

| State | Reachable now | Purpose |
|---|---|---|
| `Idle` | yes | Catalog browsing, no photo selected |
| `PreparingImage` | no | Decode/transcode/downscale (Phase 3) |
| `Preview` | no | Photo chosen, ready to upload |
| `Uploading` | no | Multipart upload with progress (Phase 4) |
| `Processing` | no | Server-side face swap in flight (Phase 4) |
| `Result` | no | Opaque result handle for a cached image (Phase 4/5) |
| `Error` | no | Mapped failure with retryability (Phase 4) |
| `Offline` | no | No network (Phase 4) |
| `BackendUnavailable` | no | 503/warming/unconfigured backend (Phase 4) |

No UI path changes `processingState`; tests still assert every action leaves it
at `Idle`. The new HTTP layer is exercised only by repository tests.

## Server configuration

`ServerConfig` is parsed once from `BuildConfig`:

| Build | `SERVER_ENVIRONMENT` | `SERVER_BASE_URL` |
|---|---|---|
| debug | `development` | `http://10.0.2.2:3000/` (emulator loopback only) |
| release | `production` | `""` by default; optional `-PkirkifyServerUrl=https://...` |

Rules enforced by `ServerConfig.parseEndpoint` before any request:

- absolute HTTP(S) URL, host required, no query/fragment, no embedded
  credentials;
- production rejects cleartext HTTP;
- non-production allows cleartext only for `localhost`, `127.0.0.1`, `::1` and
  `10.0.2.2`;
- unknown environment values fail closed to production;
- host names are lower-cased; the normalized base URL always ends in `/`;
- `TESTING` exists for tests and behaves like `DEVELOPMENT` for cleartext rules.

The release URL is intentionally absent. An independent backend can be
supplied at build time with the Gradle property; no production host is invented
or committed. The About screen displays the parsed state and explicitly says
"Not configured in this build. No production URL is bundled." plus a note that
photo processing stays unavailable until an independent backend is configured.
See `docs/decisions/0010-server-configuration.md`.

## Security and privacy posture

- Manifest requests `INTERNET` plus AndroidX's auto-generated
  `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; no storage, camera, location,
  microphone, contacts or notification permission.
- Release network security config permits no cleartext and trusts only system
  CAs. Debug overlays cleartext for `localhost`, `127.0.0.1` and `10.0.2.2`
  only; both are asserted in tests/APK inspection.
- `allowBackup="false"` plus backup/data-extraction rules exclude all app files.
- No analytics, ads, crash reporting, accounts or third-party SDKs.
- HTTP layer never logs headers, bodies, file names, content URIs, bytes,
  result URLs or exception messages; debug logging is absent in release.
- Request bodies are capped by local size checks (10 MiB); response bodies are
  read through a 64 KiB peek. Redirects are disabled.
- Photo data is only in memory in repository tests; Phase 3 must keep any temp
  files in app-private cache and delete them in `finally` blocks.
- No credentials or secrets exist in `BuildConfig` or the repository.

## Seams for later phases

| Seam | Location | Status / phase |
|---|---|---|
| Upload transport / outcome | `domain/repository/UploadRepository.kt`, `HttpUploadRepository` | implemented Phase 2, not UI-wired |
| Health probe | `domain/repository/BackendStatusRepository.kt` | implemented Phase 2, not UI-wired |
| Photo decode/HEIC/downscale | `domain/photo/PhotoPreparer.kt` | seam only, Phase 3 |
| Picker/camera UI and URI access | Gallery/Camera actions (deferred) | Phase 3 |
| Upload/processing state, progress, cancel UI | `ProcessingState` + ViewModel | Phase 4 |
| Result download/cache/save/share | `ResultId` / future repository | Phase 5 |
| Result image UI | `UploadResult.resultUrl` | Phase 4/5 |

Phase 3 should implement `PhotoPreparer` producing a validated `PhotoUpload`
(decoded, orientation-corrected, downscaled, converted from HEIC to JPEG where
needed, ≤ 10 MiB) and wire the Photo Picker. Phase 4 should drive the ViewModel's
`ProcessingState` from `UploadRepository`, including progress and cancellation.
Transport types must not leak into domain or presentation.

## Testing layers

| Layer | Tests |
|---|---|
| Domain | catalog order/IDs/uniqueness/labels; unknown ID rejection; 13 effects |
| Config | HTTPS policy, loopback-only cleartext (incl. IPv6), credentials/query/fragment rejection, normalization, fail-closed env, unconfigured |
| DTO/mappers | verified success/error/health JSON, unknown fields, malformed JSON, path traversal rejection, all status codes, Retry-After |
| HTTP repository | MockWebServer: multipart shape/headers, success, 415/422/429/503, malformed body, timeout, refused connection, cancellation, unconfigured/invalid config, local size/MIME/effect guards, health |
| Network security | Robolectric parsed debug XML: base cleartext false, loopback domains only; release APK inspected with `aapt2` |
| ViewModel | initial state, all 13 selections, canonicalisation, deferred actions |
| Manifest | version/label, permissions, backup flag, adaptive icon |
| Compose UI | all tiles, selection semantics, CTA callbacks, touch targets, About copy |
| Navigation | Home → About via button, back button, system back, snackbar |
| Device smoke (local) | launch, Home → About → back, deferred photo message |

Compose UI tests run on Robolectric (JVM) with native graphics; HTTP tests run
on the JVM with MockWebServer; neither needs an emulator or a real backend.
