# Phase 5.2.6 — Final Architecture & Private-Use Decisions

**Date:** 2026-12-16
**Phase:** 5.2.6 — documentation, read-only audit and architecture/decision closure only.
**Scope:** consolidate the final private-use Android architecture, R1–R8 decision records, quality/reject policy, 13-effect resource strategy, private-bundle packaging, device-compatibility plan, HTTP-removal plan, performance/memory budgets, full planned pipeline, Mermaid diagrams, pending risks and Phase 5.3 entry criteria. **No Android pipeline, production UI/code/dependency/manifest change, HTTP removal, model/photo download/copy, embedding generation, definitive APK signing or Phase 5.3 work is performed.**

**Initial state verified before this phase's docs:**

- Android repo `~/proyectos/kirkify-android`, branch `main`, clean at `aa78d8d1d47ca161338524fcfa3e8c7495b5d36d` (`Validate installed Android ONNX runtime`). Working tree now contains only this report and the README/index update. **[V]**
- Original web repo `~/proyectos/kirkify.me-main`, clean/read-only at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`. **[V]**
- Private models unchanged outside Git: `~/models/kirkify/ghost/ghost_1_256.onnx` 514,902,950 B, SHA-256 `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`; `~/models/kirkify/arcface/backbone.pth` 261,223,796 B, SHA-256 `a566a62357f0c55b679d9ff2f022a294486568be0c00665d39029d0e46a8109b`. No new models/photos downloaded or copied; no final 27 embeddings generated. **[V]**
- Applied rules: `~/proyectos/kirkify.me-main/AGENTS.md` (original web read-only; no changes) and repo/project conventions from prior reports. No production Android source/dependency/APK changes. **[V]**

**Evidence labels:** **[V] Verified/measured**, **[DT] Documented by authoritative third party**, **[E] Estimate/recommendation**, **[P] Pending**, **[B] Blocked**. External-source and legal statements are evidence notes, not legal advice and not permission grants. All earlier reports in `docs/` were read; no earlier report is assumed to match current state without this audit.

**Decision-state definitions used in §O:** **CLOSED** = architecture/technical decision is fixed for later implementation (not implemented in this phase); **CONDITIONAL** = decision fixed with conditions/validation/owner acceptance pending; **BLOCKED** = cannot be finalized until an external/asset/owner prerequisite is resolved; **OWNER APPROVAL REQUIRED** = explicit owner risk/choice decision is required and cannot be made by the agent. No legal/licence decision is marked CLOSED merely because the app is private.

---

## A. Executive summary

**Overall result: Phase 5.2.6 architecture and private-use decision record complete; no implementation authorized. The recommended stack is technically coherent for a bounded private owner-only prototype on the measured POCO device, but legal/licence choices, effect-resource choices, threshold calibration and wider-device evidence remain owner/pending conditions.**

Key decisions:

| ID | Decision summary | State |
|---|---|---|
| **R1** | **SCRFD 10G bnkps is the technically selected primary detector for the private APK, conditional on the owner accepting unresolved InsightFace/antelope weight/dataset licence/provenance risk or obtaining clarification.** MediaPipe Face Landmarker is the backup only after runtime/telemetry/minSdk/478→5 mapping/profile/group/ARM64 validation. YuNet is not approved. No detector is declared legally authorized; no public redistribution clearance. | **OWNER APPROVAL REQUIRED** (technical selection conditional) |
| **R2** | Primary blend is **A landmark mask + Gaussian feather alpha + optional/default luminance-only LAB correction (`E_lum`)**. Admitted / admitted-with-warning / manual-review / automatic-reject policy is defined from Phase 5.2.2B evidence; **no production numeric threshold is invented or frozen** — eye-distance, crop-coverage and profile guards are pending calibration on an authorized Android/device battery with owner acceptance. Per-face reject/skip continues group processing; all-failed -> typed error. | **CONDITIONAL** |
| **R3** | All 27 effect JPEGs remain **0 VERIFIED, 1 PARTIAL (`kirk_0` EXIF hint), 26 UNVERIFIED**; no portraits copied and no embeddings generated. Options A–E are evaluated; no option is chosen for the owner. Default safe posture is to keep unverified effects disabled; private-use risk acceptance is an explicit owner decision, never rights clearance. | **OWNER APPROVAL REQUIRED** |
| **R4** | Final architecture consolidates **LocalInferenceRuntime, ModelRepository, FaceDetectionEngine, FaceAlignmentEngine, FaceSwapEngine, FaceBlendEngine, EffectRepository, LocalPhotoProcessor, ResultStore** in the existing single-module/manual-DI app; pure Kotlin primary for geometry/masks/feather/alpha/LAB/warp; no OpenCV dependency; single persistent GHOST session, sequential faces, ROI-only blend, selective output0. | **CLOSED** (design) |
| **R5** | Private offline bundle mechanism: external private resource directory + versioned SHA-256 manifest; local Gradle staging into ignored build dir; private APK built locally with models built in, private offline signing, USB/ADB transfer; atomic extraction/SHA verification/reuse/corruption repair; distinct dev (no models), private full, and CI weight-free builds; no runtime downloads; no public incomplete APK. | **CLOSED** (mechanism; asset inclusion conditional on R1/R3) |
| **R6** | Only the physical POCO F7 Pro/SM8650 is measured as reference. **No minimum-device or 8/6/4 GB support declaration** is made; those classes require physical device/full-pipeline/thermal/battery/storage tests. POCO reference profile: ~11.37 GB RAM, Android 17/API 37, arm64-v8a, diagnostic peak ~845 MiB PSS/~942–947 MiB VmHWM. | **BLOCKED** (minimum floor; POCO reference measured) |
| **R7** | Remove the Phase 2 HTTP stack (OkHttp 5.5.1, kotlinx.serialization/plugin if unused, MockWebServer tests, `INTERNET`, network security config, ServerConfig/BuildConfig URL fields, `core/network`, `core/server`, `data/remote`, HTTP repositories/DTOs/error/backend states, related tests/docs/notices) in a dedicated cleanup phase **after** local pipeline/UI result flow works. Keep photo flow, EffectCatalog, manual DI, local result concepts, ORT/model helpers; verify no INTERNET/network libs and airplane-mode installed flow. | **CONDITIONAL** (plan fixed; implementation gated on local result flow) |
| **R8** | Technical strategy: **one shared pipeline + 13 `EffectSpec` entries + private 512-d embeddings/manifest** (27×512×4 = 55,296 B raw + versioned manifest; source portraits not required at runtime); effects without authorized resources must be disableable without breaking the app; replacements require manifest/resource changes only, not pipeline code; no quality/traceability sacrifice to keep 13 slots. Final asset strategy depends on R3. | **BLOCKED** (depends on R3; technical strategy defined) |

**Recommended default path (not a substitute for owner decisions):** proceed only after explicit owner authorization with a **bounded private prototype** using the R4 architecture, R5 private bundle mechanism, SCRFD if the owner accepts the documented licence risk (or the MediaPipe backup only after its validation work), **only owner-authorized/consented/public-domain/project-created effect resources or disabled effects**, and **no release outside the owner's devices**. A complete 13-effect app additionally requires R3/R8 resolution, R2 threshold/owner acceptance, full-pipeline/thermal/battery/other-device validation and R7 HTTP cleanup. **Nothing in this phase starts Phase 5.3.**

---

## B. Objective and constraints

**Product requirements carried forward:**

- Native Android **Kotlin + Jetpack Compose** app for the owner's own Android devices; private APK transfer via USB/ADB; source may remain on GitHub; private resources stay outside Git; **no Google Play/public distribution**.
- **Fully local/offline on-device processing**, including first launch; **no servers/backend/VPS/external APIs/paid services/telemetry/accounts**; **no runtime model downloads**; no photo upload.
- Private models/resources built into a locally built private APK and validated; **no weights/photos/embeddings/private APK in Git, GitHub Actions artifacts, Releases or any public artifact**; CI remains weight-free.
- Keep 13 original effects if viable, but **do not sacrifice quality/traceability or claim rights to keep 13 slots**; an effect without authorized resources must be able to remain disabled without breaking the app.
- Private personal use does not resolve copyright, dataset, weight, personality/publicity or training-data terms; the **owner makes final licence-risk/asset decisions**. This report is not legal advice.
- Reliability/quality: avoid ghost eyes/obvious deformation; conservative reject/warn/manual-review policy; real progress/cancellation/cleanup; no fake results; no production changes in this phase.

**Explicitly not done in Phase 5.2.6:** no local face pipeline implementation; no detection/alignment/blending/definitive processing; no production UI/source/dependency/manifest/APK changes; no HTTP removal; no model/photo download or copy; no final 27 embeddings; no definitive private APK signing/build; no Phase 5.3; no original web repo changes; no telemetry/external services; no public resource publication. Read-only audits and documentation only. **[V]**

---

## C. Demonstrated technical state

### C.1 Evidence chain (measured vs unmeasured)

| Phase | Verified result | What it demonstrates | What it does not demonstrate |
|---|---|---|---|
| **5.1 / 5.1.1** | ORT Android **1.28.0** pinned (no telemetry/provider/permissions in AAR/merged manifest); private `ghost_1_256.onnx` contract: inputs `target` [1,3,256,256] + `source` [1,512] float32; output0 [1,3,256,256] + 8 intermediates; metadata/load/inference on API 36 x86_64 emulator with synthetic/real model; no network permissions. **[V]** | Runtime/model contract and private integrity/storage foundation | Physical-device performance, real face-swap pipeline, visual output quality |
| **5.2.2A** | Original GHOST ArcFace encoder (`backbone.pth`) compatibility gate **PASS**: original preprocessing (224 SCRFD, 5-pose alignment, raw 512-d no L2) matches GHOST ONNX with real embeddings; PyTorch vs ONNX ~1e-5; outputs finite; visual identity preserved on raw crops. **[V]** | Embedding space/normalization/encoder compatibility for offline embedding precompute | Android latency/memory, final 27 embeddings, side-profile robustness, full composite/13 effects, licensing clearance |
| **5.2.2B** | Five original InsightFace 0.2.1 224 templates reproduced/validated; SCRFD 10G host test detected **62 faces/45 face-containing images** (including real profiles/groups; `aldrin_b` no face); YuNet candidate **61 faces/43 images**, missed both profiles, extra face in one group, pose disagreement under hand occlusion; alignment across roll ±15–45°, moderate yaw, border/small/tiny cases; GHOST 31-case battery; **A landmark mask + Gaussian feather + E_lum** chosen; outside-mask changed pixels **0** for A/B/D/E; seamlessClone leaked 135–239,303 px in all 31 cases; multi-face 2/5/7 deterministic, masks disjoint, per-face skip works; 27 JPEGs audit 0 VERIFIED/1 PARTIAL/26 UNVERIFIED. **[V]** host | Detector comparison, alignment/blending quality evidence, reject/degraded cases, multi-face policy, portrait audit | Android implementation/latency/memory; owner photos; automatic occlusion/glasses/beard detection; final 27 embeddings; legal clearance |
| **5.2.3** | Production-readiness audit + R1–R8 baseline: pure Kotlin core; private APK bundle mechanism; HTTP removal plan; SCRFD conditional primary, MediaPipe backup, YuNet not approved; 27 portraits unverified; no minimum device declared. **[V]/[DT]** | Baseline decisions and risks | Implementation; physical benchmarks; asset/licence resolutions |
| **5.2.4** | Physical **POCO F7 Pro** (`24117RK2CG`, SM8650, arm64-v8a, Android 17/API 37, 11,367,916 kB RAM, Adreno 750) via isolated `app_process`: GHOST warmed median **414.70 ms**, p95 **418.70 ms**, sustained median 413.18 ms, peak shell PSS **833,371 kB (~814 MiB)** / VmHWM 887,516 kB (~867 MiB); GHOST-only sequential multi-face medians 450.09/918.75/2,344.90/4,731.30 ms for 1/2/5/10 faces (not full pipeline); SCRFD totals 320 **76.4–78.3 ms**, 480 171.6–172.2, 640 **295.1–296.2 ms**, 960 672.6–677.4; counts matched host reference; airplane mode; thermal status 0; APK install blocked by MIUI then. **[V]** | Real ARM64 ONNX Runtime CPU viability of GHOST/SCRFD on this POCO; measured budgets; thermal/battery indicators | Full Android pipeline; installed-app extraction/storage; other devices; long soak/unplugged battery |
| **5.2.5** | Real experimental APK installed after screen awake/unlocked: **364,666,010 B**, package `com.ghostalex07.kirkify.installedvalidation`, no permissions/INTERNET, arm64-v8a; real compressed AssetManager extraction GHOST **2,497.56 ms** / SCRFD **112.17 ms**, SHA verified, atomic move; reuse verified; same-size SCRFD corruption detected/repaired **97.98 ms**; installed GHOST warmed median **467.30 ms (run B) / 442.96 ms (run A)**, p95 **470.36/464.62 ms**, sustained median 468.72/463.99 ms; peak PSS **865,735 kB (~845 MiB)**, peak VmHWM **964,136 kB (~942 MiB)** (run A PSS 863,898 / VmHWM 969,400 ~947 MiB); SCRFD 4 images × 4 sizes counts matched host, total medians run B 320 69.8–72.0, 480 199.1–200.3, 640 340.8–343.0, 960 780.3–784.1 ms; run A 320 69.9–78.5, 480 170.4–171.4, 640 294.6–296.5, 960 674.8–678.7 ms; 286 inference runs no crash/OOM/timeout; background→foreground same session worked; airplane mode/no network; app uninstalled/device restored. **[V]** | Installed Android process, true AssetManager extraction/SHA/corruption/space logic, installed memory/latency/stability/lifecycle, offline no-INTERNET behavior | Full face pipeline, production Compose baseline, other devices, long unplugged soak, physical low-disk, cancellation/OOM injection |

### C.2 Measured constraints that shape the final design

- **POCO reference only:** SM8650/Android 17/API 37/arm64-v8a; 11,367,916 kB RAM; ~382 GB free `/data` initially; no other SoC/API/RAM-class evidence. **[V]**
- **Installed memory is substantial:** diagnostic Activity baseline PSS ~31–34 MB; SCRFD session after load ~157–168 MB PSS; GHOST after load ~729 MB PSS; peak after warmed/sustained GHOST ~845 MiB PSS / ~942–947 MiB VmHWM; after session+ORT close residual ~267–274 MB PSS until process exit/force-stop. Compose UI/preview/full-pipeline buffers will add to this and are unmeasured. **[V]/[P]**
- **Installed latency variability:** GHOST 443–467 ms median across two installed runs; SCRFD 640 295–343 ms; run B slower on larger SCRFD with warmer device/lower sampled CPU frequencies; no thermal status throttle event; not causally isolated. **[V]/[P]**
- **No full Android pipeline exists:** detection→alignment→GHOST→inverse→blend→save has not been implemented or timed as one Android flow; host Phase 5.2.2B timings are not phone timings. **[V]/[P]**

---

## D. R1 — Detector decision

### D.1 Comparison (code licence / weight licence / datasets kept separate)

No new detector weights were downloaded in Phase 5.2.6. Existing evidence from Phase 5.2.2B/5.2.3/5.2.4/5.2.5 is used. For candidates not run on the POCO (MediaPipe, YuNet), **POCO latency and memory are unmeasured and are not claimed or used as if measured**; they remain pending validation. SCRFD has real POCO measurements.

| Candidate | Quality evidence (profiles/yaw/occlusion/small/group), landmarks | Size / Android compatibility / measured POCO runtime | Code licence | Weight/model licence | Training-data provenance | Private-use assessment | Redistribution restriction |
|---|---|---|---|---|---|---|---|
| **SCRFD 10G bnkps** (`scrfd_10g_bnkps.onnx`; official GHOST `antelope` release) | Host 5.2.2B: **62 faces / 45 face-containing images**, including real left/right profiles; group 7/7; only `aldrin_b` no face; occlusion geometry derived, no occlusion-quality guarantee; 5-landmark output; direct order compatible with all 5 GHOST templates; profile target quality still degraded/reject for GHOST. Real POCO 5.2.4/5.2.5: counts matched host reference for 4 images × 4 sizes (single, profile resolution-sensitive, 7-face crew, no-face). **[V]** | ONNX **16,923,827 B**, opset11, 158 nodes, 4,225,835 parameters; dynamic input `[1,3,?,?]`, 9 outputs; ORT Android 1.28 CPU verified real on POCO: session create ~24–45 ms; total 320 ~70–78 ms, 480 ~170–200 ms, 640 ~295–343 ms, 960 ~675–784 ms; diagnostic SCRFD memory checkpoints ~157–169 MB after load / ~339–409 MB after runs PSS (not full pipeline); ~16.9 MB extra asset. **[V]** | GHOST wrapper repo Apache-2.0; InsightFace library code MIT. **[DT]/[V]** | Release body calls it “detection insightface model”; InsightFace README says models/training data are **non-commercial research only**; GHOST issue #88 ArcFace/antelope questions unanswered; FaceFusion asset metadata/licence not a permission from rightsholder. **[DT]/[P]** | Not documented in release; likely InsightFace/WIDER/RetinaFace-type data under non-commercial/research policy, not verified; no rightsholder clarification. **[DT]/[P]** | **CONDITIONAL private owner-only use** if owner accepts unresolved weight/dataset/licence risk; not a legal authorization; obtain clarification if strict. **[DT]/[P]** | **No public/commercial redistribution permission demonstrated**; keep out of public APK/CI/Releases; private bundle only. |
| **MediaPipe Face Landmarker / BlazeFace** (Google) | Official docs: FaceLandmarker bundle ~**3,758,596 B** with face detector + 478 3D landmarks + 52 blendshapes; BlazeFace alone has 6 keypoints and is insufficient for GHOST 5-point alignment; no project experiment for profile/yaw/occlusion/small/group or 478→5 mapping; requires validating derived eye corners/centers, nose, mouth corners against all five templates. **Not technically validated in this project.** **[DT]/[P]** | Requires second runtime not present now: `tasks-vision:1.4.0` AAR 459,594 B + `tasks-core:1.4.0` AAR 34,908,200 B (ARM64 native ~17 MB); latest `tasks-core` **minSdk 28** > current minSdk 26; earlier AAR inspection found `RemoteLoggingClient`/Google `datatransport` telemetry classes requiring stripping/audit/disable; **no POCO latency/memory measured**. **[V metadata]/[DT]/[P]** | MediaPipe repo **Apache-2.0**. **[DT]** | FaceLandmarker model-card metadata `license: apache-2.0`; BlazeFace/FaceMesh model cards Apache-2.0 per prior audit; third-party notices/consent/training provenance documented in model cards; not independently legally cleared for project distribution. **[DT]/[P]** | Model cards describe consented/third-party data; not fully audited by project; must retain notices and verify bundled submodels. **[DT]/[P]** | **Private use with Apache-2.0 notices possible after validation**; no project validation/permission claim yet; second runtime/telemetry/minSdk work required. **[DT]/[P]** | Apache-2.0 generally permits redistribution with notices, but telemetry stripping/privacy/notices and model-card obligations must be resolved; no clearance claimed. |
| **YuNet** (`face_detection_yunet_2023mar.onnx` / `2026may`) | Host 5.2.2B: **61 faces / 43 images**; missed both real profile images (`bigfoot_profile`, derived mirror), found extra 6th face in `sts80_breakfast` vs SCRFD 5, mis-selected pose on derived hand-occlusion image; direct 5-landmark order compatible when detected; smaller/weaker profile/occlusion/group reliability. Real POCO: unmeasured. **[V]/[P]** | ONNX **232,589 B** (2023mar; 2026may 229,738 B), opset11, 106 nodes, ~53k params; runs in existing ORT Python/Android 1.28 expected, **Android/POCO not tested**; needs own 640 decode/NMS/preprocess. **[V]/[P]** | OpenCV Zoo model directory **MIT** (Copyright 2020 Shiqi Yu); source `ShiqiYu/libfacedetection.train` MIT/BSD-3. **[DT]/[V]** | Model directory explicitly MIT; **weight-file vs dataset distinction:** training data WIDER FACE **CC BY-NC-ND**; labels relabelled using InsightFace RetinaFace/SCRFD — dataset/derivative risk unresolved. **[DT]/[P]** | WIDER FACE evaluation data + RetinaFace/SCRFD relabelling; not a clean dataset provenance record. **[DT]/[P]** | **NOT APPROVED** for production: profile/group/occlusion failures are technical blockers independent of licence; private risk acceptance cannot fix detection misses. **[V]/[DT]** | Model file MIT permits redistribution with notice, but dataset/derivative caveat unresolved; do not treat MIT as full clearance. |
| **Other local detectors (CenterFace, Ultra-Light-Fast-Generic, InsightFace RetinaFace/SCRFD 2.5G/buffalo_l, BlazeFace alone)** | No project profile/group/occlusion experiments for CenterFace/ULFD/other InsightFace variants; CenterFace old/7.3 MB; ULFD has no landmarks and needs separate 5-point model; InsightFace variants same non-commercial policy and extra/unneeded models; BlazeFace alone lacks separate left/right mouth-corner geometry. **No additional detector is technically justified** without a demonstrated profile/group/occlusion need and its own validation. **[DT]/[P]** | ULFD needs extra landmark model; InsightFace packs add unused models; CenterFace larger than YuNet; BlazeFace needs companion landmark model/MediaPipe runtime. No POCO data. **[DT]/[P]** | Respective repo licences (MIT/Apache/InsightFace wrapper). **[DT]** | CenterFace/ULFD WIDER-dataset caveats; InsightFace model policy non-commercial; no clean redistribution. **[DT]/[P]** | Not viable as primary on current evidence. **[DT]** | Not selected; no rights claim. | Unresolved/public restriction; no reason to add dependency. |

### D.2 Separate conclusions required by R1

- **Technical viability:** SCRFD 10G bnkps is the only detector experimentally validated by this project across frontal/rotated/profile/group cases and matching host reference on the POCO with real Android ORT 1.28 CPU execution. MediaPipe is a plausible backup only after its own runtime/telemetry/minSdk/mapping/profile/group/ARM64 validation; YuNet failed profile/occlusion/group tests and is not suitable for the production path without remediation.
- **Licence risk:** SCRFD's **code wrappers** (GHOST/InsightFace) and **weight release** are not the same thing; InsightFace's non-commercial/research model policy and unanswered GHOST issue questions leave weight/dataset licence unresolved. MediaPipe's Apache-2.0 code/model-card metadata is cleaner on that axis, but runtime telemetry/minSdk/notices must be handled and does not automatically validate model quality. YuNet's MIT model directory does not erase WIDER CC BY-NC-ND/RetinaFace provenance risk. No detector is declared legally authorized.
- **Private-use recommendation:** **SCRFD 10G bnkps — CONDITIONAL primary for private owner-only APK**, if the owner explicitly accepts the documented unresolved licence/provenance risk or obtains written clarification; keep it private/out of Git/CI/public artifacts. If the owner requires strict written clearance, SCRFD is **BLOCKED** until clarified/licensed; then MediaPipe Face Landmarker becomes the backup path after validation (do not substitute silently).
- **Redistribution:** no detector has demonstrated clean public/commercial redistribution clearance. Keep all detector assets private/outside Git; do not publish APKs/weights/CI artifacts.

### D.3 Decision record R1

- **Decision:** Technically select **SCRFD 10G bnkps** as primary for a private owner-only APK, conditional on owner licence-risk acceptance/clarification; MediaPipe Face Landmarker as backup after validation; YuNet and other unvalidated detectors not approved; no legal clearance implied.
- **Evidence:** Phase 5.2.2B SCRFD vs YuNet experiment; Phase 5.2.3 licence audit; Phase 5.2.4/5.2.5 real POCO SCRFD latency/counts/memory; Phase 5.2.5 installed app AssetManager extraction/SHA for SCRFD. **[V]/[DT]/[P]**
- **Risk:** Unresolved InsightFace/antelope weight/dataset licence; profile targets still degrade/reject output; no automatic occlusion detector; MediaPipe backup adds runtime/telemetry/minSdk/478→5 uncertainty; YuNet misses profiles/extra face; public redistribution blocked.
- **Dependencies:** Owner acceptance or written SCRFD licence/provenance clarification; if strict rights, MediaPipe validation (runtime, telemetry stripping, minSdk 28 decision, 478→5 mapping, profile/group/POCO benchmarks); R4 detector contract and R5 bundle inclusion; no weights in Git/CI.
- **Required action:** Owner chooses SCRFD-risk acceptance vs strict-clearance/MediaPipe path; record decision; if SCRFD approved, include only in private bundle with notices/provenance/SHA manifest; if MediaPipe chosen, perform a separate authorized validation before implementation.
- **Approver:** Owner (licence-risk/business decision) with technical lead confirmation of technical selection; legal counsel if strict rights required.

---

## E. R2 — Quality and rejection thresholds

### E.1 Evidence-based classification policy (no invented production numbers)

Phase 5.2.2B evidence is the basis; these are **policy rules and provisional guards**, not final calibrated numeric thresholds.

| Class | Criteria / observed evidence | Required behavior | Threshold status |
|---|---|---|---|
| **Admitted** | Clean frontal faces, in-plane roll/vertical tilt ±15–45° (tested; >45° untested), well-lit/usable resolution; alignment succeeds without degenerate transform; environment/face reasonably clear. Host identity cos ~0.81–0.92 on clean cases; outside mask unchanged. **[V]** | Process normally; may still show normal result preview. | No numeric guard needed beyond detection/alignment success; profile/eye/coverage guards still apply. |
| **Admitted with warning** | Moderate yaw (pose1/3: partially retained identity/profile-like/ghosted); glasses (frames/eyes/mouth can merge/ghost); beard/facial hair (texture merge); fringe/hairline artifacts; uneven/backlight (E_lum helps); small/group faces (~28–39 px eye distance measured on crew, small derived 19 px); mild border/low-res above reject floor. **[V] host** | Allow processing but surface explicit degradation warning and result review/discard; do not claim clean quality; consider stronger warning for multi-face group. | Numeric boundaries **pending calibration** (eye-distance/crop/pose context); policy categories accepted provisionally. |
| **Manual review** | Hard cases that cannot be reliably auto-classified without an approved extra model: possible mask/hand occlusion, strong glasses/beard/lighting ambiguity, borderline profile/small/border, or user-visible suspicious result. Phase 5.2.2B explicitly has **no automatic occlusion/glasses/beard detector**; occlusion/mask/hand cases produced absurd smears. **[V]/[P]** | Do not silently deliver as normal success: show explicit warning/preview requiring user confirmation/discard (or test-phase owner review); if occlusion/mask/hand is identified, prefer reject/avoid. Do not add a new segmentation/occlusion model without separate approval. | No automatic classifier/threshold approved; manual-review policy pending owner UX acceptance. |
| **Automatic reject** | (a) No face detected (`NoFacesDetected`; host `aldrin_b`); (b) detector/alignment failure, non-finite/degenerate landmarks/matrix; (c) **strong profile target pose 0/4** (host `bigfoot_profile`/derived mirror produced ghosted/warped poor output despite misleading cosine); (d) tiny/very-low-res faces (observed 9.4 px/11.5 px eye distance failed; 12.5/14 px small profiles failed/poor); (e) severe border crop (observed 0.61 inside crop/0.386 black border degraded); (f) per-face inference/error/OOM and all-fail job cases. Mask/hand occlusion is observed reject/avoid but cannot be auto-detected without a new model; use manual-review/reject when identified. **[V]/[P]** | Reject individual face or job; skip rejected face in group; never produce/save absurd face in an automatically rejected path; typed error if all faces fail. | Final numeric floors **pending calibration**; working hypotheses only from limited host samples: eye-distance ~15–20 px guard (fail <~15, warn/small at ~16–20), crop coverage ~0.75 proposed from 0.61 failure, pose template 0/4 reject; **do not freeze these as production constants without calibration**. |

### E.2 Calibration and measurement plan (required before thresholds are final)

1. **Authorized calibration battery:** owner-authorized/consented photos + public-domain/CC0/derived cases covering frontal, unmirrored left/right profiles, moderate yaw, roll ±15/30/45 and beyond, glasses, beard/facial hair, fringe, mask/hand occlusion (authorized/derived), small/tiny/group (1–10 faces), border-cropped, high/low resolution, uneven/backlight, varied skin tones/ages/lighting; no private unknown-rights photos; keep private/outside Git.
2. **Label ground truth:** per face: pose/template, approximate yaw/roll, eye distance in prepared-image pixels, crop inside fraction/black-border fraction, resolution, occlusion/glasses/beard/lighting labels, human quality classification (supported/degraded/reject, ghost-eyes/mouth, obvious deformation yes/no). Human review preferred; single-agent visual review is not a formal perceptual study.
3. **Run on device pipeline:** compute feature values (eye distance, coverage, template index, detector score, alignment residual, mask overlap, color/lighting stats) and outcomes on POCO first; calculate false-accept (absurd/ghost output admitted) and false-reject rates per rule; choose conservative thresholds maximizing avoidance of ghost eyes/deformation without excessive rejection; validate across image resolutions/devices.
4. **Freeze versioned config + tests:** thresholds in a versioned `QualityPolicy`/manifest with documented provenance; golden/replay tests on authorized fixtures; owner approves default thresholds and warning/manual policy; changes require re-calibration.

### E.3 Per-face reject in groups

- Detect all faces in one pass; sort deterministically by score desc, then bbox top y, then left x; cap at 10.
- Evaluate quality/reject **per face**. Process only valid faces sequentially with the **same single source embedding** chosen once per job; rejected/failed faces are **not swapped** (their source pixels remain untouched/bit-identical outside successful masks); record per-face rejection reason and counts `facesDetected`, `facesSwapped`, `facesRejected` + reasons/warnings.
- If **at least one face succeeds**, save the result with clear warning/metadata about skipped faces; do not abort the whole group because one face failed. If **all faces fail/reject**, return typed `NoUsableFace`/job error and no result file. Cancellation still stops between faces and cleans temp/output; no silent retry/substitution. **[V] host multi-face skip evidence**

### E.4 Decision record R2

- **Decision:** A landmark mask + Gaussian feather + luminance-only LAB correction (`E_lum`) as primary; admitted/admitted-with-warning/manual-review/automatic-reject policy as above; per-face skip/continue group behavior; numeric thresholds pending calibration and owner approval.
- **Evidence:** Phase 5.2.2B 31-case blend battery (outside-mask 0; A/E_lum metrics), difficult-case table, multi-face skip test; Phase 5.2.3 R2 audit. **[V] host**
- **Risk:** Too-loose thresholds admit ghost eyes/obvious deformation; too-strict rejects usable faces; occlusion/glasses/beard not automatically detectable; limited host image battery, no owner photos/Android calibration; warning fatigue/UX; color correction preference subjective.
- **Dependencies:** Authorized calibration battery/owner review; R4 `FaceAlignmentEngine` diagnostics (eye distance/crop coverage/template/alignment error) and `FaceBlendEngine` metrics; R6 device tests; owner UX acceptance for warnings/manual review.
- **Required action:** Implement R2 diagnostics and configurable policy in later authorized phase; run calibration on Android/POCO and owner-authorized photos; owner approves thresholds, E_lum default and manual-review behavior; add regression tests; do not ship hard-coded uncalibrated thresholds.
- **Approver:** Owner (quality/color/manual-review acceptance) + technical lead (calibration evidence); no Phase 5.3 implementation until authorized.

---

## F. R3 / R8 — 27 portraits and 13 effects

### F.1 Read-only audit (no copying/downloading/generation)

Current read-only audit of original web repo (`~/proyectos/kirkify.me-main`, `b0eba76`) confirms **27 JPEGs, 13 effect directories, 8,877,294 bytes**, matching prior audit. No source URLs/licence file/model release per file was found in the web repo. Status definitions: **VERIFIED** = licence/authorization verified; **PARTIAL** = attribution/provenance hint only; **UNVERIFIED** = no verifiable licence/source. **[V]/[DT]**

| Effect ID | Files | Bytes | Status summary |
|---|---:|---:|---|
| `kirk` | 3 | 4,001,377 | **0 VERIFIED**; `kirk_0` **PARTIAL** (EXIF Artist/Copyright hint `Gage Skidmore`, no exact URL/licence/model release); `kirk_1`, `kirk_2` UNVERIFIED |
| `beast` | 3 | 829,132 | All UNVERIFIED; README aggregate Wikimedia CC BY-SA claim only (no file pages/authors/versions) |
| `tamames` | 1 | 71,291 | UNVERIFIED |
| `speed` | 3 | 623,655 | All UNVERIFIED |
| `willyrex` | 5 | 1,141,787 | All UNVERIFIED (one XMP Picasa hint only, no licence) |
| `netanyahu` | 3 | 541,492 | All UNVERIFIED |
| `vegeta777` | 1 | 166,023 | UNVERIFIED |
| `vinicius` | 3 | 619,685 | All UNVERIFIED |
| `yamal` | 1 | 128,600 | UNVERIFIED (Canon EXIF, no author/licence) |
| `rosalia` | 1 | 575,558 | UNVERIFIED |
| `elonmusk` | 1 | 123,139 | UNVERIFIED (Canon/Photoshop EXIF, no author/licence) |
| `rubius` | 1 | 17,617 | UNVERIFIED |
| `listo` | 1 | 37,938 | UNVERIFIED (commit mention “provided” only; no licence) |
| **Total** | **27** | **8,877,294** | **0 VERIFIED, 1 PARTIAL, 26 UNVERIFIED** |

No portraits were copied, no embeddings generated, no identities independently authenticated, no rightsholder contacted. Personality/publicity rights are separate from copyright; repo MIT code does not grant photo rights. **[V]/[DT]/[P]**

### F.2 Options A–E

| Option | Technical viability | Effort | Quality | Compatibility with 13 effects | Rights | Portrait replacement need |
|---|---|---|---|---|---|---|
| **A. Verified-license compatible photos** | New portraits can be run through same offline source-embedding pipeline; no runtime portrait needed. | Medium–high: per-file source/permission verification, attribution/licence records, model/personality review, new embeddings/manifest. | Controllable; depends on chosen portraits; verify embedding identity compatibility and raw 512-d normalization. | Preserves 13 named effects only where verified photos genuinely represent the intended person/semantic; otherwise labels/identities must change honestly. | Stronger copyright position if exact licence verified; publicity/personality/model-release rights still need review; attribution/share-alike compliance if applicable. | **Yes** for replaced files/effects; manifest-only change for pipeline. |
| **B. Own / consented photos** | Same shared source-embedding pipeline; owner/consenting friends/family provide photos with written consent/scope. | Medium: consent records, photo quality/selection, embeddings/manifest. | High because owner controls capture/lighting/resolution; avoid lookalikes/impersonation. | Mechanics preserved for 13 slots; **named public-figure identities change** unless consent from that person; names/effects may need rename/re-scope. | Strongest consent/privacy position if written consent covers use/storage/private-device scope; no public distribution. | **Yes**; new identities/labels; source images remain private. |
| **C. Original project-created assets** | Commission/own original portraits/characters (consenting models/photographer or original illustration/rendered characters with clear ownership/terms; no AI imitation of protected real person). | Medium–high: design/creation/licence of tools/consent records. | Can be high/controlled; may not match original named celebrity effects. | 13-slot mechanics preserved; identities/semantics change unless intended as new original effects; must disclose. | Clearest copyright/consent if properly documented; verify tool/model asset licences; no real-person likeness rights issue for original characters. | **Yes**; all replaced assets/embeddings; no real-portrait rights claim. |
| **D. Keep effects disabled until authorized** | `EffectRepository` marks effect unavailable; shared pipeline remains functional for authorized resources; disabled effect returns typed `EffectUnavailable`/disabled UI without crash/fake result. | Low–medium: UI disabled state, manifest status flags, tests; no asset generation needed now. | Quality unchanged for enabled effects; no low-quality substitute; cannot deliver unverified effects. | 13 IDs remain in catalog/config, but some/all disabled; future replacements require manifest/resources only; **safest interim posture**. | No unverified portraits/embeddings included; avoids rights risk during development. | No replacement needed until owner selects assets; later replacement by manifest/assets. |
| **E. Keep private resources with explicit owner risk acceptance** | Original 27 JPEGs + offline precomputed embeddings + private APK only; same pipeline; no redistribution/public artifact. | Low: owner risk acceptance record + private embedding generation later after authorization. | Preserves original named source identities most closely; visual quality validated separately per pipeline. | Full 13-effect mechanics and original identities possible privately. | **Rights remain unresolved** (copyright/publicity/model dataset caveats); explicit owner risk acceptance only, never described as licensed/cleared; no sharing outside owner's devices/public release. | **No** for private experiment; still keep private/provenance hashes. |

- **Do not sacrifice quality or traceability to keep 13 effects artificially:** do not use unknown replacements or silently rename identities; if an effect lacks authorized resources, keep it disabled with clear UI/error; preserve exact effect IDs/order for configuration where feasible, but semantic labels must remain truthful. **Owner must choose/act; agent does not decide legal risk acceptance.** Default safe interim posture recommended: **Option D** until owner decides A/B/C/E (or a mixed per-effect strategy).

### F.3 Shared pipeline, EffectSpec and embedding manifest (defined, not generated)

- **Uniform pipeline:** `LocalPhotoProcessor` handles all effects; no effect-specific code/model. `EffectSpec(effectId, displayName, availability/status, sourceEmbeddings)` maps to the 13 fixed effect IDs; original source-vector counts are `kirk 3, beast 3, tamames 1, speed 3, willyrex 5, netanyahu 3, vegeta777 1, vinicius 3, yamal 1, rosalia 1, elonmusk 1, rubius 1, listo 1` = **27**.
- **Embeddings:** each source face is a raw **512-d float32 little-endian** vector from the validated original GHOST ArcFace preprocessing (`raw no-L2`), exact compatibility model/preprocessing version recorded; raw payload **27 × 512 × 4 = 55,296 bytes** plus **versioned manifest** (JSON/schema or binary header as approved later). Manifest must include: schema/bundle version; effect IDs/order/display metadata/availability status; per-effect vector count and offsets/lengths; embedding file size and SHA-256; model/preprocessing version hashes (GHOST/encoder pipeline); finite/count validation; provenance fields (source description, licence/consent/risk-acceptance status, attribution notes; never claim verified when it is not); optional authorized thumbnails metadata (procedural artwork may remain separate). Source JPEGs are **not required at runtime** once embeddings are generated; private source/embedding files stay outside Git/CI/public artifacts.
- **Behavior:** validate schema/counts/finite floats/SHA-256; uniform random selection of **one** source embedding per job using injectable RNG, applied to all target faces; disabled effect -> typed `EffectUnavailable`/no fallback; replacing assets or disabling one effect updates manifest/resources without pipeline code change. No final 27 embeddings generated in this phase; no private JPEGs copied.

### F.4 Decision records R3 and R8

**R3 — 27 portrait rights/asset decision**

- **Decision:** Audit complete (0 VERIFIED/1 PARTIAL/26 UNVERIFIED); present options A–E; **do not include unverified portraits/embeddings in any build or generate final embeddings without explicit owner decision/rights action**; recommend Option D as safe interim default; owner chooses clearance/replacement/consent/original/risk-acceptance/mixed strategy.
- **Evidence:** Read-only repo audit 27 files/13 effects/8,877,294 B; prior 5.2.3/5.2.2B audits; metadata hints only (`kirk_0`, README `beasts`, etc.); no source/licence manifest. **[V]/[DT]/[P]**
- **Risk:** Copyright/personality/publicity/model-release infringement; contamination from unverified images; embeddings are derived data; replacements change named identities/endorsement; owner may need public-release clearance later.
- **Dependencies:** Rightsholder/licence/consent evidence for A/B/C; owner written risk acceptance for E; UI disabled state for D; private manifest/embedding generation phase; R8 technical strategy.
- **Required action:** Owner chooses option per effect/file and records licence/consent/risk decision; verify and store provenance hashes/attribution privately; if D, mark disabled; if E, owner signs explicit risk acceptance and only then generate embeddings privately; do not download/copy images now or publish any asset.
- **Approver:** Owner (rights/asset-risk decision; legal counsel where required). Agent cannot approve legal/rights risk.

**R8 — Final 13-effect strategy**

- **Decision:** Technical strategy fixed: one shared pipeline + 13 `EffectSpec` entries + private precomputed embeddings + versioned manifest, per-effect disable/availability, truthful labels/traceability; final asset composition **blocked on R3/owner choice**; no automatic substitutions; no final embeddings now.
- **Evidence:** Original web behavior/config 13 effects/27 sources; Phase 5.2.2B/5.2.3 feasibility; Phase 5.2.5 runtime shows model/AI pipeline feasible; manifest/embedding sizes tiny vs model. **[V]/[DT]**
- **Risk:** Unverified effects included by mistake; user expectation mismatch if disabled/changed; manifest/schema errors; embeddings mismatch encoder/preprocessing; losing traceability for replacements; legal risk unchanged.
- **Dependencies:** R3 owner decision/provenance; R4 `EffectRepository`/pipeline contracts; R5 private bundle; offline embedding tool (not implemented, later authorized; ArcFace private/host-only with licence conditions).
- **Required action:** Implement generic `EffectSpec`/manifest loader + disabled-state behavior later; after R3 decision generate/verify private embeddings (only authorized ones) with hashes/provenance; test disabled/unavailable and replacement paths; never claim unresolved rights.
- **Approver:** Owner (asset strategy/risk) + technical lead (manifest/pipeline compatibility).

---

## G. R4 — Final local Android architecture

### G.1 Component consolidation (single `:app` module, manual DI `AppContainer`, no new frameworks)

| Component | Responsibility | Inputs → outputs | Dependencies | Errors / cancellation / lifecycle |
|---|---|---|---|---|
| **LocalInferenceRuntime** | Own process-wide `OrtEnvironment` and lazy single persistent **GHOST** CPU session + one approved detector session; configure ORT 1.28 CPU (`ALL_OPT`, intra=2/inter=1/arena configurable after benchmark); serialize inference with `Mutex`; keep sessions warm across faces/jobs; close only explicit runtime shutdown, never on job cancel. | RuntimeConfig + verified model file paths → ready engines/sessions | ORT Android 1.28, `ModelRepository` verified paths, coroutine `Mutex`, app lifecycle/AppContainer | `RuntimeInitFailed`, `ModelLoadFailed`, `SessionClosed`, `OutOfMemory`; lazy load off main thread; release result/tensors/inputs in `finally`; blocking ORT `run` not interruptible — cooperative cancellation before/after run; no ArcFace/no per-face session. |
| **ModelRepository** | Read private bundle manifest/BuildConfig; validate schema/version/hashes/sizes; free-space preflight; stream-extract from assets to app-private storage using temp+fsync+SHA+atomic rename; reuse verified files; detect/delete/re-extract corrupt; cleanup temp/orphans; no network/download. | Private bundle assets/manifest → `VerifiedBundle(version, modelPaths, embeddingManifest)` | AssetManager, `StatFs`, `Sha256`, filesystem, BuildConfig bundle flags | `ModelNotConfigured`, `ModelMissing`, `ModelIntegrityMismatch`, `InsufficientStorage`, `StorageFailure`, `OutOfMemory`; cancellable during copy; temp deleted in `finally`; never overwrite valid with corrupt. |
| **FaceDetectionEngine** | Wrap approved detector (R1: SCRFD conditional primary / MediaPipe backup later); preprocessing (SCRFD 640 aspect-fit top-left pad, `(px-127.5)/128`, BGR→RGB), ORT run, decode scores/bbox/5-kpts, NMS threshold/IoU, deterministic sort/cap 10; convert to prepared-image coordinates. | `ImagePixels` (prepared image) → `List<DetectedFace(order, box, score, landmarks5)>` | LocalInferenceRuntime detector session, preprocess buffers, ORT tensors | `DetectorFailed`, `OutOfMemory`, **no faces = valid empty list**; release result/tensors in `finally`; no per-face model reload; detector model must be included only per R1/R5. |
| **FaceAlignmentEngine** | Pure Kotlin exact InsightFace 0.2.1 five-template selection (`src1..src5`, similarity least squares, lowest landmark distance), 224×224 bilinear border-0 crop, 256 RGB target resize, inverse matrix, mapped landmarks/bbox, coverage/eye-distance/alignment-error diagnostics; configurable guards. | `ImagePixels + DetectedFace` → `AlignedFace(crop224Rgb, target256Rgb, M224, invM224, templateIndex, mappedLandmarks, coverage, eyeDistancePx, alignmentError)` | Pure Kotlin math/pixel buffers; no Android Bitmap/ORT requirement in core | `AlignmentFailed` / per-face reject reasons (`StrongProfile`, `TooSmall`, `BorderCrop`, `LowResolution`, etc.); deterministic, golden-testable; per-face buffers released after blend; thresholds policy from R2. |
| **FaceSwapEngine** | Wrap single GHOST session; validate target/source shapes/finiteness; target RGB normalization `(c/255-0.5)/0.5` NCHW float32; source raw 512-d as validated (no L2); `session.run(inputs, setOf("0"))`; validate output0 `[1,3,256,256]`; denormalize `(y*0.5+0.5)*255` RGB; never materialize outputs1–8. | `AlignedFace.target256 + SourceEmbedding(512 raw float32)` → `GeneratedFace256` | LocalInferenceRuntime/ORT, direct ByteBuffers | `InvalidInput`, `InferenceFailed`, `OutOfMemory`, `SessionClosed`; close result/tensors/inputs in `finally`; cancellation checked before/after; one session reused sequentially. |
| **FaceBlendEngine** | Pure Kotlin primary: landmark A mask in 224 (hull/bbox contour+landmarks, erode 5, border fade 10, Gaussian sigma 5; B ellipse fallback only if chosen), optional/default luminance-only LAB correction inside mask, 256→224 bilinear resize, inverse ROI warp with face `BORDER_REPLICATE` and mask constant 0, alpha blend only where mask >0, clip 0..255; verify unchanged outside mask. | `MutableOutputPixels + GeneratedFace256 + AlignedFace + BlendConfig` → `CompositeResult(changedBounds, maskStats, warnings)` | Pure Kotlin pixel/color math; no OpenCV/extra model | `BlendFailed`, `InvalidDimensions`, `OutOfMemory`; per-face ROI buffers only, no full-size float arrays; release buffers after face; no color correction outside mask; thresholds/color default pending R2 calibration. |
| **EffectRepository** | Validate/load private `EffectSpec`/manifest & embeddings (13 IDs/counts 3/3/1/3/5/3/1/3/1/1/1/1/1=27; 55,296 B raw + manifest); finite/schema/SHA checks; expose available/disabled effects; uniform random pick once per job via injectable RNG; no portraits required at runtime. | Verified manifest/assets → `EffectEmbeddingSet(effectId, status, List<SourceEmbedding(512)>)` | ModelRepository/private bundle, RNG provider | `EffectUnavailable`, `InvalidManifest`, `OutOfMemory`; disabled effects never fallback; source JPEG not loaded; replacements by manifest only; no embeddings generated in this phase. |
| **LocalPhotoProcessor** | Domain orchestrator behind interface: validate input, ensure models/effect/runtime, choose source embedding once, detect faces, quality/reject per face, deterministic sequential align→swap→blend into single mutable output, cap 10, per-face skip/continue, real stage progress, cancellation checkpoints, temp cleanup, save via ResultStore, return result metadata. | `PreparedPhoto + effectId + progress callback` → `ProcessedPhoto(resultId, output path, dimensions, effectId, facesDetected, facesSwapped, facesRejected, rejectionReasons, warnings)` | ModelRepository, EffectRepository, LocalInferenceRuntime, all face engines, ResultStore, coroutines/domain interfaces | Typed `LocalProcessingError`: `ModelNotConfigured`, `ModelIntegrity`, `EffectUnavailable`, `InvalidInput`, `NoFacesDetected`, `NoUsableFace`, `DetectorFailed`, `AlignmentFailed`, `InferenceFailed`, `OutOfMemory`, `StorageFailure`; cancellation rethrows and cleans; no fake result/progress; no HTTP/UI dependency. |
| **ResultStore** | Persist/load/delete processed results in app-private storage (`filesDir/results/` etc.) with unique temp, fsync/close, optional metadata/size/SHA, atomic rename; opaque `ResultId`; orphan/temp/retention cleanup; no external storage/network. | Output JPEG bytes/bitmap + metadata → `ResultId/ProcessedPhoto`; lookup/delete/cleanup | App-private filesystem, metadata serialization/local storage | `StorageFailure`, `InsufficientStorage`, `ResultMissing`, `OutOfMemory`; temp delete in `finally`; no partial result visible; backup disabled/private. |

### G.2 Coordinate/transform and memory contract

- **Coordinates:** landmarks/source bbox in prepared-image pixel coordinates (origin top-left, x right, y down). `M224` maps full prepared image → 224×224 aligned crop via similarity (uniform scale/rotation/translation) selected by lowest distance to one of 5 original `insightface==0.2.1` templates; warp bilinear `borderValue=0`. `target256` resizes 224→256 RGB for GHOST. `invM224` maps 224→prepared image for ROI reconstruction.
- **Reconstruction math:** GHOST output0 RGB [-1,1] → clamp/denormalize `(y*0.5+0.5)*255` → resize 256→224 bilinear; inverse warp face ROI with `BORDER_REPLICATE`, mask ROI with constant 0; alpha composite `out = round(target*(1-a) + warped*a)` clipped 0..255 only where mask alpha >0; non-face pixels must remain bit-identical outside mask. Mask A: landmark/bbox hull in 224, erode 5, border fade 10, Gaussian sigma 5; E_lum: convert masked swapped/target 224 crops to CIE LAB, `L' = (L - mean_s)*(std_t/std_s) + mean_t` over mask >0.5, keep a/b; convert back; optional toggle/fallback A without color.
- **Memory/ownership:** one decoded mutable output bitmap (prepared max side ≤2560 → ≤25 MiB ARGB_8888) plus one prepared JPEG file; **no full-size float arrays**; per-face aligned 224/256/mask/tensor buffers are small (sub-MiB to few MiB) and released after each face; safe reuse of small scratch buffers allowed but no retaining per-face arrays; no duplicate full-size bitmap/preview retained during processing unless user-visible preview decoded separately under existing bound; ORT selective output0 (~0.75 MiB float output), close result/tensors/inputs in `finally`; detector result/NMS buffers small; no ArcFace in APK; no OpenCV dependency. If later ARM64 benchmark shows pure Kotlin warp/blend insufficient, OpenCV may be evaluated only with measured benefit + owner approval; not preventive.
- **Error/cancellation/lifecycle:** domain interfaces carry no Android/ORT/OkHttp/serialization types; `AppContainer` wires local implementations later; lazy runtime init off main; `Mutex` serializes ORT run; cancellation checked before model load/detection/each face/align/swap/blend/save and between stages; blocking ORT call completes then cancellation is observed; cancellation does not close shared runtime/session; `finally` releases per-job resources and deletes temp; catch `OutOfMemoryError` → typed error/release/no partial output; session closed only explicit app shutdown/clear; progress uses real stages only.

### G.3 Decision record R4

- **Decision:** Consolidate the nine components exactly as above; pure Kotlin primary for geometry/masks/feather/alpha/LAB/warp; no OpenCV; one persistent GHOST session; sequential faces; ROI-only blend; single mutable output; selective output0; manual DI/single module; define contracts/data/errors/cancellation/memory now; implementation later only.
- **Evidence:** Phase 5.2.2B validated alignment/blending/multi-face math and outside-mask=0; Phase 5.2.3 architecture; Phase 5.2.4/5.2.5 POCO runtime/memory/session/extraction evidence; current app already has `PhotoPreparer`/manual DI/ORT 1.28 foundation. **[V]/[E]**
- **Risk:** Pure Kotlin performance on full-size images unmeasured; implementation/golden-test drift vs Python reference; memory peak from Compose/full pipeline/bitmaps; session blocking/cancellation; allocator residual after close; over-engineering vs bounded prototype; OpenCV not used may be slower but unproven.
- **Dependencies:** R1 detector selection/engine; R2 quality policy; R3/R8 effect manifest; R5 bundle; R6 device validation; R7 later HTTP cleanup; owner authorization for implementation.
- **Required action:** Implement pure Kotlin alignment/blend + orchestrator/engines behind interfaces in later authorized phase with golden tests against Phase 5.2.2B references; measure on POCO; reopen OpenCV only with measured evidence/owner approval; no production changes in this phase.
- **Approver:** Owner (scope/dependency approval) + technical lead (architecture contract acceptance).

---

## H. R5 — Private bundle, offline packaging and build separation

### H.1 Build-time mechanism (external private directory; no private data in Git)

- **External private bundle directory** outside repo, mode 700, e.g. `~/models/kirkify/private-bundle/v1/` (not created now):
  ```text
  v1/
    bundle-manifest.json          # schema/version, entries, bytes, SHA-256, kind, required/optional, status/provenance notes
    models/ghost_1_256.onnx       # 514,902,950 B, SHA-256 4eac2802…b3e924 (owner-accepted private generator)
    models/<approved-detector>.onnx # only after R1 owner/licence decision; SCRFD 16,923,827 B hash 5838f7fe…5b5b91 if selected
    effects/effect_embeddings.bin # only after R3/R8; 27*512*4=55,296 B raw + versioned manifest (NOT generated now)
    effects/effect-manifest.json  # only after R3/R8
    notices/                      # required third-party notices/attribution for included assets only
  ```
- **Gradle local injection:** local property/env e.g. `-PkirkifyPrivateBundleDir=...` / `KIRKIFY_PRIVATE_BUNDLE_DIR` (no path in versioned source); build task validates manifest JSON/schema/version, required entries present, exact sizes/SHA-256, no undeclared/private assets; computes bundle version/manifest hash; stages only under ignored `app/build/generated/privateBundleAssets/`; injects BuildConfig/config metadata (bundle version/hash/bundled flag) without leaking paths; `.gitignore` and pre-commit/CI checks prevent model/embedding/private images/APK tracking. Existing `kirkifyGhostModelPath` mechanism can be superseded/extended; keep backward-safe until implementation phase.
- **Distinct builds (never confuse them):**
  1. **Dev/public-source APK (weight-free):** default/CI build without private bundle; `PRIVATE_BUNDLE_BUNDLED=false`; no models/embeddings; reports explicit `ModelNotConfigured`/disabled processing, **not** a public incomplete app asking to download models; CI uploads weight-free artifact only; public repo source remains buildable/testable.
  2. **Full private APK:** built locally by owner with approved external private bundle; contains required private models/resources and notices at install; signed with **owner-controlled offline keystore outside Git/CI**; transferred USB/ADB to owner's devices; same signing key for updates; never committed/uploaded to GitHub/CI Releases; verify APK/asset hashes; airplane-mode first launch works.
  3. **CI APK:** weight-free only for build/test/lint verification; must never include private bundle/assets and must not publish a private-capable artifact. CI checks fail if private extensions/resources appear in tracked/untracked/scanned paths.
- **Runtime extraction/verification (`ModelRepository`):**
  1. Read build-time manifest/config; if unbundled -> typed `ModelNotConfigured` (no download/fake result).
  2. Verify manifest schema/version/hash and required entries; compute total uncompressed need; free-space preflight `available >= required + safety margin` (GHOST ~515 MB + detector ~16.9 MB + optional manifest/embeddings; recommend **≥ ~0.7–1 GB free** on first run; measured diagnostic installed storage ~0.86 GiB total; reject `InsufficientStorage` before copy).
  3. For each required asset: if destination exists with exact size/SHA-256 -> verified reuse (no copy); else stream `AssetManager.open` to unique same-dir `.tmp` (bounded buffer, size cap, streaming SHA-256), fsync, verify size/SHA, atomic rename; delete temp on any error/cancel; never replace valid with corrupt; cleanup stale temp/orphans.
  4. Verify all required assets/manifest before ready; validate embeddings schema/counts/finite floats (55,296 B + manifest) and small manifest/notices; missing/corrupt/space errors typed; no network/download/network permission; extraction idempotent; bundle version upgrade validates new bundle before replacing stale files.
  5. Measured reference (Phase 5.2.5): compressed-asset extraction GHOST 2,497.56 ms / SCRFD 112.17 ms; valid reuse SHA verify GHOST 357–504 ms / SCRFD 13.5 ms; same-size corruption detection + re-extract 97.98 ms; atomic move true; ~0.86 GiB installed diagnostic footprint. Production Compose/UI/extra assets add size; no definitive APK created now. **[V]**
- **Signing/transfer:** owner-held keystore outside repo/CI, private offline signing; USB/ADB install/update; no Play/Google services/AAB asset delivery/runtime download; no public APK/weights/embeddings/private artifacts on GitHub/Releases/CI.

### H.2 Decision record R5

- **Decision:** Adopt external private bundle + versioned manifest + local Gradle staging + private APK offline signing + runtime atomic SHA-verified extraction/reuse/corruption repair; keep dev/CI builds weight-free and explicit; no runtime downloads/public incomplete APK; no definitive APK created now.
- **Evidence:** Phase 5.2.3 mechanism; Phase 5.2.4 private APK evidence; Phase 5.2.5 real installed AssetManager extraction/SHA/free-space/corruption/reuse/storage measurements; Phase 5.1/5.1.1 existing Gradle private model pattern and ORT 1.28 no permissions. **[V]/[E]**
- **Risk:** Large private APK (~348 MiB diagnostic) + extracted models (~507 MiB) ≈0.86 GiB; storage/low-space/interrupted extraction on other devices; accidental commit/CI artifact/APK leakage; keystore loss/update mismatch; private asset inclusion before R1/R3 approval; signing key/APK distribution handling.
- **Dependencies:** R1 detector asset decision; R3/R8 effect resource decision; owner private bundle directory + offline keystore; R4 `ModelRepository`/`EffectRepository`; later implementation phase; CI weight-free checks.
- **Required action:** Owner approves private bundle directory and keystore policy; implement manifest parser/stager/extraction/tests in later authorized phase; include only approved assets; verify no private files in Git/CI; run low-storage/interruption tests on devices; do not create/sign definitive APK in this phase.
- **Approver:** Owner (bundle contents, signing key, private distribution/risk) + technical lead (build/runtime mechanism).

---

## I. R6 — Device compatibility and minimum-device policy

### I.1 Measured reference profile (only tested device)

**Reference tested device — POCO F7 Pro only [V]:** Xiaomi `24117RK2CG` (`zorn_eea`), Qualcomm SM8650 (Snapdragon 8 Gen 3), Adreno 750, arm64-v8a only, Android 17/API 37, **11,367,916 kB RAM (~11.37 GB displayed)**, 8 cores, ~479G `/data` total / ~382G free initially. Phase 5.2.5 installed diagnostic APK (364,666,010 B; extracted models 531,826,777 B; ~0.86 GiB total app storage) ran real GHOST/SCRFD offline with peak PSS **~845 MiB**, peak VmHWM **~942–947 MiB**, GHOST warmed median **443–467 ms**, p95 **465–470 ms**, SCRFD 640 total **295–343 ms**, session creation ~0.75 s, extraction ~2.6 s GHOST, 286 runs no crash/OOM/timeout, background→foreground session reuse, airplane mode. Runs were ~61–66 s, AC charging, thermal status 0 (CPU HAL peak 75–84 °C); no long soak, unplugged battery, low-disk physical test, or full pipeline.

### I.2 Provisional compatibility matrix (no minimum declared)

| Class / profile | Evidence / expected fit | Missing evidence to declare support | Provisional decision |
|---|---|---|---|
| **POCO F7 Pro / SM8650, ~12 GB, Android 17/API 37, arm64-v8a** | Real installed diagnostic GHOST/SCRFD runtime measured with ~845 MiB PSS / ~942–947 MiB VmHWM; no full pipeline/full soak. **[V]** | Full Android pipeline latency/memory, Compose baseline, 10-face repeated thermal/unplugged battery, low-disk/interrupted extraction, cancellation/OOM; long soak. | **Reference profile only**; do not extrapolate to other SM8650/OEM devices or call it a universal 12 GB guarantee. |
| **Other ~12 GB devices** | Only model/memory reasoning; other SoCs/Android builds untested. **[E]/[P]** | Same full benchmark suite on each physical device; ABI/API/storage/thermal/battery. | **Not claimed**; requires per-device tests. |
| **8 GB RAM devices** | Diagnostic peak process HWM ~0.94 GiB plus full pipeline output bitmap (≤25 MiB estimate), per-face buffers, Compose/UI, JPEG encode, OS/other apps; likely feasible candidate on paper but unproven. **[E]/[P]** | Full pipeline + Compose memory peak, Android memory pressure/LMK, 10-face soak, thermal/battery, storage, extraction, Android/API version, SoC performance, all on a physical 8 GB arm64 device. | **Candidate class only, not confirmed**; no support promise until physical measurements. |
| **6 GB RAM devices** | Higher LMK/memory-pressure/thermal risk with ~0.94 GiB diagnostic HWM + full pipeline/UI/other apps; no physical test. **[E]/[P]** | Physical 6 GB device tests under memory pressure/background apps; full pipeline; 1/2/5/10 faces; low storage; thermal/battery; lower-end SoC timing. | **Borderline/not declared**; support only if measured acceptable and owner accepts. |
| **4 GB RAM / 32-bit / older devices** | 4 GB likely at risk due ~0.9 GiB process peak + Android/other apps + full pipeline/Compose; 32-bit ABI not targeted (model/runtime address-space risk); no physical test. **[E]/[P]** | Physical 4 GB tests (if ever proposed) with peak memory/LMK/full pipeline/thermal; separate 32-bit decision not planned. | **Expected unsupported/not declared**; do not target without data; no 4 GB support claim. |

- **Other dimensions to measure before a device floor:** ABI (arm64-v8a production only); Android/API compatibility (current minSdk 26 but only API 37 POCO tested; ORT 1.28 CPU; NNAPI/WebGPU/XNNPACK not validated; MediaPipe backup would raise minSdk to 28 if chosen); storage required (~0.86 GiB diagnostic + safety margin; recommend ≥1 GB free first run; update/free-space behavior); input resolution/face count (PhotoPreparer ≤2560 px/≤10 MiB; 1–10 faces sequential; 8–10 face full pipeline untested); thermal throttling/long soak; unplugged battery drain; Android LMK/background/rotation/process-death; app UI/Compose baseline. **[V]/[E]/[P]**
- **Compatibility validation plan:** for each candidate owner device: record model/SoC/ABI/RAM/API/storage/thermal state; install same private APK; airplane-mode first launch; measure extraction/load/PSS/RSS/HWM; full pipeline 1/2/5/10 faces repeated (5–10 cycles), p50/p90/p95/max; Compose/result memory; cold/warm start; 5–10 min unplugged thermal/battery; low storage/corruption/interrupted extraction; cancellation/OOM/process death; offline/no-network verification. Define pass/fail budgets with owner after baseline; no extrapolation from POCO/emulator/PC across SoCs.

### I.3 Decision record R6

- **Decision:** No definitive minimum-device declaration; POCO F7 Pro/SM8650 is the sole measured reference; 12 GB other devices, 8 GB, 6 GB and 4 GB classes require physical full-pipeline validation; 4 GB/32-bit expected unsupported pending data.
- **Evidence:** Phase 5.2.4/5.2.5 POCO measurements; memory/storage/thermal figures; Phase 5.2.3/5.2.1 tentative device classes; no other physical devices tested. **[V]/[P]**
- **Risk:** Wrong floor causes OOM/LMK/brick-like failure or misleading support claims; memory peak/full pipeline/thermal/battery unknown; low RAM/low storage devices; other SoC/API incompatibility; owner may lack physical test devices.
- **Dependencies:** Full Android pipeline implemented and measured; owner-provided/authorized physical devices; benchmark plan; final app UI/Compose and R7 cleanup baseline.
- **Required action:** Keep POCO reference profile only; do not declare 8/6/4 GB support; after pipeline implementation run the benchmark matrix on available devices and choose minimum with data + owner acceptance; document gaps/unsupported devices.
- **Approver:** Owner (supported-device policy/minimum acceptance) + technical lead (measured evidence).

---

## J. R7 — HTTP removal plan

### J.1 Current production audit (unchanged at `aa78d8d`)

Current production app still contains the Phase 2 remote seam even though the user-facing Phase 3 flow does not upload: **[V]**

- **Manifest/config:** only app-declared `<uses-permission android:name="android.permission.INTERNET" />`; `android:networkSecurityConfig="@xml/network_security_config"`; debug `network_security_config.xml`; release/debug BuildConfig `SERVER_ENVIRONMENT`/`SERVER_BASE_URL` and Gradle `releaseServerUrl`; debug base URL `http://10.0.2.2:3000/`.
- **Dependencies/plugins:** `okhttp` 5.5.1 (implementation), `mockwebserver3-junit4` (test), `kotlinx-serialization-json` 1.13.0, `kotlin.serialization` Gradle plugin; ORT 1.28 contributes no permissions/providers; AndroidX/Compose unaffected.
- **Source:** `core/network/{HttpClientFactory,CallAwait,HttpLogger}.kt`, `core/server/ServerConfig.kt`, `data/remote/{KirkifyApi,KirkifyJson}.kt`, `data/remote/dto/ApiDtos.kt`, `data/remote/mapper/{NetworkFailureMapper,ResponseMappers}.kt` (incl. `BackendStatusMapper`), `data/repository/HttpUploadRepository.kt` (`HttpUploadRepository`, `HttpBackendStatusRepository`, `UnconfiguredUploadRepository`, `UnconfiguredBackendStatusRepository`), `domain/repository/{UploadRepository,BackendStatusRepository}.kt`, `domain/model/{PhotoUpload,UploadError,UploadResult,BackendStatus}.kt`; `AppContainer`/`DefaultAppContainer` server fields & repos; `KirkifyApplication` server config; `AboutScreen` backend status; `ProcessingState.Uploading/Offline/BackendUnavailable`; Casting placeholder copy/README/docs/ADRs/notices/tests referencing HTTP.
- **Tests:** `core/server/ServerConfigTest.kt`, `data/remote/UploadResponseMapperTest.kt`, `data/repository/HttpUploadRepositoryTest.kt` (MockWebServer), `AppManifestTest` asserting INTERNET/networkSecurityConfig, UI tests for backend status/placeholder; `OnnxManifestTest` asserts ORT no extra permission; `GhostOnnxInstrumentedTest` currently asserts INTERNET because Phase 2 retained.
- **Retained local infrastructure to keep:** `PhotoPreparer`/`AndroidPhotoPreparer`, `CameraCaptureStore`/`AndroidCameraCaptureStore`, `PhotoSourceStore`, `ImageFormatDetector`, `PhotoPreviewDecoder`, FileProvider/camera intent; `EffectCatalog`/`Effect`/13 IDs/order, procedural artwork/navigation/theme; manual DI `AppContainer`; `ProcessingState` local concepts (`PreparingImage/Preview/Processing/Result/Error`, removing remote-only states or repurposing local `Processing`/`Result`), `PhotoDraft`, `ResultId`; ORT 1.28 helpers/private storage/SHA/`GhostOnnxEngine` concepts refactored into `LocalInferenceRuntime`/`FaceSwapEngine`; backup disabled/privacy posture.

### J.2 Removal plan (after local pipeline/result UI exists; do not delete now)

1. **Interface/flow replacement:** add/replace with local domain ports (`LocalPhotoProcessor`, `ResultStore`); wire `CastingViewModel`/Compose to selected effect + prepared photo → real local progress/cancel → local result/preview/save (no fake result); keep photo picker/camera/preview/photo prepare flow intact; keep real local result state/errors; remove remote-specific UI/strings only when local flow replaces placeholder.
2. **Remove HTTP deps/permission/config only when unused:** verify via dependency report + grep/static checks that OkHttp, MockWebServer, kotlinx.serialization/plugin, ServerConfig/BuildConfig URL fields are unused; remove them from `build.gradle.kts`, `libs.versions.toml`; remove `releaseServerUrl` and BuildConfig fields; remove manifest `INTERNET` and `networkSecurityConfig` (delete xml or replace no-network policy as appropriate); delete `core/network`, `core/server`, `data/remote`, `HttpUploadRepository`/`HttpBackendStatusRepository`/Unconfigured remote repos, `UploadRepository`/`BackendStatusRepository`, remote DTO/error/backend models; simplify `AppContainer`/`KirkifyApplication`/About/Casting placeholders; retain local-only dependencies (ORT, Compose, AndroidX photo/Exif, lifecycle, coroutines).
3. **Tests/docs/notices:** remove HTTP unit/MockWebServer tests; update `AppManifestTest` to assert **no INTERNET/ACCESS_NETWORK_STATE and no app permissions** (plus FileProvider/camera intact), update `OnnxManifestTest` expectation (no network permission overall), update UI/navigation tests for local result flow, remove backend status strings/About claims; update README/docs/architecture/backend-contract (historical/superseded)/ADRs 0003/0008/0009/0010/0011 (status notes)/NOTICE (remove OkHttp/kotlinx.serialization credits if removed); keep historical Phase 1/2 reports clearly historical.
4. **Verification:** run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`; inspect merged manifest + `aapt2 dump permissions/badging` (no INTERNET/ACCESS_NETWORK_STATE), dependency graph/static grep (no okhttp/serialization/network classes/URLs), network-security config absent/valid; install private app and test **airplane mode first launch and full local flow**; verify no network permission/sockets (static + runtime observation; distinguish absence of permission from full packet capture); verify weight-free CI still uploads only model-free APK; update privacy copy truthfully.

### J.3 Decision record R7

- **Decision:** Remove the Phase 2 HTTP stack, INTERNET/network config, remote repositories/DTOs/config/BuildConfig fields, OkHttp/serialization deps/plugin, network tests/docs/notices in a dedicated later cleanup phase after local pipeline/result UI integration; retain local photo/effect/DI/ORT/result concepts; no deletion now.
- **Evidence:** Current repo audit at `aa78d8d` (manifest/deps/source/tests references above); Phase 5.2.3 R7 audit; final product requires fully local airplane-mode/no-network/no unnecessary permissions; Phase 5.2.5 proved installed diagnostic app can run offline with no permissions/ORT 1.28. **[V]**
- **Risk:** Removing HTTP before local result flow breaks placeholder UI/tests; leaving it leaves INTERNET/OkHttp/serialization/privacy review failure; stale tests/docs/notices; accidental network code/permission regression; forgetting merged-manifest/permission verification.
- **Dependencies:** R4 local pipeline + UI result flow implemented and approved; R5 private packaging; R2/R3 effect policies; owner authorization for cleanup phase; tests/docs/notices updates.
- **Required action:** Keep Phase 2 untouched now; after local result flow approval execute checklist above; verify no network permission/libs and airplane-mode installed flow; preserve historical docs; remove/update dependency notices; final app must have no INTERNET/OkHttp/serialization/remote config.
- **Approver:** Owner (scope/schedule authorization) + technical lead (removal verification); no implementation in Phase 5.2.6.

---

## K. Performance and memory budgets

### K.1 Measured real-device baseline (POCO F7 Pro; no host/emulator mixed in)

| Measurement | 5.2.4 app_process harness | 5.2.5 installed diagnostic run A / run B | Notes |
|---|---:|---:|---|
| ORT environment init | 44.60 ms | 21.66 / 20.66 ms | installed process | 
| GHOST model copy+verify / AssetManager extraction | 1,094.5 ms file copy | 2,497.56 ms compressed asset extraction; reuse verify 504.28 / 357.72 ms | AssetManager decompression included |
| GHOST session create / close | 920.96 / 53.76 ms | 746.90 / 36.51 ms · 753.12 / 43.30 ms | one persistent session recommended |
| GHOST first inference total | 475.62 ms | 497.23 / 577.71 ms | first-run warmup/alloc overhead |
| GHOST 30 warmed total median / p90 / p95 | 414.70 / 416.66 / 418.70 ms | 442.96 / 464.56 / 464.62 · 467.30 / 469.38 / 470.36 ms | run-to-run variation ~5.5% |
| GHOST 40 sustained total median / p95 / max | 413.18 / 439.25 / 568.75 ms | 463.99 / 466.71 / 467.02 · 468.72 / 471.09 / 472.83 ms | sustained blocks flat; short runs |
| GHOST peak PSS | 833,371 kB (~814 MiB) | 863,898 kB (~844 MiB) / 865,735 kB (~845 MiB) | diagnostic Activity baseline ~31–34 MB PSS |
| GHOST peak VmHWM | 887,516 kB (~867 MiB) | 969,400 kB (~947 MiB) / 964,136 kB (~942 MiB) | peak native heap ~910 MB |
| Post-close/final PSS | ~98 MB (process ended shell harness) | 274,160 / 267,043 kB | residual allocator/Activity; process alive until cleanup |
| SCRFD session create / close | 44.99 / 12.39 ms | 25.24 / 7.42 · 24.38 / 7.96 ms | detector session tiny |
| SCRFD 320 total median | 76.4–78.3 ms | 69.87–78.50 / 69.77–72.02 ms | 4 authorized images, 3 measured repeats |
| SCRFD 480 total median | 171.6–172.2 ms | 170.36–171.42 / 199.07–200.25 ms | run B warmer/lower freq |
| SCRFD 640 total median | 295.1–296.2 ms | 294.63–296.49 / 340.77–343.00 ms | selected detector input |
| SCRFD 960 total median | 672.6–677.4 ms | 674.75–678.74 / 780.30–784.07 ms | high-res option |
| GHOST-only sequential multi-face simulation (1/2/5/10 faces, same session, precomputed targets) | 450.09 / 918.75 / 2,344.90 / 4,731.30 ms median | not measured in 5.2.5 | **not full pipeline**; per-face ~450–473 ms |
| Battery/thermal | status 0; CPU peak 85.3 °C; charging | status 0; CPU peak 84.1/75.5 °C; charging 61–62% | short runs, drain unmeasurable |
| Stability | ~197 runs no crash/OOM | 286 runs over 2 full runs no crash/OOM/timeout | first output fully finite-scanned; later shape-checked/copied |

Host Phase 5.2.2B stage timings (AMD Ryzen 5 PRO 5675U; **not phone**): SCRFD host ~122/155 ms, alignment/preprocess ~33 ms, GHOST host mean 261.9 ms, landmark mask+feather ~1.2 ms, full-size prototype inverse warp+alpha ~26.9 ms, luminance color correction+warp+blend ~26.0 ms, host full battery case mean 2.12 s. Do not use as Android budgets. **[V] host**

### K.2 Initial budgets (measured vs estimate)

- **Measured process memory baseline for private runtime on POCO:** diagnostic installed peak **~845 MiB PSS / ~942–947 MiB VmHWM** with GHOST+SCRFD+minimal Activity; model files 514.9 MB + 16.9 MB extracted, APK ~348 MiB, total installed ~0.86 GiB; final residual ~267–274 MB PSS until process exit. This leaves limited headroom on 8 GB and likely risk on 6/4 GB devices; **not a minimum-device declaration**. **[V]/[E]**
- **Full pipeline memory estimate (unmeasured):** one prepared output bitmap up to 25 MiB (2560×2560 ARGB_8888) plus per-face aligned/target/mask/tensor buffers (sub-MiB to few MiB each, released per face), preview/Compose/UI, JPEG encode buffers, detector input ~640² float (~4.9 MB) and small results; plan for **≥ ~1 GiB process peak headroom** on this device class and measure full pipeline/Compose; no claim for 8/6/4 GB. **[E]/[P]**
- **Latency budget per image (measured components + estimate):** SCRFD 640 ≈0.30–0.34 s once per image + GHOST ≈0.44–0.47 s per face + pure-Kotlin alignment/blend/preprocess/save unmeasured (host references small); one-face end-to-end estimate ≈0.8–1.1 s (not measured); 10-face full pipeline estimate >5 s (GHOST alone 4.4–4.7 s + detection/blending/save; harness GHOST-only 10 faces 4.73 s); repeated/long jobs may throttle. Do not promise full-pipeline times. **[V]/[E]/[P]**
- **Storage budget:** private APK with GHOST+SCRFD+embeddings/notices ~0.86 GiB installed/on-device in diagnostic (APK 348 MiB + extracted models 507 MiB); first-run extraction needs free space for models + safety margin (R5 recommends ≥~0.7–1 GB free; check on device); updates may require temporary extra space; embeddings tiny (55,296 B + manifest); no source portraits runtime copy if embeddings-only. **[V]/[E]**

### K.3 Required runtime/memory engineering measures

1. **Single persistent GHOST session/process** reused for all faces/jobs (session create ~0.75 s; avoid duplicate 515 MB model/session); one detector session lazy; no per-face session/model copies; single `OrtEnvironment`.
2. **Sequential face processing with `Mutex`**, no parallel ORT runs; per-face buffers released after blend; face cap 10; progress per face.
3. **Tensor/resource lifetime:** create target/source direct `ByteBuffer` tensors, request only output `"0"`, close `OrtSession.Result`/inputs/tensors in `finally`; never materialize outputs 1–8 (saves native buffers and ~24.6 MiB float arrays); release detector result/NMS buffers.
4. **Safe buffer reuse:** reuse small per-face scratch arrays where ownership is clear (aligned crop, mask, resize temp, RGB bytes); never share mutable buffers across in-flight tensors; no unbounded caches; no retained bitmaps/tensors across jobs; clear references for GC/native release.
5. **Avoid unnecessary copies:** decode prepared JPEG once into one mutable output bitmap; retain untouched original file for comparison/save if needed rather than duplicate full bitmap; ROI-only inverse warp and alpha blend into output; no full-size float warps/masks; JPEG encode from output without extra full-size float buffer; reuse output bitmap for next job where safe/recycle old preview.
6. **Resolution limits:** retain existing `PhotoPreparer` ≤2560 px max side / ≤10 MiB JPEG; consider lower processing cap only if measured memory/performance needs it and owner approves product tradeoff; do not upscale beyond prepared image; SCRFD process at 640 unless smaller/larger images justify, per measured budgets.
7. **Cooperative cancellation and per-face errors:** check cancellation before load/detect/each face/align/swap/blend/save; ORT `session.run` remains blocking/non-interruptible; cancellation cleans per-job temp/output and does not close shared session; per-face reject/failure skips face and continues; all-fail returns typed error; no fake progress/result.
8. **OOM/error handling:** catch `OutOfMemoryError` at stage boundaries, release/recycle quiet, delete temp, return typed `OutOfMemory`/Storage error; no partial output visible; startup cleanup orphans/stale temp; storage preflight before extraction; low-space/corruption detection; no forced instability tests on physical device.
9. **Session shutdown:** close ORT sessions/options only explicit shutdown/cleanup (not cancellation); measured residual PSS after close ~267–274 MB in still-running Activity shows process-level cleanup/force-stop may be needed; consider runtime lifecycle when app background/killed; no quantization/FP16/INT8/NNAPI/WebGPU latency/memory claims without separate validation.

### K.4 Decision record — budgets (supports R4/R6)

- **Decision:** Use measured POCO diagnostic budgets as initial engineering baseline (peak ~845 MiB PSS/~942–947 MiB VmHWM; GHOST ~443–467 ms; SCRFD 640 ~295–343 ms; storage ~0.86 GiB) with measured/estimated separation; adopt memory/copy/sequential/cancellation measures; do not declare device minimums or full-pipeline latencies yet.
- **Evidence:** Phase 5.2.4/5.2.5 real POCO measurements; Phase 5.2.2B host references only; Phase 5.2.3 memory guidance; Phase 5.2.5 installed memory residual. **[V]/[E]**
- **Risk:** Full pipeline/Compose/full-size bitmaps push memory on lower-RAM devices; thermal/long-soak/battery unmeasured; pure Kotlin blending timing unknown; allocator retention; OOM/LMK; underestimating 10-face jobs.
- **Dependencies:** R4 implementation and golden tests; R6 physical device tests; R2 policy; owner budgets/acceptance; full pipeline measurement.
- **Required action:** Implement memory-safe measures in later authorized phase; measure full pipeline + Compose on POCO and candidate devices; update budgets with real data; set acceptance thresholds with owner; revisit OpenCV/arena/threads only with measured evidence.
- **Approver:** Technical lead (budget/measurement acceptance) + owner (performance/quality/device expectations).

---

## L. Full planned pipeline (design only — not implemented)

The future `LocalPhotoProcessor` flow (single shared pipeline for all effects) is defined as:

1. **Photo selection & preparation (existing Phase 3):** user selects gallery photo or system camera capture; `PhotoPreparer` fixes EXIF orientation, bounds longest side ≤2560 px, encodes JPEG ≤10 MiB, stores in app-private temp, strips metadata/GPS; no upload/network; preparation errors typed; `cleanupOrphans` at startup. Output `PreparedPhoto` metadata/private path; original source not modified. **[V] existing code**
2. **Invocation/validation:** `LocalPhotoProcessor.process(preparedPhoto, effectId, onProgress)` validates prepared JPEG exists/readable/JPEG/non-empty/dimensions consistent with metadata; ensures bundle runtime/effect availability; checks free space for result/temp; if models unbundled/missing/corrupt/low storage -> typed error, no fake result. `EffectRepository` validates manifest/embedding counts/finite/SHA and selects **one source embedding uniformly at random once per job via injectable RNG**; same source for all target faces; disabled effect -> `EffectUnavailable`. `LocalInferenceRuntime` lazily initializes/uses single GHOST (+ approved detector) session; no per-face reload; no network.
3. **Image/normalization boundary:** decode prepared JPEG once into **one mutable ARGB_8888 output bitmap** (bounded ≤2560 px, ≤25 MiB); keep source file untouched for comparison/save if needed; no full-size float buffers; release prior preview/bitmap; progress `LoadingAssets`.
4. **Detection (`FaceDetectionEngine`):** single detector pass on prepared image (SCRFD primary conditional; 640 input aspect-fit top-left pad, BGR→RGB, `(px-127.5)/128`; ORT run; decode scores/bbox/5-kpts at strides 8/16/32; NMS threshold 0.6/IoU 0.4; map to prepared-image coords); deterministic sort score desc → top y → left x; cap 10; no faces -> `NoFacesDetected`; release detector result/tensors/buffers; progress `Detecting`.
5. **Quality/reject evaluation (R2):** per detected face compute diagnostics available without new model: template/pose selection, alignment error, crop coverage/black-border fraction, eye distance, resolution, mask overlap; classify admitted / admitted-with-warning / manual-review / automatic-reject per R2 policy; mark warnings/reasons; if all faces rejected -> `NoUsableFace` (no output). No automatic glasses/beard/mask/hand classifier claimed; manual-review warning/confirmation/discard policy per owner approval; thresholds configurable/pending calibration.
6. **Per-face loop (sequential, in deterministic order):**
   - check cancellation; progress `SwappingFace(i,n)`/`BlendingFace(i,n)`;
   - **Alignment (`FaceAlignmentEngine`, pure Kotlin):** choose lowest-distance template among exact original InsightFace 0.2.1 5 templates (`src1..src5`) using similarity least-squares fit to 5 landmarks; compute `M224` source→224; bilinear warp `borderValue=0` to 224 RGB; resize 224→256 RGB for GHOST; compute `invM224` and mapped landmarks/bbox/coverage/eye distance; degenerate/non-finite/guard failure -> reject this face and continue.
   - **Source embedding:** already selected once for job (raw 512-d float32 no L2; validated against manifest/encoder version).
   - **GHOST inference (`FaceSwapEngine`):** target RGB `(c/255-0.5)/0.5` NCHW float32 `[1,3,256,256]`; source `[1,512]`; single persistent session `session.run(inputs, setOf("0"))`; validate output0 shape/finiteness; denormalize RGB `(y*0.5+0.5)*255`; never materialize outputs1–8; close result/tensors/inputs in `finally`; OOM/inference error -> skip this face (or job error if unrecoverable) with cleanup.
   - **Blend/reconstruction (`FaceBlendEngine`, pure Kotlin):** resize generated 256→224 bilinear; build landmark A mask in 224 (hull/bbox contour+landmarks, erode 5, border fade 10, Gaussian sigma 5), optional/default luminance-only LAB correction inside mask>0.5; inverse warp face ROI `BORDER_REPLICATE` and mask ROI constant 0; alpha composite `round(target*(1-a)+warped*a)` clip 0..255 **only into output ROI where mask>0**; verify pixels outside mask unchanged; accumulate warnings; release per-face buffers; update `facesSwapped`/`facesRejected`/reasons; cancelled/temp cleanup in `finally`.
7. **Save result (`ResultStore`):** if `facesSwapped >= 1`, encode output JPEG to unique temp in app-private results/cache, flush/fsync/close, verify size/hash/metadata, atomic rename to result path; create opaque `ResultId`/metadata (effectId, width/height, facesDetected/Swapped/Rejected, rejection reasons/warnings, timestamps/version); progress `Saving`; cleanup per-job temp/prepared state per retention; return `ProcessedPhoto`. If zero faces swapped/rejected -> typed `NoUsableFace`/error, delete temp, no result saved.
8. **Cleanup/error/cancellation invariants:** cancellation rethrows/returns cancelled, deletes temp/output, releases bitmaps/buffers/tensors, never closes shared runtime/session; all-fail errors typed; no partial visible files; OOM caught/mapped; real stage progress only; no network/HTTP/telemetry; no fake success/image.
9. **Result consumption (later UI phase):** ViewModel shows real result preview/save/retry/change photo; no upload; result retention/orphans cleaned; About/Privacy reframed local-only when R7 done. Not implemented now.

---

## M. Mermaid architecture diagram (target local architecture)

```mermaid
flowchart TB
    subgraph UI["Presentation (Compose, future local result flow)"]
        Screen["CastingScreen / Result UI"]
        VM["CastingViewModel"]
    end

    subgraph DOMAIN["Domain (pure Kotlin, no Android/ORT/HTTP)"]
        Effect["Effect / EffectCatalog (13 IDs)"]
        Prepared["PreparedPhoto / PhotoPreparer contract"]
        LPP["LocalPhotoProcessor contract"]
        RStore["ResultStore contract"]
        Models["ProcessedPhoto / ResultId / PipelineStage / FaceRejectReason"]
        Errors["LocalProcessingError"]
    end

    subgraph INFRA["Infrastructure / Android adapters (manual AppContainer)"]
        AppC["AppContainer"]
        Photo["AndroidPhotoPreparer / CameraCaptureStore"]
        LIR["LocalInferenceRuntime (single OrtEnvironment + persistent GHOST/detector sessions + Mutex)"]
        MR["ModelRepository (private bundle manifest/SHA/atomic extraction/reuse/corruption)"]
        ER["EffectRepository (EffectSpec + private 512-d embeddings manifest)"]
        FDE["FaceDetectionEngine (conditional SCRFD; MediaPipe backup later)"]
        FAE["FaceAlignmentEngine (pure Kotlin 5 templates/similarity/inverse)"]
        FSE["FaceSwapEngine (GHOST output0)"]
        FBE["FaceBlendEngine (pure Kotlin mask/feather/LAB luminance/ROI alpha)"]
        LPPImpl["AndroidLocalPhotoProcessor (orchestrator)"]
        RS["AndroidResultStore (private JPEG atomic files)"]
        Bundle["External private bundle (build time only; models/embeddings/notices; never Git/CI)"]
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
    MR --> Bundle
    LIR --> FSE
    LIR --> FDE
    FDE --> FAE
    FAE --> FSE
    FSE --> FBE
    Models --> LPPImpl
    Errors --> LPPImpl
```

---

## N. Mermaid processing-flow diagram (target local pipeline)

```mermaid
flowchart TD
    A["Prepared private JPEG (PhotoPreparer: EXIF fixed, <=2560 px, <=10 MiB)"] --> B["LocalPhotoProcessor validate input/effect/bundle"]
    B -->|invalid/model missing/corrupt/effect disabled/low space| ERR["Typed LocalProcessingError; cleanup temp; no result"]
    B --> C["ModelRepository verify private bundle/extract/reuse; LocalInferenceRuntime lazy sessions"]
    C --> D["EffectRepository load EffectSpec; choose ONE source embedding uniformly (injectable RNG)"]
    D --> E["Decode prepared image once to single mutable output bitmap; release old preview"]
    E --> F["FaceDetectionEngine single pass (SCRFD conditional) -> DetectedFace[]; deterministic sort/cap 10"]
    F -->|0 faces| ERR
    F --> G["Per-face R2 quality/reject diagnostics (pose/eye distance/coverage/alignment)"]
    G --> H{"Next face?"}
    H -->|no more| S{"facesSwapped >= 1?"}
    H -->|yes| I["Alignment: pure Kotlin 5-template similarity, 224 crop, 256 target, inverse matrix, guards"]
    I -->|rejected/failed| SKIP["Record face rejected; leave pixels untouched; continue"]
    I --> J["FaceSwapEngine: GHOST single persistent session, output0 only, target RGB [-1,1] NCHW + raw source 512"]
    J -->|inference/OOM/cancel error| SKIP
    J --> K["FaceBlendEngine: 256->224, landmark mask + Gaussian feather, optional E_lum LAB luminance, ROI inverse warp + alpha composite"]
    K --> L["Update mutable output only inside mask; verify outside unchanged; release face buffers"]
    SKIP --> H
    L --> H
    S -->|no (all failed/rejected)| ERR
    S -->|yes| M["ResultStore: encode JPEG temp -> fsync/verify -> atomic rename; write metadata"]
    M --> N["Return ProcessedPhoto/ResultId with counts/reasons/warnings; cleanup per-job temp/buffers"]
    ERR --> O["Cancellation rethrows; finally releases ORT result/tensors/bitmaps/buffers; deletes temp"]
    N --> O
```

---

## O. R1–R8 decision matrix

| ID | Decision | State | Evidence | Risk | Dependencies | Required action | Approver |
|---|---|---|---|---|---|---|---|
| **R1** | Detector: SCRFD 10G bnkps technically selected primary for private APK, conditional on owner licence-risk acceptance/clarification; MediaPipe Face Landmarker backup only after runtime/telemetry/minSdk/5-point/profile/group/ARM64 validation; YuNet and others not approved; no legal clearance/public redistribution. | **OWNER APPROVAL REQUIRED** (technical selection conditional) | 5.2.2B SCRFD 62/45 vs YuNet profile/group failures; 5.2.3 licence audit; 5.2.4/5.2.5 real POCO SCRFD counts/latency/memory; MediaPipe metadata/runtime/telemetry/minSdk facts. **[V]/[DT]/[P]** | InsightFace/antelope weight/dataset licence unresolved; profile GHOST quality degraded; no auto occlusion; MediaPipe second runtime/telemetry/minSdk/mapping unvalidated; YuNet misses profiles/extra face. | Owner risk decision or written SCRFD clarification; strict-rights alternative MediaPipe validation; R4 detector engine contract; R5 private bundle; no weights in Git/CI. | Owner decides SCRFD-risk acceptance vs strict clearance/MediaPipe path; record decision; include only chosen approved asset privately with hash/notices; if MediaPipe chosen validate first; never claim legal authorization. | **Owner** (licence risk/final choice) + technical lead (technical selection); legal counsel if strict rights. |
| **R2** | Blending/quality: A landmark mask + Gaussian feather + `E_lum` luminance-only LAB correction; admitted / admitted-with-warning / manual-review / automatic-reject policy; per-face group skip/continue; numeric thresholds pending calibration, no invented constants. | **CONDITIONAL** | 5.2.2B 31-case blend/color battery; outside-mask 0 for A/B/D/E; seamlessClone leakage; difficult-case table; multi-face skip test. **[V] host** | Uncalibrated thresholds either ghost-eyes/obvious deformation accepted or usable faces rejected; occlusion/glasses/beard not auto-detectable; limited battery/no owner photos/Android calibration; manual-review UX. | Calibration battery/owner review; R4 alignment diagnostics/blend metrics; R6 device tests; owner acceptance of color/warning/manual policy. | Implement configurable diagnostics/policy later; calibrate on Android/POCO + authorized photos; owner approves thresholds/color/manual-review behavior; golden/replay tests; no hard-coded uncalibrated numbers. | **Owner** (quality/color/manual policy) + technical lead (calibration evidence). |
| **R3** | 27 portrait rights/assets: audit complete 0 VERIFIED/1 PARTIAL/26 UNVERIFIED; options A–E presented; no unverified copies/embeddings included/generated; default safe posture keep disabled; owner chooses clearance/replacement/consent/project-created/private risk acceptance. | **OWNER APPROVAL REQUIRED** | Read-only audit 27 files/13 effects/8,877,294 B; prior 5.2.2B/5.2.3 audits; metadata hints only; no source/licence manifest; no copies/downloads. **[V]/[DT]/[P]** | Copyright/personality/publicity/model-release infringement; derived embeddings; replacement changes identities/endorsement; risk acceptance does not resolve rights. | Owner decision A–E per effect/file; provenance/licence/consent records; R8 manifest; R5 private bundle; UI disabled state; private embedding generation later authorized. | Owner selects option and records decision/evidence; verify/store provenance privately; if D mark disabled; if E explicit private-only risk acceptance then generate embeddings privately later; no downloads/copies/publishing now. | **Owner** (rights/asset-risk decision; counsel where required). |
| **R4** | Final local architecture: consolidate nine components in single module/manual DI; pure Kotlin primary geometry/mask/feather/alpha/LAB/warp; no OpenCV; single persistent GHOST session; sequential faces; ROI-only blend; single mutable output; selective output0; contracts/errors/cancel/memory defined. | **CLOSED** (design; implementation not started) | 5.2.2B alignment/blend/multi-face math; 5.2.3 architecture; 5.2.4/5.2.5 POCO runtime/session/memory/extraction; current PhotoPreparer/DI/ORT foundation. **[V]/[E]** | Pure Kotlin full-pipeline perf unmeasured; golden drift vs reference; Compose/bitmap memory; blocking ORT cancel; allocator residual; over/under-engineering. | R1 detector engine; R2 policy; R3/R8 effects; R5 bundle; R6 device validation; R7 later cleanup; explicit owner Phase 5.3 authorization. | Implement components/contracts with golden JVM tests + mock orchestrator later; benchmark POCO; OpenCV only if measured benefit + owner approval; no production changes now. | **Owner** (scope/dependency approval) + technical lead (architecture acceptance). |
| **R5** | Private bundle/packaging: external private dir + versioned SHA-256 manifest + local Gradle staging + private APK offline signing + atomic extraction/SHA/reuse/corruption repair; dev weight-free APK vs private full APK vs CI weight-free build; no runtime downloads/public incomplete app; no definitive APK now. | **CLOSED** (mechanism; asset inclusion conditional R1/R3) | 5.2.3 mechanism; 5.1/5.1.1 private staging; 5.2.4 APK; 5.2.5 real installed extraction 2.50 s/112 ms, reuse, corruption repair 97.98 ms, ~0.86 GiB storage, no permissions. **[V]/[E]** | Large APK/storage (~0.86 GiB); low-disk/interrupted extraction on other devices; accidental commit/CI artifact leakage; keystore loss/update mismatch; including unapproved assets. | R1/R3 asset choices; owner bundle dir/keystore; R4 ModelRepository/EffectRepository; later implementation/test phase; CI checks. | Owner approves bundle dir/key policy; implement manifest/extraction/tests later; include only approved assets; verify no private files in Git/CI; test low-space/interruption on devices; no definitive signing/build now. | **Owner** (bundle contents/signing/private distribution) + technical lead (mechanism). |
| **R6** | Device compatibility: POCO F7 Pro/SM8650 only measured reference; no minimum-device/8/6/4 GB declaration; other 12 GB/8 GB/6 GB/4 GB/other SoC/API require physical full-pipeline/thermal/battery/storage tests; 4 GB/32-bit expected unsupported pending data. | **BLOCKED** (minimum floor; POCO reference measured) | 5.2.4/5.2.5 POCO measurements (~845 MiB PSS, ~942–947 MiB VmHWM, 443–467 ms GHOST, 295–343 ms SCRFD 640, ~0.86 GiB storage, short charging runs); no other physical devices/full pipeline. **[V]/[P]** | Wrong floor/misleading support; OOM/LMK on lower RAM; SoC/API incompatibility; long soak/battery/thermal unknown; owner may lack devices. | Full Android pipeline + Compose baseline; owner-provided physical devices; benchmark plan; R5 packaging/cleanup. | Keep POCO reference only; no extrapolation; after pipeline implement run benchmark matrix on available devices; choose minimum/unsupported classes with measured data + owner acceptance. | **Owner** (supported-device policy/minimum) + technical lead (data). |
| **R7** | HTTP removal: remove Phase 2 OkHttp/serialization/plugin/ServerConfig/BuildConfig URL/INTERNET/network config/remote repos/DTOs/errors/tests/docs/notices in dedicated cleanup after local pipeline/UI result flow; keep photo/effect/DI/ORT/local result concepts; no deletion now. | **CONDITIONAL** (plan fixed; gated on local result flow) | Repo audit at aa78d8d confirms current HTTP stack/permission/deps/source/tests; 5.2.3 R7 audit; 5.2.5 offline no-permission installed diagnostic; product requires local-only/no-network. **[V]** | Removing early breaks placeholder UI/tests; leaving violates offline/privacy; stale tests/docs/notices; network permission regression. | R4 local pipeline + UI result flow implemented/approved; R5 private packaging; R2/R3 policies; owner cleanup authorization. | Keep Phase 2 unchanged now; after result flow approval execute removal checklist; test merged manifest/no INTERNET/no network libs; airplane-mode installed flow; update docs/notices/tests; remove unused deps only when verified. | **Owner** (scope/schedule) + technical lead (removal verification). |
| **R8** | 13-effect strategy: shared pipeline + 13 EffectSpec + private 512-d precomputed embeddings (27×512×4 = 55,296 B raw + versioned manifest), per-effect disable/availability, truthful labels/traceability, manifest-only replacement; final asset composition blocked on R3/owner; no automatic substitution; no final embeddings now. | **BLOCKED** (technical strategy defined; assets depend on R3) | Original web 13 effects/27 sources counts; 5.2.2B/5.2.3 feasibility; small embedding size vs model; effect IDs/order/counts verified. **[V]/[DT]** | Unverified assets included; disabled effects UX; manifest/encoder mismatch; identity/endorsement changes if replaced; legal risk. | R3 owner asset decision; R4 EffectRepository; R5 bundle; offline embedding tool later authorized; owner labels/UI semantics. | Implement generic EffectSpec/manifest/disabled state later; after R3 decision generate/verify only authorized private embeddings with hashes/provenance; test disabled/replacement; no claims for unresolved rights. | **Owner** (asset strategy/risk) + technical lead (manifest/pipeline). |

---

## P. Pending risks

1. **R1 detector licence/provenance:** SCRFD 10G bnkps weight/dataset terms unresolved (InsightFace non-commercial/research policy, unanswered GHOST release questions, undocumented training provenance); no rightsholder contact; public redistribution blocked. MediaPipe backup has cleaner code/model-card Apache-2.0 metadata but unvalidated quality, second runtime, minSdk 28, 478→5 mapping and telemetry stripping/notices risk; YuNet has technical profile/group failures plus WIDER CC BY-NC-ND provenance.
2. **R2 quality/reject calibration:** no production numeric thresholds approved; host evidence limited mostly Western historical/astronaut authorized images, derived difficult cases, no owner photos; no automatic occlusion/glasses/beard detector; risk of ghost eyes/obvious deformation if warnings/thresholds too loose or rejecting usable faces if too strict; manual-review UX/owner acceptance pending; human perceptual validation not done.
3. **R3/R8 portrait/effect rights and scope:** 27 portraits 0 VERIFIED/1 PARTIAL/26 UNVERIFIED; copyright/personality/publicity/model-release rights unresolved; embeddings are derived assets; replacements change named identities/effect semantics; disabling effects may affect product expectations; final 13-effect composition not decided; no embeddings generated; no legal clearance.
4. **R4/R5 implementation/packaging risks:** no Android full pipeline exists yet; pure Kotlin warp/blend/mask/LAB performance/memory/correctness unmeasured on Android; private APK ~348 MiB + extracted ~507 MiB / ~0.86 GiB; storage/free-space/interrupted extraction/corruption beyond tested diagnostic not validated on other devices; accidental private asset/APK/embedding commit or CI artifact leak; keystore loss/update signing mismatch; low-storage/API/ABI constraints.
5. **R6 device/compatibility risk:** only POCO/SM8650 tested; 8/6/4 GB and other SoCs/Android APIs unproven; peak diagnostic ~845 MiB PSS/~942–947 MiB VmHWM leaves limited headroom; long unplugged soak, battery drain, thermal throttling, Compose baseline, full pipeline multi-face memory not measured; no minimum device can be promised.
6. **R7 future removal risk:** HTTP/OkHttp/serialization/INTERNET still present now by design; removal must happen after local UI/result flow or placeholder breaks; stale tests/docs/notices could mislead; final no-network proof needs merged-manifest/dependency/static + installed airplane-mode tests (absence of permission not full packet capture).
7. **Operational/process risks:** no implementation/model/embedding/APK authorized yet; Phase 5.3 not started; private resources must remain outside Git; owner decisions needed before any asset inclusion; external licence/source facts may change; report is evidence/audit, not legal advice or permission.

---

## Q. Entry criteria for Phase 5.3

**No Phase 5.3 work may start until the owner explicitly authorizes it and the following gate is satisfied.** Distinguish a **bounded local private prototype** from a **complete 13-effect app**: a prototype does not need to resolve every public/commercial or all-13-effect issue, but it must stay honestly scoped/private and not ship/publicize unresolved resources; a complete app must satisfy all applicable items.

### Q.1 Required before pipeline implementation (bounded private prototype minimum)

1. **Owner authorization:** explicit written authorization for Phase 5.3 scope (which components/effects/assets/devices are in scope; private owner-only, no public distribution), and acknowledgment that Phase 5.2.6 is architecture/plan only.
2. **Architecture/contracts defined:** R4 final component list/contracts/data types/errors/progress/cancellation/resource ownership/memory rules accepted; single persistent GHOST session, sequential faces, pure Kotlin primary/no OpenCV, selective output0, ROI-only blend, single mutable output; golden-test plan against Phase 5.2.2B references.
3. **Detector technically selected and licence risks documented:** R1 technical selection SCRFD conditionally documented; owner records explicit SCRFD private-use risk acceptance **or** obtains written licence/provenance clarification **or** chooses MediaPipe backup and completes its separate runtime/telemetry/minSdk/5-point/profile/group/ARM64 validation before inclusion; YuNet not used; no weights/private assets in Git/CI; hash/size manifest planned.
4. **Licence/provenance decisions for included resources documented:** GHOST generator private-use conditions acknowledged; ArcFace/encoder used only offline private build-time tool under owner acceptance and not shipped; SCRFD/MediaPipe conditions as above; any included effect assets/embeddings/portraits have owner decision/provenance/consent/risk acceptance; no claim of rights clearance; for prototype, at least one authorized/consented/public-domain/project-created test embedding/resource path or explicit disabled-effect test path; no final 27 embeddings generated until R3 owner decision.
5. **Effect-resource strategy defined:** R3/R8 chosen option/variant documented; per-effect availability/disabled behavior (`EffectUnavailable`, UI disabled state, no crash/fake result); shared pipeline + `EffectSpec` + versioned manifest schema/checksum/counts (27×512×4=55,296 B raw + manifest) defined; no quality/traceability sacrifice; replacements manifest-only; for complete app all 13 effects cleared/authorized or intentionally disabled/accepted with owner sign-off.
6. **Quality/reject policy defined for prototype:** R2 algorithm A+E_lum and admitted/warn/manual/reject categories accepted; thresholds explicitly marked provisional/calibrated as agreed; group per-face skip/continue/all-fail behavior; no invented numbers in code without calibration/owner approval; result preview/confirmation/discard plan; acceptance tests for outside-mask unchanged/no ghost-eyes/obvious deformation on authorized test battery.
7. **Private packaging plan ready:** R5 external private bundle directory/manifest schema/hash validation/staging; owner-controlled offline keystore/bundle path; dev weight-free vs private full vs CI weight-free build distinction; runtime extraction/SHA/free-space/atomic/reuse/corruption/typed error tests; no public incomplete APK requiring downloads; no private resources in Git/CI/Releases.
8. **HTTP removal plan approved:** R7 checklist/sequence/verification approved; actual removal not required before a bounded local prototype if local pipeline is built behind interfaces and existing app is not broken/publicized, but **must** be executed and verified before complete local app/UI release; for prototype no new network/login/telemetry/cloud dependency may be added.
9. **Memory/performance budgets and acceptance tests:** baseline measured POCO budgets accepted (peak ~845 MiB PSS/~942–947 MiB VmHWM diagnostic; GHOST ~443–467 ms; SCRFD 640 ~295–343 ms; storage ~0.86 GiB) with estimates clearly labeled; full-pipeline memory/copy/cancellation/OOM/cleanup acceptance tests defined; no full-pipeline latency claim before measurement; device test plan/targets identified; no minimum device declaration from POCO alone.
10. **Test/verification plan:** JVM golden tests for 5-template similarity/warp/inverse/ROI/mask/feather/LAB/outside-mask zero; deterministic multi-face per-face reject/skip and all-fail; mock engine/orchestrator/cancellation/temp cleanup/OOM tests; SCRFD preprocessing/decode/NMS/order tests with authorized fixture; ModelRepository/EffectRepository manifest/hash/corruption/free-space tests; Android/POCO installed private APK airplane-mode tests with authorized images (1/2/5/10 faces), latency/memory/thermal/lifecycle; CI weight-free + no-INTERNET/no-private-assets checks; visual/owner review; privacy/no logs/personal data.

### Q.2 Additional blockers before a complete 13-effect/private release app

- R3/R8 final per-effect asset decision and generation/verification of only authorized private embeddings (no final 27 embeddings before this).
- R2 calibrated thresholds/color/manual-review UX owner approval + full-pipeline real-device quality review.
- R6 physical device validation/owner-approved supported-device policy if claiming beyond POCO reference; long unplugged thermal/battery soak, full pipeline/Compose memory, low-storage/recovery, cancellation/OOM.
- R7 HTTP removal completed and verified: no INTERNET/network permission/OkHttp/serialization/remote config; installed airplane-mode end-to-end; docs/notices/privacy updated.
- Definitive private APK signing/build only after these; private bundle/keystore policy; no public distribution.

**Current gate status: NOT YET MET — R1/R2/R3/R8/R5/R6/R7 owner/validation actions remain pending; no Phase 5.3 authorization.**

---

## R. Final recommendation

**Adopt this Phase 5.2.6 architecture and decision record as the baseline for any future authorized local implementation; do not implement anything now.**

Recommended owner decision sequence:

1. **R1:** accept SCRFD 10G bnkps private-use risk or request/obtain clarification; if strict written clearance required, choose MediaPipe backup and authorize its validation; keep assets private/outside Git.
2. **R2:** approve A + E_lum default and the reject/warn/manual-review policy; authorize calibration on owner/consented/public-domain photos and Android/POCO; thresholds remain provisional until then.
3. **R3/R8:** choose per-effect asset strategy among A–E (default safe interim: disabled); if private originals/risk acceptance chosen, record explicit owner acceptance and keep everything private; no final embeddings until then; ensure disabled effects work without breaking app.
4. **R4/R5:** confirm pure-Kotlin architecture and private bundle/offline keystore/dir policy; prepare manifest/signing plan in implementation phase only; keep dev/CI builds weight-free.
5. **R6:** provide/authorize physical devices for full-pipeline/thermal/battery/storage benchmarks; keep POCO as reference only; do not declare 8/6/4 GB support.
6. **R7:** schedule HTTP removal only after local pipeline/result UI works; remove permission/deps/config/tests/docs/notices and verify airplane-mode/no-network installed flow.
7. **Then explicitly authorize Phase 5.3** only for the scoped bounded private prototype (or complete app if all conditions met). **Stop after this report; no Android pipeline, HTTP removal, 13 effects, embeddings, definitive APK/model packaging, production app changes or Phase 5.3 started. Await explicit owner instructions.**

---

## Read-only audit/evidence summary (private references)

```text
Android repo: ~/proyectos/kirkify-android @ aa78d8d, clean before docs
Original web: ~/proyectos/kirkify.me-main @ b0eba76, read-only/clean
Private models unchanged:
  ~/models/kirkify/ghost/ghost_1_256.onnx  514,902,950 B  SHA-256 4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924
  ~/models/kirkify/arcface/backbone.pth    261,223,796 B  SHA-256 a566a62357f0c55b679d9ff2f022a294486568be0c00665d39029d0e46a8109b
Prior reports read: docs/PHASE4*.md, PHASE5.1*.md, PHASE5.2.1/5.2.2A/5.2.2B/5.2.3/5.2.4/5.2.5*.md, architecture/backend-contract/building, README/docs index
Read-only portrait audit confirmed: 13 effect dirs, 27 JPEGs, 8,877,294 B; no copies/downloads/embeddings generated
No production source/dependency/manifest/APK/HTTP changes; no private resources committed; no Phase 5.3
```

No private model, photo, embedding or private APK is committed to Git; only this report and the README/docs index are versioned. Historical reports remain historical and unchanged.
