# Phase 3 report — local photo flow and preview

**Date:** 2026-12-15
**Version:** 0.1.0 (versionCode 1, unchanged)
**Scope:** gallery selection, camera capture, local PhotoPreparer, real preview
and choose-another, with **no upload**. No Phase 4 work.
**Verdict:** PASS for the Phase 3 scope (all unit/lint/build/device checks below; limitations listed honestly).

## 1. What was implemented

- **Gallery:** system photo picker via
  `ActivityResultContracts.PickVisualMedia(ImageOnly)`, AndroidX fallback on
  older APIs, content URIs only, no storage permission.
- **Camera:** system camera app via `ActivityResultContracts.TakePicture` with
  a `cacheDir/camera_captures/` file exposed through a non-exported FileProvider
  (`${applicationId}.fileprovider`, cache-path grant). No `CAMERA` permission,
  no shared storage, no gallery auto-save. `<queries>` for `IMAGE_CAPTURE` on
  Android 11+.
- **PhotoPreparer:** `AndroidPhotoPreparer` behind domain `PhotoPreparer`,
  Compose-independent, IO dispatcher, bounds-first decode, byte sniffing,
  EXIF orientation physically applied, metadata/GPS stripped, max side 2560 px
  aspect-preserving without upscale, HEIC/HEIF → JPEG on API 28+ where the
  platform decoder supports it, white flattening of transparency, JPEG quality
  ladder + bounded resize vs actual 10 MiB file length, typed errors, strict
  cleanup and cancellation.
- **ViewModel/UI:** `ProcessingState` now drives `PreparingImage`,
  `Preview(PreparedPhoto)` and typed preparation `Error`; new
  `PhotoPickerState` covers awaiting/cancelled/failed picker or camera;
  generation counter + job cancellation prevents older preparations from
  overwriting newer selections. Real preview decoded off-main at ≤ 1280 px with
  correct aspect ratio. A non-interactive "Process with <effect> — PHASE 4"
  placeholder clearly states upload arrives in Phase 4; no network call is made.
- **About copy** updated to describe local preparation and zero-permission
  gallery/camera accurately; footer Phase 3.

## 2. Photo picker (API, compatibility, permissions, tests)

- API: `ActivityResultContracts.PickVisualMedia`,
  `PickVisualMediaRequest(ImageOnly)`. On API 33+ / backported picker this is
  the platform photo picker; the AndroidX contract falls back to a document
  picker on earlier APIs compatible with minSdk 26.
- No `READ_MEDIA_IMAGES`, `READ_EXTERNAL_STORAGE` or any storage permission is
  declared. The manifest still declares only `INTERNET` (plus AndroidX's
  internal dynamic-receiver permission). `AppManifestTest` asserts this.
- URIs are read only through `ContentResolver.openInputStream`; no file paths
  are assumed. Cancellation returns null → `pickState = Cancelled(Gallery)`,
  leaving an existing preview intact (and Idle if none).
- Tests: ViewModel launch/cancel/replacement tests; Compose cancelled/awaiting
  UI tests; manual emulator verification with a pushed photo and system picker
  (selected and previewed `1200 × 800`, then cancelled picker and confirmed
  preview preserved). Instrumented device test checks camera/photo-picker
  intent availability. The system picker UI itself is not automated in CI.

## 3. Camera choice and behavior

- Chosen: system camera intent via `ActivityResultContracts.TakePicture`
  (justified in `ADR-0012`) vs CameraX. CameraX was rejected: large dependency,
  custom preview/lens/lifecycle code and runtime `CAMERA` permission for a
  single still photo; system camera is native, permission-free and familiar.
- Capture target is a unique app-private `cacheDir/camera_captures/capture_<uuid>.jpg`
  with a temporary FileProvider grant. On cancel, launch failure or after
  preparation/error the file is deleted. On ViewModel creation, captures older
  than 1 hour are removed (`cleanupAbandoned`).
- No `CAMERA` permission is declared (Android does not require it for a
  delegated capture intent; declaring it would force a runtime request).
- Tests: ViewModel camera launch/result/cancel/launch-failure/storage-failure
  and target deletion; integration test refuses deleting files outside the
  capture directory and cleans by age; instrumented test verifies
  `IMAGE_CAPTURE` resolves on the emulator; manual emulator run through
  `com.android.camera2/CaptureActivity` (shutter + Done) produced a real preview
  (`1392 × 1856`, 37 KB JPEG) and left `camera_captures/` empty. Camera cancel
  is covered by unit/ViewModel tests; manual emulator check done for picker
  cancel.

## 4. PhotoPreparer details

- **Location:** `data/photo/AndroidPhotoPreparer.kt` behind
  `domain/photo/PhotoPreparer.kt`; source abstraction `PhotoSourceStore`
  (`AndroidPhotoSourceStore` uses `ContentResolver`). No Compose dependency.
- **Format detection:** `ImageFormatDetector` sniffs JPEG/PNG/WebP and ISO-BMFF
  `ftyp` HEIC/HEIF brands; AVIF and GIF/text are unsupported. Unsupported
  format errors never hit the backend.
- **Decode/memory:** `BitmapFactory` bounds first; safety caps 250 MP pixels /
  32,000 px side → `ImageDimensionsTooLarge`; reject empty (`EmptyImage`),
  corrupt (`InvalidImage`), unreadable (`SourceUnavailable`). Power-of-two
  `inSampleSize` targeting 2560 px; `OutOfMemoryError` mapped to typed
  `ImageDimensionsTooLarge`; bitmaps/streams released in `finally`.
- **EXIF:** AndroidX `ExifInterface` 1.4.2 (small, justified dependency vs
  platform limitations; ADR-0013). All eight orientations applied physically;
  output is freshly JPEG-encoded so orientation, GPS and camera metadata are
  stripped. Tests assert dimensions for ROTATE_90/180/270, FLIP_H/V,
  TRANSPOSE/TRANSVERSE and absence of orientation/GPS/MAKE.
- **Resize:** max longest side **2560 px**; preserves aspect ratio; never
  upscales small images; rationale documented in `ADR-0013` (face detail,
  backend output ~3000 px cap, memory).
- **HEIC/HEIF:** detected by bytes/MIME; API 28+ attempts platform
  `BitmapFactory` decode and encodes JPEG; API < 28 or decode failure returns
  `HeicConversionFailed` (never sent to backend). Real emulator API 36 test
  converts a self-generated 64×48 HEIC fixture to 64×48 JPEG through the real
  ContentResolver/FileProvider. Robolectric JVM test accepts either conversion
  or typed failure depending on its decoder. No libheif dependency bundled;
  API 26–27 HEIC is a documented limitation.
- **Output:** always JPEG (`image/jpeg`, `"photo.jpg"`), transparency composited
  on white. JPEG chosen for photos, verified backend acceptance, small size and
  metadata stripping; keeping PNG/WebP rejected in ADR.
- **Typed errors:** `SourceUnavailable`, `EmptyImage`, `UnsupportedFormat`,
  `InvalidImage`, `ImageDimensionsTooLarge`, `HeicConversionFailed`,
  `CannotFitSizeLimit`, `StorageError`. `CancellationException` rethrown.

## 5. 10 MiB strategy and evidence

- `PhotoUpload.MAX_BYTES` = 10 MiB = 10,485,760 bytes, matching the verified
  backend default. Output is checked by actual `File.length()`, not an estimate.
- Quality ladder default `[90, 85, 80, 75, 70, 65, 60]`; if still over, longest
  side scales by 0.8 (min 1024 px, max 8 rounds), quality ladder repeats; final
  length re-checked before rename. Exhaustion → `CannotFitSizeLimit`; temp
  deleted. `ImageDimensionsTooLarge` (source pixel safety) is a distinct error.
- Evidence: `PhotoPreparerTest` default config maxBytes = 10 MiB; tight-budget
  test (`maxBytes = 25,000`, 1200×900 noisy image) succeeds with actual length
  ≤ 25,000; impossible test (`maxBytes = 100`, one quality) returns
  `CannotFitSizeLimit` and leaves no `.tmp`/`.jpg`; all success tests assert
  `sizeBytes`/file length ≤ limit.

## 6. Temp management and privacy

- Prepared output: `cacheDir/prepared/prepared_<uuid>.jpg` (+ transient `.tmp`),
  deleted on error/cancel in preparer `finally`, previous prepared file deleted
  on new selection, current file deleted in `onCleared`, orphaned prepared files
  deleted on ViewModel creation (`cleanupOrphans`).
- Camera captures: `cacheDir/camera_captures/capture_<uuid>.jpg`, deleted on
  cancel/launch failure/after preparation (`finally`), files older than 1 hour
  cleaned at ViewModel creation. FileProvider non-exported, temporary grant,
  `cache-path` limited to `camera_captures/`; `AppManifestTest` verifies
  exported=false, grantUriPermissions=true, no read/write permission.
- `discard` refuses paths outside `prepared/`; integration test verifies delete
  refuses files outside `camera_captures/`.
- No public/shared storage, no media scan, no logging of URIs/paths/source
  filenames/image content/EXIF. Domain metadata uses generic `"photo.jpg"`;
  UI shows dimensions/size/JPEG only. No external processing service.
- Verified on emulator after camera flow: cache contained only the prepared JPEG,
  camera captures directory empty.

## 7. Compose states, preview, errors, cancellation

- States: initial Idle; picker/camera awaiting (actions disabled, status strip);
  cancelled status (existing preview preserved); selection error panel (typed
  picker/camera/storage); preparing card with progress (screen remains
  scrollable, effect picker usable); preview card with real image, dimensions/
  size/JPEG, metadata-stripped note, Phase 4 process placeholder, "choose
  another"; preparation error panel with typed human messages and optional retry
  hint.
- Preview decoding: `PhotoPreviewDecoder.decode(path, maxSide=1280)` bounds +
  sampling + proportional scale; Compose loads it on `Dispatchers.Default`,
  replaces/recycles on path change, renders via `BoxWithConstraints` preserving
  aspect ratio (fits 380 dp height and available width). Tested decode bounds,
  no upscale, corrupt/missing, and Compose real-image preview test.
- Process placeholder is a non-clickable Surface labelled "Process with <effect>
  · PHASE 4" plus explicit "Upload and processing arrive in Phase 4. Nothing is
  sent yet." All existing 13-effect design is preserved.
- Cancellation of picker/camera is neutral, not an error; coroutine cancellation
  is never swallowed or converted to error. `CastingViewModelTest` covers cancel
  with/without preview, launch failures, storage failure and prepare failure.

## 8. Lifecycle and concurrency

- Configuration change: ViewModel survives, keeps preview/pending camera/coroutine;
  ActivityResultRegistry re-delivers results. Robolectric recreation test added
  (`NavigationTest.activityRecreationKeepsHomeScreenAndStateCoherent`, passes).
- Process death: no bitmap/large state in SavedStateHandle/Bundle; recreated
  ViewModel starts Idle, calls `cleanupOrphans()`/`cleanupAbandoned()`, and asks
  the user to reselect. A stale camera result with no pending target is ignored
  as cancelled and never pretends a file exists. Manual process-kill test not
  performed; behavior is designed and cleanup/idle creation is unit-tested.
- Older preparation cannot override newer: generation counter + job cancel;
  test uses a misbehaving preparer that returns Success after cancellation and
  asserts newer preview stays and old photo is discarded. New selection starts
  by discarding previous prepared file; camera target always deleted in finally.
- No heavy work on main: preparer runs on injected `Dispatchers.IO`; preview
  decode on `Dispatchers.Default`.

## 9. Tests and results

Commands run on 2026-12-15:

```text
./gradlew :app:testDebugUnitTest
  BUILD SUCCESSFUL — 134 tests, 0 failures, 0 skipped:
    AppManifestTest                   6
    ServerConfigTest                 14
    ImageFormatDetectorTest           5
    PhotoPreparerIntegrationTest      4
    PhotoPreparerTest                20
    PhotoPreviewDecoderTest           3
    UploadResponseMapperTest         17
    HttpUploadRepositoryTest         21
    EffectCatalogTest                 6
    CastingViewModelTest             16
    AboutScreenTest                   5
    CastingScreenTest                13
    NavigationTest                    4

./gradlew :app:connectedDebugAndroidTest   (appium_api36 AVD, Android 16/API 36)
  BUILD SUCCESSFUL — 5 tests, 0 failures:
    AppSmokeTest                      2
    PhotoPreparerInstrumentedTest     3 (real HEIC→JPEG via ContentResolver,
                                          FileProvider JPEG round trip,
                                          camera intent + photo picker presence)

./gradlew :app:lintDebug
  BUILD SUCCESSFUL — "No issues found."

./gradlew :app:assembleDebug :app:assembleRelease
  BUILD SUCCESSFUL
```

JVM `PhotoPreparerTest` covers: valid JPEG, PNG transparency, WebP, corrupt
JPEG, empty bytes, unsupported text/GIF, inaccessible source, all EXIF
orientations + GPS/MAKE stripping, oversized downscale/aspect ratio, small not
upscaled, side and pixel dimension caps, compression ladder fit, impossible size
limit cleanup, HEIC fixture typed handling, cancellation propagation/cleanup,
discard ownership and orphan cleanup. Integration test covers FileProvider URI
end-to-end via ContentResolver, missing content URI, abandoned camera cleanup,
outside-directory delete refusal. `PhotoPreviewDecoderTest` covers bounded
decode/no-upscale/corrupt/missing.

Manual emulator checks (API 36, `appium_api36`):
- pushed synthetic JPEG to `/sdcard/Pictures`, opened app → Gallery → system
  Photo Picker → selected photo → preview appeared with real image and
  `1200 × 800 · 17 KB · JPEG`;
- Camera action opened system camera (`com.android.camera2/CaptureActivity`),
  captured and confirmed → preview `1392 × 1856 · 37 KB · JPEG`; camera cache
  directory empty afterward;
- "Choose another photo" opened picker, Back cancelled → cancellation message
  shown and previous preview preserved;
- `adb logcat` showed no `KirkifyHttp` lines; `dumpsys package` showed only
  `INTERNET` granted; no upload request was made.

**Not run / not automated:** physical-device OEM camera behavior, Android
6–12 (API 26–32) device runs, process-death manual kill test, automated system
photo-picker/camera UI interaction (manual emulator only), HEIC orientation
fixture on a real rotated HEIC photo, performance/memory profiling. Robolectric
HEIC test accepts conversion or typed failure where its decoder lacks support;
the API 36 emulator test proves real conversion. The libjpeg native warning in
test output comes from the deliberate truncated-JPEG test.

## 10. Builds and APK inspection

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` — 14,931,885 bytes,
  sha256 `960b509c00acf8f465d9736b67216bc5cf6fcad9b7d53d43a5b33a1f3b429a24`,
  debug-signed, `com.ghostalex07.kirkify.debug`, 0.1.0 (1).
- Release APK: `app/build/outputs/apk/release/app-release-unsigned.apk` —
  1,548,154 bytes, sha256
  `ec9db8aa40fed9b36d736889059e2a183d1c81e692b947ac8107cc4adb398dd7`,
  unsigned (expected), `com.ghostalex07.kirkify`, 0.1.0 (1), minSdk 26,
  targetSdk 37.
- Release manifest (`aapt2 dump badging/xmltree`): permissions `INTERNET` and
  AndroidX internal dynamic-receiver permission only; no CAMERA/storage;
  `queries` for `android.media.action.IMAGE_CAPTURE`; FileProvider
  `com.ghostalex07.kirkify.fileprovider` exported=false,
  grantUriPermissions=true; release NSC cleartext false/system CAs; release
  `BuildConfig` `SERVER_ENVIRONMENT="production"`, `SERVER_BASE_URL=""`.

## 11. Documentation and ADRs

- Updated `README.md`, `docs/architecture.md`, `docs/building.md`,
  `NOTICE.md` (AndroidX ExifInterface).
- Added `docs/decisions/0012-photo-selection-and-camera.md`,
  `0013-photo-preparation-pipeline.md`,
  `0014-photo-state-and-temp-lifecycle.md`.
- Added this `docs/PHASE3-REPORT.md`.
- `docs/PHASE0-REPORT.md`, `docs/PHASE1-REPORT.md`, `docs/PHASE2-REPORT.md`
  were not modified.

## 12. Limitations and pending

- HEIC/HEIF requires Android API 28+ and a platform decoder that supports the
  file variant; API 26–27 returns a typed error (documented).
- Photo picker on API 26–32 uses the AndroidX fallback path; tested only on
  API 36 emulator (system picker).
- Camera behavior depends on the system camera app; verified on emulator
  camera2 only.
- Process death behavior is coherent (Idle + orphan cleanup) but only
  config-change recreation and unit-level cleanup are automated; no manual
  process-kill test.
- No upload/progress/cancel/result/save/share by design.
- No performance/memory benchmark; decode caps and 2560 px target bound memory.

## 13. Phase 4 recommendation

Read `PreparedPhoto.localPath` off-main into `PhotoUpload` (using verified
`image/jpeg` and actual size), wire `UploadRepository.upload` from
`CastingViewModel` with `ProcessingState.Uploading/Processing/Result/Error`,
add progress/cancel UI (cancel the coroutine, which propagates to OkHttp
`Call.cancel`), map `UploadError` to user strings, keep the Phase 4 placeholder
replaced only when upload is actually implemented, and download/cache result
via `UploadResult.resultUrl` with the same origin validation. Do not add
WorkManager/history/auth; no Fly.io or invented production host.
