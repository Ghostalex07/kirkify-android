# Phase 5.1 — Local ONNX Runtime + GHOST 1-Block Loading/Inference PoC

**Date:** 2026-12-15
**Scope:** isolated ONNX Runtime Android integration, private model storage/integrity foundation, model metadata inspection code, and a guarded real GHOST 1-block inference PoC. No face-swap pipeline, YuNet, face detection, alignment, blending, multi-face processing, 13-effect processing, result UI, HTTP removal, Phase 5.2, or original-web-repository changes.
**Base commit:** `27745f445921b0c52e91c85f7118971936f589ea` (`Research personal-use offline model options`).
**No weights, private photos, or secrets were added to Git; no model was downloaded or fabricated.**

**Evidence labels:** **[V] Verified** (inspected/executed), **[E] Estimate/Inference**, **[P] Pending/Blocked**, **[DT] Third-party documented**.

---

## A. Objective

Demonstrate a real local inference-engine foundation with:

- ONNX Runtime Android 1.28.0 dependency (MIT, no telemetry/provider/extra permissions).
- Runtime initialization on Android.
- App-private model storage with controlled copy, size/SHA-256 integrity verification, atomic replacement, insufficient-space and corrupt/truncated-file handling.
- Session creation/close and model input/output metadata inspection through official ONNX Runtime Java APIs.
- Guarded real CPU inference capability with input validation, output shape/NaN/Inf checks, metrics and cancellation/cleanup.
- No network, no telemetry, no downloads, no external services, no model weights in version control.
- Keep app behavior/UI unchanged; model work isolated under `core/inference` and tests.

**Result headline:** runtime integration, private-storage/integrity layer, metadata/inference code and tests are implemented and verified; **real GHOST model load/metadata/inference is BLOCKED because no owner-provided `ghost_1_256.onnx` exists in configured/local searched locations.** No fake model or simulated inference result was produced.

---

## B. Initial repository state (verified before changes)

- **Branch/HEAD:** `main` at `27745f445921b0c52e91c85f7118971936f589ea` (`Research personal-use offline model options`); prior commits `aa11a91` (Phase 4.1), `b4f8a72` (Phase 4), `05f951c` (Phase 3). Working tree clean before changes. **[V]**
- **Reports/ADRs present:** `docs/PHASE4-FEASIBILITY-REPORT.md`, `docs/PHASE4.1-MODEL-LEGAL-REVIEW.md`, `docs/PHASE4.2-PERSONAL-USE-MODEL-RESEARCH.md`, `docs/PHASE0`–`PHASE3` reports, ADRs `0001`–`0014`. No prior report was modified. **[V]**
- **Original web repo:** `/home/vaca/proyectos/kirkify.me-main` at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`, clean, untouched. **[V]**
- **Android architecture before changes:** single `:app` module, Kotlin 2.5.0/Compose BOM 2026.12.00, AGP 9.5.3, JDK 21/JVM 17, minSdk 26/targetSdk 37, manual DI (`DefaultAppContainer`), OkHttp 5.5.1/serialization/Coroutines, photo prep/preview from Phase 3, HTTP layer from Phase 2 retained but unwired, `INTERNET` permission already present from Phase 1/2, remote-processing strings/Phase 4 placeholder unchanged. **[V]**
- **Existing dependencies/versions:** checked `gradle/libs.versions.toml` and `app/build.gradle.kts` (no ONNX Runtime before this phase; no modified unrelated deps). **[V]**
- **Private model search (no model found):**
  - Checked environment variables for GHOST/model/ONNX paths (none set), `local.properties` (only `sdk.dir=/home/vaca/Android/Sdk`), project root and `app/` tree (only `tiny.heic` test fixtures; no model files), `/home/vaca/proyectos`, `/home/vaca/Downloads`, `/home/vaca/Documents`, `/home/vaca/Android`, `/home/vaca/.cache` (bounded max depth 4 searches for `ghost_1_256.onnx`, `ghost*.onnx`, `G_unet_1block.pth`, `*ghost*.onnx`); no model file exists. `/home/vaca/Descargas` and `/home/vaca/Models` did not exist. No indiscriminate disk scan and no downloads. **[V]**
  - Expected private model name retained: `ghost_1_256.onnx`; alternative `G_unet_1block.pth` not converted in this phase per scope.

---

## C. Dependency used

| Item | Verified result |
|---|---|
| Coordinate | `com.microsoft.onnxruntime:onnxruntime-android:1.28.0` (pinned in `gradle/libs.versions.toml`, added to `implementation` in `app/build.gradle.kts`). |
| Availability/license | Verified on Maven Central (POM license MIT; AAR 45,634,470 bytes; AAR sha256 `f351a0638696f54b35184290dbc001d66daae17281ad0b548d2c70347d53b8a9`; POM sha256 `0e575ec392a5ab9220924db266214459ae8912fec2427cf826c650b70f6a2947`). POM has no dependency entries (no unwanted transitive libraries). **[V]** |
| Why 1.28.0 | Phase 4.1 found 1.29.0+ AARs add `INTERNET`/`ACCESS_NETWORK_STATE`, an auto-start `TelemetryInitializer` ContentProvider and default-on 1DS telemetry; 1.28.0 has no telemetry classes, no extra permissions/provider, includes CPU + NNAPI + WebGPU + XNNPACK native providers, and is ARM64/x86_64 capable. Newer 1.32 is newer-version lint warning only; intentional pin for no-telemetry PoC. **[V]/[DT]** |
| AAR manifest / compatibility | `minSdkVersion=24` (app minSdk 26), no permissions/provider, ABIs in AAR: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`; Java API compiled with project AGP 9.5.3/Kotlin 2.5.0/JVM 17. **[V]** |
| App ABI filters added | Debug: `arm64-v8a`, `x86_64` (emulator tests); Release: `arm64-v8a` only. This cuts APK from all-ABI 133,689,650 B debug / 120,209,700 B release to **78,507,854 B debug** (arm64+x86_64) and **30,256,065 B release** (arm64-only; includes 28,637,280 B `libonnxruntime.so` + 111,648 B `libonnxruntime4j_jni.so` uncompressed). **[V]** |
| Operator requirements for GHOST | **Blocked/Pending:** GHOST ONNX file is absent, so its opset/operator list cannot be inspected in this environment. ONNX Runtime 1.28.0 CPU provider initializes on the API 36 emulator; YuNet's previously inspected opset-11 graph is unrelated and not used here. Exact GHOST operator compatibility remains to be verified once the owner model is supplied. **[P]** |
| Runtime init result on emulator | `OnnxRuntimeHost().initialize()` succeeded on `appium_api36` AVD (Android 16/API 36, `x86_64`, Google `sdk_gphone64_x86_64`): version **1.28.0**, available providers `[CPUExecutionProvider, NnapiExecutionProvider, WebGpuExecutionProvider, XnnpackExecutionProvider]`; runtime init ~**90 ms**, PSS 125,517 KB → 141,285 KB (emulator only, one run, not a phone benchmark). PoC session uses CPU default only; NNAPI/XNNPACK not explicitly registered. **[V] (emulator)** |

---

## D. Architecture

All new production code is isolated in `app/src/main/java/com/ghostalex07/kirkify/core/inference/`; it is **not wired into `AppContainer`, ViewModel, Compose UI, photo pipeline, or HTTP layer**.

| File | Responsibility |
|---|---|
| `GhostPocError.kt` | Sealed typed errors (`ModelNotConfigured`, `InvalidModelConfig`, `ModelMissing`, `ModelUnreadable`, `ModelSizeMismatch`, `ModelIntegrityMismatch`, `InsufficientStorage`, `ModelSourceUnavailable`, `StorageFailure`, `RuntimeInitializationFailed`, `ModelLoadFailed`, `ModelMetadataFailed`, `InvalidInput`, `UnsupportedOutput`, `InferenceFailed`, `SessionClosed`, `OutOfMemory`) and sealed `GhostPocResult<T>`; no raw filesystem path or raw exception text exposed; `safeDetail()` maps to exception class/category only; `quietClose()` helper. |
| `Sha256.kt` | Streaming SHA-256 over bytes/stream/file with 64 KiB buffer, hex validation/normalization; no full-model allocation. |
| `GhostModelSpec.kt` | Owner model descriptor (`ghost_1_256.onnx`, asset path `private-models/ghost_1_256.onnx`, expected size, expected SHA-256); rejects unsafe names/paths/malformed config; maps `BuildConfig` values to configured/not-configured/invalid result. |
| `GhostModelStore.kt` | App-private storage (`filesDir/models`) model paths; `verifyExisting` checks existence, regular file, size and SHA-256; `install` controlled copy from explicit input stream to hidden temp file, free-space precheck, write+sync, size/SHA verify, atomic/fallback move; never overwrites a valid model; corrupt/truncated sources fail without creating destination and delete temp; replaces corrupt existing only after new temp verified; `cleanupTempFiles`; cancellation checks and stream cleanup in `finally`. |
| `GhostModelPreparation.kt` | Android helper `storeFor(context)` (`filesDir/models`) and `prepareBundledModel(context, spec)` which calls the store using `context.assets.open(spec.assetPath)`; no network/download. |
| `GhostMetadata.kt` | `GhostTensorSpec` (name, Java/ONNX type, shape with null for dynamic dimensions, shape matching), `GhostInferenceInput`, `GhostInferenceOutput`, `GhostModelMetadata` (inputs/outputs/producer/graph/domain/description/modelVersion/customMetadata), validation of complete/unique/known inputs, float32-only inputs, shape/data-length and finite input values; `fromSession(session)` reads official `OrtSession.getInputInfo()`, `getOutputInfo()`, `getMetadata()` and maps `TensorInfo` shapes/types. |
| `OnnxRuntimeHost.kt` | Initializes/queries official `OrtEnvironment.getEnvironment()`, version and available providers; catches OOM/linkage/exception into typed errors; documents ORT environment singleton (close is no-op/shutdown hook), no duplicate environments. |
| `GhostOnnxEngine.kt` | Owns `OrtSession.SessionOptions` + `OrtSession`; `load(store, spec, config)` verifies file, initializes runtime, sets `ALL_OPT`, intra/inter threads (defaults 2/1), CPU arena, creates session from verified file path, reads metadata, records integrity/session/total load times; failures/cancellation close partial session/options; `infer(inputs)` validates metadata, creates direct `FloatBuffer` `OnnxTensor`s, runs CPU session, checks output float32 types/shapes/values/non-finite count, measures inference time, closes `Result`/tensors/session/options; `close()` idempotent; cooperative coroutine cancellation before/after stages (native `session.run` remains blocking and is not interruptible mid-call). |

**Isolation/UI:** existing app behavior/UI strings/screens/HTTP layer untouched; no YuNet/detection/alignment/blending/effects/result pipeline code added. No new permissions/manifest components added.

---

## E. Private model location and management

- **Build-time configuration (no absolute personal path in versioned code):**
  - Gradle property: `-PkirkifyGhostModelPath=/absolute/local/path/ghost_1_256.onnx` or `kirkifyGhostModelPath=...` in untracked `~/.gradle/gradle.properties`.
  - Environment variable: `KIRKIFY_GHOST_MODEL_PATH=/absolute/local/path/ghost_1_256.onnx`.
  - If a path is set but missing, Gradle fails with a clear error. If no property/env is set (current repo/CI), build succeeds weight-free.
  - If provided, configuration computes file size + SHA-256 (streaming) and injects `BuildConfig.GHOST_MODEL_BUNDLED=true`, `GHOST_MODEL_SHA256`, `GHOST_MODEL_SIZE`; a `Copy` task places the file only under generated build assets `build/generated/privateModelAssets/private-models/ghost_1_256.onnx` (never source/Git). Current generated config verified `GHOST_MODEL_BUNDLED=false`, `GHOST_MODEL_SHA256=""`, `GHOST_MODEL_SIZE=0L`.
- **Runtime private storage:** `filesDir/models/ghost_1_256.onnx`. `GhostModelPreparation.prepareBundledModel` copies the optional bundled asset to private storage via `GhostModelStore.install`; no model download, no license lookup, no external service.
- **Integrity:** expected size and SHA-256 required; streamed SHA-256 during copy and checked against BuildConfig-computed digest; corrupted/truncated/wrong-size existing or incoming files produce typed errors; temp files are dot-prefixed `.tmp` in same directory and removed on every failure/cancellation; atomic move with `Files.move` (`ATOMIC_MOVE` + `REPLACE_EXISTING`, fallback `REPLACE_EXISTING`); valid existing model returned untouched without source open; insufficient free space checked before copy (`freeSpaceProvider`, injectable in tests); OOM mapped to `OutOfMemory`.
- **No model found in current environment:** verified by search described in §B; no model was created/downloaded/substituted. Runtime cannot load or infer; missing-model path returns `ModelMissing` and `GhostModelSpec.fromBuildConfig(false,...)` returns `ModelNotConfigured`. **[V]/[P]**

---

## F. Model SHA-256

- **Owner-provided model not present:** no real `ghost_1_256.onnx` SHA-256 could be computed or verified. Do not invent a hash. Current BuildConfig has empty `GHOST_MODEL_SHA256` and `GHOST_MODEL_BUNDLED=false`; runtime reports `ModelNotConfigured`/`ModelMissing`. **[V]/[P]**
- **When supplied locally:** Gradle computes the SHA-256/size from the owner file at configuration time and injects them into the local build; runtime verifies the extracted/copied private file against that expected hash. The model remains outside Git; no hash/weight is committed here. **[V] implementation, [P] real model hash**

---

## G. Real GHOST metadata

**Blocked:** no `ghost_1_256.onnx` exists in configured/local search paths; therefore real input/output names, count, types, shapes, dynamic dimensions, opset, operators, model version/custom metadata could not be inspected. No metadata values were fabricated.

The implemented `GhostModelMetadata.fromSession` is ready to report:

- Inputs: names, `OnnxJavaType`/`OnnxTensorType`, shapes with negative dimensions shown as `?` (dynamic), count.
- Outputs: names, types, shapes, types/count.
- Model metadata exposed by ORT Java API: `producerName`, `graphName`, `domain`, `description`, `version`, `customMetadata` (ORT Java API does not expose ONNX opset/operator graph directly; those must be inspected separately from the `.onnx` file with an ONNX parser once the model is supplied).

Expected file size of `ghost_1_256.onnx` from FaceFusion documentation is 514,902,950 bytes, but **not verified locally** and not hardcoded as a substitute for owner configuration. **[P]**

---

## H. Inputs/outputs contract

**Real GHOST contract is Pending/Blocked** until the owner supplies the ONNX model. The PoC does not assume input names, resolution, normalization, channel order, value range, identity embedding format, extra inputs or output layout; `GhostOnnxEngine` accepts caller tensors only after validating them against the model's actual ORT metadata:

- All model inputs must be supplied exactly once, no unknown/missing/duplicate names.
- PoC supports float32 input tensors only; concrete shapes must match model fixed dimensions; null metadata dimensions accept positive caller dimensions.
- Input element count and finite values are validated (`NaN`/`Inf` rejected).
- Output tensors must be float32; shapes copied from actual output; non-finite count recorded (`GhostInferenceResult.hasNonFiniteValues`); caller can inspect output values.

No image preprocessing, face detection, alignment, embedding generation, blending or visual face-swap validation exists in Phase 5.1. **[P]**

---

## I. Operator compatibility

- **GHOST model operators/opset:** **[P] Blocked** — cannot inspect without the owner model. Required verification before real inference:
  - Inspect opset/imports and unique operator set from the `.onnx` (e.g. local Python `onnx` script, not added as app dependency; no model download here).
  - Confirm ONNX Runtime Android 1.28.0 CPU EP supports every operator/shape/attribute; log ORT session error if unsupported.
- **ONNX Runtime 1.28.0 runtime:** initialized successfully on API 36 x86_64 emulator; CPU provider available and used by session options (no NNAPI/XNNPACK registration). **[V] (emulator)**
- **Prior verified YuNet/inswapper graphs are not used here**; no face-swap engine/detection/alignment implemented in Phase 5.1. **[V]**

---

## J. Load result

| Stage | Result |
|---|---|
| ONNX Runtime integration/initialization | **Verified on emulator** (`appium_api36`, Android 16/API 36, x86_64): ORT 1.28.0, CPU provider available, ~90 ms init. **[V] emulator** |
| Private model available | **Blocked:** no model configured/found; `GHOST_MODEL_BUNDLED=false`. **[V]/[P]** |
| Integrity/SHA-256 verification | Code + 13 unit tests pass using temporary test payloads; **real GHOST file not verified** (absent). **[V] logic / [P] real file** |
| Model load / session creation | **Blocked:** instrumented missing-model test called `GhostOnnxEngine.load` and got typed `ModelMissing`, no fake success/session. **[V] missing path / [P] real model** |
| Metadata inspection | **Blocked** for real model; mapper/validation code unit-tested; real metadata test is model-dependent and skipped. **[P]** |

---

## K. Inference result

**Not executed on a real GHOST model.** Required inputs/model are unavailable; no tensor values, outputs, visual results or performance measurements were invented. The synthetic-tensor instrumented test (`bundledGhostModelLoadsMetadataAndRunsSyntheticCpuInferenceWhenPresent`) is gated by `assumeTrue(BuildConfig.GHOST_MODEL_BUNDLED)` and will:

1. Install/verify bundled private model from local APK asset into private storage.
2. Load ORT session, inspect metadata, log inputs/outputs.
3. Build small finite synthetic float32 tensors matching fixed metadata shapes (no personal photos).
4. Run first + 3 repeat CPU inferences, verify success/no NaN/Inf, log inference times and PSS before/after load/inference, verify session closes and post-close inference returns `SessionClosed`.
5. Skipped in CI/current environment because `GHOST_MODEL_BUNDLED=false` (reported skipped, not pass). **[V] test skipped [P] real inference pending**.

**Distinction:** runtime initialized = **YES (emulator)**; model loaded = **BLOCKED**; metadata inspected (real) = **BLOCKED**; real inference executed = **BLOCKED**; visual result validated = **NOT IMPLEMENTED/BLOCKED**.

---

## L. No network / telemetry verification

- **ORT 1.28.0 AAR inspection (2026-12-15):**
  - No `ai.onnxruntime.TelemetryInitializer`, no `ai.onnxruntime.telemetry.*` classes; no `OneCollector`/`mobile.events.data.microsoft.com`/`ORT_DISABLE_TELEMETRY` telemetry strings in ARM64 native library (checked against previously downloaded AAR/classes/source metadata; no telemetry code). **[V]**
  - Manifest declares no `INTERNET`, `ACCESS_NETWORK_STATE` or provider; only `minSdkVersion=24`. **[V]**
  - License MIT; no remote/cloud provider code used; PoC initializes CPU EP only (default) and creates sessions from local files. **[V]**
- **Merged release/debug manifest inspected with `aapt2` after build:**
  - Permissions remain only pre-existing app `INTERNET` + AndroidX internal `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (debug/release); **no `ACCESS_NETWORK_STATE`, no `ACCESS_WIFI_STATE`, no extra permission from ORT**.
  - Providers: `androidx.core.content.FileProvider` and `androidx.startup.InitializationProvider` (AndroidX/emoji/lifecycle/okhttp/profileinstaller startup) only; **no ONNX telemetry provider**.
  - APK dex string scan for `TelemetryInitializer|OneCollector|mobile.events.data.microsoft.com|ai/onnxruntime/telemetry` found no matches (debug and release). **[V]**
- **Runtime/offline test:** emulator airplane mode enabled (`adb shell cmd connectivity airplane-mode enable`, `settings get global airplane_mode_on = 1`) during `connectedDebugAndroidTest`; ORT runtime init and missing-model test passed. No network code was added; no telemetry initialization/HTTP client in ORT 1.28; no model download/ownership lookup at runtime. **[V] emulator**
- **Caveats:** app still has pre-existing Phase 2 `INTERNET` permission/OkHttp HTTP layer (not removed per Phase 5.1 exclusions); no packet capture/network traffic audit of the whole pre-existing app was performed; no claim is made that deleting/absence of ONNX telemetry equals full-app network silence until Phase 5.2/5.3 removes the old HTTP layer and verifies no traffic. No external service/hosting/Fly used. **[V]/[P]**

---

## M. Merged manifest permissions

Verified on assembled `app-debug.apk` and `app-release-unsigned.apk` via `aapt2 dump permissions` / `aapt2 dump xmltree --file AndroidManifest.xml`:

```text
Debug:
uses-permission: android.permission.INTERNET                         (pre-existing app permission)
uses-permission: com.ghostalex07.kirkify.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION (AndroidX)
Release:
uses-permission: android.permission.INTERNET                         (pre-existing app permission)
uses-permission: com.ghostalex07.kirkify.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION (AndroidX)
Providers: FileProvider (app), androidx.startup.InitializationProvider (AndroidX); no ORT provider.
```

No source manifest edit was made; ONNX Runtime 1.28.0 contributed no permission/provider. `OnnxManifestTest` (2 unit tests) asserts absence of `ACCESS_NETWORK_STATE`/`ACCESS_WIFI_STATE` and ONNX telemetry provider in Robolectric merged manifest; instrumented test also asserts no telemetry provider/permission. **[V]**

---

## N. Benchmarks

**No physical ARM64 device was used/available in this phase; all runtime measurements are emulator-only and not phone performance evidence.** No GHOST load/inference benchmarks can be produced without the model; no numbers were invented. **[V]/[P]**

| Measurement | Environment/result |
|---|---|
| Device/emulator | `appium_api36` AVD, Google `sdk_gphone64_x86_64`, Android 16/API 36, `x86_64` (reports `x86_64,arm64-v8a` supported ABIs); 4 GB RAM, ~8.2 GB free `/data` (emulator config) — **emulator only**. **[V]** |
| ORT init | ~90 ms (one run), PSS 125,517 KB → 141,285 KB (emulator, single run, logging-only; not a benchmark suite). **[V] emulator** |
| GHOST model size/SHA | Not available (no model). **[P]** |
| GHOST session init/load | Not executed (no model). **[P]** |
| GHOST inference first/repeat/median | Not executed (no model). **[P]** |
| Peak PSS/thermal/battery/multi-face | Not executed; no 2–3 GB phone viability conclusion possible. **[P]** |
| APK sizes | Debug `78,507,854` bytes (arm64-v8a + x86_64), sha256 `122a38df7ea16cbaaf9ffd84863764939165d288e0cedb9c5d366558486a75e8`; release unsigned `30,256,065` bytes (arm64-v8a only; includes 28,637,280 B `libonnxruntime.so` + 111,648 B `libonnxruntime4j_jni.so` uncompressed), sha256 `38435e655f8b8f5fa35557f4006020f11a5f5702d2ee3b8c659303312b1c285f`. Final build inspected. **[V]** |

---

## O. Tests executed

**Commands/results on 2026-12-15:**

| Command | Result |
|---|---|
| `./gradlew :app:testDebugUnitTest` | **BUILD SUCCESSFUL — 164 tests, 0 failures, 0 skipped** across 19 classes. Existing 134 tests + 30 new tests. **[V]** |
| New JVM tests | `Sha256Test` 4; `GhostModelSpecTest` 4; `GhostModelStoreTest` 13 (missing, truncated size, same-size hash corrupt, corrupt/oversized source, valid not overwritten, replace corrupt, insufficient space, source unavailable, stream close on success/cancel, temp cleanup); `GhostMetadataTest` 5 (dynamic shapes, input contract/unknown/missing/duplicate/shape/type/NaN/Inf, runtime config); `GhostModelPreparationTest` 2 (private path config, missing asset error/no fake file); `OnnxManifestTest` 2 (no extra network permission/telemetry provider). **[V]** |
| `./gradlew :app:lintDebug` | **BUILD SUCCESSFUL**; 4 non-blocking warnings: `NewerVersionAvailable` for ORT 1.32.0 (intentional 1.28 telemetry-free pin), `ChromeOsAbiSupport` (release intentionally filters arm64-v8a only; debug keeps x86_64), 2× `UsableSpace` (uses `File.usableSpace`; injectable free-space provider in tests). **[V]** |
| `./gradlew :app:assembleDebug :app:assembleRelease` | **BUILD SUCCESSFUL**; debug/release APKs assembled with ABI filters; R8 release succeeds; native libs packaged. **[V]** |
| `./gradlew :app:connectedDebugAndroidTest` on `appium_api36(AVD) - 16` (airplane mode on) | **BUILD SUCCESSFUL — 9 tests, 0 failures, 1 skipped.** Existing 5 device tests pass; new 4: `runtimeInitializesAndReportsCpuProvider` PASS (ORT 1.28.0, CPU provider, ~90 ms), `missingPrivateModelReturnsBlockedErrorNotSuccess` PASS (`ModelMissing`), `runtimeWithoutModelIsOfflineAndHasNoOnnxTelemetryPermissions` PASS, `bundledGhostModelLoadsMetadataAndRunsSyntheticCpuInferenceWhenPresent` **SKIPPED** (model not bundled). **[V] emulator** |
| Test identification | Real-model tests require local private model (`GHOST_MODEL_BUNDLED=true`); all other tests and CI are weight-free. No large model fixtures in Git. **[V]** |

---

## P. Limitations

- **Real model validation BLOCKED:** no owner-provided `ghost_1_256.onnx` in configured/local locations; no download/fabrication performed. Real hash, metadata, opset/operators, load/inference, output quality and dates/visual result are all pending.
- **No physical ARM64 device benchmarks:** emulator is x86_64 API 36, not phone hardware; runtime init/PSS numbers are emulator-only; no RAM/thermal/battery/latency claims for 2–3 GB/4–6 GB/8 GB phones.
- **No face-swap pipeline:** no YuNet/detection/alignment/embedding/blending/multi-face/13-effect/result/UI changes; Phase 5.1 does not demonstrate face swapping or effect output.
- No packet capture/full-app network audit; existing `INTERNET` permission and Phase 2 HTTP layer remain pre-existing (not removed per strict scope). ORT 1.28 telemetry absence is verified from AAR/classes/native strings/merged manifest/tests, not exhaustive runtime packet capture.
- No model conversion from `G_unet_1block.pth`; only ONNX candidate path prepared.
- `GhostOnnxEngine` supports float32 inputs/outputs only; generic shape validation/negative dynamic dims await real GHOST metadata; no visual input preparation.
- Native ORT `session.run` is blocking and cannot be cancelled mid-inference; cancellation is cooperative before/after stages.
- Real model Gradle injection path/property behavior with an actual file was not executed because no model exists; configuration code/unit mapping is implemented and default weight-free path verified.
- Existing lint warnings (newer ORT version, usableSpace) documented; no functionality affected.

---

## Q. Status: PASS / PARTIAL / BLOCKED / FAIL

**PARTIAL — runtime/integrity foundation PASS; real GHOST model validation BLOCKED.**

- **PASS (verified):** ONNX Runtime Android 1.28.0 integrated; runtime initializes on emulator; private model store/controlled copy/SHA-256/size/corruption/insufficient-space/atomic replacement implemented and unit-tested; metadata/inference wrapper with typed errors, resource cleanup, cancellation checks, output validation implemented; no new network permission/telemetry provider; merged manifest inspected; airplane-mode emulator tests; all weight-free unit/device tests pass; debug/release builds/lint pass; no app UI/behavior/HTTP/original web changes.
- **BLOCKED:** real GHOST `ghost_1_256.onnx` absent → real SHA-256, metadata input/output contract, opset/operators, session load, inference, real memory/latency/thermal benchmarks, visual validation not executed.
- **Not claimed:** PASS for real GHOST loading/inference; performance acceptability; any phone benchmark; face swap output.

---

## R. Recommendation for Phase 5.2

1. **Owner supplies private model locally** (not in Git/CI/releases), e.g. run locally:
   ```bash
   ./gradlew :app:assembleDebug -PkirkifyGhostModelPath=/absolute/local/ghost_1_256.onnx
   # or KIRKIFY_GHOST_MODEL_PATH=/absolute/local/ghost_1_256.onnx ./gradlew ...
   ```
   This computes SHA/size into local BuildConfig and stages the generated asset only under `build/`.
2. Inspect the `.onnx` opset/operators externally (local Python `onnx`, no app dependency/model download), then run the gated instrumented model test on emulator for metadata/inference and on a physical ARM64 device **when available** for genuine load/inference/RAM/thermal benchmarks; record device/Android/ABI/ORT version/model SHA, first vs repeat timings, PSS/peak memory, OOM/instability. Do not treat emulator timings as phone benchmarks.
3. Verify GHOST input contract/normalization/embedding requirements before implementing alignment/swap preprocessing; do not assume loading equals face swapping. Resolve real model metadata/ops first, then after explicit authorization proceed to Phase 5.2 face pipeline/input preparation; keep private weights outside public repo; keep no-new-network/no-telemetry guarantees (eventually remove pre-existing HTTP/INTERNET in a later approved phase). **STOP here; do not start Phase 5.2 without user authorization.**

---

### Files changed in Phase 5.1

- `gradle/libs.versions.toml`: add pinned `onnxruntime = "1.28.0"` and library alias.
- `app/build.gradle.kts`: add ORT dependency; optional local private model Gradle property/env + generated build asset + BuildConfig hash/size/bundled fields; debug/release ABI filters.
- New `app/src/main/java/com/ghostalex07/kirkify/core/inference/` files: `GhostPocError.kt`, `Sha256.kt`, `GhostModelSpec.kt`, `GhostModelStore.kt`, `GhostModelPreparation.kt`, `GhostMetadata.kt`, `OnnxRuntimeHost.kt`, `GhostOnnxEngine.kt`.
- New tests: `app/src/test/java/com/ghostalex07/kirkify/core/inference/{Sha256Test,GhostModelSpecTest,GhostModelStoreTest,GhostMetadataTest,GhostModelPreparationTest}.kt`, `app/src/test/java/com/ghostalex07/kirkify/OnnxManifestTest.kt`, `app/src/androidTest/java/com/ghostalex07/kirkify/GhostOnnxInstrumentedTest.kt`.
- Docs: this report, README/architecture/building/NOTICE updates; prior Phase reports untouched.
