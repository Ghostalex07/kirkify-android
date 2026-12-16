# Architecture

Kirkify is a single-module Android app. Phase 1 built the Compose UI, catalog
and state seams; Phase 2 added the HTTP/backend communication layer behind
domain interfaces; Phase 3 added the local photo selection, camera capture,
preparation and preview flow. Phase 4/4.1/4.2 were research-only. Phase 5.1
adds an **isolated** ONNX Runtime Android 1.28.0 + private GHOST model
integrity/load/metadata/inference foundation under `core/inference`; it is not
wired to the UI, ViewModel or HTTP layer. The UI never calls the network: no
upload request is made; the Phase 4 placeholder remains unchanged.

## Runtime shape

```text
MainActivity
  └─ KirkifyTheme
      └─ KirkifyApp (Navigation Compose)
          ├─ CastingRoute
          │    ├─ ActivityResult launchers: PickVisualMedia + TakePicture
          │    ├─ CastingViewModel ── PhotoPreparer / CameraCaptureStore
          │    └─ CastingScreen (contact sheet, effect card, photo workspace, CTA)
          └─ AboutRoute ── ServerConfig (typed, from BuildConfig)

KirkifyApplication
  └─ DefaultAppContainer (manual DI)
      ├─ ServerConfig
      ├─ OkHttpClient (one shared client, lazy) → Upload/Health repositories (Phase 2, unused by UI)
      ├─ AndroidPhotoPreparer (source store + PhotoPreparerConfig)
      └─ AndroidCameraCaptureStore (FileProvider URI + cache cleanup)
```

- `MainActivity` installs the Android 12+ splash, enables edge-to-edge and hosts
  Compose. Both gallery and camera are launched through
  `rememberLauncherForActivityResult`; the ViewModel emits one-shot
  `CastingEffect` commands and receives URI/success callbacks.
- `KirkifyApplication` lazily creates `AppContainer`. No Hilt, KSP, Room or
  WorkManager.
- Navigation uses two string routes (`home`, `about`) in one `NavHost`.
- State is a `StateFlow<CastingUiState>` collected with
  `collectAsStateWithLifecycle`. One-shot launch commands use a buffered
  `Channel`.

## Package map

```text
com.ghostalex07.kirkify
├─ core/
│  ├─ designsystem/   Color, Type, Theme, StudioBackground, custom Canvas glyphs
│  ├─ inference/      Phase 5.1 isolated ONNX/ GHOST PoC: Sha256, GhostModelSpec/Store/Preparation,
│  │                  GhostMetadata, OnnxRuntimeHost, GhostOnnxEngine (not UI-wired)
│  ├─ network/        HttpClientFactory, NetworkTimeouts, Call.awaitResponse, safe logger
│  ├─ server/         ServerEnvironment, ServerEndpoint, ServerConfig validation
│  └─ di/             AppContainer (manual DI)
├─ domain/
│  ├─ model/          Effect, EffectCatalog, PhotoDraft, PhotoUpload, ResultId,
│  │                  ProcessingState, UploadError, UploadResult, BackendStatus
│  ├─ photo/          PhotoPreparer/PreparedPhoto/PhotoPreparationError,
│  │                  CameraCaptureStore/CameraCaptureTarget/PhotoSelectionError
│  └─ repository/     UploadRepository, UploadOutcome, BackendStatusRepository
├─ data/
│  ├─ remote/         KirkifyApi, HttpExchange, KirkifyJson, dto/, mapper/
│  ├─ repository/     HttpUploadRepository, HttpBackendStatusRepository, unconfigured stubs
│  └─ photo/          AndroidPhotoPreparer, PhotoPreparerConfig, ImageFormatDetector,
│                     AndroidCameraCaptureStore, PhotoSourceStore/Android impl,
│                     PhotoPreviewDecoder
└─ presentation/
   ├─ casting/        CastingScreen, CastingRoute, CastingViewModel
   ├─ about/          AboutRoute (privacy, credits, backend status)
   └─ navigation/     KirkifyApp + route constants
```

Domain types carry no OkHttp, kotlinx.serialization or Android Bitmap types.
DTOs are `internal`; preview decoding happens only in the presentation helper.

## Effect catalog

`EffectCatalog.all` is the single source of truth for IDs, order and labels:

```text
kirk, beast, tamames, speed, willyrex, netanyahu, vegeta777,
vinicius, yamal, rosalia, elonmusk, rubius, listo
```

Labels may be human-friendly; IDs never drift. `CastingViewModel` and
`HttpUploadRepository` canonicalise through `EffectCatalog.find`. Tile artwork
is original procedural `FaceMark` drawing (`ADR-0002`).

## Photo selection flow (Phase 3)

1. **Gallery:** `CastingViewModel.onChoosePhoto()` / `onGallery()` sets
   `pickerState = Awaiting(Gallery)` and emits `LaunchGallery`. Compose launches
   `PickVisualMediaRequest(ImageOnly)`. `onGalleryResult(uri)` starts preparation
   or, on null, records `Cancelled(Gallery)` and keeps any existing preview.
2. **Camera:** `onCamera()` asks `CameraCaptureStore.newCaptureTarget()` for a
   private cache file + FileProvider URI, emits `LaunchCamera(uri)`; Compose
   launches `TakePicture`. On success `onCameraResult(true)` prepares the URI and
   deletes the capture in `finally`; false deletes it and records
   `Cancelled(Camera)`. Launch failures map to `CameraUnavailable`.
3. **Preparation:** `onGalleryResult(non-null)` / `onCameraResult(true)` cancels
   any older job, increments a generation counter, discards the previous
   prepared file, sets `PreparingImage`, and runs `PhotoPreparer.prepare(uri)` in
   `viewModelScope`. The UI remains scrollable and interactive.
4. **Preview/local processing (Phase 5.3):** success stores `PreparedPhoto` in
   `ProcessingState.Preview`; `PreviewCard` decodes it off-main with
   `PhotoPreviewDecoder` at ≤ 1280 px, displays it with preserved aspect ratio
   and metadata (`width × height · size · JPEG`). Official effects without
   verified private resources are disabled; an available effect (or the
   separately labeled test-only fixture) enables local processing with real
   stage progress/cancel, typed errors and a result card with preview/local
   save. "Choose another" reopens the picker.
5. **Errors/cancel:** typed `PhotoPreparationError` or
   `PhotoSelectionError` become human strings in Compose. Cancellation of the
   picker/camera is a neutral status, not an error. Coroutine cancellation is
   rethrown and never shown as failure.

See `ADR-0012`, `ADR-0014`.

## Photo preparation pipeline (Phase 3)

`AndroidPhotoPreparer` (in `data/photo`, behind `domain/photo/PhotoPreparer`)
runs on an injected IO dispatcher and is independent of Compose.

- **Source:** `PhotoSourceStore` (production: `ContentResolver.openInputStream`
  on the URI, never a file path). Header bytes are sniffed:
  JPEG / PNG / WebP / HEIC-HEIF (`ftyp` brands; AVIF rejected as unsupported).
- **Bounds and guards:** `BitmapFactory` bounds first; reject dims beyond
  250 MP or 32,000 px side (`ImageDimensionsTooLarge`), empty input
  (`EmptyImage`), unknown format (`UnsupportedFormat`), undecodable/corrupt
  (`InvalidImage`), unavailable URI (`SourceUnavailable`).
- **Decode:** power-of-two `inSampleSize` targeting the output side; ARGB_8888;
  `OutOfMemoryError` mapped to `ImageDimensionsTooLarge`; bitmaps recycled in
  `finally`.
- **EXIF:** AndroidX `ExifInterface` 1.4.2; all eight orientation modes applied
  physically with `Matrix`; output re-encoded JPEG carries no orientation/GPS/
  camera metadata.
- **Resize:** longest side ≤ **2560 px**, aspect ratio preserved, never
  upscaled, small images unchanged. Rationale in `ADR-0013`.
- **HEIC/HEIF:** platform `BitmapFactory` decode on API 28+ where supported;
  API < 28 or decode failure → `HeicConversionFailed`, never sent to backend.
- **Output:** always JPEG; transparent images flattened onto white; quality
  ladder `90…60`; if still > 10 MiB, scale by 0.8 to a 1024 px floor (max 8
  rounds); final actual file length re-checked before atomic rename. Impossible
  → `CannotFitSizeLimit` (distinct from pixel-dimension error). Temp/partial
  files deleted on error/cancel in `finally`.
- **Typed errors:** `SourceUnavailable`, `EmptyImage`, `UnsupportedFormat`,
  `InvalidImage`, `ImageDimensionsTooLarge`, `HeicConversionFailed`,
  `CannotFitSizeLimit`, `StorageError`.
- **Preview decoder:** bounds + sample + scale to ≤ 1280 px; returns null if
  missing/corrupt; bitmap recycled on disposal.

## Local ONNX Runtime foundation (Phase 5.1, isolated)

- **Dependency:** `com.microsoft.onnxruntime:onnxruntime-android:1.28.0` (MIT,
  pinned for no telemetry/permissions/provider; 1.29+ adds default 1DS telemetry
  and network permissions). Debug ABI filters `arm64-v8a` + `x86_64` (emulator);
  release `arm64-v8a` only. Merged manifests keep only pre-existing app
  `INTERNET` and AndroidX receiver permissions; no ONNX provider/permission.
- **Private model configuration:** optional local Gradle property
  `kirkifyGhostModelPath` or env `KIRKIFY_GHOST_MODEL_PATH` points to the
  owner's `ghost_1_256.onnx`. The path is not stored in versioned code; Gradle
  computes size/SHA-256 and stages the file only under ignored
  `build/generated/privateModelAssets/` for a local build. CI has no model.
- **Runtime components:** `GhostModelStore`/`GhostModelPreparation` copy the
  bundled private asset (if any) to app-private `filesDir/models/` with
  size/SHA-256 validation, atomic replacement, corruption/truncated/space
  checks and temp cleanup; `GhostOnnxEngine` creates/closes one CPU ORT session
  from verified storage, inspects inputs/outputs/model metadata, validates
  float32 inputs/outputs (including NaN/Inf), measures load/inference time,
  checks OOM/closed/cancellation and never downloads anything.
- **Status:** runtime init verified on API 36 x86_64 emulator; real GHOST model
  load/metadata/inference is blocked until the owner supplies the private model
  (`GHOST_MODEL_BUNDLED=false` in CI). No YuNet/detection/alignment/blending/
  effects pipeline exists in Phase 5.1.

## Local face pipeline (Phase 5.3, implemented)

All processing is fully local/offline; no network dependency in the pipeline. Components:
`core/inference/LocalInferenceRuntime` (single ORT 1.28 CPU environment; persistent
GHOST + SCRFD sessions; `Mutex`; explicit close; no per-face reload),
`core/inference/PrivateBundleRepository` (`ModelRepository`: manifest/SHA/size/free-space
validation, atomic extraction to `filesDir/models`, verified reuse, corruption repair),
`core/inference/ScrfdModel` + `ScrfdFaceDetectionEngine` (SCRFD 0.2.1 preprocessing/decode/NMS/sort/cap 10/5 landmarks),
`core/face/InsightFaceAlignmentEngine` + `FaceGeometry` (exact 5 InsightFace 0.2.1 templates, similarity, 224 crop, 256 target, inverse),
`core/face/LandmarkFaceBlendEngine` + `FaceMaskBuilder`/`RgbLab` (pure Kotlin landmark mask, erode, border fade, Gaussian feather,
luminance-only LAB correction, ROI inverse warp and alpha composite; pixels outside mask unchanged),
`core/inference/GhostFaceSwapEngine` (GHOST target/source tensors, output0 only),
`data/processing/PrivateEffectRepository` (13 official `EffectSpec` entries pending/disabled unless
`available_private`; isolated `test_only_fixture` never an official effect; validated 512-d embeddings manifest),
`core/processing/DefaultLocalPhotoProcessor` (sequential deterministic multi-face, per-face reject/skip, progress/cancel/OOM/typed errors),
`data/processing/AndroidLocalImageCodec`, `AndroidResultStore` (`filesDir/results/result-*.jpg` + JSON metadata, atomic),
`AndroidResultExporter` (API 29+ MediaStore `Pictures/Kirkify` without permission; <29 app-specific Pictures).
Private bundle: local Gradle property `kirkifyPrivateBundleDir`/env `KIRKIFY_PRIVATE_BUNDLE_DIR` validates an external private
manifest (schema/version/file sizes/SHA-256) and stages only into ignored `build/generated/privateBundleAssets/private-bundle`;
default/CI tasks delete stale private staging and BuildConfig `PRIVATE_BUNDLE_BUNDLED=false`. HTTP layer is retained unchanged
for a later cleanup phase and is not invoked by the local pipeline.

## HTTP layer (Phase 2, retained as seam)

```
UploadRepository.upload(photo, effect)
  └─ HttpUploadRepository
       ├─ config check (ServerConfig) + local validation + catalog check
       ├─ KirkifyApi.upload ── OkHttpClient (timeouts, UA/log interceptors)
       └─ UploadResponseMapper ── UploadOutcome.Success / Failure(UploadError)
```

- Shared `OkHttpClient` (`HttpClientFactory`): connect 10 s, write 30 s,
  read 75 s, call 90 s; redirects and retries disabled; no cache/cookies/auth;
  `User-Agent: Kirkify-Android/<version>`; debug-only safe logging (method,
  path, status, duration, request id; never headers/bodies/filenames).
- `Call.awaitResponse()` bridges OkHttp async calls to coroutine cancellation.
- DTOs in `data/remote/dto`: verified upload/error/health shapes, unknown keys
  ignored, body read capped at 64 KiB (`peekBody`).
- `UploadError` vocabulary in `domain/model/UploadError.kt`; raw backend
  messages and exceptions never reach UI. Full mapping and contract are in
  `ADR-0008`/`ADR-0009` and `docs/backend-contract.md`.
- **Neither Phase 3 nor Phase 5.3 invokes these repositories.** The local
  pipeline is completely separate; no `/api/upload` or `/healthz` call is made
  by the photo/local-processing flow. The legacy seam remains until the later
  R7 cleanup phase.

## UI state model

`ProcessingState`:

| State | Reachable now | Purpose |
|---|---|---|
| `Idle` | yes | Initial / no photo prepared |
| `PreparingImage(sourceName)` | yes | Local preparation in progress |
| `Preview(PreparedPhoto)` | yes | Prepared JPEG ready for preview/local processing |
| `LocalProcessing(stage)` | yes | Real local pipeline stage progress; cancellable between stages |
| `Completed(ProcessedPhoto)` | yes | Local result ready for preview/save |
| `LocalError(LocalProcessingError)` | yes | Typed local pipeline failure |
| `Error(message, retryable, preparationError)` | yes (local) | Photo preparation failure |
| `Uploading` | no (retained seam) | Phase 2/4 legacy HTTP seam, not invoked |
| `Processing` | no (retained seam) | Phase 2/4 legacy HTTP seam, not invoked |
| `Result` | no (retained seam) | Phase 2/4 legacy HTTP seam, not invoked |
| `Offline` | no (retained seam) | Legacy HTTP seam, not invoked |
| `BackendUnavailable` | no (retained seam) | Legacy HTTP seam, not invoked |

`PhotoPickerState` (Phase 3 UI state): `Idle`, `Awaiting(source)`,
`Cancelled(source)`, `Failed(source, PhotoSelectionError)`. `PhotoSelectionError`:
`PickerUnavailable`, `CameraUnavailable`, `CaptureStorageUnavailable`.

## Temporary files and lifecycle

- Prepared JPEGs: `cacheDir/prepared/prepared_<uuid>.jpg` (+ transient `.tmp`).
- Camera captures: `cacheDir/camera_captures/capture_<uuid>.jpg`; exposed only
  through non-exported `FileProvider` authority `${applicationId}.fileprovider`
  with `cache-path` limited to `camera_captures/`.
- Cleanup: preparer deletes temp/partial files on error/cancel; ViewModel
  deletes previous prepared file on replacement and all current files in
  `onCleared`; camera captures deleted on cancel/error/after preparation;
  `cleanupOrphans()` removes prepared files and `cleanupAbandoned()` removes
  camera captures older than 1 hour when a new ViewModel initializes.
- Configuration changes retain the ViewModel, coroutine, pending camera target
  and preview. Process death loses in-memory state (no bitmaps or paths in
  SavedStateHandle/Bundle): the recreated ViewModel starts at `Idle`, cleans
  prepared orphans and asks the user to reselect; a stale camera result is
  ignored/cancelled. See `ADR-0014`.

## Server configuration

Unchanged from Phase 2 (`ADR-0010`): `DEVELOPMENT`, `TESTING`, `PRODUCTION`;
debug `http://10.0.2.2:3000/`; release `SERVER_BASE_URL=""` (unconfigured) with
optional `-PkirkifyServerUrl=https://...`; production requires HTTPS; no
credentials/query/fragment; unknown env fails closed. About shows the honest
unconfigured state; no production URL is invented.

## Security and privacy posture

- Manifest requests only `INTERNET` (+ AndroidX internal dynamic receiver
  permission); no CAMERA, storage, media, location, microphone, contacts or
  notification permission. A `<queries>` entry only resolves the camera intent.
- System photo picker and camera intent; no broad storage access; camera capture
  only in app-private cache via non-exported FileProvider.
- Release network security config denies cleartext, system CAs only; debug
  cleartext only for localhost/127.0.0.1/10.0.2.2.
- `allowBackup="false"` plus backup/data-extraction rules exclude app data.
- No analytics, ads, accounts or crash SDK; no HTTP requests in Phase 3.
- Photo source names/paths/URIs/bytes and EXIF are never logged or surfaced;
  prepared output is a metadata-stripped JPEG. About copy updated to describe
  local preparation and permissions accurately.

## Seams for later phases

| Seam | Location | Status / phase |
|---|---|---|
| Gallery/camera selection | `CastingRoute` launchers + `PhotoPickerState` | implemented Phase 3 |
| Photo decode/EXIF/HEIC/resize/JPEG | `AndroidPhotoPreparer` | implemented Phase 3 |
| Prepared file for upload | `PreparedPhoto.localPath` + `PhotoDraft` | Phase 4 reads bytes into `PhotoUpload` |
| Upload transport / outcome | `UploadRepository`, `HttpUploadRepository` | Phase 2, not UI-wired |
| Health probe | `BackendStatusRepository` | Phase 2, not UI-wired |
| Upload/progress/cancel/result states | `ProcessingState`, `CastingViewModel` | Phase 4 |
| Result download/cache/save/share | `ResultId` / future repository | Phase 5 |

Phase 4 should convert `PreparedPhoto` into `PhotoUpload` (read the prepared
JPEG with the verified size/type), drive `ProcessingState.Uploading/Processing/
Result/Error`, add progress/cancel UI, and map `UploadError` strings. Transport
types must stay out of presentation.

## Testing layers

| Layer | Tests |
|---|---|
| Domain/config | catalog IDs; ServerConfig policies; effect/state invariants |
| Photo preparer (JVM Robolectric) | JPEG/PNG/WebP, alpha flatten, corrupt/empty/unsupported, inaccessible URI, all EXIF orientations + GPS stripping, downscale/aspect/no-upscale, dimension caps, tight 10 MiB ladder, impossible limit, HEIC fixture, cancellation, temp cleanup/discard/orphans |
| Photo integration (JVM Robolectric) | FileProvider content URI end-to-end through ContentResolver, missing URI, abandoned camera capture cleanup, outside-directory delete refusal |
| Preview decoder | bounded decode/downscale, no upscale, missing/corrupt returns null |
| HTTP layer | DTO/mapper tests, MockWebServer multipart/status/timeout/cancel tests |
| ViewModel | initial/cleanup, gallery/camera launch events, cancel, selection/preparation errors, replacement discards, generation race with slow old prepare, camera target deletion |
| Compose UI | 13 effects, selection, preparing, real-image preview, Phase 4 placeholder, awaiting/cancelled/selection/preparation errors, touch targets |
| Manifest/NSC | version/label, INTERNET-only permissions, FileProvider flags, backup, adaptive icon, debug cleartext domains, no ONNX extra permissions/telemetry provider |
| ONNX/GHOST PoC (JVM) | SHA-256 vectors/streaming, model spec/path validation, private store missing/corrupt/truncated/size/hash/space/atomic/temp cleanup/stream close, metadata input validation, missing bundled asset |
| ONNX/GHOST PoC (device emulator) | runtime init/version/CPU provider, missing-model blocked error, no telemetry provider/extra permission, model-dependent GHOST metadata/inference test skipped unless private model bundled |
| Navigation | Home ↔ About, system back, choose-photo never fakes processing |
| Device (emulator API 36) | App smoke, real HEIC→JPEG via ContentResolver, JPEG FileProvider round trip, camera intent + photo picker availability |
