# Phase 5.2.3 — Production Readiness and Technical Decision Gate

**Date:** 2026-12-15
**Phase:** 5.2.3 — research, audit and documentation only.
**Scope:** production-readiness audit and R1–R8 decision gate covering detector options/licences, the 27 effect portraits, pure Kotlin vs OpenCV Android, private model/embedding packaging, physical-device benchmark plan, final component architecture, HTTP-layer removal plan, and the next-phase plan.

**Explicitly not done:** no production face-processing implementation; no production Android screen/logic changes; no Android dependency/manifest/APK changes; no HTTP removal; no Phase 5.3 or later-phase start; no new weights downloaded or copied into the repo; no embeddings generated; no private images/models in Git; no model/embedding publication; no original web repository changes; no legal uncertainty resolved by assumption.

**Initial state verified:** Android `~/proyectos/kirkify-android`, branch `main`, HEAD `a1d5e00be587fbe5ed678d914ee898839f7d51b4` (`Validate GHOST alignment and blending pipeline`), clean before this report's docs. Original web `~/proyectos/kirkify.me-main`, HEAD `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`, clean/read-only. Private models unchanged: `~/models/kirkify/ghost/ghost_1_256.onnx` (514,902,950 B, SHA-256 `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`, mode 600) and `~/models/kirkify/arcface/backbone.pth` (261,223,796 B, SHA-256 `a566a62357f0c55b679d9ff2f022a294486568be0c00665d39029d0e46a8109b`, mode 600). No new private images/weights downloaded in this phase. **[V]**

**Evidence labels:** **[V] Verified**, **[DT] Documented by authoritative third party**, **[E] Estimate/recommendation for later validation**, **[P] Pending**, **[B] Blocked**. External sources accessed 2026-12-15 unless noted; not legal advice. Legal statements are evidence notes, not permission grants.

---

## A. Executive summary and gate result

**Gate result: documentation/decision audit complete; production implementation remains BLOCKED/CONDITIONAL on explicit decisions and physical benchmarks. No implementation phase authorized.**

Non-negotiable target retained: 100% local on-device processing; full airplane-mode use from first launch; no servers/backend/VPS/paid services; no runtime model downloads; private owner-only APK transferred among the owner's own Android devices; private weights/resources never in GitHub/CI/public releases; original web repo untouched; final app carries no unnecessary network dependencies.

Key gate outcomes:

1. **Detector (R1) — CONDITIONAL, no fully clean option.** **SCRFD 10G bnkps** (`scrfd_10g_bnkps.onnx`, 16,923,827 B, official GHOST `antelope` release, graph inspected: IR6/opset11, 158 nodes, 4,225,835 parameters, dynamic `[1,3,?,?]` input, 9 score/bbox/5-keypoint outputs) is the only detector experimentally validated across profiles/rotation/occlusion/group (62 faces/45 images in Phase 5.2.2B, including real profiles; only `aldrin_b` no face). It is recommended **conditionally for private owner-only continuation**, because its weight/dataset licence is not established: InsightFace policy says models/training data are non-commercial research only; GHOST release calls antelope “detection insightface model”; GHOST issue #88 antelope question unanswered. **Backup: MediaPipe Face Landmarker** (Apache-2.0 code/model-card metadata; 3,758,596 B model bundle; 478 3D landmarks + 52 blendshapes) has cleaner licence provenance but requires a second runtime (`tasks-vision` 459,594 B + `tasks-core` 34,908,200 B, latest minSdk 28, telemetry/network classes requiring removal/audit), 478→5 alignment-point derivation and profile/group/ARM64 validation. **YuNet** (232,589 B, MIT model-dir file, WIDER CC BY-NC-ND/RetinaFace provenance risk) is **not approved**: host experiments missed both real profiles, found an extra group face and mis-selected a pose under occlusion. **No detector is cleared for public redistribution.**
2. **27 portraits (R3) — BLOCKED; all unverified.** Read-only audit of 27 JPEGs (8,877,294 B) found no source URLs/licences/model releases; `kirk_0.jpg` has photographer metadata `Gage Skidmore` only (PARTIAL at best); `beasts` has only an aggregate README Wikimedia CC BY-SA claim without file pages/authors/versions; all 27 are **NO VERIFICADO/UNVERIFIED** for authorization (none VERIFIED). No portraits copied or embeddings generated. **13 effects remain technically viable via one shared pipeline + 13 `EffectSpec` entries + precomputed embeddings (27×512×4 = 55,296 B raw + manifest)**; owners can clear/licence originals, replace with owned/consented/project-created assets or (last resort) explicitly accept private-use risk; no automatic substitutions.
3. **Blending/processing (R2) — algorithm CONDITIONAL/DECIDED experimentally, numeric thresholds pending.** Phase 5.2.2B validated landmark-mask + Gaussian feather alpha blending with luminance-only LAB correction (`E_lum`) as the best balance: non-face pixels bit-identical (0 changed outside mask), identity nearly unchanged, luminance mismatch reduced, no new native dependency; OpenCV `seamlessClone` rejected (leaks outside mask in all 31 cases, lower identity). Strong profiles, mask/hand occlusions, tiny/border faces are reject/degraded; moderate yaw/glasses/beard are degraded. Thresholds and owner acceptance remain conditional on Android/device/owner validation.
4. **Pure Kotlin vs OpenCV Android (R4) — DECIDED: pure Kotlin core recommended, no OpenCV dependency.** Chosen geometry, masks, separable Gaussian feather, LAB/luminance conversion, inverse warp ROI and alpha composition are implementable/testable in Kotlin/JVM with no new native library; OpenCV Maven AAR is 117–148 MB (4.12.0/5.1.0 full AAR sizes) and adds native/ABI/maintenance/test cost; keep OpenCV only as a future fallback if physical ARM64 benchmarks prove pure Kotlin inadequate.
5. **Private packaging (R5) — mechanism DECIDED: local private APK with build-generated assets + verified private extraction.** Extend existing `kirkifyGhostModelPath` mechanism to a private bundle directory outside Git containing a versioned SHA-256 manifest; Gradle stages it only under ignored `app/build/generated/privateModelAssets/`; app verifies/copies all assets to private storage with free-space preflight, streaming SHA-256, atomic rename, typed failures and zero network/download. AAB/Play Asset Delivery rejected for private sideload/offline/no-service product; no model/embedding in CI/GitHub Releases/public artifacts. Only legally approved assets may be included; GHOST/SCRFD/portrait assets remain private/conditional/blocked per R1/R3.
6. **Minimum devices (R6) — BLOCKED pending physical ARM64 benchmarks.** No minimum requirement is declared from PC/emulator data. Plan defines RAM/PSS peak, init/load/extraction, 1/2/5/10-face latency, temperature/throttling, battery, storage/APK/extracted space, cancellation/OOM recovery and offline checks across tentative high/mid/low classes; owner must provide/authorize real ARM64 devices.
7. **Final architecture (R6/block 6) — defined, not implemented.** Refined contracts for `LocalInferenceRuntime`, `ModelRepository`, `FaceDetectionEngine`, `FaceAlignmentEngine`, `FaceSwapEngine`, `FaceBlendEngine`, `EffectRepository`, `LocalPhotoProcessor`, and new `ResultStore`, with domain/infrastructure separation, errors, cancellation, progress, sequential multi-face, face-reject criteria and memory ownership; Mermaid architecture/flow diagrams included.
8. **HTTP removal (R7) — DECIDED: remove in a dedicated cleanup sub-phase after local pipeline/UI result flow exists.** Audit identifies Phase 2 files/deps/permission/UI/tests/docs to remove, what to reuse (`PhotoPreparer`, camera/picker, `EffectCatalog`, manual DI, local result state), and when. Nothing removed now; final app must have no `INTERNET`/OkHttp/remote DTOs/config/network states.
9. **13-effect strategy (R8) — BLOCKED on R3 assets, technical strategy valid.** Shared pipeline + `EffectSpec` IDs + private precomputed embedding manifest; options are clear/original licence, owner-consented/project-created replacements, or explicit private-risk acceptance; no pipeline code change for replacements; final asset choices require owner decision.

**Closed vs blocked at end of this report:**

- **Closed/decided (subject to later implementation and owner sign-off on scope):** R4 pure Kotlin core; R5 private APK asset-bundle mechanism; R7 HTTP removal decision/plan; R2 algorithm selection (A landmark + E_lum recommended; exact reject thresholds still conditional).
- **Conditional:** R1 SCRFD private-use conditional / MediaPipe backup; R2 numeric thresholds/visual acceptance policy; GHOST generator private-use conditions.
- **Blocked until owner action/measurements:** R3 27-portrait rights; R6 physical ARM64 minimum benchmarks; R8 final 13-effect asset strategy (asset rights); R1 public redistribution/clear weight licence if strict rights required.

**Next phase would be** (only with explicit owner authorization): owner decisions + private ARM64 benchmark preparation, then a separate local Android implementation phase following the architecture/plan in this report; **nothing started here.**

---

## B. Baseline audit (actual repo/code state)

- **Android repo:** `~/proyectos/kirkify-android` clean at `a1d5e00`; branches/state as above. **[V]**
- **Original web repo:** `~/proyectos/kirkify.me-main` clean at `b0eba76`; 27 effect JPEGs under 13 dirs, plus web static assets; untouched. **[V]**
- **Current app behaviour:** Phase 1 Compose catalog/navigation/theme; Phase 2 HTTP layer retained as unused seam; Phase 3 local photo picker/camera, `PhotoPreparer` (EXIF, 2560 px max side, JPEG ≤10 MiB, temp cleanup), preview, placeholder process control; no local face swap wired. Phase 5.1 isolated ORT Android 1.28.0/GHOST PoC under `core/inference` not UI-wired. **[V]**
- **Dependencies/config currently present:** `com.microsoft.onnxruntime:onnxruntime-android:1.28.0` (pinned telemetry-free; no permissions/provider); OkHttp 5.5.1 + kotlinx.serialization 1.13.0 + `kotlin.serialization` plugin + MockWebServer test-only; Gradle `releaseServerUrl`/`SERVER_ENVIRONMENT`/`SERVER_BASE_URL`; manifest has only app-declared `android.permission.INTERNET` plus AndroidX internal receiver permission, `networkSecurityConfig`; backup disabled; ABI debug arm64-v8a+x86_64, release arm64-v8a. **[V]**
- **Current private packaging:** Gradle `kirkifyGhostModelPath`/`KIRKIFY_GHOST_MODEL_PATH` copies GHOST ONNX to ignored `app/build/generated/privateModelAssets/private-models/`; injects `GHOST_MODEL_BUNDLED/SHA256/SIZE`; runtime `GhostModelStore` stream-copies bundled asset to `filesDir/models/`, size/SHA-256 verify, atomic rename, free-space check against expected model size, temp cleanup. Public/CI build is weight-free (`GHOST_MODEL_BUNDLED=false`) and CI uploads weight-free debug APK artifact. **[V]**
- **Prior phase evidence cross-check:** Phase 5.2.2A PASS encoder gate (original ArcFace raw 512 no-L2; PyTorch/ONNX ~1e-5; FaceFusion raw vs CrossFace comparison); Phase 5.2.2B PASS experimental validation (5 templates, SCRFD baseline/YuNet comparison, forward/inverse transforms, 31 blending battery, 2/5/7-face tests, 27-portrait audit; no Android/phone benchmarks). **[V]**
- **Docs/README state:** README status at Phase 5.2.2B; docs index lists prior reports; architecture/building/backend-contract/ADRs document current Phase 2/5.1 state. This phase updates only this report and README index/status; no production files changed. **[V]**

---

## 1. Detector research and recommendation (Block 1)

No new model weights were downloaded in this phase. SCRFD graph facts below were inspected read-only from the existing private Phase 5.2.2A experiment file; other candidates use prior verified metadata/official docs/model-card metadata only.

### 1.1 Comparison

| Candidate | Architecture / real size / landmarks | Profile/yaw/roll/occlusion/group observations | ARM64 / ORT / Android dependencies | Code licence / weight licence / training provenance | Private use / redistribution | Decision |
|---|---|---|---|---|---|---|
| **SCRFD 10G bnkps** (used in experiments; official GHOST release `antelope`) | ONNX, **16,923,827 B**, IR6, opset11, producer `pytorch 1.6`, 158 nodes, 125 initializers, **4,225,835 parameters**; input `input.1` dynamic `[1,3,?,?]`; 9 outputs: scores/bboxes/kps at strides 8/16/32; **5 keypoints** (10 coords/face); no metadata/custom ops; standard Conv/AveragePool/MaxPool/Resize/Add/Shape/Slice/Transpose/etc. **[V] graph inspected** | Phase 5.2.2B: detected 45/45 face-containing images (62 faces), including real left/right/profile photos and derived rotation/border/occlusion/group; only `aldrin_b` no face; group 7/7 faces; host CPU detection ~122–155 ms. Profile detection strong; occlusion derives geometry but **no occlusion-quality guarantee**; moderate/strong profile target GHOST quality degraded/reject. **[V] host** | Host Python ORT 1.32 CPU verified; all ops are standard opset11 and expected on ORT Android 1.28 CPU, **but Android load/latency not tested**; no extra runtime beyond existing ORT AAR; extra ONNX file ~16.9 MB. **[V]/[P]** | GHOST wrapper/repo Apache-2.0; InsightFace library code MIT; **weight release body “detection insightface model”**; InsightFace README (fetched 2026-12-15) says models/training data are non-commercial research only and directs licensing; GHOST issue #88 ArcFace/antelope permission questions unanswered; training-data provenance not documented (likely WIDER/InsightFace policy, not verified). **[DT]/[P]** | **Private personal use: CONDITIONAL only** on owner risk acceptance/possible clarification; **no public/commercial redistribution permission demonstrated**; do not ship in public APK/CI/Releases. **[DT]/[P]** | **Recommended primary — CONDITIONAL** for private owner-only continuation; not clean for redistribution. |
| **MediaPipe Face Landmarker / BlazeFace** (Google) | Model bundle `face_landmarker.task` **3,758,596 B** (HEAD 2026-12-15); contains face detector 128×128 + FaceLandmarker-V2 256×256 + blendshape; outputs **478 3D face landmarks** (+52 blendshapes, optional transform matrix); BlazeFace detector 6 keypoints (not enough alone for 5-point GHOST template); short-range BlazeFace 229,746 B/full-range 1,083,786 B per Phase 4.2. **[V]/[DT]** | Official docs: 478 landmarks; short-range BlazeFace trained/evaluated on consented mobile AR images, optimized front-camera; group/profile/roll/occlusion/wild quality not established by project experiments; 5 alignment points must be derived from 478 mesh indices (eye corners/eye centers/mouth corners/nose) and validated across all 5 InsightFace 0.2.1 templates; no Android project benchmark. **[DT]/[P]** | Requires second runtime: `com.google.mediapipe:tasks-vision:1.4.0` AAR **459,594 B** + `com.google.mediapipe:tasks-core:1.4.0` AAR **34,908,200 B** (Google Maven HEAD 2026-12-15; ARM64 JNI ~17,020,632 B per Phase 4.2); latest tasks-core **minSdk 28** > app minSdk 26 (Phase 4.2 AAR inspection); Phase 4.2 found `RemoteLoggingClient`/Google `datatransport` telemetry code requiring stripping/audit/disable; model can be bundled as private APK asset, no runtime download; no ONNX Runtime use. **[V metadata]/[DT]** | MediaPipe repo LICENSE **Apache-2.0** (fetched 2026-12-15); FaceLandmarker LiteRT/HuggingFace model card metadata `license: apache-2.0` (fetched 2026-12-15); BlazeFace/FaceMesh model cards Apache-2.0 per Phase 4.2; third-party notices/consent/training provenance documented in model cards; no direct claim that all submodels are clean beyond Apache-2.0 metadata. **[V]/[DT]** | **Private use: Apache-2.0 permits with notices** (keep model card notices); **redistribution: Apache-2.0 generally permits with notices** but runtime telemetry/stripping and third-party notices/privacy must be addressed; no project permission/validation yet. **[DT]/[P]** | **Backup** — cleanest code/model metadata, but heavy second runtime/minSdk 28/telemetry/478→5 mapping and unvalidated profile/group/Android performance. |
| **OpenCV Zoo YuNet** (`face_detection_yunet_2023mar.onnx` / `2026may`) | ONNX opset11, 106 nodes, 53,121 params; **232,589 B** (2023mar fixed 640×640) / **229,738 B** (2026may dynamic); direct **5 landmarks**; 12 score/bbox/kps outputs. **[V] prior/private hash** | Phase 5.2.2B host test: 43/45 face images (61 faces); **missed both real profile photos** (`bigfoot_profile`, mirrored), found extra face in `sts80_breakfast` (6 vs SCRFD 5), pose mismatch on derived hand occlusion; matched first-face pose 42/43; 5-point order direct-compatible with all 5 templates. Lightweight, fast, but profile/occlusion/group reliability weaker. **[V] host** | Runs in existing ORT Python/Android 1.28 CPU (opset11 standard ops; Android load/latency pending); no extra runtime; small ~232 KB. **[V]/[P]** | OpenCV Zoo model dir **MIT** (`LICENSE`, Copyright 2020 Shiqi Yu; fetched 2026-12-15); source `ShiqiYu/libfacedetection.train` commit MIT / newer BSD-3; **training data WIDER FACE CC BY-NC-ND**, labels relabelled using InsightFace RetinaFace (and newer SCRFD per Phase 4.1/4.2); model-file MIT vs dataset-derivative risk unresolved. **[V]/[DT]/[P]** | Private use conditional; model file MIT permits redistribution with notice, but WIDER NC-ND/RetinaFace provenance caveat requires legal acceptance; not approved for production due experiment profile/group failures. **[DT]/[P]** | **Not approved** currently; lightweight fallback only if profile/occlusion/group issues fixed and WIDER/RetinaFace risk accepted. |
| **CenterFace** | MIT repo, ONNX weights ~7.3 MB (7,304,518/7,532,772 B per Phase 4.2), 5 landmarks; older 2021. | No project experiment; WIDER FACE training; likely decent frontal, profile/group/occlusion unverified. | Could run ORT; larger than YuNet; no Android test. | MIT repo/weights (weight-specific statement absent); WIDER CC BY-NC-ND training caveat. **[DT]/[P]** | Private conditional; redistribution dataset caveat; not selected. | Not chosen. |
| **Ultra-Light-Fast-Generic-Face-Detector-1MB** | MIT repo, ~1 MB ONNX; **no landmarks**; WIDER/RetinaFace relabel caveat. | No project test; frontal detection only; needs separate 5-point landmark model (extra model/licence). | ONNX/ORT possible; extra landmark dependency. | MIT repo; WIDER caveat; no landmarks. **[DT]/[P]** | Not preferred; extra dependency. | Not chosen. |
| **InsightFace RetinaFace / SCRFD 2.5G / buffalo_l `det_10g`** | Same InsightFace/SCRFD family; other sizes not downloaded/inspected this phase. | No additional advantage over SCRFD 10G; buffalo_l also includes recognition models not needed. | ORT possible; licence policy same/worse; larger packs. | InsightFace README: models/training data non-commercial research only; licensing contacts. **[DT]** | Not clean; no additional permission. | Not selected. |
| **BlazeFace alone** | 6 keypoints (eyes, nose, mouth, tragions) — no separate left/right mouth corners; short/full range TFLite. | Not direct 5-point template compatible; needs companion landmark model. | Adds MediaPipe runtime; no benefit alone. | Apache-2.0 model card/code; still no 5-point solution. **[DT]** | Backup path is FaceLandmarker bundle, not BlazeFace alone. | Not standalone. |

### 1.2 Required detector decisions and conditions

- **Recommended option:** **SCRFD 10G bnkps — CONDITIONAL**, for private owner-only continuation because it is the only detector experimentally validated on all orientations/group/profile cases and matches original alignment templates. Conditions: existing private asset only; no public/commercial distribution; owner accepts unresolved InsightFace/GHOST antelope/WIDER/RetinaFace-type provenance and licence uncertainty, or obtains written clarification; ORT Android 1.28 CPU load/latency/validation still required; no automatic permission claim. If written clearance is required, SCRFD becomes **BLOCKED** until rights are clarified/licensed.
- **Backup:** **MediaPipe Face Landmarker** (with its bundled face detector; BlazeFace alone insufficient) — cleaner Apache-2.0 code/model metadata, but requires approval/implementation of second runtime, minSdk 28 handling/decision, telemetry/network code removal/audit, 478→5 landmark mapping against all 5 templates, profile/group/occlusion/ARM64 validation, and model notice compliance. Not approved yet.
- **YuNet:** not approved due host profile/group/pose failures + WIDER/RetinaFace provenance; CenterFace/ULFD/InsightFace variants not selected.
- **Legal conditions pending:** (1) SCRFD antelope weight licence/private-use/redistribution clarification from ai-forever/InsightFace; (2) SCRFD training data provenance/terms (including WIDER/RetinaFace or other datasets); (3) GHOST issue #88/#25 unanswered questions; (4) MediaPipe model/Tasks third-party notices/telemetry and minSdk decision if chosen; (5) YuNet WIDER CC BY-NC-ND/RetinaFace/SCRFD relabel acceptance if ever used; (6) GHOST/ArcFace generator/embedding conditions from Phase 4/5.2.2A remain.
- **Automatic rejection criterion:** Any model lacking **explicit weight/model licence terms from the rightsholder or authoritative repository**, **verifiable source URL/hash/version**, **documented training-data terms compatible with intended use**, and **offline Android integration with no hidden network/telemetry** is automatically **rejected** for production packaging/public/commercial use. For private personal use, unresolved weight/dataset restrictions are **not permission**: they require explicit owner risk acceptance and private-only handling, and must not be described as licensed/clean; if strict written rights are required and unresolved, the model is **BLOCKED**.
- **Current approval status:** **no detector option is fully approvable for public/commercial redistribution today.** SCRFD 10G bnkps is the recommended conditional private-use option; MediaPipe Face Landmarker is the backup after runtime/telemetry/minSdk/5-point/Android validation; YuNet/CenterFace/ULFD/InsightFace variants are not selected/approved. If strict written clearance is required and no clarification is obtained, detector packaging remains **BLOCKED**.

---

## 2. 27 portraits and 13 effects (Block 2)

### 2.1 Read-only audit of original web repo (`~/proyectos/kirkify.me-main`, b0eba76)

Method: existing read-only audit script `inspect_web_portraits.py` + current repo check; no images copied/downloaded; no embeddings generated. Person column is the project's effect/filename label only — **no biometric identity authentication or endorsement verified**. Original source URLs: none recorded in repo; raw `http://` strings are standard metadata schema namespaces, not source citations. Status definitions: **VERIFIED** = licence/authorization verified; **PARTIAL** = some attribution/provenance hint only; **UNVERIFIED** = no verifiable licence/source.

| Effect / identifier | File | Dimensions | Bytes | Project label / person (not independently authenticated) | Known origin / provenance / source URL | Relevant EXIF | Licence / authorization status |
|---|---|---:|---:|---|---|---|---|
| kirk | `kirks/kirk_0.jpg` | 2454×3274 | 3,951,927 | Project label `kirk` (Kirk) | Added initial commit `a27d475`; no source URL | Artist/Copyright `Gage Skidmore`; Canon EOS 5D IV; Photoshop 7; DateTime 2024; GPSInfo present | **PARTIAL** — photographer metadata hint only; no exact source URL/licence/model release |
| kirk | `kirks/kirk_1.jpg` | 474×355 | 15,709 | Project label `kirk` | commit `a27d475`; none | none | **UNVERIFIED** |
| kirk | `kirks/kirk_2.jpg` | 474×553 | 33,741 | Project label `kirk` | commit `a27d475`; none | none | **UNVERIFIED** |
| beast | `beasts/beast_0.jpg` | 2136×2847 | 651,498 | Project label `beast` / MrBeast | commit `ed8236c`; README aggregate claim Wikimedia CC BY-SA only; no file page/author/version | none | **UNVERIFIED** (aggregate claim not verifiable per file) |
| beast | `beasts/beast_1.jpg` | 838×1017 | 122,287 | Project label `beast` | same | none | **UNVERIFIED** |
| beast | `beasts/beast_2.jpg` | 534×712 | 55,347 | Project label `beast` | same | none | **UNVERIFIED** |
| tamames | `tamames/tamames_0.jpg` | 700×875 | 71,291 | Project label `tamames` | commit `1f878b3`; none | none | **UNVERIFIED** |
| speed | `speed/speed_0.jpg` | 800×1200 | 217,783 | Project label `speed` | commit `544a514`; none | none | **UNVERIFIED** |
| speed | `speed/speed_1.jpg` | 800×1200 | 213,601 | Project label `speed` | commit `544a514`; none | none | **UNVERIFIED** |
| speed | `speed/speed_2.jpg` | 800×1200 | 192,271 | Project label `speed` | commit `544a514`; none | none | **UNVERIFIED** |
| willyrex | `willyrex/willyrex_0.jpg` | 1080×1350 | 507,523 | Project label `willyrex` | commit `b0eba76`; none | none | **UNVERIFIED** |
| willyrex | `willyrex/willyrex_1.jpg` | 990×557 | 211,865 | Project label `willyrex` | commit `b0eba76`; none | Software Photoshop CC 2017 (Mac); DateTime 2019; Artist `Picasa` | **UNVERIFIED** (metadata hint only) |
| willyrex | `willyrex/willyrex_2.jpg` | 640×640 | 123,619 | Project label `willyrex` | commit `b0eba76`; none | Software `Google` | **UNVERIFIED** |
| willyrex | `willyrex/willyrex_3.jpg` | 1200×675 | 66,379 | Project label `willyrex` | commit `b0eba76`; none | none | **UNVERIFIED** |
| willyrex | `willyrex/willyrex_4.jpg` | 1920×1080 | 232,401 | Project label `willyrex` | commit `b0eba76`; none | none | **UNVERIFIED** |
| netanyahu | `netanyahu/netanyahu_0.jpg` | 883×1200 | 187,043 | Project label `netanyahu` | commit `8ded412`; none | none | **UNVERIFIED** |
| netanyahu | `netanyahu/netanyahu_1.jpg` | 900×1200 | 179,114 | Project label `netanyahu` | commit `8ded412`; none | none | **UNVERIFIED** |
| netanyahu | `netanyahu/netanyahu_2.jpg` | 824×1200 | 175,335 | Project label `netanyahu` | commit `8ded412`; none | none | **UNVERIFIED** |
| vegeta777 | `vegeta777/vegeta777_0.jpg` | 960×1200 | 166,023 | Project label `vegeta777` | commit `cc5aad8`; none | none | **UNVERIFIED** |
| vinicius | `vinicius/vinicius_0.jpg` | 800×1200 | 170,195 | Project label `vinicius` | commit `cc5aad8`; none | none | **UNVERIFIED** |
| vinicius | `vinicius/vinicius_1.jpg` | 835×1200 | 184,432 | Project label `vinicius` | commit `cc5aad8`; none | none | **UNVERIFIED** |
| vinicius | `vinicius/vinicius_2.jpg` | 800×1200 | 265,058 | Project label `vinicius` | commit `cc5aad8`; none | none | **UNVERIFIED** |
| yamal | `yamal/yamal_0.jpg` | 558×783 | 128,600 | Project label `yamal` | commit `4958789`; none | Canon EOS R6m2; DateTime 2025; blank Artist/Copyright; GPSInfo present | **UNVERIFIED** |
| rosalia | `rosalia/rosalia_0.jpg` | 1280×2117 | 575,558 | Project label `rosalia` | commit `4958789`; none | none | **UNVERIFIED** |
| elonmusk | `elonmusk/elonmusk_0.jpg` | 377×503 | 123,139 | Project label `elonmusk` | commit `4958789`; none | Canon EOS 5D III; Photoshop 2018; DateTime 2018; GPSInfo present | **UNVERIFIED** |
| rubius | `rubius/rubius_0.jpg` | 380×507 | 17,617 | Project label `rubius` | commit `4958789`; none | none | **UNVERIFIED** |
| listo | `listo/listo_0.jpg` | 540×360 | 37,938 | Project label `listo` | commit `d06d0cc` says “provided listo.png”; no source URL | none | **UNVERIFIED** |

**Totals:** 27 files, **8,877,294 bytes**; 1 PARTIAL (`kirk_0` metadata hint), 26 UNVERIFIED, **0 VERIFIED**. Public GitHub visibility and aggregate README claims do not grant rights; personality/publicity rights and model releases are not established. No files copied; no embeddings generated; all remain pending owner action. **[V]/[DT]/[P]**

### 2.2 Alternatives to keep the 13 effects (no automatic substitution)

| Option | Description | Technical consequences | Rights/conditions |
|---|---|---|---|
| A. Keep original 27 privately | Keep original files and precompute 27 private embeddings; only private owner APK | No pipeline/code changes; preserves original identities; embeddings 55,296 B + manifest; source portraits remain private | **BLOCKED/UNVERIFIED**; owner could explicitly accept private personal-use risk (Phase 4.2 conditional), never public release/redistribution; copyright/personality rights remain |
| B. Clear/licence originals | Verify exact source URL/author/licence/permission for each file; locate `beasts` Wikimedia file pages/authors/versions, `kirk_0` Gage Skidmore exact photo licence, etc.; record attribution/licence files and hashes | Same portraits/embeddings; manifest metadata gains source/licence/attribution; no pipeline change | Requires per-file evidence and compliance; public figures/personality rights still need review; no automatic assumption |
| C. Verified compatible-licence portraits | Replace unclear files with explicitly verified public-domain/CC0/permissive-licence portraits (documented source/author/file page/licence/hash); for public figures prefer official/authorized portraits if licence permits; avoid unknown reuploads | New offline embeddings/manifest; 13 slots/IDs retained; if different person, names/labels/effect semantics must change to avoid false identity/endorsement; no pipeline change; source portrait at runtime unnecessary | Copyright clearer if licence verified; likeness/publicity rights may still restrict; user says do not automatically substitute |
| D. Owner/consented photos | Owner and consenting friends provide per-slot portraits with written consent/usage scope | New embeddings; preserves 13-slot mechanics; changes named identities; ideal for fully rights-clean private/future sharing; no pipeline change | Strongest consent/privacy position; maintain consent records privately and do not publish without permission |
| E. Project-created original assets | Commission/own original portraits/characters (photographs of consenting models, original illustration/rendered characters created for project) with clear ownership/terms; not AI-generated substitutes for real validation cases | New embeddings/manifest; changes identities/appearance/names; may align with ADR-0002 abstract artwork; requires new visual assets/design; no pipeline change | Clear copyright if owned/commissioned with terms; verify any tool/asset licences; avoid implying endorsement by named public figures |
| F. Disable effects until cleared | Keep code/13-slot catalog but mark unapproved effects unavailable with clear error; no fake result | Some effects unusable; `EffectUnavailable`; architecture already supports per-effect missing manifest; preserves future expansion | Safest interim privacy/rights posture; no unverified images/embeddings in APK |

- **Shared configuration + precomputed embeddings is viable:** one detection/alignment/swap/blend pipeline runs all effects; `EffectSpec(effectId, sourceEmbeddingIds, embeddings)` maps to 13 entries with original counts 3/3/1/3/5/3/1/3/1/1/1/1/1 = 27 sources; each embedding raw 512 float32 little-endian; total 27×512×4 = **55,296 bytes** + versioned manifest SHA-256; one uniform random source per job; same source all faces; no model duplicates; replacing/clearing portraits requires only new private embedding manifest + optional thumbnails/names, no pipeline code changes. Source portrait images are not required at runtime (only embeddings), reducing APK/media footprint; embeddings are derived from portraits and must remain private/pending. No final 27 embeddings generated in this phase. **[V]/[E]/[P]**

---

## 3. Pure Kotlin vs OpenCV Android (Block 3)

Chosen Phase 5.2.2B technique (A landmark mask + Gaussian feather alpha blend + optional LAB luminance correction; inverse affine warp + ROI composite) requires geometry, sampling, masking, blur, color conversion and blending. No dependency added in this phase.

| Operation | Pure Kotlin/JVM | OpenCV Android | Notes |
|---|---|---|---|
| Similarity fit/template selection | Closed-form 2D similarity least squares, exact 0.2.1 five-template distance comparison, inverse affine; fully deterministic | `estimateAffinePartial2D` (RANSAC) / matrix utils | GHOST template selection needs custom 5-template loop anyway; least squares straightforward; pure Kotlin easier golden tests |
| Warp/resize/inverse warp | Bilinear sampling with explicit `BORDER_ZERO`/`BORDER_REPLICATE`; ROI-only loops; float/Int arithmetic | `warpAffine`, `resize` optimized native C++ | Pure Kotlin needs careful coordinate/pixel-center semantics and golden tests against Python/OpenCV reference; ROI small relative to GHOST latency |
| Landmark/ellipse masks | Point-in-polygon/convex hull fill, ellipse, erode, border fade on 224×224 crop | `fillConvexPoly`, `ellipse`, `erode`, `GaussianBlur` | Pure Kotlin simple, deterministic, no JNI; our Python reference already validates concepts |
| Gaussian feather | Separable Gaussian kernel on 224×224 mask (tiny ~65k pixels) | Native `GaussianBlur` | Pure Kotlin trivial at this size; float/quantized kernel chosen and tested |
| RGB/LAB conversion + luminance correction | sRGB↔CIE LAB formulas or equivalent luminance-only transform on masked 224 crop; clamp/test | `cvtColor(BGR2LAB)` | Pure Kotlin formula must match chosen reference tolerance; simple 224 crop; optional/default feature; no aggressive chroma transfer |
| Final composition | In-place output pixel buffer/IntArray or Bitmap pixel access, alpha blend within ROI, exact 0 outside mask | Native Mat ops/ROI; `seamlessClone` rejected | Pure Kotlin ROI avoids full-size float copies; need avoid repeated `getPixels` full-image copies on Android; benchmark |
| `seamlessClone` | Not implemented (rejected) | `Photo.seamlessClone` available if ever needed | Rejected by experiment (`outside_mask_changed` 135–239,303 px all cases; identity drop); no need |

- **ARM64 performance:** no project ARM64 Android benchmark exists; pure Kotlin loops on 224×224 crops and face ROI are expected to be small relative to GHOST CPU inference (~250–300 ms host; emulator ~370 ms earlier) but must be measured on physical ARM64; OpenCV native likely faster for warps/blur but not proven in this app and not needed for chosen technique. **[E]/[P]**
- **Temp memory:** pure Kotlin can allocate only 224×224/256×256 scratch (~0.2–0.3 MB each) and blend ROI in place; OpenCV Mats are native allocations and `seamlessClone`/full-image warps risk extra full-size copies; both must obey ROI-only discipline. **[E]**
- **APK size/native deps:** OpenCV Maven Central `org.opencv:opencv` metadata fetched 2026-12-15: latest 5.1.0; AAR HEAD sizes **147,907,333 B (5.1.0)**, **123,380,341 B (4.14.0)**, **117,745,028 B (4.12.0)** (all ABIs in AAR; ABI splits/filters reduce installed size but native library still large relative to current app and ORT 1.28 ~45.6 MB AAR). Pure Kotlin adds no native dependency/ABI packaging surface; avoids OpenCV version/16KB page-size/security/maintenance/test-binary updates. **[V metadata]/[E]**
- **Maintainability/Android compatibility/unit tests:** pure Kotlin core can be tested on JVM golden vectors/Robolectric with deterministic results; OpenCV Java bindings need Android/native or Robolectric caveats, version/packaging coordination, and Apache-2.0 notices; Android `Bitmap`/`Canvas` Matrix filtering lacks guaranteed custom border semantics/float precision and is not ideal as core. Pure Kotlin recommended; OpenCV Android only as future fallback after physical ARM64 benchmark + owner approval. **[V]/[E]**
- **Concrete recommendation:** keep a pure-Kotlin `core/face` math/blend module operating on small pixel buffers (`ByteArray`/`IntArray`); use `android.graphics.Bitmap` only at data boundary; no OpenCV dependency now. **[E]**

---

## 4. Private model/embedding packaging (Block 4)

### 4.1 Options compared

| Option | Offline first boot/private distribution fit | Pros | Cons | Decision |
|---|---|---|---|---|
| **Private APK with build-generated assets** | **Yes** — all required files inside locally built APK; no network/download/Play/services | Simple local Gradle injection + `AssetManager`; standard APK signing/ADB; deterministic hashes; existing Phase 5.1 mechanism exists; works airplane mode first launch | Large private APK (model-containing debug APK measured 394.6 MB; installed + extracted ~0.9 GB); every app update carries weights; extraction copy cost; private APK must not be published/uploaded | **Recommended** |
| Android App Bundle / Play Asset Delivery | No/not suitable — requires Play/Google distribution/services, AAB/signing/upload; not private sideload; offline asset delivery semantics depend on Play | Delta/split delivery, smaller initial download | Violates no external services/private transfer; Play signing/upload/account; asset packs via store infrastructure; no need | **Rejected** (reference only) |
| Runtime download/S3/VPS/CDN | No — violates offline/no-download/server prohibition | Smaller APK | Requires network/permissions/servers/downloads; fails airplane first launch | **Rejected** |
| External/removable/Files import after install | Partial — could copy owner-provided file via SAF/USB with no network | Smaller APK; owner supplies file | Extra manual onboarding/UX; first launch not self-contained; potential wrong/corrupt file paths/permissions; not chosen for core | Optional future, not selected |
| Sideload companion data via adb push into app-private? | Not generally accessible without `run-as`/debug; not production | No APK bloat | Debug-only/unsafe/root-dependent; no | **Rejected** |

### 4.2 Concrete mechanism (to implement in a later authorized phase)

- **External private bundle directory (outside Git), e.g. `~/models/kirkify/private-bundle/v1/` mode 700:**
  ```text
  v1/
    bundle-manifest.json       # version, entries: logical path, destination name, bytes, sha256, required/optional/status, provenance notes
    ghost_1_256.onnx           # required, 514,902,950 B, sha256 4eac2802...b3e924
    detector/<approved>.onnx   # ONLY after R1 licence/approval (currently blocked/not included)
    effects/manifest.json      # ONLY after R3 rights/approval
    effects/effect_embeddings.bin  # 27*512*4 = 55,296 B raw float32 + manifest; NOT generated now
    notices/                   # required third-party licence/notice texts for included assets
  ```
- **Gradle local injection (no paths in versioned source):** add local property/env (future name e.g., `kirkifyPrivateBundleDir`/`KIRKIFY_PRIVATE_BUNDLE_DIR`) analogous to existing `kirkifyGhostModelPath`; validate manifest schema, expected files/hashes/sizes; compute bundle hash/version; stage files only under ignored `app/build/generated/privateModelAssets/`; generate BuildConfig fields or copy `bundle-manifest.json` as asset. Default/CI without property remains weight-free; CI must fail/check if accidental model/embedding files exist in source; never upload private APK/asset bundle to GitHub Actions artifacts/Releases. Existing `kirkifyGhostModelPath` could remain as sub-input or be superseded by `bundleDir` in later phase; keep backward-safe.
- **Runtime `ModelRepository` installation:**
  1. Read build-time bundle manifest/BuildConfig; if unbundled -> `ModelNotConfigured` (clear error; no download/fake result).
  2. Compute total compressed/uncompressed requirement from manifest; check app-private destination free space via `StatFs.usableSpace`/`StorageManager` with required sum + safety margin (GHOST 514.9 MB + detector + embeddings + manifest; e.g., ≥ ~0.7–1 GB free on first boot); reject with `InsufficientStorage` before copying.
  3. For each required asset: if destination exists with exact size/SHA-256 -> verified reuse; else stream `AssetManager.open` to unique `.tmp`/`.part` in same private dir with 64 KiB buffer, enforce expected max size, update SHA-256 while copying, `flush`/`fd.sync`, verify final size/SHA-256, atomic rename (fallback non-atomic move with verification); never replace valid verified file with incomplete/corrupt temp; delete temp in `finally`/on cancellation.
  4. Verify manifest/hash/version and all required assets before reporting ready; missing/corrupt/mismatch -> typed failures (`Missing`, `IntegrityMismatch`, `StorageFailure`, `OutOfMemory`, `ModelNotConfigured`); cleanup stale temp/orphan files; no network APIs anywhere.
  5. Embeddings are small (55 KB + manifest); may be read/verified directly from assets into memory or copied to private dir with same manifest; detector ONNX (future approved) copied path for ORT session; GHOST copied path for ORT.
- **Signing/transfer:** Use owner-controlled keystore outside Git/CI for durable private release builds (do not rely on debug signing long-term; current debug APK is test-only); transfer same signed APK to owner's devices via USB/ADB (`adb install -r` requires same signing key) or local file manager; verify APK/asset hashes; no Play/Store/public GitHub artifact; keep private APK offline.
- **Legal inclusion matrix:**

| Resource | May be included in private owner APK? | Public/Git/CI/Releases? | Notes |
|---|---|---|---|
| GHOST `ghost_1_256.onnx` | **CONDITIONAL private only** after owner accepts Phase 4.2/5.2.1/5.2.2A conditions; issue #88 Apache-2.0 statement + unresolved NVIDIA CC BY-NC-SA/dataset/FaceFusion conversion | **NO** until legal clearance | Never in Git/LFS/CI/public artifacts; private bundle only |
| Original GHOST ArcFace `backbone.pth` | **NO** (not needed in APK; offline precompute only; InsightFace non-commercial/unresolved) | **NO** | Do not pack; offline host use conditional/private only |
| SCRFD antelope `scrfd_10g_bnkps.onnx` | **BLOCKED** until R1 licence/provenance/private-use acceptance; experimental private only | **NO** | Not in APK until approved/checked |
| MediaPipe FaceLandmarker bundle | **NOT YET**; could be included with Apache-2.0 notices/telemetry-stripped runtime if R1 selects backup and minSdk/validation cleared | Only with notices/terms; no current download | Not downloaded/packaged now |
| YuNet | **NOT APPROVED** (profile/group failures + WIDER caveat); do not package | No | Model-dir MIT vs dataset caveat pending |
| 27 effect portraits/effect embeddings | **BLOCKED** until R3 rights/permission or owner explicit private-only risk acceptance + no final embeddings generated now | **NO unverified portraits/embeddings** | Architecture supports later approved private manifest |
| ORT Android 1.28.0 | Existing MIT dependency in future app; no telemetry/permissions | Public dependency permitted with notices | Keep pinned; no ORT change now |
| Notices/fonts/Compose/Kotlin | Included per existing notices/third-party licences | Yes | Update notices for every included asset |

---

## 5. Minimum devices and benchmark plan (Block 5)

**No definitive minimum device requirement is declared.** Evidence available is host CPU and x86_64 API 36 emulator only: emulator PSS ~948–973 MB after synthetic GHOST inference (Phase 5.1.1), 515 MB model, ~262–304 ms host GHOST latency, no Android ARM64 real-image/thermal/memory data. Do not derive phone minimums from these. **[V]/[P]**

### 5.1 Benchmark plan (real ARM64 owner devices, only after authorization)

- **Device inventory metadata per device:** manufacturer/model, SoC, CPU cores/ABIs (`arm64-v8a`), RAM, Android/API, storage free, current thermal/power mode, screen/background state, app build hash/version, model/bundle manifest hash.
- **Install/storage:** APK bytes, installed APK storage, extracted private files, total app storage, first-run free-space preflight margin, asset extraction/copy time, SHA-256 verify time, cold/warm app start to local pipeline ready.
- **Memory:** baseline PSS/RSS/native heap after app start; during asset extraction; after GHOST session load; after detector load; peak during 1/2/5/10-face jobs; per-face incremental; memory after results saved; background/rotation/process-death behavior; capture via `adb shell dumpsys meminfo <pkg>`, `/proc/<pid>/status`/`smaps` as available, Android Studio profiler/logcat timings; detect low-memory reclaim/LMK/OOM.
- **Latency:** per-stage and total for 1, 2, 5, 10 faces, repeated warm runs (at least 5–10 repetitions), cold process start vs warm session; report p50/p90/min/max; separate detection/alignment/swap/blend/save/load times; cancellation request→stop latency between stages/faces; emulator results clearly separated from phone.
- **Thermal/throttling/battery:** repeated 10-face jobs (e.g., 5–10 cycles) while logging battery temperature, thermal status (`dumpsys thermalservice`, thermal zones), CPU frequency/load, battery %/charging/current; note throttling/latency degradation and approximate battery drain; do not claim sustained performance from single run.
- **Error/recovery tests:** airplane mode/offline first launch; no network permission/connection; missing/corrupt private asset -> typed error/no crash; insufficient storage; background/kill during extraction/processing with cleanup on next launch; OOM simulation/real low-memory; inference error/session failure recovery; cancellation temp cleanup; repeated attach/detach.
- **Pipeline copy/memory guidance:** reuse existing `PhotoPreparer` prepared JPEG (≤2560 px, ≤10 MiB) without duplicate decode/re-encode; avoid full-size float/ARGB copies; warp/blend only inverse-mapped ROI around each face into single mutable output bitmap; keep 224/256 crop/mask buffers small and release per face; reuse a single output bitmap and per-job pixel buffers; direct ByteBuffer for ORT target `[1,3,256,256]` and source `[1,512]`; request only output `0`; close `OrtSession.Result`/inputs in `finally`; one GHOST session/process; no ArcFace in APK; no multiple faces in parallel; release preview/old bitmaps; clean temp files atomically; if 2560px peak memory proves too high on target devices, consider lower processing cap only with owner-approved product tradeoff (not decided now).
- **Tentative device classes (hypotheses only, no promise):**
  - **A / candidate target:** arm64-v8a, Android 10+ (API 29+), ≥8 GB RAM, ≥2 GB free storage; likely viable candidate but requires benchmark + thermal/battery pass.
  - **B / borderline:** arm64-v8a, 6 GB RAM; likely memory/LMK/thermal risk with 10 faces; support only if measured acceptable and owner accepts.
  - **C / expected unsupported:** ≤4 GB RAM, 32-bit ABI, low storage, old APIs; likely OOM/poor latency; not targeted without measurement.
  - Actual minimum will be chosen only after physical benchmarks; emulator/device-specific results recorded separately.

---

## 6. Final architecture and contracts (Block 6)

**No components implemented in this phase; contracts only.** Keep single `:app` module/manual DI (`AppContainer`), domain/infrastructure separation, pure Kotlin core, no Hilt/Room/WorkManager/OpenCV.

### 6.1 Mermaid architecture diagram

```mermaid
flowchart TB
    subgraph UI["Presentation (Compose, later phase)"]
        Screen["CastingScreen / Result UI"]
        VM["CastingViewModel"]
    end

    subgraph DOMAIN["Domain (pure Kotlin, no Android/ORT/HTTP)"]
        Effect["Effect / EffectCatalog"]
        Prepared["PreparedPhoto / PhotoPreparer interface"]
        LPP["LocalPhotoProcessor interface"]
        RStore["ResultStore interface"]
        ProcModel["ProcessedPhoto / ResultId / PipelineStage"]
        Errors["LocalProcessingError / FaceRejectReason"]
    end

    subgraph INFRA["Infrastructure / data (Android adapters)"]
        AppC["AppContainer (manual DI)"]
        Photo["AndroidPhotoPreparer / AndroidCameraCaptureStore"]
        LIR["LocalInferenceRuntime\n(single OrtEnvironment + sessions)"]
        MR["ModelRepository\n(manifest, SHA-256, private storage)"]
        ER["EffectRepository\n(private EffectSpec embeddings)"]
        FDE["FaceDetectionEngine\n(approved detector later)"]
        FAE["FaceAlignmentEngine\n(pure Kotlin five templates)"]
        FSE["FaceSwapEngine\n(GHOST ONNX output0)"]
        FBE["FaceBlendEngine\n(pure Kotlin mask/feather/LAB luminance)"]
        LPPImpl["AndroidLocalPhotoProcessor\n(orchestrator + ResultStore impl)"]
        RS["AndroidResultStore\n(private JPEG atomic files)"]
        Assets["Private bundle assets\n(only legally approved files)"]
    end

    Screen --> VM
    VM --> LPP
    VM --> Prepared
    VM --> RStore
    VM --> Effect
    LPP -. implemented by .-> LPPImpl
    RStore -. implemented by .-> RS
    Prepared -. implemented by .-> Photo
    AppC --> Photo
    AppC --> LIR
    AppC --> MR
    AppC --> ER
    AppC --> LPPImpl
    AppC --> RS
    LPPImpl --> MR
    LPPImpl --> ER
    LPPImpl --> LIR
    LPPImpl --> FDE
    LPPImpl --> FAE
    LPPImpl --> FSE
    LPPImpl --> FBE
    LPPImpl --> RS
    MR --> Assets
    LIR --> FSE
    LIR --> FDE
    FSE --> FBE
    FDE --> FAE
    FAE --> FSE
    ProcModel --> LPPImpl
    Errors --> LPPImpl
```

### 6.2 Mermaid processing-flow diagram

```mermaid
flowchart TD
    A["Prepared local JPEG (PhotoPreparer: EXIF fixed, <=2560 px, <=10 MiB)"] --> B["LocalPhotoProcessor.validateInput(effectId, photo file)"]
    B -->|invalid/missing| ERR["Typed LocalProcessingError; cleanup temp; no result"]
    B --> C["ModelRepository.verifyRequiredAssets()"]
    C -->|unbundled/missing/corrupt/low space| ERR
    C --> D["EffectRepository.load(effectId) -> source embeddings"]
    D -->|unavailable/empty| ERR
    D --> E["Uniform random pick ONE source embedding for this job (injectable RNG)"]
    E --> F["FaceDetectionEngine.detect -> DetectedFace[]"]
    F -->|0 faces| ERR
    F --> G["Deterministic sort (score desc, y, x); cap 10"]
    G --> H["Select single source embedding applied to all faces"]
    H --> I["For each face sequentially: check cancellation"]
    I --> J["FaceAlignmentEngine: five-template selection, similarity, 224 crop, inverse matrix, coverage/eye-distance guards"]
    J -->|AlignmentFailed / rejected| SKIP["Record face rejected; continue to next face"]
    J --> K["FaceSwapEngine: RGB [-1,1] NCHW -> single ORT session run output 0 only -> RGB 256"]
    K -->|InferenceFailed/OOM| SKIP
    K --> L["FaceBlendEngine: 256->224 resize, landmark mask + Gaussian feather, optional LAB luminance correction, inverse warp ROI, alpha blend"]
    L --> M["Update mutable output pixels only inside mask; release face buffers"]
    SKIP --> N{"More faces?"}
    M --> N
    N -->|yes| I
    N -->|no, some faces succeeded| O["Write output JPEG via ResultStore temp -> fsync -> SHA/size -> atomic rename"]
    N -->|all faces failed/rejected| ERR
    O --> P["Persist result metadata; cleanup per-job temp/prepared state; return ProcessedPhoto/ResultId"]
    ERR --> Q["Cancellation rethrows; finally releases ORT result/inputs, bitmaps/buffers, deletes temp files"]
```

### 6.3 Contracts and responsibilities

| Component | Responsibility | Inputs -> outputs | Errors / cancellation / memory |
|---|---|---|---|
| **LocalInferenceRuntime** | Own process-wide `OrtEnvironment`; lazy-create single GHOST CPU session (and one approved detector session later); configure ORT 1.28 CPU threads/arena; serialize inference with `Mutex`; close sessions only on runtime shutdown, never on job cancellation. | runtime config + verified model files -> loaded ready engines | `RuntimeInitFailed`, `ModelLoadFailed`, `SessionClosed`, `OutOfMemory`; no session per face; no ArcFace; release result/tensors in `finally`; cancellation checked between stages; ORT run itself non-interruptible. |
| **ModelRepository** | Read private bundle manifest/build config; validate all required assets sizes/SHA-256; free-space preflight; stream-copy from assets to app-private storage with temp/atomic rename; reject missing/corrupt; no network/download; expose only verified file paths/asset bytes. | private bundle manifest/assets -> `VerifiedBundle(version, files, embeddings?)` | `ModelNotConfigured`, `ModelMissing`, `ModelIntegrityMismatch`, `InsufficientStorage`, `StorageFailure`, `OutOfMemory`; cancellable during copy with temp cleanup; never overwrite valid with corrupt; single install per process/job; cleanup orphan temp. |
| **FaceDetectionEngine** | Wrap approved detector (pending R1: SCRFD conditional or MediaPipe backup; YuNet not approved); exact preprocessing, decode, NMS, deterministic sort/cap 10; detect principal/multiple faces; return raw landmarks5 in prepared-image pixel coords. | prepared image pixels -> `List<DetectedFace(order, box, score, landmarks5)>` | `DetectorFailed`, `OutOfMemory`; empty list is valid no-face (processor maps `NoFacesDetected`); no second runtime without R1; close detector result/tensors in `finally`; per-job only. |
| **FaceAlignmentEngine** | Pure Kotlin exact original InsightFace 0.2.1 five-template selection and similarity fit; 224×224 bilinear border-0 crop; 256 target resize; inverse matrix; mapped landmarks/bbox; crop coverage/eye-distance/degenerate checks; optional face reject classification. | `ImagePixels + DetectedFace` -> `AlignedFace(crop224Rgb, target256Rgb, M224, invM224, templateIndex, mappedLandmarks, coverage, eyeDistance, alignmentError)` | `AlignmentFailed`; reject/degrade reasons (`StrongProfile`, `TooSmall`, `BorderCrop`, `LowResolutionCandidate`, `ModerateYawDegraded`; thresholds configurable); skip face; release scratch buffers after blend. |
| **FaceSwapEngine** | Wrap single GHOST ONNX CPU session; validate target/source; RGB `(c/255-0.5)/0.5` NCHW; `run(inputs, setOf("0"))`; denormalize RGB `GeneratedFace256`; no L2/embedding alteration; release result/tensors/inputs `finally`. | `AlignedFace.target256 + SourceEmbedding(512 raw float32)` -> `GeneratedFace256` | `InvalidInput`, `InferenceFailed`, `OutOfMemory`, `SessionClosed`; pre/post cancellation checks; never retain outputs1–8; no multiple model copies. |
| **FaceBlendEngine** | Pure Kotlin: build landmark mask in 224 (hull of mapped bbox/landmarks, erode 5/σ5/border fade 10 configurable; ellipse fallback); optional luminance-only LAB L mean/std correction inside mask; 256→224 bilinear; ROI inverse warp `BORDER_REPLICATE` face/constant-0 mask; alpha composite into mutable output; verify unchanged outside mask. | `MutableOutputPixels + GeneratedFace256 + AlignedFace + BlendConfig` -> `CompositeResult(changedBounds, maskStats)` | `BlendFailed`, `InvalidDimensions`, `OutOfMemory`; no full-size float buffers; no extra segmentation model; per-face buffers released; no color correction outside mask; rejection policy must avoid absurd occluded/strong-profile results. |
| **EffectRepository** | Load verified private `EffectSpec` manifest (13 effect IDs; counts 3/3/1/3/5/3/1/3/1/1/1/1/1 = 27; raw 512 float32 little-endian = 55,296 B + manifest); validate schema/counts/finite; no portraits required at runtime; support owner-authorized replacement assets without pipeline change. | verified manifest/asset stream -> `EffectEmbeddingSet(effectId, List<FloatArray(512)>)` | `EffectUnavailable`, `InvalidManifest`, `OutOfMemory`; uniform random selection once/job by processor RNG; no fallback effect; no final embeddings generated until R3; replacement changes manifest only. |
| **LocalPhotoProcessor** | Orchestrate input validation, asset/effect/runtime load, detect, deterministic sequential multi-face align→swap→blend, score/skip/reject individual faces, max 10, same source all faces, real stage progress, cancellation, temp cleanup, save via ResultStore; no fake results. | `PreparedPhoto + effectId + progress callback` -> `ProcessedPhoto(resultId, outputPath, width, height, effectId, facesDetected, facesSwapped, facesRejected, reasons)` | Sealed `LocalProcessingError`: `ModelNotConfigured`, `ModelIntegrity`, `EffectUnavailable`, `InvalidInput`, `NoFacesDetected`, `NoUsableFace`, `DetectorFailed`, `AlignmentFailed`, `InferenceFailed`, `OutOfMemory`, `StorageFailure`; cancellation rethrows; `finally` releases/cleans; no network/UI/HTTP dependency. |
| **ResultStore** | Persist/delete processed results in app-private storage (`filesDir/results/` or equivalent) with atomic temp write, JPEG/metadata, ResultId opaque handle, cleanup temp/orphans/retention; never external storage/network. | `Generated result JPEG/metadata` -> `ResultId/ProcessedPhoto`; `load/delete/cleanup` | `StorageFailure`, `InsufficientStorage`, `ResultMissing`, `OutOfMemory`; write temp + fsync/close + atomic rename; delete temp `finally`; cleanup stale/orphan results on init/clear; no backup (existing rules exclude app files). |

- **Image validation:** prepared JPEG must exist, be readable, non-empty, correct JPEG bytes, within existing `PhotoPreparer` limits (≤2560 max side, ≤10 MiB), dimensions >0 and consistent with `PreparedPhoto`; do not re-run EXIF/HEIC path; reject corrupt/missing as `InvalidInput`; never create fake placeholder/result. **[E]**
- **Face-reject criteria (policy pending R2):** reject face if detector/alignment fails, landmarks non-finite/degenerate, crop coverage below configurable threshold (~0.75 proposed from border test 0.61), eye distance below configurable threshold (~15–20 px proposed from 9–12 px failures vs 19+ px degraded/supported), strong profile template 0/4 (recommended reject/avoid), or all faces rejected -> `NoUsableFace`/`NoFacesDetected`; warn/degrade for moderate yaw, glasses, beard/facial hair, small group faces, uneven/backlight; mask/hand occlusion cannot be auto-detected without a new approved model -> document limitation and UX warning/manual policy; do not silently produce absurd results; thresholds must be validated on Android/owner photos before finalizing. **[V]/[P]**
- **Progress/cancellation/resource release:** real stage events only (`LoadingAssets`, `Detecting`, `SwappingFace(i,n)`, `BlendingFace(i,n)`, `Saving`); `ensureActive()` before/after stages; blocking ORT run not interruptible; cancellation does not close shared runtime; release per-face aligned/generated/mask buffers; one output bitmap; temp files cleanup; no network.
- **Domain/infrastructure boundary:** domain packages carry no Android/ORT/OkHttp/serialization types (except existing `PreparedPhoto` path/width/height pattern); core/face pure Kotlin; data/Android adapters own Bitmap/files/AssetManager/StatFs; future `CastingViewModel` receives `LocalPhotoProcessor`/`ResultStore` interfaces via `AppContainer`.

---

## 7. HTTP layer removal audit (Block 7)

Current Phase 2 HTTP layer remains present but unused by UI/photo flow; non-negotiable final product is fully local, so this layer must be removed in a later dedicated cleanup phase (not now). Audit from current code at `a1d5e00`:

### 7.1 Remove (when local pipeline/result integration is ready)

- **Dependencies/Gradle:** `libs.okhttp`/OkHttp 5.5.1, `libs.okhttp.mockwebserver` test-only, `libs.kotlinx.serialization.json` if no other usage (currently only remote DTO/JSON grep), `kotlin.serialization` plugin (`alias(libs.plugins.kotlin.serialization)`), `libs.versions.toml` entries if unused, `releaseServerUrl` Gradle property/`releaseServerUrlLiteral`, `SERVER_ENVIRONMENT`/`SERVER_BASE_URL` BuildConfig fields, `User-Agent`/http timeouts config.
- **Manifest/config:** `android.permission.INTERNET` (only app-declared permission currently), `android:networkSecurityConfig="@xml/network_security_config"` and `res/xml/network_security_config.xml` (or replace with no-network policy if needed); adjust `AppManifestTest`/manifest tests to assert no INTERNET/permissions; verify merged manifest (ORT 1.28 has none); keep FileProvider/camera/picker.
- **Source files/modules:** `core/network/{HttpClientFactory,CallAwait,HttpLogger}.kt`; `core/server/ServerConfig.kt`; `data/remote/{KirkifyApi.kt,KirkifyJson.kt,dto/ApiDtos.kt,mapper/NetworkFailureMapper.kt,mapper/ResponseMappers.kt}` (including `BackendStatusMapper`); `data/repository/{HttpUploadRepository.kt,HttpBackendStatusRepository.kt,Unconfigured*.kt}`; `domain/repository/{UploadRepository.kt,BackendStatusRepository.kt}`; `domain/model/{PhotoUpload.kt,UploadError.kt,UploadResult.kt,BackendStatus.kt}`; remove/adjust remote-specific parts of `AppContainer`/`KirkifyApplication`/`AboutScreen` (`BackendBlock`, backend status fields/strings), `CastingScreen` placeholder/strings if replaced by local result flow; `ProcessingState.Uploading/Offline/BackendUnavailable` remove; `ProcessingState.Processing/Result/Error` can be repurposed/adapted for local processing/result/local error; `ResultId` can be reused for opaque local result handle; do not delete local photo flow.
- **Tests:** remove/replace `core/server/ServerConfigTest.kt`, `data/remote/UploadResponseMapperTest.kt`, `data/repository/HttpUploadRepositoryTest.kt`, HTTP/MockWebServer tests; update `AppManifestTest` permission/NSC assertions, `AboutScreenTest`/`CastingScreenTest`/`NavigationTest` expectations for local copy/result flow; keep `Ghost*`/`OnnxManifestTest` and photo pipeline tests; add no-network/manifest/no-INTERNET tests.
- **Docs/notices:** update `README.md` (remove Backend section/HTTPS config), `docs/architecture.md`, `docs/backend-contract.md` mark historical/superseded, ADRs 0003/0008/0009/0010/0011 mark superseded; `NOTICE.md` remove OkHttp/kotlinx.serialization credits if dependencies removed; `docs/building.md` remove backend config/HTTP sections; historical Phase 1/2 reports remain historical artifacts; update privacy strings (no upload/network claims truthful for local processing).

### 7.2 Reuse/keep

- `PhotoPreparer`/`AndroidPhotoPreparer` (gallery/camera EXIF/resize/JPEG/temp cleanup), `CameraCaptureStore`/`AndroidCameraCaptureStore`, `PhotoSourceStore`, `ImageFormatDetector`, `PhotoPreviewDecoder`.
- `EffectCatalog`/`Effect` IDs/labels/order (13 effects), ADR-0002 abstract tile artwork.
- Compose theme/navigation/About layout/Credits (update copy), manual `AppContainer`, `ProcessingState` local states/`PhotoDraft`/`ResultId` as reusable concepts, `BuildConfig.VERSION_NAME/CODE`, backup disabled/security posture, manifest camera FileProvider queries, `PhotoPreparer` max side/JPEG logic.
- ONNX Runtime 1.28 pinned, private model storage helpers/SHA-256, `GhostOnnxEngine` concepts reused/refactored for `FaceSwapEngine`/`LocalInferenceRuntime`; private asset verification pattern.
- New components from report §6: LocalInferenceRuntime/ModelRepository/EffectRepository/detector/alignment/swap/blend/LocalPhotoProcessor/ResultStore; UI result flow later.

### 7.3 When/how

- Dedicated cleanup sub-phase **after** local pipeline and result UI/ViewModel integration are implemented/approved (so the app is never without a working result path); not in Phase 5.2.3. Order: implement local pipeline/UI behind interfaces → remove HTTP usage/wiring → remove deps/permission/config/tests/docs → verify `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease` and merged manifest/no INTERNET/no network libs/airplane-mode offline tests/static dependency check; keep historical docs; update notices. Until then, Phase 2 code remains untouched per constraints. **[V]/[E]**

---

## 8. R1–R8 decision matrix

| ID | Decision | Options | Available evidence | Risks | Recommendation | Status | Conditions to unblock |
|---|---|---|---|---|---|---|---|
| **R1** | Production detector + licence | (a) SCRFD 10G bnkps; (b) MediaPipe Face Landmarker/BlazeFace; (c) YuNet/CenterFace/ULFD/InsightFace variants; (d) no detector approved | SCRFD: 16,923,827 B, opset11/4.23M params, 62 faces/45 images incl profiles/groups, host only; weight InsightFace/antelope non-commercial/unclear. MediaPipe: Apache-2.0 code/model metadata, 3.76 MB bundle, 478 landmarks, tasks-core 34.9 MB/minSdk28/telemetry, no project benchmark, 478→5 mapping needed. YuNet: MIT model file 232 KB, profile misses/extra group face in experiment, WIDER NC-ND/RetinaFace. **[V]/[DT]** | Detector licence/provenance; profile/occlusion failure; second runtime/privacy/telemetry/minSdk; Android ORT untested; profile/group quality; no clean redistribution permission | **SCRFD 10G bnkps CONDITIONAL primary for private owner-only continuation; MediaPipe Face Landmarker backup; YuNet not approved; automatic rejection criterion for models without explicit weight licence+provenance+compatible use.** If strict written clearance required, SCRFD blocked until clarified. | **CONDITIONAL / BLOCKED for public redistribution** | Owner private-use risk acceptance or written licence/training-data clarification for SCRFD; if strict rights, choose MediaPipe only after telemetry/minSdk/5-point/Android validation; no weights/publish in public repo; physical Android test. |
| **R2** | Blending + acceptance/reject thresholds | A landmark mask; B ellipse; C seamlessClone; D soft rect; E luminance/mean-std; reject thresholds | Phase 5.2.2B: A+E_lum chosen visually/metrics; outside-mask 0; identity mean ~0.81; C leaks 135–239k px all 31; strong profiles/occlusions reject; moderate yaw/glasses/beard degraded; thresholds from limited images **[V]/[P]** | Overly strict thresholds reject usable faces; too loose yields absurd results; no automatic occlusion detector; no Android/owner photo validation | Recommend A landmark + Gaussian feather + optional/default luminance-only LAB correction; configurable coverage/eye-distance/size/profile guards; skip failed/rejected face; all fail -> error; manual/owner warning for degraded; thresholds pending calibration | **CONDITIONAL** (algorithm decision closed: A+E_lum; numeric policy pending) | Owner approves color-correction default + reject/degrade policy; validate thresholds on Android + owner-authorized photos; decide whether future occlusion/segmentation model is allowed (not now). |
| **R3** | 27 portrait rights | A keep private with risk acceptance; B verify/licence originals; C verified PD/CC0/permissive replacements; D owner/consented photos; E project-created assets; F disable until cleared | 27 JPEGs 8,877,294 B; 1 PARTIAL metadata (`kirk_0` Gage Skidmore), 26 UNVERIFIED, 0 VERIFIED; `beasts` aggregate README claim only; no source URLs/licences; no embeddings generated **[V]/[DT]/[P]** | Copyright/personality rights; public/commercial release; unverified files; replacement changes identities/endorsement; private APK risk acceptance | **Do not copy/generate embeddings/publish until rights resolved or explicit owner private-only risk acceptance; no automatic substitutions.** Prefer B (clear/licence originals), D/E (owner/consented/project-created) for clean rights; F safest interim; A only private owner risk. | **BLOCKED** | Owner choice/action: verify/licence/clear originals or approve replacements/owner-consented/project-created assets and provide written provenance/licence/consent; or explicit documented private-only risk acceptance for A (still no public release); then generate private embeddings later. |
| **R4** | Pure Kotlin vs OpenCV Android | Pure Kotlin core; OpenCV Android AAR; mixed | Chosen ops implementable/testable in Kotlin; Python/OpenCV reference validates; OpenCV AAR 117–148 MB (4.12–5.1), native/ABI/test/maintenance overhead; pure Kotlin no new native deps; no ARM64 benchmark yet **[V metadata]/[E]/[P]** | Kotlin loops maybe slower on low-end devices; OpenCV bloat/native/ABI/security; implementation correctness must match reference | **Pure Kotlin core recommended; no OpenCV dependency now.** Bitmap adapter only; benchmark pure Kotlin on physical ARM64; OpenCV only as fallback if measured too slow + owner approves dependency. | **DECIDED** (implementation pending later authorization) | If ARM64 benchmark shows unacceptable blend/alignment latency, reopen with measured data/owner approval; golden tests must verify Kotlin math vs reference. |
| **R5** | Private model/embedding packaging | Private APK build-generated assets; AAB/PAD; runtime download; external import | Existing Phase 5.1 Gradle private model staging + SHA/atomic extraction works offline; model APK measured 394.6 MB / installed+extracted ~0.91 GB; AAB/PAD needs Play/services; runtime download violates requirements; no network allowed **[V]/[E]** | Large private APK/storage; duplicate APK asset+extracted copy; accidental public/CI upload; free space; signing/update key; blocked assets cannot be included | **Private APK with external private bundle + SHA-256 manifest + verified extraction; reject AAB/PAD/runtime download; extend existing Gradle mechanism to bundle manifest; no weights/embeddings in Git/CI/public artifacts; only legally approved assets included.** | **DECIDED** mechanism (implementation later; asset inclusion conditional on R1/R3) | Owner approves private bundle directory/key handling; implement manifest/extraction tests in later phase; only include GHOST/SCRFD/embeddings after respective approvals; owner-controlled signing key offline; physical storage/free-space validation. |
| **R6** | Minimum devices / benchmarks | Declare from emulator/host; benchmark physical ARM64; no minimum yet | Emulator synthetic PSS 948–973 MB; host CPU timings only; no ARM64 real-image/thermal/battery data; prepared image ≤2560; 515 MB model + detector/ORT **[V]/[P]** | Wrong minimum could mislead/brick/OOM; thermal throttling; low RAM; storage; missing device classes | **No minimum declared; define/run physical ARM64 benchmark plan (RAM/PSS/init/latency 1/2/5/10 faces/thermal/battery/storage/cancel/OOM/offline); tentative A/B/C classes only; adaptive ROI/low-copy pipeline first.** | **BLOCKED** (plan defined) | Owner provides/authorizes physical ARM64 devices and benchmark phase; measure representative devices; then select minimum with data and owner acceptance. |
| **R7** | HTTP layer removal | Keep Phase 2 seam; remove now; remove later dedicated cleanup | Current HTTP layer unused by UI but present; OkHttp/serialization/deps, INTERNET permission, networkSecurityConfig, ServerConfig/DTO/repos/error states, tests/UI About/README/docs; final product fully local/no unnecessary network **[V]** | Removing before local result flow breaks UX/placeholder; leaving it violates final offline/no-network goal; stale tests/docs; accidental network permission | **Remove in a dedicated later cleanup sub-phase after local pipeline/result UI integration; remove all Phase 2 transport/DTO/config/INTERNET/NSC/repos/errors/tests/docs/notices; reuse photo flow/catalog/manual DI/local result concepts; do not delete anything now.** | **DECIDED** (schedule/timing closed; implementation later) | Local pipeline/result flow implemented and approved first; cleanup checklist + no-INTERNET/no-network dependency tests + airplane-mode validation; preserve historical docs. |
| **R8** | Final strategy for 13 effects | Keep originals private risk; clear/licence originals; replace with verified PD/CC0/permissive; owner/consented; project-created original; disable until cleared | Shared pipeline + EffectSpec/55,296 B embeddings technically viable; 0/27 portraits VERIFIED; no automatic substitution; R3 blocked; ADR-0002 abstract artwork existing **[V]/[DT]/[P]** | Mixing unverified assets; identity/endorsement changes if replacing; user expectations; legal risk; embeddings derived from portraits | **Technical strategy: one pipeline + 13 EffectSpec entries + private precomputed embeddings/manifest; keep 13 slots; replacements require manifest/asset changes only, no pipeline change. Asset strategy: no automatic substitution; prefer R3-B/D/E; R3-A only explicit private risk, R3-F interim disable; final decision blocked on R3.** | **BLOCKED** (technical strategy viable/decided; final assets blocked on R3) | Resolve R3 per effect/file (licence/authorization or replacement/consent/project-created); owner approves named identity/UI labels/endorsement implications; then private embedding manifest generation (not now). |

---

## 9. Concrete plan for the next phase (not started)

1. **Owner decision gate:** resolve/acknowledge R1–R8: detector path/licences (conditional SCRFD private vs MediaPipe backup), reject/degrade thresholds + blend/color default, 27-portrait path (clear/licence/replace/private-risk/interim disable), pure Kotlin confirmation, private bundle directory/signing key, physical ARM64 devices for benchmarks. No implementation until explicit authorization.
2. **Private ARM64 benchmark phase (before implementation promises):** provide/authorize devices; measure install/storage/extraction/load/PSS/RSS/1/2/5/10-face latency/thermal/battery/cancel/OOM/offline for chosen model stack; verify no network/airplane first boot; choose device floor only from data.
3. **Local Android implementation phase (separate authorization):**
   - Implement pure Kotlin core (`FaceAlignmentEngine` all five templates/similarity/warp/resize/inverse; `FaceBlendEngine` landmark mask/Gaussian/LAB luminance/ROI composite) with JVM golden tests against Phase 5.2.2B references.
   - Implement approved detector wrapper + `LocalInferenceRuntime`/single GHOST session/selective output0 + `ModelRepository`/private bundle manifest/extraction + `EffectRepository` (only approved effect embeddings) + `LocalPhotoProcessor`/`ResultStore`/cancellation/progress/reject policy + tests.
   - Implement UI result flow/`CastingViewModel` wiring behind interfaces; private local APK build; emulator/device tests; no HTTP yet if needed until local flow works.
4. **Dedicated HTTP cleanup sub-phase:** remove Phase 2 files/deps/INTERNET/NSC/config/tests/docs/notices as per §7; verify no network permissions/libraries, airplane mode first launch, offline operation, weight-free CI, notices.
5. **Docs/tests/CI/final private packaging:** update notices/licenses per included assets; owner-controlled signing; USB/ADB transfer; verify private APK has no weights in Git/CI/public artifacts; stop before next phase; explicit owner authorization each stage.

---

## 10. Evidence, sources and limitations

### Sources checked (2026-12-15 unless noted)

- **Phase reports/local audits:** `docs/PHASE4-FEASIBILITY-REPORT.md`, `PHASE4.1-MODEL-LEGAL-REVIEW.md`, `PHASE4.2-PERSONAL-USE-MODEL-RESEARCH.md`, `PHASE5.1-ONNX-GHOST-POC.md`, `PHASE5.1.1-GHOST-MODEL-ACQUISITION.md`, `PHASE5.2.1-FACE-PIPELINE-DESIGN.md`, `PHASE5.2.2A-ARCface-COMPATIBILITY.md`, `PHASE5.2.2B-ALIGNMENT-BLENDING-VALIDATION.md`; private audit logs under `~/models/kirkify/experiments/phase5.2.2b/logs/` (`web_portraits_audit.json`, `alignment_results.json`, `pipeline_battery_results.json`, `multiface_results.json`, `yunet_vs_scrfd.json`); private SCRFD graph inspection `logs/scrfd_model_inspection.txt`. **[V]**
- **GHOST:** `https://github.com/ai-forever/ghost` LICENSE Apache-2.0; releases `sber-swap-v2.0`, `arcface`, `antelope` metadata (`scrfd_10g_bnkps.onnx` 16,923,827 B; `glintr100.onnx`; `backbone.pth` 261,223,796 B); issue #88 maintainer statement 2024-01-15 + unanswered ArcFace/antelope/CC BY-NC-SA questions; issue #25 ArcFace dataset unanswered. **[DT]**
- **InsightFace:** README fetched `https://raw.githubusercontent.com/deepinsight/insightface/master/README.md` 2026-12-15: code MIT; training data and models trained with data non-commercial research only; inswapper/buffalo licensing contacts. **[DT]**
- **MediaPipe:** `https://ai.google.dev/edge/mediapipe/solutions/vision/face_landmarker/android` (last updated 2026-12-14, fetched 2026-12-15; 478 landmarks + 52 blendshapes, FaceLandmarker bundle); `https://ai.google.dev/edge/mediapipe/solutions/vision/face_detector/android` (BlazeFace short/full, 6 keypoints, Pixel 6 CPU 2.94 ms/GPU 7.41 ms); `https://github.com/google-ai-edge/mediapipe` LICENSE Apache-2.0; HuggingFace `litert-community/MediaPipe-FaceLandmarker` API metadata license `apache-2.0`, bundle 3,758,596 B HEAD; Google Maven HEAD `tasks-vision:1.4.0` AAR 459,594 B, `tasks-core:1.4.0` AAR 34,908,200 B; Phase 4.2 AAR inspection minSdk 28/telemetry classes. **[V metadata]/[DT]**
- **OpenCV Zoo YuNet:** `https://github.com/opencv/opencv_zoo/tree/main/models/face_detection_yunet` README/LICENSE fetched 2026-12-15: MIT License Copyright 2020 Shiqi Yu, MIT directory, WIDER FACE evaluation, 2023mar/2026may details; WIDER FACE CC BY-NC-ND/RetinaFace/SCRFD relabel per Phase 4.1/4.2. **[V]/[DT]**
- **OpenCV:** `https://raw.githubusercontent.com/opencv/opencv/4.x/LICENSE`/`5.x/LICENSE` Apache-2.0; Maven Central `org.opencv:opencv` metadata latest 5.1.0, AAR HEAD sizes 4.12.0 117,745,028 B / 4.14.0 123,380,341 B / 5.1.0 147,907,333 B (fetched 2026-12-15). **[V metadata]**
- **Local code/docs:** Android `a1d5e00` app code/Gradle/manifest/tests/docs audit; original web `b0eba76` read-only 27-file audit. **[V]**
- **No new weights downloaded** in this phase; no embeddings generated; no production/AOT/HTTP/manifest changes; no original web changes; no rightsholder contacted.

### Limitations

- Not legal advice; no licences/permissions resolved; all GHOST/SCRFD/ArcFace/portrait/MediaPipe/YuNet legal conclusions are evidence/risk notes only.
- No physical ARM64 benchmarks; no Android implementation/emulator real-image test in this phase; performance/memory estimates are host/emulator/structural only.
- Detector SCRFD graph/ORT compatibility inspected host-only; Android ORT 1.28 behavior untested; MediaPipe runtime/5-point mapping untested; YuNet profile/group failures observed on small public-domain battery.
- Portrait audit uses metadata/repo labels; no independent identity authentication, source clearance, consent verification or image-content legal review; 27 files statuses remain provisional pending rightsholder evidence.
- Some metadata facts rely on prior Phase 4.1/4.2/5.2.2A/B verified reports as recorded; official web sources can change after 2026-12-15.
- Recommended architecture/packaging/HTTP removal are designs only; no component implemented; decisions R1/R2/R3/R6/R8 conditional/blocked as shown.

---

## Final decision summary

**Closed/decided (for later implementation subject to owner authorization):** pure Kotlin core (R4), private APK build-generated asset bundle mechanism (R5), HTTP layer removal decision/plan (R7), primary blending algorithm landmark mask + Gaussian feather + LAB luminance correction (R2 algorithm part).

**Conditional:** SCRFD 10G bnkps detector for private owner-only continuation with MediaPipe Face Landmarker backup and no public redistribution clearance (R1); numeric reject/accept thresholds and degraded-warning policy (R2); GHOST generator private-use conditions.

**Blocked:** 27-portrait rights/final effect embeddings and final 13-effect asset strategy (R3/R8); definitive minimum device requirements pending physical ARM64 benchmarks (R6); any public/commercial redistribution/clean weight licence claim (R1/GHOST).

**Next phase (not started, requires explicit owner authorization):** owner decisions + private ARM64 benchmark phase, then separate local Android implementation per report §9, then dedicated HTTP cleanup; no Phase 5.3/next implementation until authorized. **Stop here.**
