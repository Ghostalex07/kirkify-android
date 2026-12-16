# Kirkify for Android

Kirkify for Android is a native Android app built with Kotlin, Jetpack Compose
and Material 3. It presents 13 original effects in a warm dark studio interface
and is fully local/offline: photos are prepared and processed on-device with
private ONNX models, with no network permission or remote backend/client code.

**Status: Phase 5.5 — complete private beta effect expansion: all 13 official effects implemented and validated locally (physical POCO not independently measured this phase; user-reported Phase 5.3.3 result recorded separately).**
All 13 official effects are now enabled in the private Phase 5.5 bundle (`available_private`): Kirk (3 unchanged embeddings), Beast/MrBeast (3 unchanged embeddings), and 11 newly enabled effects (tamames, speed, willyrex, netanyahu, vegeta777, vinicius, yamal, rosalia, elonmusk, rubius, listo) from **26 usable local portraits out of 27 inspected**; `vinicius_0.jpg` had no detectable face and was skipped, and multi-face speed portraits use only the visually verified intended foreground subject. Twenty new raw 512-d float32 embeddings were generated with the validated original SCRFD + InsightFace 0.2.1 five-pose alignment + GHOST ArcFace no-L2 pipeline; existing Kirk/Beast embedding bytes were preserved byte-for-byte, GHOST/SCRFD and runtime pipeline code unchanged, no new dependencies, no downloads, and no test fixture/test images in the clean beta bundle. The private Phase 5.5 beta was validated on the KVM-accelerated API 36 x86_64 emulator in airplane mode: **26 instrumented tests OK** (22 passes + 4 JUnit-assumption skips), including real full-model processing and MediaStore export for **every one of the 13 effects** with distinct metadata-correct JPEGs, Charlie/Beast regression, strong-profile rejection, cancellation/error handling, 7-face group, repeat stability/cleanup; actual Android JPEG visual QA was performed for all 13 with intended-source identity cosine 0.748–0.871 and documented private-beta limitations. **171 JVM tests / 0 failures** (22 suites); lint **0 errors / 7 warnings**; clean weight-free debug/release/androidTest builds pass. New private beta APK (debug-signed, outside Git, **not published**, 409,663,341 B, SHA-256 `724fe626…`) contains the all-13 private bundle and has no network permission; previous Phase 5.4/5.3.3/5.3.1 APKs and bundles are preserved untouched as rollback. The user separately reports manual testing of the Phase 5.3.3 beta on the physical POCO F7 Pro worked (app and GHOST model); that is **user-reported only** — no POCO was connected during Phase 5.5 and no physical-device performance/thermal/memory numbers are claimed or invented. Phase 5.3.3 had already removed the legacy HTTP/backend stack; no network permission/backend code was reintroduced and no private models/portraits/embeddings/APKs are committed or published. Clean default/CI builds remain weight-free (debug ~77.8 MB; unsigned release ~30.3 MB; no Phase 5.6 started). Detailed inventory, all 27 portrait findings, embedding hashes, per-effect tests/visual QA, final APK/rollback and limitations are in `docs/PHASE5.5-COMPLETE-EFFECT-EXPANSION.md`.
Phase 5.3 implemented/validated the local pipeline with a private test fixture on an API 36 x86_64 emulator under airplane mode; Phase 5.3.1 prepared the Charlie Kirk-only private beta bundles and UI/tests; Phase 5.3.2 completed full-model accelerated-emulator validation and actual Android JPEG visual QA; Phase 5.3.3 removed the legacy HTTP/backend layer and hardened fully offline operation; Phase 5.4 implemented and validated Beast/MrBeast as the first additional effect; Phase 5.5 expanded to all 13 effects in one coordinated phase. Phases 4/4.1/4.2/5.2.1 were research/documentation only; 5.2.2A validated GHOST ArcFace compatibility; 5.2.2B validated alignment/blending/multi-face on authorized assets; 5.2.3 documented production readiness; 5.2.4/5.2.5 benchmarked GHOST/SCRFD on the physical POCO via an isolated harness/diagnostic APK; 5.2.6 closed the final architecture/private-use decision record (R1 SCRFD conditional/owner licence decision; R2 quality thresholds pending calibration; R3/R8 portrait/effect rights pending owner; R4 pure-Kotlin architecture; R5 private offline bundle; R6 POCO reference only; R7 HTTP removal plan; R8 shared 13-EffectSpec strategy). Phase 5.1/5.1.1 added the isolated ONNX Runtime Android 1.28.0 + GHOST PoC foundation and acquired the private `ghost_1_256.onnx` outside Git. Nothing is uploaded or downloaded by the local pipeline; **no weights, photos or embeddings are bundled in the public repository or CI**, and private model/test resources remain outside Git at `~/models/kirkify/`.

Phase 1 delivered the effect catalog, selection, navigation, About/Privacy
screen, theming and build pipeline. Phase 2 added a legacy HTTP layer (removed
in Phase 5.3.3). Phase 3 adds the complete local photo flow: system photo
picker, system camera capture, orientation-corrected decoding, HEIC/HEIF
conversion where the platform supports it, bounded downscaling, strict 10 MiB
JPEG preparation, a real preview and "choose another photo". **Nothing is
uploaded in this phase** — there is no `POST /api/upload` call, no progress, no
result. The upload/process control is visibly a Phase 4 placeholder and does
nothing.
uploaded in this phase** — there is no `POST /api/upload` call, no progress, no
result. The upload/process control is visibly a Phase 4 placeholder and does
nothing.

## What works today

- All 13 official effects (`kirk`, `beast`, `tamames`, `speed`, `willyrex`,
  `netanyahu`, `vegeta777`, `vinicius`, `yamal`, `rosalia`, `elonmusk`,
  `rubius`, `listo`) in a visual contact sheet, with clear selection and
  accessible radio semantics.
- Home/Casting and About/Privacy with Navigation Compose, back handling and a
  fully local privacy/local-processing About screen with no backend-status UI.
- **Gallery** via the Android system photo picker (`PickVisualMedia`) — no
  storage permission, no file-path assumptions; user cancellation keeps the
  current photo.
- **Camera** via the system camera app (`ActivityResultContracts.TakePicture`)
  writing into app-private cache through a temporary FileProvider URI — no
  CAMERA or storage permission, no auto-save to the gallery, temp files deleted
  after preparation/cancel/error.
- **PhotoPreparer** (central, Compose-independent): sniffed format detection,
  EXIF orientation physically applied, metadata/GPS stripped, no upscaling,
  2560 px max side preserving aspect ratio, HEIC/HEIF → JPEG on API 28+ where
  the platform decoder supports it, transparent images flattened on white, JPEG
  quality/resize ladder enforced against the actual final file size ≤ 10 MiB,
  typed errors for every failure.
- **Real preview**: decoded on a background dispatcher at a bounded size, correct
  aspect ratio on phone/tablet widths, with "Choose another photo". Preparation
  never blocks the UI.
- **Local processing flow (Phase 5.3 / 5.3.1)**: when a private bundle with verified
  models/effects is installed, an available effect/test-only fixture can be
  processed entirely on-device with real stage progress, cooperative cancel,
  comprehensible typed errors, result preview and local save (MediaStore
  `Pictures/Kirkify` on API 29+ without permission). Official effects without
  verified private resources stay disabled/pending; the Phase 5.3.1 private
  beta enables only Kirk (3 local embeddings) and excludes the test-only
  fixture, while validation bundles may add authorized test images. Default/CI
  builds remain weight-free and disable processing with an honest message.
- Typical photo flow states: initial, picker/camera awaiting, cancelled,
  selection error, preparing, preview, preparation error. An older preparation
  can never overwrite a newer selection.
- Custom Material 3 theme, Bricolage Grotesque typography, adaptive + monochrome
  launcher icon, Android 12+ splash, edge-to-edge layout.
- 171 JVM tests including photo pipeline, EXIF, HEIC fixture, compression limit,
  cancellation, temp cleanup, ViewModel concurrency, Robolectric Compose UI
  tests, local pipeline/private-bundle tests (all-13 availability, selection,
  embedding isolation/no-fallback) and navigation; local pipeline/UI
  instrumented suites run with a private bundle on an accelerated API 36
  emulator; lint clean; debug and unsigned release builds pass locally and
  remain weight-free.

## Phase 5.1 local inference PoC (not wired into UI)

- **ONNX Runtime Android 1.28.0** (MIT) added; intentionally pinned instead of
  1.32 because 1.29+ AARs add network permissions/provider and default-on
  telemetry. Merged manifests have no network permissions/provider; no
  telemetry code is present.
- **Private model stays outside Git:** local build property
  `kirkifyGhostModelPath` or env `KIRKIFY_GHOST_MODEL_PATH` points to the
  owner's `ghost_1_256.onnx`. Gradle computes its size/SHA-256 and stages it
  only under ignored `build/generated/privateModelAssets/` for that local build.
  See [docs/building.md](docs/building.md) and
  [docs/PHASE5.1-ONNX-GHOST-POC.md](docs/PHASE5.1-ONNX-GHOST-POC.md).
- **Runtime code:** streaming SHA-256, app-private model store with
  size/SHA/atomic/corruption/insufficient-space handling, metadata
  inspection/validation, CPU session load/inference wrapper with cleanup and
  typed errors. Phase 5.1.1 verified real private model load/metadata/inference
  on the API 36 x86_64 emulator using synthetic tensors; see
  [docs/PHASE5.1.1-GHOST-MODEL-ACQUISITION.md](docs/PHASE5.1.1-GHOST-MODEL-ACQUISITION.md).
  No model weights are committed to Git or CI; face-swap preprocessing remains Phase 5.2.
- **ABI filters:** debug `arm64-v8a` + `x86_64` (emulator); release
  `arm64-v8a` only. No model weights, portraits or personal images are in the
  repository or CI.

## Not in this phase

Production 13-effect resources/authorized portraits or final 27 embeddings,
physical POCO full-pipeline validation (device unavailable), public/private APK
publication, history/accounts/analytics. See `docs/PHASE3-REPORT.md`,
`docs/PHASE5.1-ONNX-GHOST-POC.md`,
`docs/PHASE5.3-LOCAL-ANDROID-PIPELINE.md` and
`docs/PHASE5.3.3-LEGACY-BACKEND-REMOVAL.md` for boundaries.

## Requirements

- JDK 21 (Gradle runs on 21; bytecode targets Java 17)
- Android SDK platform 37.2 and build-tools 37.0.0
- No global Gradle installation: the wrapper pins Gradle 9.9.4

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
Full instructions and signing notes live in [docs/building.md](docs/building.md).

## Documentation

- [docs/architecture.md](docs/architecture.md) — local architecture, photo pipeline, state model, private bundle and test layers
- [docs/backend-contract.md](docs/backend-contract.md) — historical Phase 2 contract for the original web backend (Android HTTP layer removed in Phase 5.3.3)
- [docs/building.md](docs/building.md) — build, test, emulator checks, CI, signing
- [docs/PHASE3-REPORT.md](docs/PHASE3-REPORT.md) — Phase 3 work and verification
- [docs/PHASE4-FEASIBILITY-REPORT.md](docs/PHASE4-FEASIBILITY-REPORT.md) — Phase 4 feasibility research
- [docs/PHASE4.1-MODEL-LEGAL-REVIEW.md](docs/PHASE4.1-MODEL-LEGAL-REVIEW.md) — Phase 4.1 model/licence review
- [docs/PHASE4.2-PERSONAL-USE-MODEL-RESEARCH.md](docs/PHASE4.2-PERSONAL-USE-MODEL-RESEARCH.md) — Phase 4.2 personal-use model research
- [docs/PHASE5.1-ONNX-GHOST-POC.md](docs/PHASE5.1-ONNX-GHOST-POC.md) — Phase 5.1 local ONNX/GHOST PoC report
- [docs/PHASE5.1.1-GHOST-MODEL-ACQUISITION.md](docs/PHASE5.1.1-GHOST-MODEL-ACQUISITION.md) — Phase 5.1.1 private GHOST model acquisition/verification report
- [docs/PHASE5.2.1-FACE-PIPELINE-DESIGN.md](docs/PHASE5.2.1-FACE-PIPELINE-DESIGN.md) — Phase 5.2.1 research/model compatibility/face pipeline design (PARTIAL; no implementation)
- [docs/PHASE5.2.2A-ARCface-COMPATIBILITY.md](docs/PHASE5.2.2A-ARCface-COMPATIBILITY.md) — Phase 5.2.2A original GHOST ArcFace encoder compatibility gate (PASS, isolated experiment)
- [docs/PHASE5.2.2B-ALIGNMENT-BLENDING-VALIDATION.md](docs/PHASE5.2.2B-ALIGNMENT-BLENDING-VALIDATION.md) — Phase 5.2.2B experimental alignment/blending/multi-face validation (isolated; no Android implementation)
- [docs/PHASE5.2.3-PRODUCTION-READINESS.md](docs/PHASE5.2.3-PRODUCTION-READINESS.md) — Phase 5.2.3 production-readiness audit and R1–R8 technical decision gate (research/documentation only)
- [docs/PHASE5.2.4-ARM64-DEVICE-BENCHMARK.md](docs/PHASE5.2.4-ARM64-DEVICE-BENCHMARK.md) — Phase 5.2.4 physical POCO ARM64 GHOST/SCRFD benchmark and feasibility (isolated harness; CONDITIONAL GO)
- [docs/PHASE5.2.5-INSTALLED-ANDROID-RUNTIME-VALIDATION.md](docs/PHASE5.2.5-INSTALLED-ANDROID-RUNTIME-VALIDATION.md) — Phase 5.2.5 installed experimental Android runtime validation on physical POCO (real APK, extraction, offline GHOST/SCRFD; CONDITIONAL GO)
- [docs/PHASE5.2.6-FINAL-ARCHITECTURE-DECISIONS.md](docs/PHASE5.2.6-FINAL-ARCHITECTURE-DECISIONS.md) — Phase 5.2.6 final private-use architecture, R1–R8 decision matrix, private bundle/HTTP plan, budgets and Phase 5.3 entry criteria (audit/design only)
- [docs/PHASE5.3-LOCAL-ANDROID-PIPELINE.md](docs/PHASE5.3-LOCAL-ANDROID-PIPELINE.md) — Phase 5.3 local Android pipeline implementation, private bundle/UI integration and JVM/emulator validation (physical POCO blocked; official effects disabled pending resources)
- [docs/PHASE5.3.1-CHARLIE-KIRK-BETA-PREPARATION.md](docs/PHASE5.3.1-CHARLIE-KIRK-BETA-PREPARATION.md) — Phase 5.3.1 first private Charlie Kirk beta preparation: sources/embeddings, private bundles, visual QA, emulator validation, APK metadata, HTTP deferral and limitations (physical POCO blocked/not performed)
- [docs/PHASE5.3.2-FULL-MODEL-BETA-VALIDATION.md](docs/PHASE5.3.2-FULL-MODEL-BETA-VALIDATION.md) — Phase 5.3.2 full-model Charlie Kirk beta validation on KVM-accelerated emulator: KVM diagnosis, single/7-face/strong-profile/cancel/error/export/offline/stability tests, actual Android JPEG visual QA, performance/PSS and limitations (physical POCO not performed)
- [docs/PHASE5.3.3-LEGACY-BACKEND-REMOVAL.md](docs/PHASE5.3.3-LEGACY-BACKEND-REMOVAL.md) — Phase 5.3.3 legacy HTTP/backend removal, manifest/dependency audit, fully local offline hardening, full-model regression and new private beta APK metadata (physical POCO not performed)
- [docs/PHASE5.4-EFFECT-EXPANSION.md](docs/PHASE5.4-EFFECT-EXPANSION.md) — Phase 5.4 13-effect inventory/readiness classification, Beast/MrBeast embedding generation/provenance, Kirk+Beast bundle and APK, full-model validation and actual Android visual QA (physical POCO not measured by agent; user-reported earlier beta validation recorded separately)
- [docs/PHASE5.5-COMPLETE-EFFECT-EXPANSION.md](docs/PHASE5.5-COMPLETE-EFFECT-EXPANSION.md) — Phase 5.5 all-13-effect expansion: all 27 portrait inspections/selections, 20 new embeddings, all-13 bundle/APK, per-effect emulator/processing/visual QA and limitations (no physical POCO measurement)
- [docs/PHASE2-REPORT.md](docs/PHASE2-REPORT.md) — Phase 2 HTTP layer (historical)
- [docs/PHASE1-REPORT.md](docs/PHASE1-REPORT.md) — Phase 1 foundation (historical)
- [docs/decisions/](docs/decisions/) — ADRs for the main choices
- [docs/PHASE0-REPORT.md](docs/PHASE0-REPORT.md) — original audit (historical)

## Offline processing and permissions

The app has no network permission, no network-security config, no HTTP client
or backend URL configuration. The unused Phase 2 legacy backend layer (OkHttp,
`ServerConfig`, upload/health repositories and remote UI copy) was removed in
Phase 5.3.3; `docs/backend-contract.md` is retained only as historical context
for the separate web project. Local processing uses the private bundle staged
from outside Git; the local preparer always outputs a stripped, sized JPEG
≤ 10 MiB. No network access is needed or requested.

## Credits and asset rights

- Typeface: [Bricolage Grotesque](https://github.com/google/fonts/tree/main/ofl/bricolagegrotesque)
  by Mathieu Triay, SIL Open Font License 1.1. The license ships at
  `app/src/main/assets/licenses/OFL-BricolageGrotesque.txt`.
- Framework: Kotlin, Jetpack Compose, AndroidX and Material 3 (Apache 2.0).
- Test-only JSON parser: kotlinx.serialization JSON (Apache 2.0) for the
  alignment-golden JVM fixture; no production HTTP/JSON stack is included.
  AndroidX ExifInterface (Apache 2.0).
- ONNX Runtime Android 1.28.0 (MIT, Microsoft Corporation) for the isolated
  Phase 5.1 PoC; no model weights are redistributed. See [NOTICE.md](NOTICE.md).
- Test fixtures are generated for this project: synthetic images, a tiny
  self-generated HEIC container, and synthetic EXIF data. No personal photos,
  third-party portraits, source-face photos, model weights or audio are bundled.
- Effect tile artwork is original typographic/geometric artwork created for this
  project.
- The original Kirkify web project is MIT licensed, © 2025 Dylan Oonk. This repo
  reuses only the effect identifiers and product vocabulary, not its image assets.

Kirkify is an unofficial fan project. Effect labels name public figures for
identification only and do not imply endorsement.
