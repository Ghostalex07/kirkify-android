# Phase 5.3 — Local Android Pipeline Implementation

**Date:** 2026-12-16
**Phase:** 5.3 — authorized implementation of the local offline Android face pipeline, isolated private-bundle integration and UI flow. **Stopped at the end of Phase 5.3; no Phase 5.4, no APK publication, no licence resolution, no original web changes.**

**Initial state verified:** Android repo `~/proyectos/kirkify-android` clean at `acd5e6a0acc8b7b7cbf9404b9f282547bc17457f` (`Define final private-use Android architecture`); original web repo `~/proyectos/kirkify.me-main` clean/read-only at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`; private GHOST `~/models/kirkify/ghost/ghost_1_256.onnx` 514,902,950 B SHA-256 `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`; private SCRFD existing in `~/models/kirkify/experiments/phase5.2.4/assets_src/models/scrfd_10g_bnkps.onnx` 16,923,827 B SHA-256 `5838f7fe053675b1c7a08b633df49e7af5495cee0493c7dcf6697200b85b5b91`; private ArcFace encoder 261,223,796 B SHA-256 `a566a62357f0c55b679d9ff2f022a294486568be0c00665d39029d0e46a8109b` untouched. No new weights downloaded. **[V]**

**Authorization position recorded:** owner authorized SCRFD 10G bnkps as private-prototype detector and accepts the documented weight/dataset licence uncertainty; this is not legal clearance, does not authorize public/commercial redistribution or publishing models/photos/embeddings. GHOST remains a candidate under its documented private-use caveats. The app remains offline; no servers/hosting/external services/telemetry/runtime downloads added. HTTP removal is deferred to a later dedicated cleanup. **[V]/[P]**

---

## A. General result

**Implemented the real local Android face pipeline end-to-end in the app architecture and validated it with real ONNX models on the available local Android emulator (API 36, x86_64) using a private test-only bundle and authorized public-domain test images. Physical POCO F7 Pro validation is BLOCKED because no physical device was connected via ADB during this session.**

- Implemented contracts/components from Phase 5.2.6: `LocalInferenceRuntime`, `ModelRepository`, `FaceDetectionEngine`, `FaceAlignmentEngine`, `FaceSwapEngine`, `FaceBlendEngine`, `EffectRepository`, `LocalPhotoProcessor`, `ResultStore`, plus `AndroidLocalImageCodec`, `AndroidResultExporter` and UI/ViewModel integration. No new dependencies (no Hilt/Room/WorkManager/OpenCV); ORT Android 1.28.0 CPU only. **[V]**
- **Real SCRFD 10G bnkps** loaded from app-private extracted storage and ran on the emulator with exact expected detection counts and scores for all 14 test image/resolution cases (no face, frontal, 7-face group, profile resolution sensitivity 320/480/640/960, small/tiny face, border crop, mask/hand occlusion derived cases, rotated face, two-face group). Scores matched Phase 5.2.2B host reference to 3 decimals. **[V] emulator**
- **Real alignment** matched the Phase 5.2.2B template/geometry golden data (6 cases, matrix tolerance <5e-3 / c/f <0.05), and emulator detection→alignment gave expected template indices (jemison frontal 2, bigfoot profile 4, rot+45 2) with eye distances consistent with host reference. **[V] JVM + emulator**
- **Real GHOST** ran from the single persistent CPU session with raw 512-d source embedding and 256×256 target, output0 only; full pipeline produced real result JPEGs on the emulator for authorized public-domain test photos using the clearly labeled `test_only_fixture` (not one of the 13 official effects). Emulator totals: one-face authorized `williams_target.jpg` full pipeline ≈**3.34–3.48 s**, 7-face `sts47_crew.jpg` ≈**5.39–5.58 s** (includes SCRFD/alignment/GHOST/blend/save; emulator only, not POCO). **[V] emulator**
- **Pure Kotlin blending/reconstruction** implemented ROI-only mask + erode/border fade/Gaussian feather + optional LAB luminance correction + inverse warp + alpha composite; JVM tests proved **0 pixels changed outside the mask** and no output outside ROI; emulator full pipeline passed. **[V]**
- **Private bundle mechanism** implemented in Gradle (external private dir validated by manifest/hash/size, staged only into ignored build dir) and runtime (manifest hash, streaming SHA extraction, reuse, corruption repair, free-space preflight, typed errors); default/CI builds clean stale private staging and contain no private assets. **[V]**
- **EffectRepository** supports 13 official `EffectSpec` entries (all deliberately `pending_resources`/disabled because the 27 portraits remain unverified) plus an isolated `test_only_fixture` when present in a private bundle; no final 27 embeddings generated. UI keeps official effects represented but disabled; test fixture is explicitly marked "TEST-ONLY FIXTURE · NOT AN OFFICIAL EFFECT". **[V]**
- **Tests:** **218 JVM tests, 0 failures**; **15 connected instrumented tests on emulator, 0 failures, 1 skipped** (existing synthetic GHOST test skipped because old `GHOST_MODEL_BUNDLED=false`; private-bundle pipeline/UI tests all passed) while emulator airplane mode was on (`Active default network: none`). Lint: 0 errors (remaining warnings non-blocking); debug/release default builds pass and contain no private assets. **[V]**
- **Physical POCO:** `adb devices -l` showed no physical device during the session (only the locally started emulator `appium_api36`); therefore **physical POCO full-pipeline end-to-end validation was not performed and is BLOCKED**, and no POCO performance/memory/thermal claims are made for Phase 5.3. Prior Phase 5.2.4/5.2.5 POCO measurements remain prior-phase evidence only. **[P]/[B]**

---

## B. Initial repository state

| Item | Verified state |
|---|---|
| Android repo | `~/proyectos/kirkify-android`, branch `main`, clean at `acd5e6a0acc8b7b7cbf9404b9f282547bc17457f` before Phase 5.3 edits. **[V]** |
| Original web repo | `~/proyectos/kirkify.me-main` clean/read-only at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`; untouched. **[V]** |
| Private models | GHOST `ghost_1_256.onnx` size/SHA verified; SCRFD `scrfd_10g_bnkps.onnx` size/SHA verified; ArcFace unchanged; no downloads. **[V]** |
| Applied instructions | Project/root rules and `docs/PHASE5.2.6-FINAL-ARCHITECTURE-DECISIONS.md` + prior reports read; no separate Android-repo `AGENTS.md` found; web `AGENTS.md` read-only. **[V]** |
| Device availability | Physical POCO serial `a3105617` was **not** connected via `adb devices -l` at any phase check (`List of devices attached` empty); emulator `appium_api36` (API 36, x86_64) was started locally for instrumented validation and stopped afterwards. **[V]** |
| Private test bundle (outside Git) | `~/models/kirkify/phase5.3-private-bundle/` mode 700, manifest SHA-256 `bc42684a22cfec25307843bc93ccf89627a77ce8c4c65f99b0118ee6e37e4abf`: hard-linked GHOST/SCRFD, 13 pending official effects + `test_only_fixture` using Phase 5.2.4 authorized NASA `jemison_a` embedding SHA `d74f57435bf68c038dd81c30310a69a1503abc26238d58bc0f0d07291e024f0d` (test-only label), and authorized public-domain/derived test images. No private resources copied into repo. **[V]** |

---

## C. Components implemented

| Component | Implementation | Status |
|---|---|---|
| **LocalInferenceRuntime** | `core/inference/LocalInferenceRuntime.kt`: process-wide `OrtEnvironment`; lazy single GHOST CPU session + SCRFD session; duplicate-load protection via `Mutex`; serialized inference; GHOST `session.run(inputs, setOf("0"))`; SCRFD all 9 outputs copied/validated; direct ByteBuffer tensors; result/tensor close in `finally`; OOM/OrtException typed mapping; `SessionClosed`; explicit idempotent `close()`; no session reload per face. | Implemented; emulator real GHOST/SCRFD passed. JVM fake-level runtime errors covered; ORT native only instrumented (emulator). |
| **ModelRepository** | `core/inference/PrivateBundleRepository.kt` (`PrivateBundleModelRepository`): parses/validates `private-bundle/bundle-manifest.json`; BuildConfig manifest SHA/version checks; required entry kinds (`ghost_model`, `detector_model`, optional paired `effect_manifest`/`effect_embeddings`); path traversal guards; free-space margin (64 MiB); streaming manifest/asset size + SHA-256; model extraction to `filesDir/models` with same-dir temp + fsync + atomic move; verified reuse without opening model asset; corrupt same-size repair; stale temp cleanup; typed errors. | Implemented; JVM manifest/extraction/reuse/corruption/space tests + emulator real extraction/reuse via instrumented tests passed. |
| **FaceDetectionEngine (SCRFD)** | `core/inference/ScrfdModel.kt` + `core/inference/FaceEngines.kt` (`ScrfdFaceDetectionEngine`): exact SCRFD 0.2.1 preprocessing (640 input, aspect-fit top-left pad, RGB `(px-127.5)/128`, zero padding), ORT input `input.1 [1,3,?,?]`, 9 outputs (`448/471/494` scores, `451/474/497` boxes, `454/477/500` 5-kpts; anchors 2 per grid cell), bbox/kps decode/div `detScale`, score 0.6 threshold, NMS IoU 0.4, deterministic sort score desc → y → x, cap 10, 5 landmarks in prepared coordinates. | Implemented; JVM math/preprocess/NMS tests + emulator real counts/scores across 14 cases passed. |
| **FaceAlignmentEngine** | `core/face/FaceGeometry.kt` + `InsightFaceAlignmentEngine.kt`: exact InsightFace 0.2.1 five 224 templates (`src1..src5` ×2), closed-form similarity least-squares fit, lowest total landmark error template selection, bilinear 224 crop with border 0 (source via inverse M), 256 target RGB resize, inverse affine, mapped landmarks/bbox, inside-image/black-border fraction, eye distance/yaw proxy/alignment error, degenerate guards; no wrong mirror. | Implemented; JVM golden 6-case matrices/poses + emulator detection→alignment pose/geometry passed. |
| **FaceSwapEngine (GHOST)** | `core/inference/FaceEngines.kt` (`GhostFaceSwapEngine`): target `[1,3,256,256]` RGB normalized `(c/255-0.5)/0.5` NCHW; source raw 512-d; persistent session; selective output0; output shape/finiteness validation; denormalize `(y*0.5+0.5)*255`; release result/tensors in `finally`; no outputs 1–8 materialized. | Implemented; emulator real GHOST full pipeline + multi-face passed. |
| **FaceBlendEngine** | `core/face/FaceMaskBuilder.kt`, `RgbLab.kt`, `LandmarkFaceBlendEngine.kt`: landmark 9-point bbox contour + 5 mapped landmarks convex hull, truncation to integer coords, 5×5 erode, 10-px border fade, separable Gaussian sigma 5; optional luminance-only LAB mean/std correction over mask >0.5; 256→224 bilinear resize; ROI inverse warp with `BORDER_REPLICATE` face + constant-0 mask; alpha composite with rounding/clipping only where alpha>0; reports changed pixels/box/mask coverage. | Implemented; JVM tests prove 0 changed pixels outside mask, ROI-only changes, luminance correction inside mask only, LAB roundtrip; emulator full pipeline passed. |
| **EffectRepository** | `data/processing/PrivateEffectRepository.kt`: manifest schema 1, version, 512 float32-le embeddings, exact 13 official IDs (order/names from `EffectCatalog`), availability `pending_resources`/`disabled`/`available_private`/`available_test_only`; optional single test-only entry (`test_*`, `isTestOnly=true`, cannot be official or `available_private`); embedding range/finite/SHA checks; provenance required for available; uniform RNG source selection in processor; disabled -> `EffectUnavailable`. | Implemented; JVM manifest/availability/corruption/invalid cases + emulator real bundle/UI test passed. |
| **LocalPhotoProcessor** | `core/processing/DefaultLocalPhotoProcessor.kt`: validate model/effect resources, select one source embedding uniformly once/job, decode prepared JPEG, detect/sort/cap 10, per-face align/quality (strong Profile template 0/4 reject; calibration-gated nullable numeric guards)/swap/blend sequentially, per-face error skip and continue, all-fail -> `NoUsableFace`/`NoFacesDetected`, real progress stages, cancellation checks, OOM handling, codec JPEG encode, ResultStore save. | Implemented; JVM mock-engine tests for happy/multi-face/group skip/per-face failures/all-reject/no-face/cancel/OOM/fatal errors; emulator real full pipeline/multi-face/strong-profile reject passed. |
| **ResultStore / exporter / codec** | `data/processing/AndroidResultStore.kt`: app-private `filesDir/results/result-<uuid>.jpg` + `.json` metadata, temp+fsync+atomic move, delete/cleanup; `AndroidResultExporter.kt`: API 29+ MediaStore `Pictures/Kirkify` without permission, <29 app-specific external Pictures; `AndroidLocalImageCodec.kt`: Bitmap decode prepared JPEG to `ArgbImage`, JPEG encode quality 90; OOM typed. | Implemented; JVM store tests + emulator full pipeline save/exporter passed (emulator wrote `Pictures/Kirkify/...`). |
| **Android UI/ViewModel** | `CastingViewModel.kt`, `CastingScreen.kt`, `KirkifyApp.kt`, `AppContainer.kt`, `ProcessingState.kt`, strings: UI loads effects; official 13 disabled/pending unless valid `available_private` resources; separate test-only fixture card/badge; Preview process button only for available option; real stage progress card + cancel; typed local errors with human messages; result card preview/counts/warnings/test-only badge/save button/save status; existing photo picker/camera/prepare/retry flows kept; legacy HTTP/repositories untouched. | Implemented; JVM ViewModel/Compose UI tests + emulator real private-build UI test passed. |
| **Private bundle Gradle staging** | `app/build.gradle.kts`: `-PkirkifyPrivateBundleDir`/`KIRKIFY_PRIVATE_BUNDLE_DIR`; validates manifest schema/version/files/size/SHA/undeclared files; stages into ignored `build/generated/privateBundleAssets/private-bundle`; BuildConfig `PRIVATE_BUNDLE_BUNDLED/VERSION/MANIFEST_SHA256`; default/CI tasks delete stale private staging; existing `kirkifyGhostModelPath` kept. | Implemented; private local build succeeded; default clean build verified no private assets and `PRIVATE_BUNDLE_BUNDLED=false`. |

---

## D. SCRFD — implementation and real-model verification

**Model contract verified from existing ONNX/ORT metadata:** input `input.1` FLOAT dynamic `[1,3,?,?]`; outputs `448/471/494` score maps `[N,1]`, `451/474/497` bbox `[N,4]`, `454/477/500` keypoints `[N,10]` at strides 8/16/32 with 2 anchors/grid cell; provider CPU; no model modification/quantization. **[V]**

**Implementation details:**
- Preprocessing matches SCRFD 0.2.1: `imRatio=h/w`; portrait crops height to input size, landscape crops width; aspect-fit top-left; `detScale=newHeight/originalHeight`; bilinear source sampling; zero padding value `(0-127.5)/128`; channel order RGB `(px-127.5)/128` (matching `cv2.dnn.blobFromImage(..., swapRB=True)` from BGR source).
- Decode matches `insightface==0.2.1` `scrfd.py`: anchor center `(c*stride, r*stride)` with `loc=i/2`; bbox `cx ± bbox*stride`; keypoints `cx + kps[2k]*stride`, `cy + kps[2k+1]*stride`; divide all by `detScale`; threshold `>=0.6`; Python-style NMS IoU 0.4 with `+1` area conventions; deterministic sort by score desc, bbox top y, left x; cap 10; no face returns empty list.
- Tests (`ScrfdMathTest` JVM): decode box/landmarks/detScale, threshold, NMS overlap removal, non-overlap retention, deterministic order/cap 10, empty list, shape-mismatch typed `DetectorFailed`, aspect-fit padding/channel normalization; plus instrumented real model below.

**Real model instrumented results on emulator (API 36 x86_64, offline airplane mode, private bundle):**

| Asset | Input | Expected host count | Actual count | Scores (actual) |
|---|---:|---:|---:|---|
| `aldrin_b.jpg` | 640 | 0 | 0 | [] |
| `jemison_a.jpg` | 640 | 1 | 1 | 0.815 |
| `sts47_crew.jpg` | 640 | 7 | 7 | 0.906, 0.887, 0.885, 0.867, 0.859, 0.841, 0.819 |
| `bigfoot_profile.jpg` | 320 | 0 | 0 | [] |
| `bigfoot_profile.jpg` | 480 | 1 | 1 | 0.723 |
| `bigfoot_profile.jpg` | 640 | 1 | 1 | 0.750 |
| `bigfoot_profile.jpg` | 960 | 0 | 0 | [] |
| `jemison_small.jpg` | 640 | 1 | 1 | 0.907 |
| `jemison_tiny.jpg` | 640 | 1 | 1 | 0.776 |
| `jemison_border_left.jpg` | 640 | 1 | 1 | 0.816 |
| `williams_mask_occlusion.jpg` | 640 | 1 | 1 | 0.680 |
| `williams_hand_occlusion.jpg` | 640 | 1 | 1 | 0.825 |
| `williams_rot_p45.jpg` | 640 | 1 | 1 | 0.892 |
| `two_faces_authorized.jpg` | 640 | 2 | 2 | 0.902, 0.888 |

All 14 cases matched expected counts; scores match Phase 5.2.2B host reference (rounded to 3 decimals). Emulator detection timing after first load ~0.5–0.7 s at 640, ~0.13 s at 320, ~1.2 s at 960 (first case included model/session/first-run overhead 2.3 s); emulator-only, not phone timing. **[V] emulator**

---

## E. Alignment — implementation and golden verification

- Implemented exact five InsightFace 0.2.1 templates at 224 (`src*2`), similarity least-squares solver (closed-form complex least squares; equivalent to `skimage.transform.SimilarityTransform.estimate`; maximum matrix difference vs 62-face Phase 5.2.2B host data was ~4.5e-4 on double vs float32 inputs, 0 pose mismatches), lowest total landmark distance template selection, bilinear 224×224 crop border 0, 256×256 target RGB, inverse affine, mapped bbox/landmarks, eye distance/yaw proxy/coverage diagnostics, degenerate guards. Source landmarks use direct SCRFD eye/eye/nose/mouth/mouth order with no mirroring/reordering.
- **Golden geometry fixture** (`app/src/test/resources/fixtures/alignment_golden.json`): 6 Phase 5.2.2B authorized-image landmark/matrix cases (no images/embeddings committed; numeric geometry only): `jemison_a`, `bigfoot_profile`, `bigfoot_mirrored`, `bearded_man_cc0`, `powell_profile`, `williams_rot_p45`. JVM test verifies template index and M a/b/c/d/e/f within tolerance, inverse round-trip, 224/256 crop byte sizes, no mirror (mapped left eye x < right eye x), degenerate landmarks typed `AlignmentFailed`, inverse null for degenerate matrix.
- **Emulator real detection→alignment logs:**
  - `jemison_a.jpg`: template **2**, alignment error 27.79, eye distance **74.26 px**, inside fraction 1.0 (host Phase 5.2.2B: pose 2, eye 74.4, error 28.65).
  - `bigfoot_profile.jpg`: template **4**, error 19.16, eye 13.92, inside 1.0 (host: pose 4, eye 14.0, error 19.35).
  - `williams_rot_p45.jpg`: template **2**, error 20.49, eye 72.31 (host: pose 2, eye 72.3).
- Strong profile `bigfoot_profile` is rejected by the default quality policy (template 4) as `NoUsableFace(["STRONG_PROFILE"])`; no result saved. Numeric eye-distance/crop thresholds remain `null` by default (calibration-gated per Phase 5.2.6 R2); a configurable `QualityPolicy` supports calibration tests. **[V] JVM + emulator**

---

## F. GHOST inference — implementation and real verification

- Exact validated contract: target `[1,3,256,256]` float32 RGB normalized `(c/255-0.5)/0.5` NCHW, source `[1,512]` raw float32 from validated original ArcFace preprocessing (no L2), output0 `[1,3,256,256]` only (`session.run(inputs, setOf("0"))`), denormalize `(y*0.5+0.5)*255` clipped to bytes. I/O validated before/after; result/tensors closed in `finally`; no outputs 1–8 retained.
- `LocalInferenceRuntime` keeps one persistent GHOST session per runtime/process; no per-face reload; `Mutex` serializes runs; `close()` explicit/idempotent; closed runtime returns `SessionClosed`.
- Real emulator evidence: full pipeline ran GHOST on `williams_target.jpg` with real 512-d test fixture embedding and real aligned target; output result JPEG generated, decoded dimensions matched prepared photo, stages included detection/swapping/blending/saving; multi-face `sts47_crew` ran 7 GHOST inferences sequentially on one runtime/session (`detected=7, swapped=7, rejected=0`). No NaN/Inf; no crash/OOM. Emulator PSS observed ~244–247 MB before pipeline and ~966–967 MB after (`Debug.getPss`, emulator; not POCO). **[V] emulator**
- Not measured: POCO real GHOST latency/memory in Phase 5.3 (physical device unavailable); prior Phase 5.2.4/5.2.5 POCO numbers are not Phase 5.3 full-pipeline results.

---

## G. Blending / reconstruction — implementation and tests

- Pure Kotlin `LandmarkFaceBlendEngine` + `FaceMaskBuilder` + `RgbLab`:
  - landmark mask: transformed bbox contour 9 points + 5 mapped landmarks convex hull, truncated integer polygon fill, 5×5 erode, 10 px border fade, separable Gaussian sigma 5 (radius 15), alpha normalized 0..1;
  - optional/default `E_lum`: CIE LAB conversion (D65 sRGB), luminance-only mean/std match on mask >0.5 (clamped), convert back; no chroma transfer; fallback works with `luminanceCorrection=false`;
  - reconstruction: generated 256→224 bilinear resize, output pixel → crop via forward M (ROI only), face bilinear `BORDER_REPLICATE`, mask bilinear constant 0, `out = round(target*(1-a) + face*a)` clipped, only for alpha >1e-6; no seamlessClone; no full-size float arrays; one mutable ARGB pixel buffer;
  - reports changed pixels/box/mask coverage; rejects degenerate geometry before writing.
- JVM tests verify: mask border fade zeros, interior coverage, soft feather; blend changes only pixels where warped mask alpha >0 and leaves **0** changed pixels outside mask; luminance correction also yields **0** outside-mask differences; degenerate blend rejected; LAB roundtrip tolerance ≤2/channel. Emulator full pipeline passed and saved real JPEGs. **[V]**
- Limitation: emulator full-pipeline result images were not manually visually reviewed in this phase; visual quality relies on Phase 5.2.2B host visual evidence plus structural/leak tests. Owner visual review on device remains pending.

---

## H. Android integration (UI / ViewModel / saved output)

- **Photo flow retained:** existing gallery system picker, system camera capture, `AndroidPhotoPreparer` (EXIF/HEIC/2560 px/10 MiB/temp cleanup), preview; no new permissions.
- **Effects UI:** 13 official effects remain all represented in catalog order; when no valid private resources exist they render disabled/pending (non-selectable, semantics disabled, "PENDING" tile, selected card "PENDING RESOURCES" + reason). A separate `test_only_fixture` card appears only when the private bundle manifest contains it, with persistent "TEST-ONLY FIXTURE · NOT AN OFFICIAL EFFECT" badge/label; never part of `EffectCatalog.all` (13). If no available effect exists, Preview shows disabled process panel explaining no verified resources; opening the app never crashes from missing model/effect resources.
- **Processing UI:** selected available effect enables "Process with X"/"Process test fixture (validation only)"; real progress card shows exact stages (`LoadingAssets`, `Detecting`, `SwappingFace(i,n)`, `BlendingFace(i,n)`, `Saving`), with Cancel button; cancellation returns to Preview and late result cleanup; typed local errors map to human-readable messages (model not configured, integrity, storage, effect unavailable, no faces, no usable face, detector/alignment/inference failure, OOM, etc.).
- **Result UI:** result card previews real output JPEG (bounded decode), width×height/effect id, counts detected/swapped/rejected, rejection reasons/warnings, test-only badge when applicable, review note, Save result button calling `ResultExporter` (API 29+ MediaStore `Pictures/Kirkify` without permission; API <29 app-specific external Pictures), save status/error; choose another photo discards temp result/prepared photo safely.
- **Container/UI wiring:** `AppContainer` exposes `effectRepository`, `localPhotoProcessor`, `resultStore`, `resultExporter`; `KirkifyApp` passes them to `CastingRoute`; `CastingViewModel` loads effect state, auto-selects an available fixture when no official effect is available, preserves all existing photo-selection/cancellation races, and cancels/deletes in-flight work safely. Legacy HTTP repositories/config/permission remain untouched in this phase as required; UI copy updated locally for current behavior while backend status block remains for later R7 removal.
- **Tests:** JVM ViewModel tests cover pending disabled effects, fixture auto-select, typed local errors/retry, cancellation + late-result cleanup, save success/failure, plus existing photo flow tests. Compose UI tests cover 13 official effects, pending disabled semantics, separate fixture badge/card, preview process button, real progress stage/cancel, result card/save status, local errors. Instrumented `LocalUiInstrumentedTest` on emulator real private build verified 13 official effect tiles disabled + test fixture card/badge visible + official-disabled hint. **[V]**

---

## I. Effect resources and manifest

- **No unverified portraits incorporated; no final 27 embeddings generated.** The 27 original JPEGs remain unverified (0 VERIFIED / 1 PARTIAL / 26 UNVERIFIED) per Phase 5.2.2B/5.2.3/5.2.6.
- **Private test bundle manifest** (outside Git) defines all 13 official `EffectSpec` entries with original IDs/order and `availability: pending_resources`, count 0, provenance "No authorized portrait/embedding resource included", plus one optional test-only entry:
  - `effectId: test_only_fixture`, `displayName: Test fixture (validation only)`, `availability: available_test_only`, `isTestOnly: true`, `embeddingStartIndex: 0`, `embeddingCount: 1`, provenance citing authorized public-domain NASA `jemison_a` test embedding from Phase 5.2.4, SHA-256 `d74f57435bf68c038dd81c30310a69a1503abc26238d58bc0f0d07291e024f0d`.
  - `effect_embeddings.bin`: 2,048 bytes = one 512-d float32 little-endian vector, copied privately from the authorized Phase 5.2.4 test input to the external bundle; no production/effect embedding; not in repo.
  - Authorized test images hard-linked into private external bundle under `test/`: `jemison_a`, `aldrin_b`, `williams_target`, `bigfoot_profile`, `sts47_crew`, `jemison_small`, `jemison_tiny`, `jemison_border_left`, `williams_mask_occlusion`, `williams_hand_occlusion`, `williams_rot_p45`, `two_faces_authorized` (public-domain NASA / derived from prior authorized public-domain images, documented in Phase 5.2.2A/B reports).
- `PrivateEffectRepository` validates schema/version/13 IDs/embedding dtype/range/finite/SHA/provenance; disabled/pending official effects return `EffectUnavailable`; no fallback effect; runtime/test fixture cannot masquerade as official (`isTestOnly`/`test_*`/availability invariants). Default/CI builds without bundle return 13 pending official effects, no fixture, clear message. **[V]**

---

## J. JVM unit tests

**Result: 25 test suites, 218 tests, 0 failures/errors, 0 skipped** (`./gradlew :app:testDebugUnitTest --rerun-tasks`). New/changed coverage includes:

- `ScrfdMathTest`: decode anchor/bbox/5 kpts/detScale; threshold; NMS; deterministic order; cap 10; empty; malformed shape -> `DetectorFailed`; aspect-fit/padding/channel normalization at 640 for landscape/portrait.
- `FaceGeometryAndBlendTest`: 6-case golden alignment template/matrix/inverse/no-mirror; crop/target sizes; degenerate alignment/inverse; mask fade/interior/feather; ROI-only blend with **0 outside-mask changed pixels**; luminance correction inside mask only; degenerate blend reject; LAB roundtrip tolerance.
- `DefaultLocalPhotoProcessorTest`: single-face happy path/progress; deterministic multi-face order + cap 10 + single embedding object across faces; strong profile per-face reject while others succeed; per-face inference failure skip; all-reject `NoUsableFace`; no-face; model not configured; unavailable effect; fatal session error; OOM mapping; cancellation propagation without save.
- `PrivateBundleRepositoryTest`: unbundled `ModelNotConfigured`; manifest SHA/size validation; extraction; verified reuse without model asset open; same-size corruption repair; corrupt source integrity failure/temp cleanup; unsafe path; missing model asset; insufficient storage; paired effect entries/model-only bundle.
- `PrivateEffectRepositoryTest`: 13 pending official effects + isolated fixture; fixture embeddings; official pending unavailable; unbundled/no-effect pending; available-private validation/provenance; invalid manifests (missing official, missing provenance, official test-only, unknown id, range bounds); non-finite embedding rejection.
- `AndroidResultStoreTest`: atomic JPEG + JSON metadata write/no temp; delete/cleanup; empty JPEG failure.
- `CastingViewModelTest` additions: pending disabled not selectable; fixture auto-select + real progress/completion; process blocked for unavailable effect with typed error; local error/retry; cancellation returns to preview & deletes late result; save success/failure state. Existing 134+ tests preserved/updated for new effect availability and UI copy.
- `CastingScreenTest` / `AboutScreenTest` updated and expanded for pending disabled tiles, separate test fixture card/badge, preview process button, local progress/cancel, result/save status, typed local error, local notice/copy.

JVM tests use fake engines/repositories for orchestrator/UI; real ONNX processing is validated separately by instrumented tests (below), not claimed from fakes.

---

## K. Instrumented tests

**Environment:** local AVD `appium_api36` (Google `sdk_gphone64_x86_64`, Android 16/API 36, x86_64, 4 GB RAM), airplane mode enabled (`settings airplane_mode_on=1`, `Active default network: none`), private debug build with `-PkirkifyPrivateBundleDir=~/models/kirkify/phase5.3-private-bundle`. Private APK not published/committed. **[V] emulator**

**Result: `TEST-appium_api36(AVD) - 16.xml`: 15 tests, 0 failures, 0 errors, 1 skipped.** Suites:
- `AppSmokeTest`: 2/2 passed.
- `GhostOnnxInstrumentedTest`: 3 passed, 1 skipped (old synthetic GHOST test skipped because `GHOST_MODEL_BUNDLED=false`; 3 runtime/offline/no-permission/missing-model tests passed).
- `PhotoPreparerInstrumentedTest`: 3/3 passed.
- `LocalUiInstrumentedTest`: 1/1 passed — real private build shows 13 official effects disabled and test-only fixture separately marked.
- `LocalPipelineInstrumentedTest`: **5/5 passed** — real SCRFD 14 cases (table in §D), real alignment poses/geometry (§E), real full pipeline on authorized `williams_target.jpg` + `test_only_fixture` (SCRFD→alignment→embedding→GHOST→inverse→blend→JPEG save→MediaStore export), real 7-face `sts47_crew.jpg` multi-face pipeline, real strong-profile rejection (`NoUsableFace(["STRONG_PROFILE"])`).

**Emulator pipeline measurements (not POCO):**
- 1-face `williams_target.jpg` full pipeline: **3,337 ms / 3,478 ms** across runs; stages `LoadingAssets,Detecting,SwappingFace(1,1),BlendingFace(1,1),Saving`; result JPEG **254,963 B**; `Debug.getPss()` before ~244–247 MB, after ~966–967 MB (emulator; includes ORT model/session/allocator; not phone memory); exporter saved `Pictures/Kirkify/kirkify-result-<uuid>.jpg`.
- 7-face `sts47_crew.jpg`: **5,390–5,584 ms** total; detected 7 / swapped 7 / rejected 0; one session reused sequentially.
- SCRFD emulator: first case 2,302 ms (includes extraction/session/first-run); later 640 cases ~0.5–0.7 s; 960 ~1.2 s; 320 ~0.13 s.
- **Physical POCO:** no physical device present (`adb devices -l` showed none); all physical device tests are **BLOCKED**, including required POCO end-to-end chain, POCO full-pipeline latency/memory, multi-face timing, thermal/battery, and manual device UI flow. No POCO results are claimed for Phase 5.3.

**Commands used/for POCO resume:**
```bash
# private build + emulator/device instrumented suite (device must be connected via ADB)
./gradlew :app:connectedDebugAndroidTest -PkirkifyPrivateBundleDir=~/models/kirkify/phase5.3-private-bundle
# default weight-free checks
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease
```

---

## L. POCO physical-device results

**Status: BLOCKED — no physical POCO F7 Pro connected during Phase 5.3.** `adb devices -l` reported no devices before/after the implementation work; a local emulator was started solely for emulator validation and stopped later. No physical POCO measurements were taken in this phase. Prior Phase 5.2.4/5.2.5 POCO data remain reference only:
- 5.2.4 harness: GHOST median 414.70 ms / p95 418.70 ms / peak PSS ~814 MiB; SCRFD 640 295–296 ms.
- 5.2.5 installed diagnostic APK: GHOST median 443–467 ms / p95 465–470 ms / peak PSS ~845 MiB / VmHWM ~942–947 MiB; 286 runs no crash; SCRFD 640 295–343 ms.

Those are NOT Phase 5.3 full-pipeline results. When the POCO is reconnected, run the same instrumented private-bundle tests (SCRFD counts/resolutions, alignment, 1-face and 7-face full pipeline, strong profile rejection, exporter, UI) and record device PSS/temperature/latency; do not publish the private APK.

---

## M. Performance and memory

- **Implemented measures:** single persistent GHOST session; single persistent SCRFD session; `Mutex` serialized inference; no per-face session reload; target/source direct ByteBuffers; selective output0 only; result/tensors closed in `finally`; sequential faces; per-face buffers released for GC; ROI-only inverse warp/composite; one mutable ARGB pixel buffer + no full-size float arrays; max 10 faces; prepared image bound ≤2560 px / ≤10 MiB from existing PhotoPreparer; cancellation checks between stages/faces; OOM mapping; temp cleanup; explicit session close.
- **Emulator observation (not phone):** full pipeline 1 face ~3.3–3.5 s; 7 faces ~5.4–5.6 s; PSS after ~966–967 MB on 4 GB emulator; SCRFD 640 ~0.5–0.7 s. These reflect emulator CPU/software environment and first-load/session effects; **do not use as POCO or minimum-device performance**.
- **POCO budgets (prior measured reference only, not re-measured here):** GHOST ~0.44–0.47 s/face, SCRFD 640 ~0.30–0.34 s, peak diagnostic PSS ~845 MiB/VmHWM ~942–947 MiB, storage ~0.86 GiB. Phase 5.3 expected one-face full pipeline roughly within the prior estimate (detector + GHOST + Kotlin alignment/blend/save) but **no full-pipeline POCO timing is claimed**; must be measured on POCO.
- Observed model runtime resource behavior matches design: one GHOST session reused across 7 faces; strong profile face rejected before GHOST; test fixture embedding selected once and used for all group faces.

---

## N. Offline / privacy

- All real-model instrumented tests ran on the emulator in **airplane mode** (`airplane_mode_on=1`, `Active default network: none`): private AssetManager extraction/SHA verification, ORT session creation, SCRFD, alignment, GHOST, blending, JPEG save and MediaStore export succeeded offline. **[V] emulator**
- Local pipeline code contains no HTTP/socket/network/telemetry/download calls; all resources come from the private APK asset bundle or app-private extracted models; no runtime model downloads; no new permissions; no new dependencies; no servers/external services/analytics.
- **HTTP unchanged:** production app still retains Phase 2 `INTERNET`/OkHttp/ServerConfig/remote repositories per this phase's instruction (dedicated R7 removal later after local pipeline/UI works; HTTP not invoked by local processing). Manifest still declares `INTERNET` from Phase 2; no new permission added. Offline verification is absence of local network dependency + airplane-mode run, not a full packet capture.
- No private models/photos/embeddings/APK committed; private bundle/APK/test data stayed outside Git or in ignored local build dirs (default clean build removes stale private staging and produces weight-free APKs: debug 78,710,821 B / release 30,344,069 B after clean, no `private-bundle`/`private-models` entries). Local emulator was stopped; emulator test artifacts were local only.

---

## O. Limitations and risks

1. **Physical POCO end-to-end validation blocked:** no POCO connected via ADB during this session. Required POCO chain was proven only on API 36 x86_64 emulator with real models; ARM64 physical pipeline, real POCO latency/memory/thermal/battery, multi-face POCO timing, and manual POCO UI flow remain unvalidated in Phase 5.3. Do not claim complete POCO validation.
2. **Only test-only fixture effect available:** 13 official effects remain disabled/pending because all 27 portraits are unverified; no definitive embeddings generated; no production effect asset/licence resolution. Owner R3/R8 decision still needed. A private test fixture built from authorized NASA data is not an official effect.
3. **Quality thresholds uncalibrated:** numeric eye-distance/crop thresholds default null per Phase 5.2.6; only strong-profile template 0/4 rejection is active by default. Glasses/beard/occlusion are not automatically detected; manual result review is required; visual quality of emulator full-pipeline outputs not manually reviewed in this phase. Avoid claiming production visual acceptance.
4. **Emulator-only timings/memory:** emulator is x86_64 API36 4 GB AVD; full-pipeline 3.3–5.6 s and PSS ~967 MB are not POCO or minimum-device numbers. Physical POCO prior single-model numbers are only reference.
5. **Model licences unchanged:** SCRFD private-prototype risk accepted by owner (not legal clearance/public redistribution); GHOST private-use caveats; no public/commercial redistribution; no rightsholder resolution; test fixture/authorized NASA images used privately only.
6. **Private build/test artifacts:** local private bundle (`~/models/kirkify/phase5.3-private-bundle`) and private test APK/build staging exist only privately/ignored; not committed/published. Bundled test images and embeddings are private; future public builds/CI stay weight-free. Local emulator app data may persist in developer AVD; not published.
7. **No HTTP removal yet:** Phase 2 INTERNET/HTTP code remains in app/config/manifest/tests/docs; no new network usage added by local pipeline, but final no-INTERNET/no-network verification remains Phase 5.2.6 R7 cleanup.
8. **Android/API/ABI:** only API36 x86_64 emulator tested; arm64 POCO and other API/OEM devices unmeasured; debug ABI includes x86_64+arm64; release arm64. No minSdk/API26–35 tests.
9. **Small robustness gaps:** real cancellation during blocking ORT run cannot interrupt native execution (observed after run completes); cancellation tested at coroutine/state boundaries; low-storage/interruption/OOM on physical device not tested; no long thermal/unplugged battery soak; no visual diff/QA image snapshots committed (private assets cannot be committed).

---

## P. Modified files

**Production code/config/UI (no new dependencies; HTTP untouched):**
- `app/build.gradle.kts` — private bundle external staging/validation/buildConfig fields; stale private staging cleanup in weight-free builds.
- `app/src/main/java/com/ghostalex07/kirkify/core/di/AppContainer.kt` — local pipeline/effect/result/exporter wiring.
- `app/src/main/java/com/ghostalex07/kirkify/domain/model/ProcessingState.kt` — `LocalProcessing`, `Completed`, `LocalError`.
- `app/src/main/java/com/ghostalex07/kirkify/presentation/casting/CastingViewModel.kt` — effect availability, local processing/cancel/save/result/error state.
- `app/src/main/java/com/ghostalex07/kirkify/presentation/casting/CastingScreen.kt` — disabled official effects, separate test fixture, local progress/cancel/result/save/error UI, preview image generalization.
- `app/src/main/java/com/ghostalex07/kirkify/presentation/navigation/KirkifyApp.kt` — pass local dependencies to CastingRoute.
- `app/src/main/res/values/strings.xml` — local pipeline/error/warning/reject strings; local notice/About copy updates.
- **New production files:**
  - `app/src/main/java/com/ghostalex07/kirkify/domain/processing/LocalProcessing.kt` (contracts/data/errors/interfaces).
  - `app/src/main/java/com/ghostalex07/kirkify/core/face/{FaceGeometry,InsightFaceAlignmentEngine,QualityPolicyEvaluator,FaceMaskBuilder,RgbLab,LandmarkFaceBlendEngine}.kt`.
  - `app/src/main/java/com/ghostalex07/kirkify/core/inference/{ScrfdModel,PrivateBundleRepository,LocalInferenceRuntime,FaceEngines}.kt`.
  - `app/src/main/java/com/ghostalex07/kirkify/core/processing/DefaultLocalPhotoProcessor.kt`.
  - `app/src/main/java/com/ghostalex07/kirkify/data/processing/{PrivateEffectRepository,AndroidLocalImageCodec,AndroidResultStore,AndroidResultExporter}.kt`.

**Tests:**
- Updated: `CastingViewModelTest`, `CastingScreenTest`, `AboutScreenTest`.
- New JVM tests: `core/inference/{ScrfdMathTest,PrivateBundleRepositoryTest}.kt`, `core/face/FaceGeometryAndBlendTest.kt`, `core/processing/DefaultLocalPhotoProcessorTest.kt`, `data/processing/{PrivateEffectRepositoryTest,AndroidResultStoreTest}.kt`, `test/resources/fixtures/alignment_golden.json` (numeric geometry only, no photos/embeddings).
- New instrumented tests: `androidTest/.../LocalPipelineInstrumentedTest.kt`, `LocalUiInstrumentedTest.kt` (private-bundle conditional/skip in weight-free builds).
- **Docs:** `docs/PHASE5.3-LOCAL-ANDROID-PIPELINE.md` (this report), `README.md` status/docs index, `docs/architecture.md`, `docs/building.md` updates.

**Not modified:** original web repo; no models/photos/embeddings/private APK committed; no new Gradle deps; no HTTP removal; no Phase 5.4.

---

## Q. Commits / push

- `a63adcc` — `Add local face pipeline core and unit tests` (23 files: domain/local bundle/runtime/SCRFD/alignment/blending/processor/result store/exporter and JVM tests + numeric alignment golden fixture).
- `cb6b583` — `Wire local pipeline into Android photo flow and tests` (Gradle private bundle staging, AppContainer, ProcessingState, ViewModel/CastingScreen/strings, ViewModel/UI tests, instrumented pipeline/UI tests).
- `d1d5862` — `Document Phase 5.3 local Android pipeline` (Phase 5.3 report, README status/index, architecture/building docs).
- Pushed `main` `acd5e6a..d1d5862` (`d1d5862c137035eb257ae2fccaa84a384afa00a2`); worktree clean except this verification-note docs update committed separately. All private assets remain outside Git/ignored build dirs; no private models/photos/embeddings/APKs committed.

---

## R. CI

- **Android CI run `49762501242` — SUCCESS** (3m45s): Gradle validation, unit tests, lint, assemble debug, assemble unsigned release, upload weight-free debug APK. Weight-free CI passed with no private assets.
- Local checks before push: `./gradlew clean :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin :app:assembleDebug :app:assembleRelease` — **BUILD SUCCESSFUL**; 218 JVM tests / 0 failures; lint 0 errors (7 non-blocking warnings); default debug/release APKs contain no `private-bundle`/`private-models` entries (debug 78,709,561 B / release 30,343,025 B after clean).
- Private-bundle emulator instrumented run (outside CI, private local bundle): 15 tests / 0 failures / 1 skipped; airplane mode `Active default network: none`; logs copied privately to `~/models/kirkify/experiments/phase5.3/logs/emulator_connected_tests.xml` and `logcat-*LocalPipelineInstrumentedTest*.txt`.

---

## S. Real status of complete pipeline

| Stage | Status |
|---|---|
| Photo select/capture/prepare/preview | Implemented and JVM/emulator tested (existing Phase 3 flow retained). |
| Private bundle model/effect extraction + SHA + reuse/corruption/space | Implemented and JVM-tested + emulator real extraction/reuse tested. |
| SCRFD real ONNX detection (preprocessing/decode/NMS/counts/scores) | Implemented and validated on emulator x86_64 with real model across 14 cases (no physical POCO test). |
| Exact InsightFace 0.2.1 5-template alignment + inverse + 224/256 | Implemented and golden JVM-tested + emulator real detection→alignment tested. |
| EffectRepository / 13 official disabled + isolated test-only fixture | Implemented and tested; **no official effect is enabled** (27 portraits still unverified; no final embeddings). |
| GHOST real ONNX inference (persistent session, output0 only) | Implemented and validated inside emulator full pipeline (1-face and 7-face); no physical POCO Phase 5.3 timing/memory. |
| Pure Kotlin mask/feather/LAB/inverse/ROI blend | Implemented and JVM-tested (0 pixels changed outside mask) + emulator full pipeline passed. |
| Result JPEG save + MediaStore export + UI result/save/preview | Implemented and tested (JVM/UI mocks + emulator real result + MediaStore export). |
| Airplane-mode offline local flow | Emulator airplane mode=1 `Active default network: none`; real models/pipeline/export passed offline. |
| **Full pipeline end-to-end on physical POCO** | **BLOCKED / NOT COMPLETED — no POCO connected via ADB during Phase 5.3.** Emulator end-to-end with real models + test fixture passed; cannot classify physical POCO validation as complete. |

**Overall Phase 5.3 status: implemented + JVM-tested + emulator end-to-end validated with real models; physical POCO end-to-end validation BLOCKED; official 13 effects remain disabled pending owner resources; HTTP removal/publication/licence resolution not done. Honest classification: PARTIAL/EMULATOR-VALIDATED, PHYSICAL POCO BLOCKED.**

---

## T. Next-phase recommendation

1. **Do not start Phase 5.4.** Reconnect the physical POCO F7 Pro via USB/ADB, confirm `adb devices -l`, rebuild the private test bundle APK locally (never commit/publish), and run the same instrumented private-bundle tests on POCO to complete the required physical chain: SCRFD→alignment→embedding→GHOST→inverse→blend→JPEG save/export, 1-face and 7-face multi-face, strong-profile reject, offline airplane mode, plus PSS/memory/timing/thermal observations. Record results in a follow-up report; do not claim POCO completion until then.
2. Resolve Phase 5.2.6 owner decisions before enabling official effects: R3/R8 27-portrait resources (licence/consent/owner private-risk strategy) and manifest/embedding generation only after decision; R2 threshold calibration/visual QA/owner acceptance; production private bundle notices/signing key.
3. If/once local pipeline + UI verified on POCO, schedule the dedicated R7 HTTP cleanup (remove INTERNET/OkHttp/serialization/ServerConfig/remote code/tests/docs/notices; verify installed airplane-mode no-network flow), and update privacy/About strings accordingly. Do not publish models/APKs/embeddings or claim legal clearance. Stop after Phase 5.3 report and await explicit owner authorization for any next phase.
