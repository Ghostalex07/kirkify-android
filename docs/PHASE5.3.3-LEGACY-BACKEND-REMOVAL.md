# Phase 5.3.3 — Legacy Backend Removal and Offline Beta Hardening

**Date:** 2026-12-16
**Phase:** 5.3.3 — complete removal of the unused legacy backend/HTTP layer and hardening for a fully local, no-network-permission private Charlie Kirk beta. **Stopped at the end of Phase 5.3.3; no Phase 5.4, no additional effects, no physical POCO validation claimed, original web repo untouched.**

**Outcome: PASS.** The unused HTTP/backend layer was safely removed after audit, no network permission or network-security configuration remains in the app, the working local SCRFD/GHOST Charlie Kirk pipeline was left unchanged (same 3 embeddings), full-model regression passed on the KVM-accelerated API 36 x86_64 emulator offline, all automated checks/CI passed, and a new private beta APK was built, installed and launched offline. **Physical POCO F7 Pro validation was NOT performed because the device cannot be connected this phase.**

---

## A. General result

- Verified initial state: Android repo clean on `main` at `363c31e59fad3b4dec8148dd0d7802d99b14ff12` (`Document Phase 5.3.2 full-model beta validation`), original web repo clean/read-only at `b0eba76`; previous private beta APK at `~/models/kirkify/experiments/phase5.3.1/apk/kirkify-charlie-kirk-beta-phase5.3.1-debug.apk` (413,054,651 B SHA `5a8dee44…`) verified unchanged; clean beta bundle and validation bundle verified unchanged.
- Audited every backend/network reference across main source, tests, manifests, resources, build scripts and dependency catalogs. Confirmed the local pipeline/UI never used the Phase 2 HTTP client, `ServerConfig`, upload/health repositories or remote domain types.
- Removed the unused legacy backend layer and associated dead code/tests/build config/permissions/resources/UI block. Preserved the entire local pipeline, photo flow, private bundle staging, progress/cancel/result/MediaStore export and three Charlie Kirk embeddings unchanged.
- Hardened manifests/UI: no `INTERNET`, no `ACCESS_NETWORK_STATE`, no `network_security_config`, no backend status block or legacy "restricted/remote backend" UI copy; About now accurately states no network permission/backend client and local-only processing.
- Regression: **168 JVM tests (22 suites, 0 failures/errors/skipped)**; lint **0 errors / 6 non-blocking warnings**; clean weight-free debug/release/androidTest builds succeed with no private entries; all **23 available instrumented tests ran OK** on KVM-accelerated API 36 x86_64 emulator in airplane mode (19 assertion passes + 4 JUnit-assumption skips: 3 fixture-only tests + 1 legacy synthetic-model test), including full-model Charlie Kirk single-face deterministic JPEG SHA match, 7-face group, strong-profile rejection, cancellation/errors, repeated stability/cleanup, MediaStore export.
- New private beta APK built with the existing clean Charlie Kirk bundle, outside Git; old Phase 5.3.1 APK preserved unchanged as rollback. New APK has no network permission and no private bundle/test assets leaked into default/CI builds.
- CI workflow passes; final commits pushed to `origin/main`; Android worktree clean; no private resources in Git.

---

## B. Backend architecture audit (before removal)

Classification of every legacy backend reference inspected across `app/src/main`, `app/src/test`, `app/src/androidTest`, `app/src/main/AndroidManifest.xml`, resources, `app/build.gradle.kts`, `gradle/libs.versions.toml`:

| Reference(s) | Classification | Actual call sites / dependency finding |
|---|---|---|
| `INTERNET` permission; `android:networkSecurityConfig`; `res/xml/network_security_config.xml` + debug overlay | Legacy backend only | Only served HTTP client; no local processing reads network permission/config. Removed. |
| `core/network/{CallAwait,HttpClientFactory,HttpLogger}.kt` | Legacy backend only | Used only by `HttpUploadRepository`/`HttpBackendStatusRepository`, `AppContainer`, `KirkifyApplication` debug logger; never by local pipeline/UI. |
| `core/server/ServerConfig.kt` (`ServerConfig`, `ServerEndpoint`, `ServerEnvironment`) | Legacy backend only | Used only by `KirkifyApplication`, `AppContainer`, `HttpUploadRepository`, `HttpBackendStatusRepository`, `AboutScreen` backend block, HTTP tests. |
| `data/remote/*` (`KirkifyApi`, `KirkifyJson`, `ApiDtos`, `NetworkFailureMapper`, `ResponseMappers`) and `data/repository/HttpUploadRepository.kt` (`HttpUploadRepository`, `HttpBackendStatusRepository`, unconfigured stubs) | Legacy backend only | Only referenced by each other, `AppContainer`, HTTP tests; not imported by `LocalInferenceRuntime`, `DefaultLocalPhotoProcessor`, `PrivateEffectRepository`, `CastingViewModel` or `CastingScreen`. |
| `domain/repository/{UploadRepository,BackendStatusRepository}.kt`; `domain/model/{UploadError,UploadResult,BackendStatus}.kt` | Legacy backend only | Only consumed by removed HTTP repositories/mappers/tests; no UI/local pipeline reference. Removed. |
| `domain/model/PhotoUpload.kt` | Legacy backend only (except `MAX_BYTES` shared constant) | Remote multipart payload type; only `PhotoUpload.MAX_BYTES` was referenced by `AndroidPhotoPreparer`/`PhotoPreparerTest`. Replaced with `PhotoPreparerConfig.DEFAULT_MAX_BYTES` = 10 MiB; removed class. |
| `domain/model/ProcessingState` members `Uploading`, `Processing`, `Result`, `Offline`, `BackendUnavailable` | Dead legacy seam | Definitions only; no references in main/test/UI. Removed; local states retained. |
| `AboutScreen` `BackendBlock`, `serverConfig` parameter, `about_backend_*` strings, About/nav wiring | Legacy backend UI only | Replaced with local-only privacy/local-processing copy and no backend block. |
| `app/build.gradle.kts` `releaseServerUrl`/`kirkifyServerUrl`, `SERVER_ENVIRONMENT`/`SERVER_BASE_URL` BuildConfig fields, serialization plugin | Legacy backend build config | Only consumed by removed `ServerConfig`/remote DTOs/logging. Removed. |
| Dependencies `libs.okhttp`, `libs.okhttp.mockwebserver`, production `libs.kotlinx.serialization.json`, `kotlin-serialization` plugin | Legacy backend only | OkHttp only in removed HTTP layer/AppContainer/HTTP tests; MockWebServer only in removed HTTP repository tests; production kotlinx-serialization only in removed `data/remote` DTO/mapper; serialization compiler plugin only for `@Serializable` DTOs. Removed. |
| `LocalInferenceRuntime`, `PrivateBundleModelRepository`, `ScrfdModel`, `FaceEngines`, `LocalProcessing`/`DefaultLocalPhotoProcessor`, `PrivateEffectRepository`, `ResultStore`, `ResultExporter`, `PhotoPreparer`, camera/gallery stores, UI | Local pipeline / shared infrastructure | Fully preserved unchanged except obsolete backend wording in comments/copy and removal of dead seam states. |
| `kotlinx.serialization.json` in `FaceGeometryAndBlendTest.kt` | Shared test infrastructure | JVM golden alignment fixture parser; test-only use, genuinely used. Retained as `testImplementation` only (no compiler plugin, not in production runtime/APK code). |
| `ResultId` | Shared infrastructure | Still used by local `ProcessedPhoto`/`ResultStore`/`ResultExporter`; retained. |
| Camera `<queries>`/FileProvider, `tools` manifest namespace | Shared/local photo flow | Required for camera intent/FileProvider; retained. |

No backend component was genuinely required by local processing; removal proceeded safely in incremental steps with compile/tests after edits.

---

## C. Components removed

Removed files (tracked `git rm`):
- `app/src/main/java/com/ghostalex07/kirkify/core/network/{CallAwait,HttpClientFactory,HttpLogger}.kt`
- `app/src/main/java/com/ghostalex07/kirkify/core/server/ServerConfig.kt`
- `app/src/main/java/com/ghostalex07/kirkify/data/remote/{KirkifyApi,KirkifyJson}.kt`
- `app/src/main/java/com/ghostalex07/kirkify/data/remote/dto/ApiDtos.kt`
- `app/src/main/java/com/ghostalex07/kirkify/data/remote/mapper/{NetworkFailureMapper,ResponseMappers}.kt`
- `app/src/main/java/com/ghostalex07/kirkify/data/repository/HttpUploadRepository.kt`
- `app/src/main/java/com/ghostalex07/kirkify/domain/repository/{UploadRepository,BackendStatusRepository}.kt`
- `app/src/main/java/com/ghostalex07/kirkify/domain/model/{PhotoUpload,UploadError,UploadResult,BackendStatus}.kt`
- `app/src/main/res/xml/network_security_config.xml` and `app/src/debug/res/xml/network_security_config.xml`
- `app/src/test/java/com/ghostalex07/kirkify/core/server/ServerConfigTest.kt`
- `app/src/test/java/com/ghostalex07/kirkify/data/remote/UploadResponseMapperTest.kt`
- `app/src/test/java/com/ghostalex07/kirkify/data/repository/HttpUploadRepositoryTest.kt`

Removed/edited code/config:
- `AndroidManifest.xml`: removed `INTERNET` permission and `android:networkSecurityConfig` attribute; no `ACCESS_NETWORK_STATE` existed.
- `app/build.gradle.kts`: removed `kirkifyServerUrl`/`releaseServerUrl*` Gradle inputs, debug/release `SERVER_ENVIRONMENT`/`SERVER_BASE_URL` buildConfigFields, Kotlin serialization plugin, `implementation(libs.okhttp)`, production `implementation(libs.kotlinx.serialization.json)`, `testImplementation(libs.okhttp.mockwebserver)`, and `isReturnDefaultValues` OkHttp-specific test workaround.
- `gradle/libs.versions.toml`: removed OkHttp/MockWebServer dependency entries/version and kotlin-serialization plugin; retained test-only kotlinx-serialization-json alias.
- `AppContainer`/`DefaultAppContainer`: removed `serverConfig`, `uploadRepository`, `backendStatusRepository`, `httpLogger`, `appVersion`, environment property and `HttpClientFactory` lazy client; container now constructs only local photo/prep/inference/effect/result services.
- `KirkifyApplication`: now calls `DefaultAppContainer(appContext)` only.
- `AboutScreen`/`KirkifyApp`: removed `ServerConfig` parameter, `serverConfig` plumbing and `BackendBlock`/`backend_status` UI; retained layout/theme/credits/back behavior.
- `ProcessingState`: removed dead legacy members `Uploading`, `Processing`, `Result`, `Offline`, `BackendUnavailable`; local states unchanged.
- `PhotoUpload.MAX_BYTES` replaced with `PhotoPreparerConfig.DEFAULT_MAX_BYTES = 10L * 1024 * 1024`; `PhotoPreparer`/`AndroidPhotoPreparer` behavior unchanged.
- Strings: removed `about_backend_*` keys; updated `about_remote_body`, `about_privacy_body`, footer and disabled-effect wording to accurately state no network permission/backend code and local-only operation.
- Comments in `EffectCatalog`, `PhotoPreparer`, `AndroidPhotoPreparer`, `ProcessingState` cleaned of backend/remote wording.
- Tests updated: `AppManifestTest` now asserts no network permission, empty packaged permission list (aside from AndroidX non-network dynamic receiver permission) and no network-security config; `OnnxManifestTest` and `GhostOnnxInstrumentedTest` assert absence of `INTERNET`/`ACCESS_NETWORK_STATE`/`ACCESS_WIFI_STATE`; `AboutScreenTest` uses new signature and asserts no backend block/legacy copy; `PhotoPreparerTest` uses `PhotoPreparerConfig.DEFAULT_MAX_BYTES`.
- `README.md`, `NOTICE.md`, `docs/architecture.md`, `docs/building.md` updated; `docs/backend-contract.md` marked historical reference only; ADRs/reports remain historical.

---

## D. Components retained and why

- **Untouched local pipeline (no functional changes):** `LocalInferenceRuntime`, `PrivateBundleModelRepository`/`PrivateBundleRepository`, `ScrfdModel`/`ScrfdFaceDetectionEngine`, `InsightFaceAlignmentEngine`, `FaceGeometry`, `FaceMaskBuilder`/`RgbLab`/`LandmarkFaceBlendEngine`, `GhostFaceSwapEngine`, `PrivateEffectRepository`, `DefaultLocalPhotoProcessor`, `AndroidLocalImageCodec`, `AndroidResultStore`, `AndroidResultExporter`, `PhotoPreparer`/`AndroidPhotoPreparer` (only constant source/comment moved), camera/gallery flow, `CastingViewModel`/`CastingScreen` local UI except backend wording/About block.
- **Three Charlie Kirk embeddings unchanged:** beta bundle manifest SHA `4736b05f…` and `effect_embeddings.bin` SHA `ca17b77a…` unchanged; Kirk still `available_private`, count 3; 12 other official effects still `pending_resources` disabled; no fixture/test images in clean beta bundle. No model/photo downloads and no new embeddings generated.
- **Private-bundle staging unchanged:** Gradle property `kirkifyPrivateBundleDir`/env `KIRKIFY_PRIVATE_BUNDLE_DIR` still validates and stages the external bundle only for private builds; clean/default/CI builds remain weight-free. No private models/embeddings/APKs in Git.
- **`kotlinx.serialization.json` retained as test-only:** `FaceGeometryAndBlendTest` parses the numeric `alignment_golden.json` fixture; it is not in production runtime dependencies or app code. `kotlinx-serialization-core:1.7.3` appears transitively from AndroidX Lifecycle/Navigation/Compose (verified via `dependencyInsight`); it is not a direct app dependency, not used by app code for network/JSON, and no `okhttp`/MockWebServer remains in any configuration.
- **AndroidX internal `${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`** remains auto-merged by androidx.core; it is an internal receiver permission, not a network permission and not user-facing sensitive access. No `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CAMERA`, storage or location permission.
- **`ResultId`** retained for local result store/exporter.
- **Camera `<queries>` and FileProvider** retained for system camera intent/photo capture.

---

## E. Manifest / permissions audit (all variants)

| Variant / artifact | Result |
|---|---|
| Source `app/src/main/AndroidManifest.xml` | No `<uses-permission>` at all; no `networkSecurityConfig`; `<queries>` camera intent + non-exported FileProvider retained. |
| Merged debug manifest | Only `uses-permission com.ghostalex07.kirkify.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (AndroidX internal); provider `android:permission="android.permission.DUMP"` on androidx startup provider (framework/library internal, not app-requested); **no INTERNET/ACCESS_NETWORK_STATE/networkSecurityConfig**. |
| Merged release manifest | Only `uses-permission com.ghostalex07.kirkify.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; same library provider `DUMP` attribute; no network permission/config. |
| Merged debugAndroidTest manifest | Only `android.permission.REORDER_TASKS` (test instrumentation only); no INTERNET/ACCESS_NETWORK_STATE/networkSecurityConfig. Test APK is not production. |
| Merged debugUnitTest manifest | Robolectric/test `REORDER_TASKS` + dynamic receiver permission; no network permission. |
| `aapt2 dump permissions` release APK | Only `com.ghostalex07.kirkify.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; package `com.ghostalex07.kirkify`, minSdk 26, target 37, ABI `arm64-v8a`. |
| `aapt2 dump permissions` new private beta APK | Only `com.ghostalex07.kirkify.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; no INTERNET/ACCESS_NETWORK_STATE; no network security config resource/attribute. |
| Resource audit | `network_security_config` removed from main and debug; `AppManifestTest` asserts resource id lookup returns 0 and no network permissions. |

Audit logs saved privately under `~/models/kirkify/experiments/phase5.3.3/logs/merged_manifests_audit.txt`. No network permission remains in production debug/release or final beta APK.

---

## F. Dependency audit

- **Removed direct dependencies/config:** OkHttp (all configurations), MockWebServer (`mockwebserver3-junit4`), production `kotlinx.serialization.json`, Kotlin serialization compiler plugin. `grep -i okhttp` across generated dependency reports for debugRuntimeClasspath/releaseRuntimeClasspath/debugUnitTestRuntimeClasspath returned **0 occurrences**; no `retrofit`/`ktor` present.
- **Retained/intentional:** Kotlin coroutines, Compose/AndroidX/Navigation/Lifecycle, AndroidX ExifInterface, ONNX Runtime Android 1.28.0 (telemetry-free pinned), JUnit/Robolectric/AndroidX test libs; test-only `kotlinx.serialization.json` for golden fixture parsing.
- **Transitive note:** `kotlinx-serialization-core:1.7.3` is pulled transitively by AndroidX/Lifecycle/Navigation/Compose per `dependencyInsight` (not a direct app dependency; no serialization plugin and no app JSON/HTTP code using it). It is not a network client. Logs: `logs/dependency_debugRuntimeClasspath.txt`, `logs/dependency_releaseRuntimeClasspath.txt`, `logs/dependency_debugUnitTestRuntimeClasspath.txt`, `logs/dependency_insight_serialization_core.txt`.
- **APK DEX scan:** `classes*.dex` strings in weight-free debug, weight-free release and new private beta APK contain no `okhttp`, `HttpUploadRepository`, `HttpBackendStatusRepository`, `ServerConfig`, `KirkifyApi`, `MockWebServer`, `HttpClientFactory` or `UploadRepository` symbols. No new dependencies added.

---

## G. UI regression

- Home/Casting/photo flow preserved (no redesign): gallery/camera launchers, `AndroidPhotoPreparer`, preview, 13-effect catalog, only Kirk selectable with 3 private embeddings, 12 effects `PENDING`/disabled, no test fixture in clean beta; processing progress/cancel/result preview/save states preserved.
- About screen: removed `Backend status` block and legacy unconfigured/URL/environment/INTERNET copy; updated privacy/local-processing copy truthfully states no network permission and no backend/network client code; footer shows Phase 5.3.3. Compose tests updated and passing (`AboutScreenTest`: local copy, no INTERNET text, no `backend_status` block/legacy backend copy, back button, credits).
- New private beta APK installed on KVM accelerated emulator with airplane mode `1` / `Active default network: none`; cold launch `Status: ok`, `LaunchState: COLD`, `TotalTime: 2144 ms`; Home screenshot verified Kirk selected/enabled with checkmark, Beast/Tamames and following visible tiles `PENDING`, no test fixture; About screenshots verified updated local-only copy and no backend block (private screenshots under `~/models/kirkify/experiments/phase5.3.3/qa/new_beta_home.png`, `new_beta_about_top.png`, `new_beta_about_bottom.png`, `final_beta_home.png`; not committed).
- Automated UI regression: all JVM Compose/ViewModel tests (gallery/camera launch, effect availability/selection, processing progress/cancel/result/save/retry/error, About/navigation) pass within 168 JVM tests; instrumented `LocalUiInstrumentedTest` beta availability passes; full-model single/7-face/cancel/error/export/repeat instrumented tests pass. Gallery/camera intent availability covered by instrumented `PhotoPreparerInstrumentedTest`/`AppSmokeTest`.
- No fake loading or simulated processing introduced; backend status/remote error states removed rather than faked.

---

## H. Full-model Charlie Kirk pipeline regression (accelerated emulator)

Environment: AVD `appium_api36`, API 36, Google APIs x86_64, 6 vCPU/4 GB, launched with default KVM acceleration (`/dev/kvm` + kvm-vm + 6 vcpu FDs confirmed), `-no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot`; airplane mode `1`, `Active default network: none`. Validation build with existing validation bundle (same app code and same Charlie Kirk resources as clean beta + authorized test images): `validation-app-debug.apk` 412,392,318 B SHA `aee8579032450fd713ee4660a7a4d5879e4f5f68fab2f1602af3661132449f29`, `validation-androidTest.apk` 1,168,304 B SHA `936a85cddc5cfcc2873546e7f3424ce6a61894b02ce067dc2d6f84d99eba0a4a` (private, outside Git).

- **All available instrumented tests:** `am instrument -w -r com.ghostalex07.kirkify.debug.test/androidx.test.runner.AndroidJUnitRunner` — `Time: 40.4`, **`OK (23 tests)`**, 0 failures; 19 passed + 4 JUnit-assumption skips (3 fixture-only `LocalPipelineInstrumentedTest` because validation bundle has no fixture + 1 legacy synthetic model test). No tests removed except the obsolete HTTP/ServerConfig suites removed with the legacy layer.
- **Single face:** real SCRFD → alignment → GHOST with Kirk embedding → inverse/blend/reconstruction → JPEG save → bitmap decode → MediaStore export: **PASS**, stages `LoadingAssets, Detecting, SwappingFace(1,1), BlendingFace(1,1), Saving`, `facesDetected=1/facesSwapped=1/facesRejected=0`, result JPEG **255,533 B**, SHA-256 **`a45107a5f6ece01c42e811449df6935231a3f28620338b180d5f729e20913e2f`** (identical deterministic output to the Phase 5.3.2 visually reviewed/approved Android result), export path `Pictures/Kirkify/kirkify-result-…jpg` matching hash; cold state `stateMs=5300`, pipeline `totalMs=3690`, PSS before 125,325 kB / after 915,909 kB.
- **Multiple faces:** real 7-face `sts47_crew.jpg` with Kirk: `facesDetected=7`, `facesSwapped=7`, `facesRejected=0`, sequential `SwappingFace(1..7,total=7)` + `BlendingFace(1..7,total=7)`, single runtime session; result JPEG 377,878 B SHA-256 `1ca1c21b235057c190b67ac44733e383c57dfb33b8108a0566b08425154522e6` (source embedding selected randomly per job, so byte hash varies by selected embedding); totalMs 4,607; PSS before 1,025,307 kB / after 1,013,904 kB.
- **Strong-profile rejection:** `bigfoot_profile.jpg` returns typed `NoUsableFace([STRONG_PROFILE])`, `savedDelta=0`, no temp/result files.
- **Cancellation/errors:** cancellation at `SwappingFace` yields cancellation, stages `[LoadingAssets, Detecting, SwappingFace(1,1)]`, no Saving, `savedDelta=0`, no `.tmp`; disabled `beast` returns typed `EffectUnavailable` no save; missing prepared photo returns typed `InvalidInput("Prepared photo missing")` no save; no temp result files. Existing JVM tests retain per-face strong-profile skip/acceptance/orchestrator coverage.
- **Repeated stability/session reuse:** 3 warm single-face runs in one process succeeded (1,330 / 1,052 / 992 ms; PSS after 1,016,179 / 1,016,282 / 1,016,378 kB; pssStart 968,332 kB); results deleted cleanly via `ResultStore.delete` (`cleanupDeleted=true`), no `.tmp`.
- **Beta state/embeddings:** 13 effects, only Kirk `available_private` with 3 finite 512-d embeddings (norms 20.5922 / 21.2539 / 18.2319), 12 pending, no test fixture; disabled effect returns `EffectUnavailable`.
- **No production pipeline code was changed** in Phase 5.3.3; results match prior validated Phase 5.3.2 output hashes exactly, so visual QA acceptance for the same deterministic JPEG remains applicable; visual QA was not spuriously re-scored as a new image.

---

## I. Offline / network verification

- Airplane mode `1` and `dumpsys connectivity` `Active default network: none` were verified before the full instrumented run and before new beta APK install/launch. **[V]**
- In airplane mode the app performed cold private model extraction/SHA verification, ORT initialization, SCRFD, alignment, GHOST inference with Charlie Kirk embeddings, blending/reconstruction, JPEG save/decode, MediaStore export and new beta UI launch with no backend/HTTP/network dependency. Full-model result SHA matched Phase 5.3.2 deterministic output.
- Source scan confirms no HTTP/network/backend calls in main source; manifest/merged manifests/APKs request no network permission; dependency reports contain no OkHttp/MockWebServer/Retrofit/Ktor; APK DEX scans contain no removed network classes/strings. `dumpsys package` for new beta lists only internal dynamic-receiver permission in requested permissions.
- **No packet-level network audit/capture was performed**; offline proof is airplane-mode execution + absence of network permission/code/dependencies/APIs + manifest/dependency/APK inspection. No packet-capture claim is made.

---

## J. Automated checks, builds and CI

- **JVM unit tests:** `./gradlew :app:testDebugUnitTest --rerun-tasks` — **22 suites, 168 tests, 0 failures/errors/skipped** (52 obsolete backend tests removed with their suites; all remaining local/photo/UI/ONNX tests pass).
- **Lint:** `./gradlew :app:lintDebug` — **0 errors**, 7 non-blocking warnings (`UsableSpace` x4, `NewerVersionAvailable`, `PluralsCandidate`, `ChromeOsAbiSupport`).
- **Clean weight-free builds:** `./gradlew clean :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest --rerun-tasks` — **BUILD SUCCESSFUL**; `unzip -l` scan confirmed no `private-bundle`/`private-models`/model/photo/test assets and no `network_security` entries:
  - debug `77,804,754 B` SHA-256 `3c18645b77e7c832d9c670a7491ba7b3017f76ecc4bc406c0e506f046473163b`
  - unsigned release `30,280,719 B` SHA-256 `e35c511ab305035f443652b23fff4e76f3a0a15005a175167a38d43f81131903`
  - debug androidTest `1,167,394 B` SHA-256 `a57e812f3f4c309e530229e72a690363fe9938cdfe757c00f211567880bb8f47`
- **Instrumented:** all 23 tests OK on accelerated API 36 emulator as detailed in §H (validation bundle).
- **CI:** `.github/workflows/ci.yml` runs Gradle validation, unit tests, lint, debug assembly, unsigned release assembly, weight-free debug APK upload. Pushed commits verified in GitHub Actions Android CI (run IDs/results recorded in the follow-up verification note/final report); CI receives no private bundle/models/APKs.

---

## K. New private beta APK and rollback

| Artifact | Details |
|---|---|
| **New Phase 5.3.3 private beta APK** (outside Git) | `~/models/kirkify/experiments/phase5.3.3/apk/kirkify-charlie-kirk-beta-phase5.3.3-debug.apk` — **409,715,476 B**, SHA-256 **`85a6b84b4f8ae491b115bf91ca7f791828053d28758bad89fa8960ecfb3fb92f`**, mode 600 (rebuilt from final clean source; supersedes earlier same-phase draft build) |
| Package/version/ABIs | `com.ghostalex07.kirkify.debug`, versionName `0.1.0`, versionCode `1`; minSdk `26`, target/compile SDK `37`; native ABIs `arm64-v8a`, `x86_64` |
| Permissions | Only `com.ghostalex07.kirkify.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; **no INTERNET/ACCESS_NETWORK_STATE**; no network security config |
| Signing | APK Signature Scheme **V2** (`v1=false`, `v3=false`), debug cert `CN=Android Debug`, cert SHA-256 `a3fa2b3d11f7569a07de83539e08748c20699f583f1bd147e8fccf2b5162f3c2` (debug-signed local beta only; not release-signed; no private release keystore) |
| Embedded private bundle | Exactly 5 files under `assets/private-bundle`: GHOST 514,902,950 B SHA `4eac2802…`, SCRFD 16,923,827 B SHA `5838f7fe…`, effect manifest 6,233 B SHA `bee79f62…`, embeddings 6,144 B SHA `ca17b77a…`, bundle manifest 1,192 B SHA `4736b05f…`; only Kirk available_private count 3; 12 pending; no `test/`/fixture/NASA embedding |
| Emulator check | Installed via `cmd package install -r -t`, `pm clear`, launched offline (`am start -W`: Status ok, COLD, 2144 ms); Home/About visual screenshots verified Kirk-only enabled/no fixture/updated offline privacy copy/no backend block |
| **Preserved rollback APK** | `~/models/kirkify/experiments/phase5.3.1/apk/kirkify-charlie-kirk-beta-phase5.3.1-debug.apk` — **413,054,651 B**, SHA-256 **`5a8dee44f9281441d8128bdd93d0d0f5e6e739765cc7a52fb70a9c1e9c9dbc7e`** unchanged; still contains the old INTERNET permission/legacy HTTP code, so use only as rollback/local diagnostic and do not confuse with hardened new beta |
| Existing private bundle | `~/models/kirkify/phase5.3.1-charlie-kirk-beta-bundle` unchanged (manifest SHA `4736b05f…`, embeddings SHA `ca17b77a…`); private bundle staging required for Charlie Kirk in either APK; default/CI weight-free APK has no models/effects enabled |

No APK was published (no GitHub release/public artifact); both APKs/bundles remain private outside Git.

---

## L. Private resources outside Git

- No models, photos, embeddings, private bundles, QA images, validation APKs, beta APKs or signing keys are tracked by Git (`git ls-files` scan clean); all remain under `~/models/kirkify/` (`phase5.3.1-*` bundles, `experiments/phase5.3.3/{apk,qa,logs}`, rollback under `experiments/phase5.3.1/apk`) with private permissions.
- Original web repo `/home/vaca/proyectos/kirkify.me-main` remained clean/read-only at `b0eba76`; untouched.
- No new dependencies, no model/photo downloads, no new embeddings, no changes to the working SCRFD/GHOST pipeline, no other effects enabled, no Phase 5.4.

---

## M. Commits, push, CI and worktree

- Coherent local commits on `main`:
  - `184b995` — `Remove legacy backend and network layer` (38 files changed: deleted legacy network/server/remote/repository/domain/test files and network-security configs, updated manifest/build/catalog/DI/About/strings/ProcessingState/local comments and tests).
  - `75fcb3d` — `Document Phase 5.3.3 legacy backend removal` (6 files: new Phase 5.3.3 report, README, NOTICE, architecture/building updates, historical backend-contract note).
- Pushed `main` `363c31e..75fcb3d` (`75fcb3d2ae38605e9065217b88e9653b2e99304e`) to `origin`.
- **CI run `49812239908` — SUCCESS** (Android CI `Test, lint and build`, job `153472059318`, 6m43s, head `75fcb3d`): Gradle validation, unit tests, lint, assemble debug, assemble unsigned release, upload weight-free debug APK all succeeded; CI had no private bundle/models/APKs and remained weight-free/offline.
- Local checks before push: 168 JVM tests / 0 failures; lint 0 errors (7 warnings); clean weight-free debug/release/androidTest builds verified with no private entries; all 23 instrumented tests OK on KVM-accelerated API 36 emulator offline with validation bundle; final rebuilt private beta APK `85a6b84b…` installed/launched offline with only Kirk enabled/no network permission. A later docs-only verification commit records these results and is verified by its own CI run; emulator stopped; Android worktree clean at final commit; original web repo untouched/clean.

---

## N. Remaining limitations and risks

1. **Physical POCO F7 Pro validation NOT performed** because the device cannot be connected this phase; no physical-device latency/memory/thermal/battery/manual UI validation claims. Emulator results are API 36 x86_64 KVM-accelerated AVD only.
2. **No packet-level capture:** offline/no-network evidence rests on airplane mode, absence of network permission in source/merged manifests/APKs, absence of HTTP deps/code/symbols and offline execution; no tcpdump/pcap audit was performed. AndroidX's internal `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` remains auto-merged (non-network, library-internal).
3. **Rollback APK retained:** old Phase 5.3.1 APK still has the legacy code/INTERNET permission and must not be shipped/considered hardened; preserved only for local rollback comparison. New Phase 5.3.3 APK is the hardened deliverable.
4. **Debug-signed private beta:** new APK is debug-signed ~412 MB/private local only, still requires external private bundle staged for models; no private release keystore/signing work done (intentionally out of scope).
5. **Quality limitations unchanged:** GHOST 256 mouth softness and subtle beard/jaw shadow observations from Phase 5.3.2 remain; only Kirk private beta is enabled, 12 official effects pending; provenance/licensing uncertainties unchanged (private-use only under owner instruction, not legal clearance).
6. **Test-only serialization/transitive note:** `kotlinx.serialization.json` remains test-only for golden geometry JSON; `kotlinx-serialization-core` appears transitively from AndroidX—no production HTTP/backend code uses it. Any future dependency cleanup should check transitive trees before removing.
7. **Historical docs/ADRs:** ADRs 0003/0008/0009/0010/0011 and `docs/backend-contract.md` describe the removed Phase 2 stack as historical context; they are not current runtime behavior. Current architecture/building/README updated.
8. **UI full-picker end-to-end:** automated full-model regression exercises the actual processor/result/export path and UI Compose/ViewModel tests cover picker/gallery/camera/progress/cancel/result/save; manual interactive gallery-picker full flow on this new APK was not repeated beyond launch/About verification (existing Phase 3/5.3 emulator/manual evidence remains prior reference).

---

## O. Physical POCO statement

**Physical POCO F7 Pro validation was NOT performed in Phase 5.3.3 because the device is unavailable/cannot be connected during this work.** No physical-device ADB checks were awaited; all validation, performance/stability regression and APK checks were performed on the locally KVM-accelerated API 36 x86_64 emulator. Do not claim physical-device validation from this phase.
