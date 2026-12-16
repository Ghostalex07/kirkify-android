# Kirkify for Android

Kirkify for Android is a native Android app built with Kotlin, Jetpack Compose
and Material 3. It presents 13 original effects in a warm dark studio interface
and is architected for integration with an independent Kirkify backend: remote
processing is planned, and the project is being delivered in phases.

**Status: Phase 5.2.6 — final architecture and private-use decisions documented
(audit/design only); no Android face pipeline implemented and Phase 5.3 not
started.** The user-facing app behaviour remains the Phase 3 local photo flow
(below). Phases 4/4.1/4.2 and 5.2.1 were research/documentation only; Phase
5.2.2A validated the original GHOST ArcFace encoder compatibility gate; Phase
5.2.2B experimentally validated alignment/blending/multi-face on authorized
public-domain assets; Phase 5.2.3 completed the production-readiness audit;
Phase 5.2.4 ran real GHOST/SCRFD on the physical POCO F7 Pro via an isolated
`app_process` harness; Phase 5.2.5 installed a separate minimal diagnostic APK
and validated real AssetManager extraction/SHA-256/atomic storage/reuse/
corruption repair plus offline GHOST/SCRFD inference with ONNX Runtime Android
1.28.0 CPU (GHOST warmed median ~443–467 ms/face; SCRFD 640 ~295–343 ms; peak
installed PSS ~845 MiB / VmHWM ~947 MiB; diagnostic app/data removed after
validation). Phase 5.2.6 consolidates the R4 nine-component pure-Kotlin local
architecture, R5 private offline bundle/APK mechanism, R6 POCO reference-only
compatibility policy, R7 HTTP-removal plan and R8 shared 13-EffectSpec
embedding strategy, and records R1 detector (SCRFD conditional, owner licence
decision required; MediaPipe backup; YuNet not approved), R2 quality/reject
thresholds (A+E_lum; thresholds pending calibration), R3/R8 27-portrait rights
(0 VERIFIED / 1 PARTIAL / 26 UNVERIFIED; owner decision required) and R6
minimum-device status as owner/validation blockers. Full pipeline, production
Compose baseline, other devices and long unplugged soak remain unmeasured; no
production code, weights, photos or embeddings changed. Phase 5.1 added
isolated ONNX Runtime Android 1.28.0 and owner-provided GHOST 1-block
integrity/load/metadata/inference code and tests under `core/inference`; Phase
5.1.1 acquired the private `ghost_1_256.onnx` outside Git and verified real
metadata/CPU inference on the API 36 x86_64 emulator (synthetic tensors only;
no face-swap pipeline). Nothing is wired into the UI or pipeline; **no
weights, photos or embeddings are bundled in the public repository or CI**
and the model remains private at
`~/models/kirkify/ghost/ghost_1_256.onnx`.

Phase 1 delivered the effect catalog, selection, navigation, About/Privacy
screen, theming and build pipeline. Phase 2 added the HTTP layer ready for an
independent backend. Phase 3 adds the complete local photo flow: system photo
picker, system camera capture, orientation-corrected decoding, HEIC/HEIF
conversion where the platform supports it, bounded downscaling, strict 10 MiB
JPEG preparation, a real preview and "choose another photo". **Nothing is
uploaded in this phase** — there is no `POST /api/upload` call, no progress, no
result. The upload/process control is visibly a Phase 4 placeholder and does
nothing.

## What works today

- All 13 official effects (`kirk`, `beast`, `tamames`, `speed`, `willyrex`,
  `netanyahu`, `vegeta777`, `vinicius`, `yamal`, `rosalia`, `elonmusk`,
  `rubius`, `listo`) in a visual contact sheet, with clear selection and
  accessible radio semantics.
- Home/Casting and About/Privacy with Navigation Compose, back handling and the
  honest "not configured" backend status.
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
- Typical photo flow states: initial, picker/camera awaiting, cancelled,
  selection error, preparing, preview, preparation error. An older preparation
  can never overwrite a newer selection.
- Custom Material 3 theme, Bricolage Grotesque typography, adaptive + monochrome
  launcher icon, Android 12+ splash, edge-to-edge layout.
- 134 JVM tests including photo pipeline, EXIF, HEIC fixture, compression limit,
  cancellation, temp cleanup, MockWebServer HTTP tests, ViewModel concurrency,
  Robolectric Compose UI tests and navigation; 5 device tests run on an API 36
  emulator; lint clean; debug and unsigned release builds pass locally.

## Phase 5.1 local inference PoC (not wired into UI)

- **ONNX Runtime Android 1.28.0** (MIT) added; intentionally pinned instead of
  1.32 because 1.29+ AARs add network permissions/provider and default-on
  telemetry. Merged manifests have no ONNX permissions/provider; no telemetry
  code is present. Existing Phase 2 `INTERNET`/HTTP layer remains unchanged.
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

Real face-swap pipeline (YuNet/detection/alignment/blending/multi-face/13
effects/result), upload progress, HTTP removal, result download, before/after
compare, save/share, history, caching of results, accounts and analytics. See
`docs/PHASE3-REPORT.md` and `docs/PHASE5.1-ONNX-GHOST-POC.md` for boundaries.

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
Full instructions, backend configuration and signing notes live in
[docs/building.md](docs/building.md).

## Documentation

- [docs/architecture.md](docs/architecture.md) — structure, HTTP layer, photo pipeline, state model, seams
- [docs/backend-contract.md](docs/backend-contract.md) — verified backend contract vs proposals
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
- [docs/PHASE2-REPORT.md](docs/PHASE2-REPORT.md) — Phase 2 HTTP layer (historical)
- [docs/PHASE1-REPORT.md](docs/PHASE1-REPORT.md) — Phase 1 foundation (historical)
- [docs/decisions/](docs/decisions/) — ADRs for the main choices
- [docs/PHASE0-REPORT.md](docs/PHASE0-REPORT.md) — original audit (historical)

## Backend

Processing is planned to run remotely on an independent HTTPS backend. This
repository contains no hosting-provider configuration, no deployment tokens and
**no Fly.io dependency, URL or tooling**. Release builds deliberately ship with
an empty base URL, which the typed `ServerConfig` reports as unconfigured until
an independent backend is supplied at build time with
`-PkirkifyServerUrl=https://...`. The app cannot send photos while unconfigured.

The Phase 2 HTTP layer and `docs/backend-contract.md` remain in place as seams;
Phase 3 does not call them. The backend accepts JPEG/PNG/WebP (not HEIC), which
is why the local preparer always outputs a stripped, sized JPEG ≤ 10 MiB.

## Credits and asset rights

- Typeface: [Bricolage Grotesque](https://github.com/google/fonts/tree/main/ofl/bricolagegrotesque)
  by Mathieu Triay, SIL Open Font License 1.1. The license ships at
  `app/src/main/assets/licenses/OFL-BricolageGrotesque.txt`.
- Framework: Kotlin, Jetpack Compose, AndroidX and Material 3 (Apache 2.0).
- HTTP/JSON: OkHttp and Okio (Apache 2.0), kotlinx.serialization (Apache 2.0);
  MockWebServer is test-only (Apache 2.0). AndroidX ExifInterface (Apache 2.0).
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
