# Phase 5.2.1 — Research, Model Compatibility and Technical Design

**Date:** 2026-12-15
**Phase:** 5.2.1 — research, model compatibility analysis and technical design only.
**Scope:** read-only audit of the current Android code and the original web pipeline; primary-source research on GHOST alignment, identity embeddings, detectors, blending, memory and licences; a concrete design for the local offline face pipeline and the Phase 5.2.2 implementation plan.

**Not done in this phase (explicit exclusions):** no production pipeline implementation; no detector or encoder dependency added; no ONNX Runtime version/configuration change; no HTTP-layer removal; no APK/model-bundle change; no large model or portrait download; no weight in Git/CI/Releases; no blending implementation; no Phase 5.2.2 work; no change to the original web repository.

**Repository state at start:** Android `/home/vaca/proyectos/kirkify-android` at `5f3641b59e4ff8716a56536077af668349655dbd` (`Acquire and verify private GHOST model for Android PoC`). Original web repository `/home/vaca/proyectos/kirkify.me-main` at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6` (read-only, clean, untracked changes absent).

**Private model (outside Git):** `~/models/kirkify/ghost/ghost_1_256.onnx` = 514,902,950 bytes, SHA-256 `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`, mode 600. Verified in Phase 5.1.1: ONNX IR 7, opset 15, producer PyTorch 2.0.1, inputs `target [1,3,256,256]` float32 and `source [1,512]` float32, 9 float32 outputs (primary output `0` = `[1,3,256,256]`), 333 nodes, 128,561,501 parameters. ONNX Runtime Android 1.28.0 loads and executes it with synthetic tensors on the API 36 x86_64 emulator (median ~366–377 ms/inference; PSS ~948–973 MB after inference). No visual face swap, preprocessing, alignment, embedding compatibility, blending or physical ARM64 benchmark exists yet.

**Evidence labels:**
- **[V] Verified** — inspected directly in local repo/files, cached AAR, downloaded small source files, or fetched file metadata on 2026-12-15.
- **[DT] Documented by third party** — stated by a primary/official source fetched on 2026-12-15; not independently adjudicated.
- **[E] Estimate/inference** — technical reasoning from evidence, not a measurement.
- **[P] Pending** — requires implementation, measurement, visual validation or legal decision.

**Sources access date:** all external URLs below were fetched/checked on **2026-12-15** unless noted. Legal statements are evidence notes, not legal advice.

> **Post-Phase-5.2.2A correction (2026-12-15):** the follow-up experiment `docs/PHASE5.2.2A-ARCface-COMPATIBILITY.md` demonstrated original GHOST ArcFace encoder compatibility with `ghost_1_256.onnx` on authorized public-domain images (PASS for that isolated gate). It also corrected §H.1: original GHOST pins `insightface==0.2.1`, whose `estimate_norm(mode='None')` evaluates five pose templates `src_map[224]` and chooses the lowest-error template; frontal `src3` matches FaceFusion `arcface_112_v1`. The single `arcface_dst * 2` template discussed below reflects current InsightFace master, not original GHOST 0.2.1 behavior. This correction does not imply Android pipeline implementation; Phase 5.2.2B remains unauthorized.

---

## A. Executive summary

**Overall result: PARTIAL for Phase 5.2.1 design completeness.**

The design, provenance and implementation plan are complete and actionable, but **identity-encoder compatibility cannot be declared demonstrated**. The model takes an opaque 512-d `source` vector, while original GHOST and FaceFusion use different identity encoders (original GHOST `arcface/backbone.pth` iresnet100 vs FaceFusion ArcFace w600k + `crossface_ghost.onnx`). No ArcFace weights or crossface converter were downloaded in this phase, no embeddings were generated, and no visual/numerical compatibility test was run. Per the phase rule, this is **PARTIAL**, not PASS. Physical ARM64 performance and all 27-portrait rights also remain pending.

**Recommended design decisions (conditional on Phase 5.2.2 validation):**

1. **Generator:** keep the private, already verified FaceFusion-converted `ghost_1_256.onnx` (514,902,950 B, SHA-256 `4eac2802…b3e924`) and ONNX Runtime Android 1.28.0 CPU; do not change ORT, quantize or claim FP16/NNAPI equivalence.
2. **Identity encoder:** do **not** put an identity encoder in the APK. Precompute the 27 fixed effect source embeddings **offline/privately** on the owner's workstation using the original GHOST ArcFace `arcface/backbone.pth` (iresnet100, GHOST release `arcface`, 261,223,796 B) with exact original GHOST preprocessing (224 aligned crop → RGB [-1,1] → bilinear resize 112 → 512-d raw embedding), and ship only the 27 packed float32 embeddings (55,296 B + private manifest) in the private effect dataset. This is the closest match to the generator's original training/inference code. **Compatibility with the FaceFusion-converted ONNX must be proven in Phase 5.2.2 before implementation is accepted.** Fallback if original embeddings fail visual/identity validation: precompute offline with FaceFusion's ArcFace w600k + `crossface_ghost.onnx` (22,083,800 B, OpenRAIL-M) instead; never ship either encoder in the public repo/APK.
3. **Detector:** **YuNet** (`face_detection_yunet_2023mar.onnx`, 232,589 B, SHA-256 `8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4`, OpenCV Zoo model directory MIT, opset 11, fixed 640×640 input, 5 landmarks) through the existing ORT 1.28.0 CPU runtime. Private-use caveat: WIDER FACE is CC BY-NC-ND and training labels were relabelled with InsightFace RetinaFace/SCRFD; do not publicly redistribute adapted model/weights. MediaPipe FaceLandmarker is the cleaner-licence fallback but adds a second runtime, minSdk/telemetry work and 478→5 landmark derivation; not selected now.
4. **Landmarks:** YuNet's 5-point order (OpenCV docs/source): `[right eye, left eye, nose tip, right mouth corner, left mouth corner]`, interpreted as subject-right/viewer-left first. Map **direct index-for-index** to ArcFace/GHOST template order (viewer-left eye, viewer-right eye, nose, viewer-left mouth, viewer-right mouth); verify no horizontal mirror with an authorized/private test photo in Phase 5.2.2. Coordinates are in prepared image pixels, origin top-left, x right, y down. Never assume another detector's 5 landmarks have the same order.
5. **Alignment/crop:** reproduce **original GHOST**: InsightFace `estimate_norm(kps, crop_size=224)` similarity transform to `arcface_dst * 2` (exact 224 template listed in §H), `cv2.warpAffine` bilinear with `borderValue=0` to 224×224, then bilinear resize to 256×256 (model input). FaceFusion's alternative direct 256 crop uses normalized `arcface_112_v1 * 256` with `estimateAffinePartial2D`/RANSAC and `BORDER_REPLICATE`; its template differs materially (e.g., mouth reference y 198.88 vs ~211.12 effective for original), so it is documented as an A/B alternative, not silently mixed in.
6. **Preprocessing/normalization:** target crop RGB `(c/255 - 0.5)/0.5` = `c/127.5 - 1`, NCHW `[1,3,256,256]` in R,G,B plane order; source `[1,512]` raw precomputed float32; output only output `0` requested via ORT `session.run(inputs, setOf("0"))`, RGB `clamp(y*0.5+0.5, 0, 1)*255` (matches original GHOST and FaceFusion GHOST normalization). No ColorJitter/augmentation at inference.
7. **Blending/reconstruction:** original GHOST uses a 106-point landmark model (`2d106det`), convex hull with eyebrow expansion, adaptive erode/dilate + anisotropic Gaussian blur, crop-border fade, inverse affine with `BORDER_REPLICATE` for face and zero border for mask, then alpha blend; no color correction. Since 106-point MXNet/InsightFace model is not essential and not legally clean, design uses **classical pure-Kotlin/Android mask, feathering, inverse warp and alpha blend with no extra segmentation model**: a mask in aligned space derived from the detector box/5 landmarks, inner margin, border fade and Gaussian feather, marked as an approximation pending visual parameter validation. No extra parser/occlusion model. Original web output was produced by `inswapper_128.onnx` + `buffalo_l`, not GHOST; exact pixels cannot be reproduced, but the 13-effect user behavior can.
8. **Multi-face/13 effects:** verify and preserve original web behavior: 13 effect IDs, each mapped to its original portrait directory; uniform random choice of **one** usable source face per request; **same source applied to all detected target faces**; maximum 10 faces; no faces → error. Proposed Android: same counts/random/same-source semantics; 13 private `EffectSpec` entries; deterministic processing order (score desc, then box), sequential faces; skip individual face only on degenerate/non-finite alignment; if all skipped → typed error; no invented identities/portraits. All 27 portraits remain rights-pending and stay outside the repo; only derived embeddings/manifest may exist privately.
9. **Architecture:** add focused components `ModelRepository`, `EffectRepository`, `LocalInferenceRuntime`, `FaceDetectionEngine` (YuNet wrapper), `FaceAlignmentEngine`, `FaceSwapEngine` (GHOST wrapper), `FaceBlendEngine`, and `LocalPhotoProcessor` orchestrator behind a domain interface. No on-device identity encoder; offline private embedding tool only. No new layered framework.
10. **Memory:** model 491.05 MiB; private model debug APK measured 394,600,399 B, so installed storage with extracted model is roughly 0.91 GB (plus small assets) and first-run extraction needs ~515 MB free plus margin. Emulator PSS was 948–973 MB after PoC inference (not phone evidence). Reuse one session, request only output `0` (0.75 MiB), sequential faces, recycle bitmaps, release result/tensors in `finally`, avoid full-image float arrays; expected phone risk is high (~1 GB order process memory) on 4 GB devices, so 6 GB is borderline/8 GB+ target pending physical measurement; no quantization/FP16 changes.
11. **Licences:** GHOST generator private personal use only under Apache-2.0 maintainer statement plus unresolved NVIDIA CC BY-NC-SA/dataset/Training data caveats; ArcFace/CrossFace/YuNet-WIDER/27 portraits remain private-use risks, not public redistribution clearance; no rightsholder contacted; public repo/CI stays weight-free.
12. **Status:** **design ready, implementation blocked on explicit Phase 5.2.2 authorization and on identity-encoder compatibility proof; stop here.**

---

## B. Repo state (re-audited 2026-12-15)

| Item | Verified state |
|---|---|
| Android Git | `/home/vaca/proyectos/kirkify-android`, branch `main`, HEAD `5f3641b59e4ff8716a56536077af668349655dbd`; clean before Phase 5.2.1 docs. Phase 5.1.1 report says PASS for acquisition/verification/synthetic-tensor PoC. **[V]** |
| Original web Git | `/home/vaca/proyectos/kirkify.me-main`, HEAD `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`, clean; read-only in this phase. **[V]** |
| Current Android code | Compose UI, Phase 2 HTTP layer/`INTERNET` still present; Phase 3 `AndroidPhotoPreparer` already applies EXIF, decodes ARGB_8888, limits longest side to 2560 px, writes JPEG ≤10 MiB, cleans temp files; `CastingScreen` still shows non-clickable Phase 4 process placeholder. **[V]** |
| Isolated inference code | `core/inference/{Sha256,GhostModelSpec,GhostModelStore,GhostModelPreparation,GhostMetadata,OnnxRuntimeHost,GhostOnnxEngine,GhostPocError}.kt`; ORT Android 1.28.0 pinned; local private model injection via Gradle property; no detector/alignment/blending/effect pipeline. **[V]** |
| Private model | `~/models/kirkify/ghost/ghost_1_256.onnx`, 514,902,950 B, SHA-256 `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`, mode 600; no `.onnx`/`.pth`/portrait file in public repo. **[V]** |
| Prior docs | `docs/PHASE4.1-MODEL-LEGAL-REVIEW.md`, `docs/PHASE4.2-PERSONAL-USE-MODEL-RESEARCH.md`, `docs/PHASE4-FEASIBILITY-REPORT.md`, `docs/PHASE5.1-ONNX-GHOST-POC.md`, `docs/PHASE5.1.1-GHOST-MODEL-ACQUISITION.md`, `docs/architecture.md`, `docs/building.md`, ADRs. **[V]** |

No code, Gradle, manifest, APK, dependency or model file was modified in Phase 5.2.1; only this report and README documentation link/status note are changed.

---

## C. Complete proposed pipeline

```mermaid
flowchart TD
    A[PreparedPhoto JPEG <=2560 px, EXIF already applied] --> B[Decode ARGB_8888 input bitmap]
    B --> C[YuNet detector via ORT 1.28 CPU: 640x640 BGR 0..255, score+NMS, <=10 faces]
    C -->|0 faces| X[Typed error: NoFacesDetected]
    C -->|>=1 face| D[Choose one source embedding uniformly at random from selected effect dataset]
    D --> E[Load/verify private models and embedding manifest once: ModelRepository + LocalInferenceRuntime]
    E --> F[For each face sequentially in deterministic order]
    F --> G[FaceAlignmentEngine: similarity to GHOST 224 template, bilinear border 0; resize to 256]
    G --> H[FaceSwapEngine: RGB [-1,1] NCHW target + [1,512] source; ORT run output 0 only]
    H --> I[Denormalize output 0 RGB [0,255]; resize 256->224]
    I --> J[FaceBlendEngine: classical mask + feather + inverse affine warp + alpha blend into output bitmap]
    J -->|more faces| F
    J --> K[Encode output JPEG to cache tmp -> atomic rename]
    K --> L[Return ProcessedPhoto metadata; delete tmp on error/cancel]
```

**Flow contract:**

- Fully local/offline; no network, download, remote service or fill fake result. Model/embedding asset missing or corrupt → typed `ModelNotConfigured`/integrity error; no fallback model is substituted.
- Reuse the Phase 3 `PreparedPhoto` (JPEG ≤2560 px longest side, already EXIF-oriented/stripped, max 10 MiB) rather than inventing a second decode/EXIF path.
- Single GHOST session and single YuNet session per process, lazily loaded off the main thread; all inference calls serialized. Detector output is a list of faces; source embedding is chosen once per processing job, matching original web behavior (`choice(source_faces)`).
- Each face is fully processed sequentially (align → swap → blend) and written into the output bitmap; no parallel face inference. Overlap between sequential faces is acceptable because all target faces use the same source identity; later masks overwrite earlier pixels only inside their masks.
- Cancellation is cooperative between stages/faces (ORT `run` itself is blocking and cannot be interrupted mid-kernel); cancellation and all errors remove output temp files in `finally`.
- Output is a new app-private JPEG with the same dimensions as the prepared input; input file is never modified/deleted by the processor. No UI wiring, HTTP removal or 13-effect screen is part of Phase 5.2.2 unless separately authorized later.

---

## D. GHOST-compatible identity encoder

### D.1 Original GHOST encoder and exact preprocessing

Primary evidence: GHOST `inference.py`, `utils/inference/core.py`, `utils/inference/image_processing.py`, `insightface_func/face_detect_crop_single.py`, `network/AEI_Net.py`, `train.py`, `utils/training/Dataset.py`, `download_models.sh` at `https://github.com/ai-forever/ghost` (main commit `44e58aad8600ee83ad4c8213aaa9698ccaf66c1c`, 2025-02-25, fetched 2026-12-15). **[V]/[DT]**

- Original models in `init_models()`: antelope detector `scrfd_10g_bnkps` (640×640, `det_thresh=0.6`); generator `AEI_Net(backbone, num_blocks, c_id=512)` loaded from `--G_path` (default 2-block; 1-block release `G_unet_1block.pth`); identity encoder:
  ```python
  netArc = iresnet100(fp16=False)
  netArc.load_state_dict(torch.load('arcface_model/backbone.pth'))
  netArc.eval()
  ```
- Release `https://github.com/ai-forever/ghost/releases/tag/arcface` (published 2021-12-14, body “InsightFace arcface model”) contains `backbone.pth` **261,223,796 B** and `iresnet.py` **7,336 B** (asset metadata fetched; weights **not downloaded** in this phase). **[V] metadata**
- Source preprocessing for embedding (`inference.py` + `core.py`):
  1. `cv2.imread(source_path)` returns BGR; `crop_face(img, app, args.crop_size)` crops/aligned at `--crop_size` default **224**; then `source.append(img[:, :, ::-1])` converts the crop to **RGB**.
  2. `normalize_and_torch`: cast float32; if max > 1 divide by 255; permute to `1x3x224x224`; normalize `(x - 0.5) / 0.5`, i.e. [-1,1].
  3. `core.py`: `source_embeds.append(netArc(F.interpolate(source_curr, scale_factor=0.5, mode='bilinear', align_corners=True)))` → 112×112 bilinear resize to `iresnet100`.
  4. `netArc` returns 512-d vector from the `features` `BatchNorm1d(512)` layer (`iresnet.py` lines ~88–132). **No L2 normalization is applied before passing to `G`** (`G(Xt, embed)`); `F.normalize` is used only for target-similarity matching in video processing. Do not silently L2-normalize the source vector.
- Training path (`train.py` lines 58–72, `Dataset.py`): reads RGB, normalize [-1,1], `F.interpolate(Xs_orig, [112,112], mode='bilinear', align_corners=False)` (note `align_corners=False` in training vs `True` at inference), `embed = netArc(...)`; generator trained with `Y, _ = G(Xt, embed)`, identity loss `1 - cosine_similarity(embed, netArc(Y))`. Training data loader applies `transforms.Resize((224,224))` for ArcFace and `(256,256)` for generator; preprocessing (`preprocess_vgg.py`) crops 224 aligned faces. This confirms the expected source embedding belongs to the original GHOST iresnet100 ArcFace feature space, not an arbitrary 512-d face embedding.
- Code `iresnet.py` is an IResNet with `IBasicBlock`, `layers=[3,13,30,3]` for iresnet100, `fc` + `features` BatchNorm. `arcface/backbone.pth` weight licence/dataset not documented in the release; InsightFace model policy says non-commercial research only; GHOST issue #25 (dataset? open, no reply) and issue #88 ArcFace permission questions unanswered (details §O).

### D.2 FaceFusion's alternative encoder/converter

Primary evidence: `https://github.com/facefusion/facefusion` master files `facefusion/processors/modules/face_swapper/core.py`, `facefusion/face_recognizer.py`, `facefusion/face_helper.py`, docs `https://docs.facefusion.io/introduction/licenses` (fetched 2026-12-15). **[V]/[DT]**

- FaceFusion's `ghost_1_256` entry: vendor `ai-forever`, license `Apache-2.0`, year 2022, type `ghost`, template `arcface_112_v1`, size `(256,256)`, mean `[0.5,0.5,0.5]`, std `[0.5,0.5,0.5]`, plus companion `crossface_ghost.onnx` / `.hash`.
- FaceFusion's generic recognizer is `arcface_w600k_r50.onnx` (InsightFace, docs metadata license `Non-Commercial`, template `arcface_112_v2`, 112×112, RGB swapped from BGR `/127.5 - 1`).
- `prepare_source_embedding` for model type `ghost`:
  ```python
  source_embedding = source_face.embedding.reshape(-1, 512)
  source_embedding, _ = convert_source_embedding(source_embedding)
  source_embedding = source_embedding.reshape(1, -1)
  ```
  `convert_source_embedding` runs `crossface_ghost.onnx` on input `'input'` and returns the converted 512-d embedding (unnormalized for ghost). Thus FaceFusion does **not** feed its raw w600k ArcFace embedding directly to `ghost_1_256.onnx`; it uses CrossFace to convert into the model's expected embedding space.
- `crossface_ghost.onnx` metadata: URL `https://github.com/facefusion/facefusion-assets/releases/download/models-3.4.0/crossface_ghost.onnx`, HEAD 200, **22,083,800 B**, last-modified 2025-08-27; `.hash` contains `6cabb296`; docs list CrossFace vendor FaceFusion, license OpenRAIL-M. Weight/conversion code not downloaded/inspected in this phase. `arcface_w600k_r50` asset URL had 404 at the literal `models-3.0.0` HEAD path checked; its documented metadata is in FaceFusion source/Phase 4.2. **[V metadata]/[DT]**
- FaceFusion default `face_swapper_weight` is `0.5`; `numpy.interp(0.5, [0,1], [0.35,-0.35]) = 0.0`, so default source-embedding balancing does not add target-weight (still source path above). Not needed for our fixed-effect design.

### D.3 Recommended identity strategy

**Recommendation (primary):** precompute fixed source embeddings **offline only** with original GHOST ArcFace `arcface/backbone.pth` using D.1 preprocessing, and bundle only the 27 resulting float32 embeddings (512 per portrait; 2,048 B each; 55,296 B total) plus a private manifest with effect IDs/counts/SHA-256 in the owner's private asset injection. No identity encoder runs on Android and no encoder weight is shipped in the public repo/CI/APK.

Reasons:
1. Original GHOST generator code/paths and original release identify the native source embedding as `iresnet100` + `arcface/backbone.pth`; this avoids an extra CrossFace converter weight and matches original preprocessing semantics.
2. The product has 13 fixed effects with 27 fixed source portraits; runtime identity encoding is not needed. Pretrained ArcFace is extra size/CPU/RAM and adds a far stricter licence distribution problem.
3. Offline precomputation is private and can be validated on the owner's workstation against the FaceFusion-converted ONNX before any Android implementation depends on it.

**Mandatory fallback:** if Phase 5.2.2 compatibility validation shows original ArcFace embeddings produce wrong identity/visual output with the FaceFusion ONNX, switch the **offline** encoder to FaceFusion's ArcFace w600k + `crossface_ghost` path (private only) and re-generate embeddings. Do not implement on-device encoder switching, do not mix embedding spaces, and do not claim compatibility without evidence.

**Compatibility status:** **NOT demonstrated** (see §E). No ArcFace model was downloaded in Phase 5.2.1, no vectors generated, no visual swap executed. This is the reason the phase result is PARTIAL. If compatibility cannot be demonstrated in Phase 5.2.2, implementation must remain blocked.

---

## E. Compatibility evidence

| # | Claim / decision | Primary evidence (accessed 2026-12-15) | Status / confidence |
|---|---|---|---|
| E1 | `ghost_1_256.onnx` identity/contract | Actual local ONNX inspection and emulator load in `docs/PHASE5.1.1-GHOST-MODEL-ACQUISITION.md` §E/G: SHA-256 `4eac2802…b3e924`, size 514,902,950, IR 7 opset 15, inputs `target` `[1,3,256,256]` + `source` `[1,512]`, 9 outputs; output `0` `[1,3,256,256]`; nodes `encoder.deconv*`, `generator.AADBlk1..8`, `Tanh` final. **[V]** | Verified; model is a 1-block AEI_Net-style generator. |
| E2 | Original generator expects 512-d source from iresnet100 `backbone.pth` | GHOST `inference.py` (`netArc = iresnet100`; `load_state_dict(backbone.pth)`), `network/AEI_Net.py` (`AADGenerator(..., c_id=512)`, `forward(self, Xt, z_id)`), `train.py` (`embed = netArc(...)`, `G(Xt, embed)`). **[V]/[DT]** | Verified in original code; exact embedding space is that ArcFace model. |
| E3 | Original GHOST target preprocessing/normalization | GHOST `utils/inference/core.py` (`transform_target_to_torch`: BGR→RGB `[2,1,0] /255`, `(x-0.5)/0.5`, permute), `utils/inference/image_processing.py` (`normalize_and_torch`), `video_processing.py` (`resize_frames(..., new_size=(256,256))`). **[V]/[DT]** | Verified exact code; Android must use RGB `(c/255-0.5)/0.5` NCHW. |
| E4 | Original GHOST alignment/crop | GHOST `insightface_func/face_detect_crop_single.py` (`estimate_norm(kps, crop_size, mode='None')`, `warpAffine(..., borderValue=0.0)`), `utils/inference/image_processing.py`, InsightFace `face_align.py` (`arcface_dst`, ratio = size/112, SimilarityTransform). **[V]/[DT]** | Verified; 224 template is `arcface_dst * 2`; see §H. |
| E5 | Original GHOST embedding preprocessing | GHOST `inference.py` source crop RGB; `utils/inference/image_processing.py` normalize [-1,1]; `core.py` `F.interpolate(..., scale_factor=0.5, mode='bilinear', align_corners=True)` into `netArc`; `iresnet.py` 512 features BatchNorm output. **[V]/[DT]** | Verified in original code; note training used `align_corners=False`, inference `True`. |
| E6 | FaceFusion converted model provenance | FaceFusion `core.py` `ghost_1_256` metadata vendor ai-forever, license Apache-2.0, converter docs `netrunner.exe`, size 256, mean/std 0.5; asset release `models-3.0.0/ghost_1_256.onnx` size 514,902,950, CRC32/local SHA match. FaceFusion docs licenses page lists GHOST converter `netrunner.exe`. **[V]/[DT]** | Verified metadata/asset match; original `G_unet_1block.pth` not downloaded/byte-compared. |
| E7 | FaceFusion's own recognizer cannot be passed raw to GHOST | FaceFusion `face_recognizer` model `arcface_w600k_r50` (InsightFace Non-Commercial, template arcface_112_v2) and `core.py` `prepare_source_embedding`/`convert_source_embedding` runs `crossface_ghost.onnx` for model type ghost. **[V]/[DT]** | Strong evidence the ONNX expects a converted/native GHOST space, not raw w600k. |
| E8 | CrossFace asset size/metadata | HEAD `models-3.4.0/crossface_ghost.onnx` 22,083,800 B, last-modified 2025-08-27; hash `6cabb296`; FaceFusion license docs CrossFace OpenRAIL-M. **[V metadata]/[DT]** | Verified metadata; converter not downloaded/inspected/numerically tested. |
| E9 | ORT 1.28 CPU executes real GHOST ONNX | Phase 5.1.1 emulator run: all 9 outputs finite with synthetic float32 inputs; median inference ~366–377 ms; model load metadata; output 0 min/max finite. **[V] emulator** | Runtime/operator compatibility verified for synthetic tensors only. |
| E10 | Identity-encoder compatibility with this ONNX | No original `backbone.pth` or FaceFusion ArcFace/CrossFace weights obtained; no embeddings generated; no visual swap or cosine/identity comparison; no byte comparison with original `G_unet_1block.pth`. **[P]** | **NOT demonstrated**; blocks PASS. Must be proven in Phase 5.2.2 before implementation acceptance. |
| E11 | Alignment template difference original vs FaceFusion | Original GHOST 224 InsightFace template scaled to effective 256 vs FaceFusion `arcface_112_v1*256`; coordinates in §H differ (e.g., mouth y ~211.12 vs 198.88, eye y ~118.16 vs 116.89, x first ~87.53 vs 90.81). **[V] calculation from code** | Meaningful geometric difference; A/B visual validation needed; do not assume equivalence. |
| E12 | YuNet detector compatibility/contract | Phase 4.1/4.2 inspection: OpenCV Zoo `face_detection_yunet_2023mar.onnx` 232,589 B, sha256 `8f2383e4…`, IR 6 opset 11, input `[1,3,640,640]`, 12 outputs (cls/obj/bbox/kps at strides 8/16/32), 53,121 params; model directory MIT; WIDER/RetinaFace caveat. **[V]/[DT]** | Graph/legal evidence verified earlier; actual Android ORT 1.28 YuNet load/latency still **[P]**. |

**Decision impact:** E1–E9 make the ONNX model and original GHOST path plausible and enough to design against; E10 means no Phase 5.2.2 implementation should claim an identity swap works until the embedding path is empirically validated with authorized private images and documented. The design explicitly includes a compatibility gate and fallback encoder.

---

## F. Detector comparison

All sources checked 2026-12-15; YuNet details in Phase 4.1/4.2 were previously downloaded only as small temporary model metadata (no model downloaded in this phase).

| Detector | Code/model licence | Landmarks / output | Size & runtime | Training data / legal caveat | Android / ORT fit | Performance evidence | Decision |
|---|---|---|---|---|---|---|---|
| **OpenCV Zoo YuNet `face_detection_yunet_2023mar.onnx`** | OpenCV Zoo model dir **MIT** (`LICENSE`: Copyright 2020 Shiqi Yu); source `ShiqiYu/libfacedetection.train` MIT commit `a61a428…`; current train repo BSD-3-Clause; OpenCV 4.x Apache-2.0. | Direct 5 landmarks per face + bbox + score; 12 ONNX outputs across 3 strides; fixed input `[1,3,640,640]` (2023mar); IR6 opset11, 106 nodes, 53,121 params. **[V]** earlier | **232,589 B**; ONNX Runtime 1.28 CPU already present; no new runtime; `2026may` dynamic 229,738 B alternative (sha256 `ebafce4e…`). | WIDER FACE page licence **CC BY-NC-ND**; train labels relabelled using InsightFace RetinaFace (2023mar) / SCRFD (newer); model-file MIT permits use/redistribution with notice, dataset-derivative interpretation unresolved. Private personal use conditional; do not publicly share adapted weights. | Best: ORT-only, no OpenCV Android library necessary, tiny, standard opset11 ops (Conv/Relu/MaxPool/Resize/Add/Transpose/Reshape/Sigmoid); ORT 1.28 CPU graph support expected but **Android load/latency [P]**. | OpenCV model README table AP: easy 0.8844 / medium 0.8656 / hard 0.7503; nodes ~10×10–300×300 px training note; OpenCV docs FaceDetectorYN preprocessing/postprocess available. **[DT]** | **SELECTED (conditional private use + Phase 5.2.2 Android test).** Pin 2023mar fixed 640; 2026may equivalent fallback if dynamic needed. |
| **MediaPipe BlazeFace / FaceLandmarker** (Google) | MediaPipe code Apache-2.0; model cards Apache-2.0 (Phase 4.2) | BlazeFace gives 6 keypoints (only one mouth point) → cannot directly feed 5-point alignment; FaceLandmarker gives 478 landmarks → derive 5 points + validate. | Short-range 229,746 B / full-range 1,083,786 B; FaceLandmarker bundle ~3.76 MB; `tasks-core` AAR ~34.9 MB, ARM64 JNI ~17 MB; latest minSdk 28 > app 26; contains `RemoteLoggingClient`/datatransport telemetry requiring stripping/disable. | Cleaner consent-based short-range training data per Phase 4.2 model card; still needs privacy audit of Tasks runtime. | Heavier second runtime; minSdk mismatch; telemetry work; 6 or 478→5 mapping complexity. | Official docs Pixel 6 BlazeFace short-range 2.94 ms CPU / 7.41 ms GPU (not app measurement). **[DT]** | **CLEAN-LICENCE FALLBACK**, not selected for minimal ORT-only Phase 5.2.2. |
| **InsightFace SCRFD 10G bnkps / `antelope`** (original GHOST detector) | InsightFace model policy non-commercial research only; GHOST release asset metadata. | Direct 5 landmarks (ArcFace order), bbox, score. | **16,923,827 B** (`scrfd_10g_bnkps.onnx`, GHOST release `antelope`), 640×640; larger; original GHOST threshold 0.6. | InsightFace non-commercial model policy; GHOST issue #88 ArcFace/Antelope questions unanswered; no permission found. | Could run via ORT if equivalent ops verified, but weight policy worse and model 73× larger than YuNet. | Original GHOST uses it; no Android measurement. **[DT]/[P]** | **REJECTED for Android** (licence + size; original reference only). |
| **InsightFace `buffalo_l` `det_10g`** (original web detector) | InsightFace policy non-commercial research only; `inswapper_128` blocked; original web currently uses this. | 5 landmarks/bbox/score; FaceAnalysis. | ~Large model pack; original web `det_size=(640,640)`; `MAX_FACES=10`. | InsightFace non-commercial; `buffalo_l`/inswapper redistribution blocked in Phase 4.1/4.2. | Would add model set/InsightFace dependency; not allowed/needed. | Original web behavior reference only. **[DT]/[V web code]** | **REJECTED for Android.** |
| **CenterFace** | MIT repo; ONNX weights in repo, no separate weight statement; WIDER training. | 5 landmarks, boxes. | 7,304,518 / 7,532,772 B ONNX; larger than YuNet. | WIDER CC BY-NC-ND caveat; older inactive (last push 2021). | Could use ORT but more size; no benefit. | README WIDER AP 0.935/0.924/0.875 multi-scale/flip; no Android test. **[DT]/[P]** | **BACKUP only; not selected.** |
| **Ultra-Light-Fast-Generic-Face / MTCNN / Haar** | MIT repos (ULFD/MTCNN), weight/data provenance incomplete for MTCNN; Haar no weights licence issue but poor. | ULFD no landmarks; MTCNN 5 landmarks but multi-stage; Haar no landmarks. | ULFD ~1 MB; MTCNN ~2 MB; conversions/extra work. | WIDER/RetinaFace caveat or unknown training data. | Needs separate landmark model or conversion; worse accuracy/maintenance. | No reason to choose over YuNet. **[DT]/[P]** | **REJECTED.** |

**YuNet exact preprocessing/postprocessing design for ORT (from official OpenCV source `modules/objdetect/src/face_detect.cpp` and `include/opencv2/objdetect/face.hpp`, branch 4.x, fetched 2026-12-15):**

- OpenCV `FaceDetectorYN` builds blob with `blobFromImage(pad_image)` default options: no scale (`1.0`), mean 0, no swapRB → **float32 NCHW BGR in 0..255**, after padding to divisor 32 with constant 0. For the fixed 2023mar model the input must be exactly 640×640×3. **[V] source**
- Design choice for arbitrary prepared images (604–? up to 2560): scale down preserving aspect to fit 640×640 (`s = min(640/w, 640/h)` if max>640; no upscale if smaller), place at **top-left** on a 640×640 zero canvas (same pattern as FaceFusion `restrict_frame` + top-left `prepare_detect_frame`); feed BGR 0..255 float32. Map detections back by `x / s`, `y / s` (both axes share aspect-preserving scale; no distortion, no center offset). This differs slightly from OpenCV demo's arbitrary `setInputSize`, but is required by fixed ONNX ORT input; document and test mapping on synthetic image. **[E]/[P]**
- Output decode (exact formulas from `face_detect.cpp`): for strides `[8,16,32]`, `cls`, `obj`, `bbox`, `kps`; clamp cls/obj to [0,1], `score = sqrt(cls*obj)`; bbox center `((c + bbox[0])*stride, (r + bbox[1])*stride)`, size `(exp(bbox[2])*stride, exp(bbox[3])*stride)`, top-left `center - size/2`; landmarks `(kps[2n]+c)*stride, (kps[2n+1]+r)*stride` for n=0..4. Filter score >= threshold; NMS IoU 0.3 (OpenCV default), topK 5000 before NMS; sort selected faces by score descending, tie-break by y then x; cap at **10** faces (original web `MAX_FACES=10`). Proposed default score threshold **0.6** (matches original GHOST antelope `det_thresh=0.6`; original web detector default differs; configurable pending validation). **[V source]/[E]/[P]**
- `face_detection_yunet_2026may.onnx` has dynamic H/W input and is re-exported from 2023mar; alternative if 2023mar fixed input causes memory/quality issue; not needed initially because 640×640 fixed is deterministic. Pin whichever exact file by SHA-256 and MIT notice; no model downloaded in this phase.

---

## G. Landmark system

### G.1 Coordinate system and order

- Coordinates: `PointF(x: Float, y: Float)` in **prepared image pixel coordinates**, origin top-left, x increases right, y increases down. The prepared image has already had EXIF orientation physically applied and may have been resized to ≤2560 px longest side by `AndroidPhotoPreparer`; detector maps from its 640 letterboxed frame back to prepared-image coordinates. All alignment math uses continuous pixel coordinates consistent with `cv2.warpAffine`/`SimilarityTransform` (integer coordinates at pixel centers).
- Canonical 5-point order used by GHOST/InsightFace ArcFace template (`arcface_dst` order; terms stated relative to the viewed image to avoid mirror ambiguity):
  1. viewer-left eye (subject's right eye) — `arcface_dst[0]`
  2. viewer-right eye (subject's left eye) — `arcface_dst[1]`
  3. nose tip — `arcface_dst[2]`
  4. viewer-left mouth corner (subject's right corner) — `arcface_dst[3]`
  5. viewer-right mouth corner (subject's left corner) — `arcface_dst[4]`
- YuNet output order from OpenCV official documentation and C++ source comment (`face.hpp` lines 62–70; `face_detect.cpp` lines 180–184):
  - `0–1` bbox x,y; `2–3` w,h; `4–5` **right eye**; `6–7` **left eye**; `8–9` nose tip; `10–11` **right corner of mouth**; `12–13` **left corner of mouth**; `14` score.
  - OpenCV Python demo labels `0=right eye`, `1=left eye`, `2=nose tip`, `3=right mouth corner`, `4=left mouth corner`; subject's right eye/mouth appears on viewer-left in a frontal face. FaceFusion `detect_with_yunet` passes these coordinates directly (no reorder) to `arcface_112_v1` whose first two template x values are smaller (viewer-left) then larger (viewer-right), confirming index 0 = viewer-left eye. Therefore mapping to GHOST canonical order is **direct index-for-index** `[YuNet 0,1,2,3,4] → [ArcFace 0,1,2,3,4]`. **[V]/[DT]**
- **Mandatory validation:** before accepting Phase 5.2.2, run a mirror-sanity test on an authorized private face or synthetic labelled face (left/right eye clearly distinguished) and assert the mapped points land on the correct sides; a mirrored mapping is a blocking bug. Do not assume any other detector has this order.
- Original web uses `buffalo_l` detector whose 5 landmarks are likewise ordered for InsightFace alignment; original GHOST antelope/SCRFD kps are consumed by `face_align.estimate_norm` in the same coordinate order. No 106-point landmarks are used for GHOST alignment; 106-point `2d106det` is used only for original mask generation (not available/selected, see §J).

### G.2 Failure/degenerate guards

- Reject a detected face's landmark set if any coordinate is NaN/Inf, duplicate/degenerate triangle/eye-midpoint distance is effectively zero, or the least-squares similarity transform is non-finite/negative/zero scale; record face as `AlignmentFailed` and continue to next face. Exact minimum thresholds for "too small" are deliberately not invented here; YuNet's score threshold/min training size filters tiny faces, and any additional `minEyeDistancePx` guard is a tunable parameter to validate in Phase 5.2.2 and document. A detected face touching image borders is not rejected (original GHOST aligns with zero padding and masks with border fade); it may produce artifacts and must be reported/visually tested. If no faces detected → `NoFacesDetected`; if faces detected but all alignments fail → `NoUsableFace`; if some succeed → return result and count skipped faces. **[E]/[P]**

---

## H. Alignment / crop

### H.1 Exact original GHOST alignment (primary design)

> **Correction from Phase 5.2.2A:** use original `insightface==0.2.1` five-template `estimate_norm(mode='None')` behavior (`src_map[224]`, lowest landmark error; frontal `src3` = FaceFusion `arcface_112_v1`), not the current-master `arcface_dst * 2` paragraph retained below as historical/current-master reference. See `docs/PHASE5.2.2A-ARCface-COMPATIBILITY.md` §§C/F/H.

Evidence: InsightFace `python-package/insightface/utils/face_align.py` (`arcface_dst`, `estimate_norm`), GHOST `face_detect_crop_single.py`/`multi.py` and `image_processing.py`/`video_processing.py` (all fetched 2026-12-15).

- GHOST calls `face_align.estimate_norm(kps, crop_size, mode='None')` with `--crop_size` default **224** (“Don't change this” in `inference.py`). In the current InsightFace `face_align.py` fetched on 2026-12-15 (master), `mode` is accepted but **not used** in `estimate_norm`; GHOST's code passes `mode='None'` and hits the `image_size % 112 == 0` branch: `ratio = 224/112 = 2.0`, `diff_x = 0`, so destination = `arcface_dst * 2`:
  ```text
  arcface_dst (112 base):
    [ 38.2946,  51.6963]   # viewer-left eye
    [ 73.5318,  51.5014]   # viewer-right eye
    [ 56.0252,  71.7366]   # nose tip
    [ 41.5493,  92.3655]   # viewer-left mouth corner
    [ 70.7299,  92.2041]   # viewer-right mouth corner
  GHOST 224 destination = arcface_dst * 2:
    [ 76.5892, 103.3926]
    [147.0636, 103.0028]
    [112.0504, 143.4732]
    [ 83.0986, 184.7310]
    [141.4598, 184.4082]
  ```
- Transform: `skimage.transform.SimilarityTransform().estimate(lmk, dst)` least-squares similarity (uniform scale, rotation, translation; no shear/perspective); returns 2×3 affine `M` mapping **source image coordinates → 224 crop coordinates**. Android implementation: closed-form 2D Procrustes/Umeyama similarity solve in pure Kotlin, same continuous coordinates; include unit test against a reference matrix computed from these exact equations (no new dependency). **[V]/[DT]**
- Crop: `cv2.warpAffine(image_full, M, (224,224), borderValue=0.0)` — default OpenCV bilinear interpolation (`INTER_LINEAR`), out-of-image pixels black 0 (all channels). No `BORDER_REPLICATE` in original crop. **[V]**
- Model target resize: `resize_frames` does `cv2.resize(crop_224, (256,256))` default `INTER_LINEAR` (bilinear) before normalization. So primary Android sequence is two-step: warp source → 224 bilinear border 0, then resize 224→256 bilinear. This matches GHOST training preprocessing crops 224 + resize 256 (`preprocess_vgg.py`, `utils/training/Dataset.py`) and inference. **[V]/[DT]**
- Inverse reconstruction transform (original `get_final_image` in `image_processing.py`): after model output, `cv2.resize(model_output_256, (224,224))`; compute mask in 224 crop space; `mat_rev = cv2.invertAffineTransform(M)`; warp swapped 224 face to full frame with `mat_rev`, `borderMode=cv2.BORDER_REPLICATE` (default bilinear); warp mask 224 to full frame with `mat_rev` default bilinear/constant-0 border; alpha blend. See §J. **[V]**

### H.2 FaceFusion alternative alignment (documented difference; A/B only)

Evidence: FaceFusion `facefusion/face_helper.py` `WARP_TEMPLATE_SET['arcface_112_v1']`, `estimate_matrix_by_face_landmark_5`, `warp_face_by_face_landmark_5`; `core.py` `swap_face` uses model template/size 256 (and may use pixel boost). **[V] code**

- Normalized template `arcface_112_v1` multiplied by `crop_size` 256 (FaceFusion `warp_template_norm = template * crop_size`):
  ```text
  [ 90.81, 116.89]   [165.19, 116.89]   [128.00, 156.56]
  [ 97.06, 198.88]   [158.94, 198.88]
  ```
- Transform via `cv2.estimateAffinePartial2D(landmark, template, method=RANSAC, ransacReprojThreshold=100)`; warp `cv2.warpAffine(temp, affine, (256,256), borderMode=BORDER_REPLICATE, flags=INTER_AREA)`; prepare crop BGR→RGB /255, mean/std 0.5. This is **not identical** to original GHOST: eye positions/scale differ and mouth template y differs by ~12 px at 256; border replication vs black; interpolation INTER_AREA vs bilinear. Original GHOST is the primary design because the generator weights come from that training pipeline; however, because the ONNX conversion package was published/used by FaceFusion with `arcface_112_v1`, **Phase 5.2.2 must A/B test both on authorized private images** (original 224 template + resize vs FaceFusion direct 256 template) and record which reproduces expected identity/geometry without artifacts. Do not hardcode one silently without that test; no new user-visible setting needed.

---

## I. Preprocessing / normalization

**Target input to `ghost_1_256.onnx` (`target` [1,3,256,256] float32):**

1. Starting from aligned 224×224 BGR-equivalent crop (from prepared image pixels; Android internally ARGB), resize to 256×256 bilinear (as original `cv2.resize` before normalization).
2. Convert to RGB (original `transform_target_to_torch`: `target[:, :, :, [2,1,0]] / 255.0` because OpenCV crop was BGR; our pixel extraction is RGB directly). Use `R = (argb >> 16) & 0xFF`, `G = (argb >> 8) & 0xFF`, `B = argb & 0xFF`.
3. Normalize `(channel / 255.0 - 0.5) / 0.5 = channel / 127.5 - 1.0` to [-1, 1].
4. Layout NCHW: plane 0 = R, plane 1 = G, plane 2 = B; shape `[1, 3, 256, 256]`; all float32; verify finite values. Same as original GHOST and FaceFusion `prepare_crop_frame` (both use RGB mean/std 0.5 after BGR→RGB /255). **[V]/[DT]**

**Source input (`source` [1,512] float32):**

- Load selected precomputed 512 float32 vector from private `EffectRepository`; verify length 512 and all finite; shape `[1,512]`; pass raw values (no L2 normalization unless Phase 5.2.2 compatibility test explicitly proves original/FaceFusion expects normalization; original GHOST passes raw iresnet100 `features` output to `G`). **[V]/[DT]/[P]**

**Output handling (`output 0` [1,3,256,256] float32):**

- Request only `"0"` from ORT: `session.run(inputMap, setOf("0"))` — method exists in cached ORT Android 1.28.0 `OrtSession` via `javap` (`run(Map, Set<String>)`). **[V]** This avoids materializing outputs `1`–`8` (24.64 MiB float total in current PoC path).
- Output 0 is RGB in [-1,1] (Tanh final in graph, mapping matches FaceFusion `normalize_crop_frame` for ghost and original `torch2image`): `clamp(y * 0.5 + 0.5, 0.0, 1.0) * 255.0`; convert to uint8 clipping/truncating consistently with original (`astype(np.uint8)` after clamp) and document rounding tolerance in pixel tests. **[V] code**
- Reject non-finite output values (NaN/Inf) → `InvalidOutput`/`InferenceFailed`, no partial output saved. Do not use outputs `1`–`8` (intermediate feature outputs in Phase 5.1.1 inspection). **[V]/[P]**

**No inference-time augmentation:** no ColorJitter, no flip, no auto-rotation beyond existing EXIF in `AndroidPhotoPreparer`, no alpha premultiplication, no extra color-space conversion (output is opaque RGB; input prepared JPEG has no alpha). Size cap remains PhotoPreparer's ≤2560 px; do not add new decode path or backend 10 MiB check.

---

## J. Blending / reconstruction

### J.1 Exact original GHOST behavior (reference, for comparison)

Evidence: GHOST `utils/inference/image_processing.py` `get_final_image`, `utils/inference/masks.py` `face_mask_static`/`expand_eyebrows`/`get_mask`/`erode_and_blur`, `coordinate_reg/image_infer.py` Handler 2d106det, `utils/inference/video_processing.py`. **[V]/[DT]**

- Original GHOST uses a separate **2d106det** landmark model (MXNet; `coordinate_reg/model/2d106det` assets in repo, ~5,022,546 B params) to get 106 2D landmarks in the 224 crop coordinates via fixed transform `M = [[0.57142857,0,32],[0,0.57142857,32]]`, `IM = [[1.75,0,-56],[0,1.75,-56]]`, 192×192 input with RGB conversion; `Handler.get_without_detection_without_transform` returns 106 points.
- Mask algorithm in 224 crop space:
  - Compute `offset` from landmark x-coordinate differences between swapped output and target crop at indices 1,2,13 and 17,18,29 (`left` minus etc.; exact code in `masks.py`). Choose `erode/sigmaX/sigmaY`: `offset > 6 → (15,15,10)`; `offset > 3 → (10,10,8)`; `offset < -3 → (-5,5,10)`; else `(5,5,5)`. Eyebrow expansion factor: `2.7` if erode 15; `0.5` if erode -5; else `2.0`; modifies specific 106-point eyebrow indices (`expand_eyebrows`).
  - `get_mask`: grayscale image; `cv2.convexHull` of all 106 landmarks; `fillConvexPoly` 255.
  - `erode_and_blur`: if erode>0 erode with `erode×erode` square kernel; else dilate with `-erode` kernel; `fade_to_border=True` sets `clip_size = sigmaY * 2` pixels at all four borders of the 224 mask to 0; GaussianBlur sigmaX/sigmaY; returns mask/255. **[V]**
  - Reconstruction: `frame = cv2.resize(model_output, (224,224))`; swap warp to full image with inverse `M` (`cv2.invertAffineTransform(M)`) bilinear `BORDER_REPLICATE`; mask warp with inverse `M` bilinear constant-0; `final = mask_t * swap_t + (1 - mask_t) * final`; cast uint8. Multiple faces sequentially update the same `final` frame. **[V]**
- Original **does not** do color correction, face parsing/segmentation, hair/ear protection, occlusion handling, or blending-gradient correction; entire mask relies on convex hull + feathered edges. Original web (`kirkifier.py`) used a different model (`inswapper_128.onnx` with InsightFace `paste_back=True`, internal 128-px mask/EMAP) and `buffalo_l` detector; GHOST's mask is not the same as the web result.

### J.2 Proposed Android classical blending (no extra model)

**Recommendation:** implement pure Kotlin image operations on the aligned 256/224 crops and output bitmap; **no additional segmentation/parsing/106-point model** in Phase 5.2.2. Required operations: affine inverse, bilinear sampling with border modes, polygon/ellipse mask rasterization, inner margin (morphological erode/dilate), box border fade, separable Gaussian blur, alpha compositing, RGB→ARGB conversion. All are small (224²/256²) and testable on JVM; avoid new OpenCV Android dependency (large native libs) unless tests show pure Kotlin too slow.

- **Mask approximation (must be labeled approximate, not original coordinates):** Since the original 106-point mask model is not selected, create a face mask in the aligned 224 crop space from the detector's face box and 5 landmarks (e.g., ellipse/convex polygon fitted to mapped face bounds/landmarks; inner margin; `clip_size` border fade and Gaussian sigma chosen in Phase 5.2.2 and documented as tunable—do not claim these are original GHOST parameters). Preserve original border-fade and Gaussian feather concepts; mask values in [0,1]; mask outside face must be 0 so non-face pixels are bit-identical. Use `BORDER_REPLICATE` for the inverse-warped face (matching GHOST) and constant 0 for mask inverse warp; blend inside the destination bounding box only, clip final values to 0..255 and write back. **[E]/[P]**
- **Optional original-fidelity path (not default):** reproducing exact original 106-point adaptive mask would require privately obtaining/converting `2d106det` to ONNX (InsightFace non-commercial/MXNet model assets; extra model ~5 MB; extra licence work). Evaluate only if visual tests show classical mask insufficient; not essential for Phase 5.2.2 and not added now. **[P]**
- **Color correction:** original GHOST and FaceFusion GHOST do not perform explicit color transfer; recommend **none initially** to stay faithful and avoid extra failure modes. If seams/lighting mismatch appear in Phase 5.2.2 test images, evaluate an optional simple masked color-mean/std match in RGB/LAB as an explicit, separately documented fallback—not silently enabled. **[E]/[P]**
- **Hair/ears/periphery/occlusion:** convex-hull/ellipse mask covers face region but not full hair/ears; border fade hides crop-edge seams; generator output can hallucinate background near crop borders if mask extends; hands/glasses/hair crossing the face will be overwritten inside the mask (no occlusion model), producing artifacts. Report as known limitation; no extra models in Phase 5.2.2 unless explicitly approved. **[E]/[P]**
- **Reproducing original web result:** user-facing behavior (all detected faces up to 10, one uniform random source per request, 13 effects, result image) can be preserved; pixel-level output cannot match `inswapper_128` and GHOST is a different generator/resolution/mask. Document this product expectation; original web's inswapper/buffalo_l are licence-blocked anyway.

---

## K. Multi-face and 13 effects

### K.1 Exact original web behavior (verified from `/home/vaca/proyectos/kirkify.me-main/kirkifier.py`, read-only)

- Effect list/validation: `kirk, beast, tamames, speed, willyrex, netanyahu, vegeta777, vinicius, yamal, rosalia, elonmusk, rubius, listo`; invalid effect → `INVALID_EFFECT`.
- Effect directories/prefixes and current source file counts (verified with `ls`): `kirk` 3 (`kirk_0..2`), `beast` 3 (`beast_0..2`), `tamames` 1 (`tamames_0`), `speed` 3 (`speed_0..2`), `willyrex` 5 (`willyrex_0..4`), `netanyahu` 3 (`netanyahu_0..2`), `vegeta777` 1 (`vegeta777_0`), `vinicius` 3 (`vinicius_0..2`), `yamal` 1 (`yamal_0`), `rosalia` 1 (`rosalia_0`), `elonmusk` 1 (`elonmusk_0`), `rubius` 1 (`rubius_0`), `listo` 1 (`listo_0`) = **27 source JPEGs** total. **[V]**
- Loading (`load_faces_from_dir`): sorted `prefix_*.jpg`, slice `MAX_SOURCE_IMAGES=5`, `cv2.imread`, `recognizer.get(image, max_num=1)` (buffalo_l detection+recognition; `detected[0]`), skips unreadable/no-face images; Kirk requires ≥1 source at startup else worker fails; non-Kirk load errors produce empty list. **[V web code]**
- Request (`handle_request`/`swap_faces`): default effect `kirk`; checks target path and effect; `source_face = choice(source_faces)` — Python `random.choice` uniform one source face per request; detects target faces `detector.get(image, max_num=MAX_FACES)` with `MAX_FACES=10`; if none → `NO_FACES_DETECTED`; loops `for face in faces: result = swapper.get(result, face, source_face, paste_back=True)` sequentially, using the **same randomly selected source face for every target face**; no per-face identity/randomization; no explicit too-small/partial-face branch; detector model/threshold decides; any swapper failure aborts request → `PROCESSING_FAILED`; target images are downscaled once if longest side > `MAX_OUTPUT_SIDE=3000` using `INTER_AREA`, output `imwrite` to `.jpg` (route contract). **[V web code]**
- Multiple identities per effect: effect has 1–5 source photos of the same labelled identity/character; random picks one photo/variant per request; it is not a mapping of different identities to different target faces. Max 5 source images due `MAX_SOURCE_IMAGES=5`; all current counts fit. **[V]**
- Original GHOST CLI (not the web service) has a different multi-face/target-selection behavior: `model_inference` computes ArcFace target embeddings, matches detected faces by cosine similarity (`similarity_th=0.15`) when multiple faces/target paths are given, smooths 5-point landmarks across video frames, and swaps matched target faces with the corresponding source embedding; this is reference context only, not the web effect behavior and not proposed for Android. **[V] original code**

### K.2 Proposed Android behavior and private `EffectSpec` dataset

- Preserve 13 effect IDs and exact source counts/filenames semantics; all effects run the same pipeline; no per-effect model. Define a private manifest (not public assets/portraits):
  ```text
  EffectEmbeddingDataset v1 (private, local only)
    effectId -> sourceEmbeddingIds[0..N-1]  (N = 3/3/1/3/5/3/1/3/1/1/1/1/1)
    each embedding: 512 little-endian float32 (2048 B), finite, from corresponding private source portrait
    manifest sha256/size/version, generated offline; no portrait images required at runtime
  ```
  Keep all 27 original portraits rights-pending and outside Git/public APK; only private embeddings/manifest may be injected locally for owner-only use. Do not invent identities or portraits, do not use synthetic/other faces as substitutes. If the owner later replaces portraits with cleared/owned assets, regenerate embeddings and update manifest counts while preserving `EffectSpec` effect IDs. **[V counts]/[E]/[P]**
- Effect selection: `EffectRepository.find(effectId)`; missing/empty manifest entry → typed `EffectUnavailable` (never fallback to `kirk`); select one embedding uniformly at random once per job using injectable `Random` (tests seed; production default `Random.Default`/SecureRandom not required) and apply that same embedding to every face, matching original web. `EffectSpec` carries `effectId`, list of `SourceEmbeddingId`s/vectors, manifest version/hash; no weight/image in versioned code. **[E]**
- Multi-face target: detect up to 10 faces; deterministic order by score descending then y/x; sequential align→swap→blend; if no faces → `NoFacesDetected`; if some face degenerate alignment fails → skip it, continue; if all fail → `NoUsableFace`; partial/border faces are attempted with zero-padded alignment and masked blending; too-small faces filtered by detector score/model behavior (no invented extra model); record `facesDetected/facesSwapped/facesSkipped` for diagnostics/tests. Original web no skip policy; this graceful skip is a deliberate Android error-handling design decision to be confirmed in §Q and tested. **[E]/[P]**
- Result output: same dimensions as prepared image, JPEG in app-private cache, atomic temp/rename, no partial file on error/cancel; no result upload/network. Random selection test: with seeded RNG and multiple runs, each source index appears uniformly; single job uses same source for all faces (observable via output/test fake engine). **[E]/[P]**

---

## L. Proposed Android architecture

Keep the existing single-module/manual-DI structure (ADR-0001/`AppContainer`), add no frameworks. Reuse Phase 3 `PreparedPhoto`/`PhotoPreparer` and Phase 5.1 `Sha256`/`OnnxRuntimeHost`/`GhostModelStore`; keep existing Phase 5.1 PoC tests working.

```text
LocalPhotoProcessor (domain interface; data/processing Android impl)
  ├─ ModelRepository        verifies private GHOST/YuNet/effect manifest files (existing GhostModelStore pattern)
  ├─ EffectRepository       loads validated private EffectSpec embeddings; random/source lookup
  ├─ LocalInferenceRuntime  OrtEnvironment singleton + lazy GhostSwapEngine/YuNet sessions; Mutex; close()
  │    ├─ FaceDetectionEngine  YuNet ORT wrapper: Bitmap pixels -> List<DetectedFace>
  │    ├─ FaceSwapEngine       GHOST ORT wrapper: Aligned target + embedding -> output0 RGB256
  │    └─ (offline private tool: no on-device IdentityEmbeddingEngine)
  ├─ FaceAlignmentEngine    pure Kotlin Procrustes similarity, warp, resize, inverse matrices
  └─ FaceBlendEngine        pure Kotlin mask/feather/inverse paste/alpha compositing
```

**Responsibility/interface contract (design sketch, not implemented):**

| Component | Responsibility / proposed interface | Inputs / outputs | Errors / cancellation / lifecycle |
|---|---|---|---|
| **ModelRepository** | Resolve/install/verify private files from app assets/filesDir using streaming hash; verify GHOST spec (size/SHA), YuNet spec (size/SHA), effect embedding manifest (size/SHA/schema). Reuse `GhostModelStore` (generalize or add sibling store) and `GhostModelSpec`; no network/download. | `verifyGhostModel()`, `verifyYuNetModel()`, `verifyEffectDataset()` → `VerifiedAsset(file,size,sha)` | `ModelNotConfigured`, `ModelMissing`, `ModelIntegrityMismatch`, `InsufficientStorage`, `StorageFailure`, `OutOfMemory`; suspend off main; verify once per process/job; cancellable; temp cleanup `finally`. |
| **EffectRepository** | Load private validated `EffectSpec` dataset; expose `effects: List<EffectSpec>` and `embeddings(effectId): List<FloatArray>`; validate 13 IDs/expected counts/512 finite floats; no portraits required. | manifest file → `EffectEmbedding(effectId, embeddings: List<FloatArray>)` | `EffectUnavailable`, `InvalidManifest`; immutable after load; no network. |
| **LocalInferenceRuntime** | Own process-wide `OrtEnvironment` (via `OnnxRuntimeHost`), one `OrtSession` per model lazily; configure ORT 1.28 CPU (`intraOpNumThreads` default 2, `interOpNumThreads` 1, `OptLevel.ALL_OPT`, arena configurable); serialize `run` calls with `Mutex`; `close()` releases sessions/options; never close on cancellation. | engine config + verified files → loaded sessions | `RuntimeInitializationFailed`, `ModelLoadFailed`, `OutOfMemory`, `SessionClosed`; lazy load off main; single instance in `AppContainer`; detector session and generator session independent; close in app shutdown/clears. |
| **FaceDetectionEngine** (YuNet) | Preprocess prepared bitmap to 640×640 BGR float32 0..255 with aspect-preserving top-left pad; run ORT; decode cls/obj/bbox/kps, clamp/score/NMS/threshold/topK; map back to prepared-image pixels; sort/cap 10. | `detect(pixels: ImagePixels): List<DetectedFace>` where `DetectedFace(id, box, score, landmarks: List<PointF>)` | `DetectorFailed`, `OutOfMemory`; no faces is normal empty list; cancellable before/after run; close result/tensors in `finally`; detector results small. |
| **FaceAlignmentEngine** | Exact GHOST 224 template and similarity least-squares solver; bilinear warp source→224 border0; resize 224→256 bilinear; compute forward/inverse affine matrices and image bounding box; support FaceFusion template A/B mode internally if needed. | `(ImagePixels, DetectedFace) → AlignedFace(crop224, target256Rgb, matrix224, inverseMatrix224, bounds)` | `AlignmentFailed` (non-finite/degenerate); skip per face; pure Kotlin deterministic, no Android Bitmap dependency preferred for testability; releases intermediate arrays. |
| **FaceSwapEngine** (GHOST) | Convert `target256Rgb` to NCHW float32 RGB [-1,1], create direct input tensors for `target [1,3,256,256]` and `source [1,512]`, call `session.run(inputs, setOf("0"))` on single session, validate shape/type/finite, denormalize output0 to RGB256, close result/tensors/input closeables in `finally`. | `swap(aligned: AlignedFace, embedding: FloatArray) → SwappedFace(rgb256)` | `InvalidInput`, `UnsupportedOutput`, `InferenceFailed`, `OutOfMemory`, `SessionClosed`; blocking ORT call not interruptible; check cancellation before/after; never copy outputs 1–8. |
| **FaceBlendEngine** | Classical mask/margin/border fade/Gaussian feather in aligned space; resize swapped 256→224; inverse affine warp face with `BORDER_REPLICATE` and mask with constant 0; alpha blend into mutable output pixel buffer only within bounds; clip/write. | `(MutableImagePixels, AlignedFace, SwappedFace) → Unit` or updated bounds | `BlendFailed` on invalid dimensions; pure Kotlin testable; no extra model; deterministic; memory bounded to crop/bbox. |
| **LocalPhotoProcessor** (orchestrator) | Resolve effect, verify/load private assets through runtime, choose random source embedding once, detect faces, loop sequentially align/swap/blend, write cache JPEG temp→atomic rename, cleanup temp `finally`, emit real stage progress. Domain interface returns `ProcessedPhoto(path,width,height,effectId,facesDetected,facesSwapped,facesSkipped)`. | `suspend process(photo: PreparedPhoto, effectId: String, onStage: (Stage)->Unit): LocalProcessingOutcome` | `LocalProcessingError` (ModelNotConfigured, ModelIntegrity, EffectUnavailable, NoFacesDetected, NoUsableFace, AlignmentFailed?, InferenceFailed, OutOfMemory, StorageFailure, InvalidInput); cancellation rethrows and deletes temp; no UI/network/fake results. |
| **Offline embedding tool** (host-only, private) | Compute/verify 27 embeddings from private portraits with original GHOST ArcFace or fallback FaceFusion path; produce packed `.bin` + manifest; not production code, not in app module/deps, not committed. | private portraits/models → private embeddings+manifest | Only run locally by owner; compatibility evidence recorded; no Android identity encoder model in APK. |

**Data/domain types:** `PointF`/`FloatRect`, `DetectedFace`, `AlignedFace`, `SwappedFace`, `EffectSpec`, `ProcessedPhoto`, sealed `LocalProcessingError`. Keep Android `Bitmap`/files confined to data/implementation layer (`data/processing`, `data/photo`) where practical; pure engines can operate on `IntArray`/`ByteArray` pixel buffers for JVM tests and reuse existing pattern (`domain` types carry no Android types except existing `PreparedPhoto`). Do **not** add a separate `IdentityEmbeddingEngine` in production; if later user-supplied selfie sources become a requirement, evaluate as a new phase with licence/size/compatibility analysis.

**Progress:** real stages only: `LoadingAssets`, `Detecting(n?)`, `SwappingFace(index,total)`, `BlendingFace(index,total)`, `Saving`; no fabricated percentages. **Cancellation:** `ensureActive()` before model load, between detection and each face/stage, before save; ORT native run cannot be interrupted; on cancellation do not close shared session (only clean job resources/temp). **ORT lifecycle:** lazy load once per process on first `process`; keep sessions warm for subsequent jobs; close only on explicit app cleanup/shutdown; `LocalInferenceRuntime` owns environment/options/sessions; existing Phase 5.1 `GhostOnnxEngine` remains for PoC/tests or is refactored carefully; don't create duplicate ORT environments. **No new network permission/deps/HTTP removal in Phase 5.2.2 core; existing app `INTERNET`/Phase 2 HTTP remains untouched until a later approved phase.**

---

## M. Memory management

### M.1 Measured facts (emulator) and storage estimate

- GHOST weights on disk: 514,902,950 B = 491.05 MiB. **Measured emulator API 36 x86_64** (not phone): integrity copy+SHA 1,083–1,256 ms; session create 1,503–2,008 ms; total load 2,609–3,327 ms; PSS before load 101,997–127,180 KB → after load 661,073–687,628 KB → after inference 948,039–972,984 KB; synthetic inference median ~366–377 ms. **[V] emulator**
- Private model debug APK measured 394,600,399 B (weight-free debug APK 78,507,854 B); APK compresses model asset. Runtime private `filesDir/models/ghost_1_256.onnx` extracted copy 514,902,950 B. Installed persistent storage with private APK ≈ 394.6 MB APK + 514.9 MB extracted model = **~909.5 MB decimal (~0.85 GiB)** before YuNet (0.23 MB), embeddings (55 KB), photos/results; first-run extraction needs ≥514.9 MB free in filesDir plus margin (recommend ≥1 GB free) and atomic temp copy is renamed, not duplicated permanently. On update/reinstall, budget additional free space/old APK. **[V]/[E]**
- Emulator PSS increase over baseline: ~560 MB after model load (weights + ORT graph/runtime); ~285 MB additional after inference (activations/arena/output buffers/copies; current PoC materializes all 9 outputs = 6,459,392 floats = 24.64 MiB plus Kotlin arrays). This is functional emulator evidence only; phone memory differs with OS, compactors, ORT native allocation, CPU threads. **[V] emulator/[E]**
- Per-image Android memory (prepared ≤2560 px ARGB_8888): one full bitmap = 2560×2560×4 = 25.0 MiB (decimal 26.2 MB); input + output copy ≈ 50 MiB; preview decode ≤1280 px ~6.25 MiB; per-face aligned 224 ARGB (0.19 MiB), 256 RGB bytes (0.19 MiB), 256 mask (0.06 MiB), input/output tensor float0 ~0.75 MiB each, tiny relative to GHOST session. Face count ≤10 sequential; do not allocate 10 full-size intermediate bitmaps. **[E]**

### M.2 Design measures

1. **Single session, lazy load:** one GHOST ORT session per process reused across jobs; never load a second session per face/effect. Loading once avoids repeated 2.6–3.3 s emulator copy/session work and duplicate ~0.5 GB models.
2. **Selective output:** use `session.run(inputs, setOf("0"))` verified in ORT 1.28 Java API; close `OrtSession.Result` in `finally`; copy only output `0` (0.75 MiB floats → 256 RGB bytes), never outputs 1–8. This removes ~24 MiB Kotlin arrays and associated native output buffers in the new engine (exact peak reduction unmeasured; verify on device).
3. **Tensor lifetime:** create input `OnnxTensor`s per call (direct FloatBuffer), close inputs + result immediately after copying; no retained native tensors; release detector result/NMS buffers after decode; avoid long-lived `FloatArray`/bitmap references.
4. **Bitmap/pixel management:** reuse the existing prepared JPEG/PhotoPreparer cap 2560 px; decode input once to ARGB_8888 or process pixel rows without extra full-size arrays; allocate output bitmap once per job; warp/blend only in 224/256 per-face buffers and destination bounding box; recycle intermediates/old preview bitmaps in `finally`; catch `OutOfMemoryError` → typed error, recycle, no partial file.
5. **Sequential faces and cancellation:** process faces one at a time under a `Mutex`; free per-face `AlignedFace`/`SwappedFace` references between faces; check cancellation between faces; no parallel inference (avoid concurrent native arenas/tensors and reduce peak).
6. **ORT allocator/thread tuning (experiment only, no dependency change):** default `intraOpNumThreads=2`, `interOpNumThreads=1`, `OptLevel.ALL_OPT`, CPU arena currently `true`; `SessionOptions.setCPUArenaAllocator(false)` is available in 1.28 (verified via javap) and may release activation buffers at latency cost; `setMemoryPatternOptimization` exists too. Benchmark arena on/off and thread count 2 vs 4 on physical ARM64 before changing defaults; do not promise a latency/memory outcome without data. **[V API]/[P]**
7. **Do not propose quantization/FP16/INT8 or NNAPI/GPU as unverified fixes:** model is FP32 opset 15 with Tanh/InstanceNorm/Resize/Expand/Shape/Gemm etc; no quantized/FP16 variant compatibility or quality verification exists; NNAPI partition/fallback could change memory/latency and not guaranteed better than CPU; existing CPU EP is the only verified path. Avoid `session.close()` on cancellation; only runtime shutdown/cleanup. **[DT]/[P]**
8. **Low-memory preflight:** before first load, check storage via repository; optionally read `ActivityManager.MemoryInfo` for a non-blocking warning/typed `InsufficientMemory` policy on clearly low-RAM devices, but always catch `OutOfMemoryError` and report; no new permission. Never silently lower model quality or swap models. **[E]/[P]**

---

## N. Expected performance and device viability

| Measurement / expectation | Evidence | Status |
|---|---|---|
| Emulator x86_64 API 36: model load total 2.6–3.3 s (hash 1.08–1.26 s + session 1.5–2.0 s) | Phase 5.1.1 logcat (`GhostOnnxPoC`); emulator only | **[V] emulator** |
| Emulator GHOST inference synthetic: first 415/731 ms; repeats median 366–377 ms (individual 364–750 ms); PSS ~948–973 MB after inference | Phase 5.1.1; emulator only | **[V] emulator** |
| Host Docker CPU reference ~616 ms | Phase 5.1.1 host `onnxruntime 1.19.2`; not Android/phone | **[V] host only** |
| YuNet detection latency on Android ORT 1.28 | Not measured; 232 KB opset11 model expected small relative to GHOST but must be benchmarked | **[P]** |
| Alignment/blending pure Kotlin 224/256 ops | Expected small vs GHOST inference (65k–196k pixel ops; Gaussian blur separable), but unmeasured on device | **[E]/[P]** |
| Multi-face latency | Sequential `N × GHOST inference + per-face detect/align/blend`; 10-face worst case roughly 10× inference plus overhead (emulator synthetic ~3.7–7.5 s plus overhead; phone unknown) | **[E]/[P]** |
| Physical ARM64 phone load/RAM/thermal/battery | Not available; no physical device test in Phase 5.1.1/5.2.1 | **[P]** (blocked for claims) |
| Thermal throttling | GHOST CPU FP32 128M parameters + 515 MB model; sustained multi-face/10-face jobs likely heat/throttle; no data | **[E]/[P]** |

**Realistic tentative device viability classes (untested hypotheses, not promises):**

- **Class A — target candidate:** arm64-v8a, Android API 26+, ≥8 GB RAM, ≥2 GB free storage; likely can load/run one face but must pass cold/warm/10-face thermal and PSS tests before claim.
- **Class B — borderline:** 6 GB RAM; likely LMK/OOM/thermal risk during 10-face jobs or background pressure; require physical measurement and explicit owner acceptance if supported.
- **Class C — unsupported/expected fail:** ≤4 GB RAM, 32-bit ABI, low free storage or low-memory devices; risk of native OOM/Kill; do not target or promise performance. Emulator PSS ~0.95 GB is already close to 4 GB device constraints; actual phone may be higher/lower. **[E]/[P]**

**Benchmark plan (Phase 5.2.2, only if physical device available):** record device model/SoC/RAM/Android/ABI/build, cold load (app start, model verify, session create), warm load, per-face latency distribution p50/p90/min/max over repeated runs (1 face, 5 faces, 10 faces), peak PSS/RSS and `dumpsys meminfo`, `dumpsys thermal`/battery temperature/battery drop over sustained loop, storage after extraction, emulator separately labeled; no phone performance statements from emulator.

---

## O. Licences / provenance

**Not legal advice. No rightsholder, publisher or lawyer was contacted in this phase. Intended use is private personal offline use on owner's own devices only; public/commercial release is not cleared.** All facts below are from 2026-12-15 primary-source checks or prior Phase 4.1/4.2 reports.

| Component | Code / source provenance | Weight/model licence evidence | Training data / restrictions | Private-use assessment & handling |
|---|---|---|---|---|
| **GHOST generator `ghost_1_256.onnx` (FaceFusion conversion)** | FaceFusion asset release `models-3.0.0/ghost_1_256.onnx`, 514,902,950 B, CRC32 `53447f7f`, SHA-256 `4eac2802…b3e924`; docs converter `netrunner.exe`; original GHOST release `sber-swap-v2.0/G_unet_1block.pth` 513,995,014 B (metadata only, not downloaded); graph nodes match AEI_Net 1-block U-Net/AAD. **[V]/[DT]** | Maintainer `AlexanderGroshev` in GHOST issue #88 (2024-01-15): “The model license is Apache 2.0. Commercial use is permitted under the Apache 2.0 license.” FaceFusion metadata labels GHOST Apache-2.0/year 2022. **[DT]** | GHOST repo Apache-2.0 LICENSE, but contains NVIDIA-derived files under CC BY-NC-SA 4.0 (9 files; issue #88 follow-up unanswered). Training used VGGFace2 (archived CC BY/BY-SA ambiguity) and CelebA-HQ (CelebA non-commercial research/no derived-data exploitation terms); optional WFLW eye detector (`WFLW_4HG.pth`, academic-only page) / super-res optional not needed. **[DT]/[P]** | **Private personal noncommercial use only; unresolved dataset/NVIDIA terms and conversion provenance; no public weights/APK/CI/Releases.** Keep private `~/models/kirkify/ghost/ghost_1_256.onnx`; do not claim public redistribution clearance or full legal resolution. |
| **GHOST original ArcFace `arcface/backbone.pth`** (recommended offline encoder; **not shipped**) | GHOST release `arcface` (2021-12-14) `backbone.pth` 261,223,796 B, `iresnet.py` 7,336 B; `inference.py`/`train.py` load into `iresnet100`. **[V metadata]/[DT]** | Release body “InsightFace arcface model”; InsightFace model policy non-commercial research only (Phase 4.1/4.2); GHOST issue #25 dataset question unanswered; issue #88 ArcFace permission comments unanswered (including 2026-10-24 clarification request); no permission demonstrated. **[DT]/[P]** | Training data not documented in GHOST release; likely InsightFace recognition data; non-commercial policy. **[DT]/[P]** | **NO permission established; do not bundle/ship in APK or public repo.** If owner privately uses it offline on own workstation to precompute embeddings after accepting risk, keep weights outside repo/CI; document unresolved uncertainty; alternative FaceFusion encoder has its own non-commercial/OpenRAIL terms. |
| **FaceFusion CrossFace `crossface_ghost.onnx` + ArcFace w600k** (fallback offline encoder) | FaceFusion docs: CrossFace vendor FaceFusion, license OpenRAIL-M; `crossface_ghost.onnx` release `models-3.4.0`, 22,083,800 B, hash `6cabb296`, last-modified 2025-08-27; FaceFusion `face_recognizer` `arcface_w600k_r50` vendor InsightFace, license Non-Commercial, template arcface_112_v2. **[V metadata]/[DT]** | OpenRAIL-M use-based restrictions + InsightFace non-commercial policy; not a clean public/commercial grant. **[DT]** | CrossFace training data not verified; ArcFace data policy non-commercial. **[DT]/[P]** | Fallback private offline precompute only; do not ship in APK/public repo; keep provenance/hash; legal condition unresolved. |
| **YuNet detector `face_detection_yunet_2023mar.onnx`** | OpenCV Zoo `models/face_detection_yunet/README.md` + `LICENSE` (MIT, Copyright 2020 Shiqi Yu); source `ShiqiYu/libfacedetection.train` commit `a61a428…` MIT; model 232,589 B, sha256 `8f2383e4…`; 2026may 229,738 B sha256 `ebafce4e…`; graph inspected Phase 4.1 (opset11). **[V]/[DT]** | Model directory explicitly MIT (“All files in this directory are licensed under MIT License”). **[DT]** | WIDER FACE official page licence **CC BY-NC-ND**; train labels relabelled using InsightFace RetinaFace (2023mar) / newer SCRFD; dataset/model-derivative nuance unresolved. **[DT]/[P]** | **Conditional private noncommercial use** with MIT notice/attribution; do not publicly share adapted detector; if owner requires clean dataset licence, MediaPipe FaceLandmarker Apache-2.0 is fallback (with telemetry/minSdk/runtime work). Not downloaded in this phase. |
| **Original web `inswapper_128.onnx` + `buffalo_l`** | Web repo uses InsightFace `FaceAnalysis(buffalo_l)` + `inswapper_128.onnx` (`kirkifier.py`); original web repo code MIT. **[V web code]** | InsightFace README says models/training data non-commercial research only; inswapper licensing contact; no grant to this project. **[DT]** | InsightFace non-commercial; exact training data not verified. **[DT]/[P]** | **Not used in Android design**; retained only as behavior reference; blocked for distribution/public use. |
| **ONNX Runtime Android 1.28.0** | Maven Central `com.microsoft.onnxruntime:onnxruntime-android:1.28.0`, AAR 45,634,470 B, ARM64 `.so` 28,637,280 B uncompressed; no telemetry classes/provider/permissions; source/LICENSE MIT. **[V] earlier** | MIT (Microsoft Corporation); include notices. **[V]/[DT]** | N/A | **Pinned/unchanged**; no bump to 1.29+/1.32 (default 1DS telemetry/network permissions/provider). |
| **OpenCV library/source** | We only used OpenCV source/docs as reference for YuNet formulas; **no OpenCV Android dependency added**. OpenCV 4.x source Apache-2.0; OpenCV Zoo model dir MIT. | N/A (not bundled code in this phase) | N/A | Prefer pure Kotlin implementation for alignment/blend to avoid new native dependency; if OpenCV library is later proposed, re-review licence/size. |
| **Kotlin/Compose/AndroidX** | Existing project dependencies: Apache-2.0 (and test-only EPL/JUnit etc); existing notices in `NOTICE.md`. | Apache-2.0 etc. **[V]** | N/A | Unchanged; no new dependencies in Phase 5.2.1. |
| **27 effect portraits and derived embeddings** | Original web repo has 27 JPEGs (13 effect dirs, total 8,877,294 B per Phase 4.1/4.2); no source URLs/licences/model releases; `kirk_0` EXIF Gage Skidmore only; `beasts` README Wikimedia CC BY-SA claim without file pages; others unsourced. **[V]/[DT]** | All **NO VERIFICADO** for redistribution. **[DT]/[P]** | Copyright/personality rights; stems/derived embeddings may be considered derived data; keep private. | **Rights-pending; keep 27 portraits and derived embedding dataset outside public repo/CI/Releases until resolved.** Private owner-use may proceed only with owner risk acceptance; no invented identities/portraits; replacing with owned/consented/synthetic faces changes named identities and requires new manifest. |

**Provenance caveat:** FaceFusion asset conversion used converter `netrunner.exe` per docs; conversion script/source/terms are not fully documented, and original `G_unet_1block.pth` was not downloaded/byte-compared. The ONNX was verified as a valid 1-block graph and asset hash/CRC matches FaceFusion's published `.hash`, but exact weight equivalence to the original release remains inference from structure/size/provenance, not a byte-level proof. **[DT]/[E]/[P]**

---

## P. Technical risks

| ID | Risk | Evidence / impact | Mitigation / status |
|---|---|---|---|
| R1 | **Identity embedding space mismatch** — original GHOST ArcFace vs FaceFusion w600k/CrossFace vs ONNX expected vector unknown; wrong embedding could produce wrong identity, distorted face, or no resemblance. | §D/E; no weights/visual test; core blocker for PASS. | **Gate Phase 5.2.2:** obtain private original encoder (or fallback) + authorized test image; precompute embeddings; run visual/identity A/B with both alignment templates; document output; if cannot demonstrate, stop/block implementation. |
| R2 | **Alignment template mismatch** original 224 InsightFace vs FaceFusion 256 `arcface_112_v1` + border/interpolation; crop zoom/translation differences. | §H; model is FaceFusion-converted but weights trained on original 224 pipeline. | Implement configurable internal alignment mode; A/B on authorized private images; choose and record; unit-test exact matrices/coordinates. |
| R3 | **Mask approximation/artifacts** without 2d106det: seam, hair/ears/periphery, hands/glasses occlusion, cloned background near crop edges, no color correction. | §J; original GHOST mask unavailable/licence/MXNet; web result used different inswapper mask. | Classical feathered mask with border fade, validate on authorized images; keep optional private 2d106det path explicit/not default; document limitations; no extra segmentation model without approval. |
| R4 | **Licence/rights uncertainty** GHOST datasets/NVIDIA CC BY-NC-SA, ArcFace/CrossFace/YuNet-WIDER, 27 portraits rights-pending; no public redistribution clearance. | §O; Phase 4.1/4.2 unresolved; no rightsholder contacted. | Private personal owner-devices only; no weights/portraits in public repo/CI/Releases; keep notices/provenance; owner risk acceptance or obtain permissions; if strict written clearance required, NO-GO. |
| R5 | **Memory/OOM/LMK** 491 MiB weights + ORT + activations/buffers; emulator PSS ~948–973 MB; 4 GB phones may kill; bitmap up to 25 MiB each + output. | §M/N; only emulator synthetic measurement; no physical device. | Single session, output0 only, sequential faces, recycle buffers, selective output, catch OOM, storage preflight; benchmark on physical ARM64 6/8 GB; document device floor, no promise. |
| R6 | **Performance/thermal** load 2.6–3.3 s emulator, inference ~0.37 s emulator synthetic; phone unknown; multi-face linear; sustained CPU throttle. | §N; no physical ARM64 measurement. | No phone claims; benchmark cold/warm/per-face/10-face/thermal/battery on real device; keep CPU EP; don't change ORT/quantize without validation. |
| R7 | **Detector accuracy/landmark errors** YuNet trained ~10–300 px faces; small/rotated/crowded faces may miss or misalign; Direct order mirror risk; no auto-rotation beyond EXIF. | §F/G; YuNet Android unmeasured; original GHOST antelope used 640 threshold 0.6; web buffalo_l. | Pin YuNet 2023mar; validate decode/NMS/landmarks with synthetic and authorized private photo; test mirror order explicitly; configurable score threshold; report no-face/skip; fallback MediaPipe if needed later. |
| R8 | **Partial/too-small faces** no original explicit min-size; clipping/border artifacts; skip policy may differ from original web (which attempts all detected and aborts job on error). | §G/K; original web code `loop faces` no try. | Design skips degenerate alignment only, reports count; tune optional minimum guard only with validation; document difference; decide in §Q. |
| R9 | **Private model/asset leakage** accidental commit/CI artifact/public APK/weight upload; local debug APK contains weights. | §M/O; Phase 4.2 T5; private APK 394 MB. | Keep Gradle private property/ignored `build/` staging, `.gitignore`, no CI model, no public release, verify `git status`/`find` before commits; private APK stays owner device only. |
| R10 | **ORT/dependency drift** bumping ORT 1.29+ adds telemetry/network permissions/provider; new dependencies enlarge APK/attack surface. | Phase 4.2 K; Phase 5.1.1 verification. | Pin ORT 1.28.0, no new dependency in design; CI checks manifest/permissions; re-audit any change. |
| R11 | **Output/temp/cancellation bugs** partial output, temp leaks, cancellation after native run starts, fake progress/results. | New pipeline design; existing patterns. | Atomic temp/rename, `finally` cleanup, cancellation checks between stages, real stage events only, typed errors, tests for temp/error/cancel. |
| R12 | **Original web result mismatch** GHOST 256 vs web inswapper_128/buffalo_l; exact pixels/identity style cannot match. | §J/K; web code verified. | State product behavior preserved, not exact visual output; do not claim reproduction; test authorized images and document differences. |

---

## Q. Pending decisions needing approval

| ID | Decision | Needed before | Options / recommendation |
|---|---|---|---|
| Q1 | **Identity encoder path & licence risk acceptance** | Phase 5.2.2 implementation acceptance | Prefer original GHOST ArcFace `backbone.pth` offline precompute (exact original code path) with owner acceptance of InsightFace non-commercial/unresolved terms; fallback FaceFusion ArcFace w600k + CrossFace OpenRAIL-M offline; no on-device encoder. Need owner confirmation and compatibility proof. |
| Q2 | **Alignment template choice** | Phase 5.2.2 visual validation | Use original GHOST 224 template as primary; A/B FaceFusion direct 256 `arcface_112_v1`; choose based on authorized private images; record in ADR/report. No UI choice. |
| Q3 | **Detector & YuNet WIDER caveat** | Phase 5.2.2 | YuNet 2023mar 232,589 B (MIT file; WIDER CC BY-NC-ND private-use risk) recommended; accept private-use condition or choose MediaPipe FaceLandmarker (Apache-2.0 but extra runtime/minSdk28/telemetry work); choose 2023mar vs 2026may dynamic if fixed input issue. |
| Q4 | **Blend mask fidelity/color correction/skip policy** | Phase 5.2.2 | Classical pure-Kotlin mask approximation (recommended, no extra model) vs private 2d106det conversion; no color correction initially; skip degenerate faces and continue vs abort job (recommend skip, report); partial/small face policy and optional min guard tuning. |
| Q5 | **27 portraits / effect embeddings rights** | Before private asset generation/use | Keep originals private outside repo only if owner accepts unresolved rights risk; or verify/replace with owned/consented/synthetic faces (changes named identities); all 27 remain NO VERIFICADO; precomputed embeddings are private derived assets. |
| Q6 | **Device/memory policy & benchmark devices** | Before phone viability claim | Define supported device floor (tentative 8 GB Class A, 6 GB borderline, ≤4 GB unsupported), required free storage (~1 GB), physical ARM64 test devices, acceptable latency/thermal thresholds; emulator results never used as phone claim. |
| Q7 | **Private asset packaging** | Phase 5.2.2 | Extend local Gradle private-path injection for YuNet + effect embeddings/manifest with size/SHA-256 BuildConfig fields (no public weights); decide whether embeddings can be side-loaded/updated via private build only; keep public CI weight-free. |
| Q8 | **Later UI/HTTP removal scope** | After Phase 5.2.2 | Core pipeline only in Phase 5.2.2; Compose wiring, 13-effect result screen, HTTP removal/`INTERNET` removal, save/share deferred to explicit later phase; do not start automatically. |

---

## R. Phase 5.2.2 implementation plan (NOT started; requires explicit authorization)

**Goal:** implement and verify the core local offline face pipeline behind a small interface with private local assets, synthetic/authorized tests, and compatibility proof; do not implement UI/HTTP removal/Phase 5.2.3 unless explicitly authorized.

1. **Preconditions/gates:** owner approves Q1/Q2/Q3/Q4/Q5/Q6/Q7; explicitly authorizes Phase 5.2.2. No Phase 5.2.2 code before that. Keep public repo weight-free, private model path outside Git unchanged.
2. **Private identity validation & offline embedding dataset (host/private):**
   - Obtain original `arcface/backbone.pth` (or approved fallback) privately outside repo; verify hash/provenance; run a private host script (kept outside app/versioned code or under ignored private tooling, not a production dependency) that aligns private source portraits with original GHOST 224 template and computes raw 512-d embeddings per §D; for an authorized private test face, run host/A/B visual swap checks with `ghost_1_256.onnx` and both alignment templates.
   - Record compatibility evidence (image comparison/identity inspection, output hashes, templates, embedding checks); if wrong/failed, try fallback facefusion path; if neither works, block Phase 5.2.2 acceptance and report.
   - Generate private `effect_embeddings.bin` + manifest with 13 effect IDs/counts (sum 27), SHA-256/size; verify no portraits/weights in public repo; all 27 remain private.
3. **Private asset wiring & ModelRepository/EffectRepository:**
   - Add local Gradle properties/env for YuNet model path and private effect embedding dataset path (names proposed: `kirkifyYuNetModelPath`, `kirkifyEffectEmbeddingsPath`) mirroring existing `kirkifyGhostModelPath`; compute size/SHA-256, stage only under ignored `app/build/generated/privateModelAssets/`; BuildConfig fields; default/CI remains `false`/empty and weight-free; include YuNet MIT notice in private build/NOTICE as appropriate.
   - Generalize/reuse `GhostModelStore`/`Sha256` for verified model files; implement `ModelRepository`/`EffectRepository` with schema/512/finite checks, typed errors, atomic extraction/temp cleanup, no network.
4. **Pure Kotlin geometry/image engine:**
   - Implement exact original GHOST 224 template similarity solver, affine inverse, bilinear warp (border 0 / replicate), bilinear 224→256 resize, output tensor normalization/denormalization, classical mask/margin/border fade/Gaussian blur/alpha blend; no new dependencies; JVM unit tests with exact template values, identity/rotation/scale transforms, border pixels, mask/bounds, non-face pixels unchanged, clip/truncation rules. Add internal alignment mode for A/B FaceFusion template only if needed for validation and not user-visible.
5. **ORT engines on existing 1.28.0:**
   - `YuNetFaceDetector` via existing ORT 1.28 CPU with exact §F preprocessing (BGR 0..255, 640×640 aspect-fit top-left pad) and §F decode/NMS/sort/cap 10; validate tensor names (`cls_8..`, `obj_*`, `bbox_*`, `kps_*`) and close results/tensors; unit tests with fake tensors/decode and device test with private YuNet model.
   - `GhostSwapEngine` reusing `OnnxRuntimeHost`/model store; input validation, `session.run(inputs, setOf("0"))`, output finite/shape/RGB denormalize, `finally` release; keep Phase 5.1 `GhostOnnxEngine` tests/API intact or refactor with passing tests; no ORT version changes.
6. **Orchestrator/runtime/domain:**
   - Implement `LocalInferenceRuntime` (lazy single sessions, Mutex, lifecycle, close), `FaceDetectionEngine`, `FaceAlignmentEngine`, `FaceSwapEngine`, `FaceBlendEngine`, `LocalPhotoProcessor` + typed `LocalProcessingError`/stage events, domain interface + Android impl under data/processing, `AppContainer` lazy wiring only (UI still not calling pipeline); no HTTP removal/`INTERNET` change; no new permissions.
   - Implement temp output JPEG atomic write/cleanup in `finally`, cancellation between stages, OOM mapping, skip-degenerate-face policy; record face counts; no fake progress/results.
7. **Verification & benchmarks:**
   - JVM: `./gradlew :app:testDebugUnitTest :app:lintDebug`; unit tests for geometry, detector decode, engine tensor contracts, orchestrator fake engines, cancellation/temp cleanup, random/source selection, manifest integrity, default weight-free BuildConfig; existing 164+ tests pass.
   - Emulator with private assets: build via local properties; `./gradlew :app:connectedDebugAndroidTest ...`; extend device tests for YuNet load/detection (synthetic/authorized), GHOST real inference with real embedding test asset, one/multi-face synthetic/authorized test, no-face/error/cancel, non-face pixels unchanged, output finite; keep model-dependent tests skipped in default/CI. Measure emulator separately.
   - Physical ARM64 benchmark plan per §N (cold/warm load, 1/5/10-face latency, PSS/RSS, thermal/battery, storage); do not claim phone viability until measured and owner accepts thresholds.
   - Visual A/B on authorized private test images: original template vs FaceFusion template, encoder path, mask quality; document results and limitations; no third-party portraits/public images in repo.
8. **Docs/git/stop:** update ADRs/reports with compatibility evidence, measured emulator vs phone data, limitations/risk acceptance; `git status`/find confirms no weights/portraits/public APK artifacts; commit/push docs + safe code changes with clear message; CI green; **stop; do not start UI/HTTP removal or Phase 5.2.3 without explicit authorization.**

---

## S. Acceptance criteria

**Phase 5.2.1 (this phase) — achieved subject to review:**

- [x] Complete design report with sections A–S, primary-source evidence URLs/file/sections, access date, confidence labels, honest limitations.
- [x] Current repo state and original web behavior re-audited; original web repo untouched.
- [x] No production code/dependency/manifest/APK/ORT/HTTP/model changes; no large model/portrait downloads; no weights in repo/Git/CI; git diff only documentation (+README docs link/status note).
- [x] Explicit PARTIAL status because identity-encoder compatibility is not demonstrated; no false PASS; Phase 5.2.2 not started.
- [ ] CI green after doc commit/push (see final report).
- [ ] Owner decisions/licenses in §Q acknowledged before Phase 5.2.2.

**Phase 5.2.2 (future, blocked until authorization and criteria met):**

- [ ] Identity encoder compatibility demonstrated on authorized private test image(s): chosen offline encoder + preprocessing produces expected source identity/visual swap with the exact `ghost_1_256.onnx`; fallback/blocker process documented; no unverified embedding-normalization/space assumptions.
- [ ] Model/asset integrity: GHOST size/SHA-256 `4eac2802…b3e924`, YuNet pinned size/SHA, effect manifest schema/counts/hash; missing/corrupt/wrong-size triggers typed errors, no fallback/fake result; no network/download; public/CI build remains weight-free.
- [ ] Exact alignment/tensor tests pass: original 224 template matrix and similarity solver match reference; bilinear border/replicate/inverse mapping; target RGB [-1,1] NCHW; output normalization; only output `0` requested/copied; no NaN/Inf output accepted; unit tests cover mirror/landmark order.
- [ ] Classical mask/blend tests pass: non-face pixels unchanged, face region blended, border fade/feather, no extra segmentation model/dependency; documented approximation vs original GHOST 106-point mask; color correction decision documented; partial/degenerate face policy tested.
- [ ] Multi-face/effects tests pass: ≤10 faces, same random source for all faces, uniform source selection/seeded RNG, 13 `EffectSpec` mapping/counts, no faces→error, degenerate skip/all-fail→error, no portrait/weight in public repo/CI.
- [ ] Orchestrator/runtime tests pass: sequential single-session processing, progress stages truthful, cancellation/temp/partial cleanup, OOM mapped, ORT lifecycle/tensor release no leaks; existing tests/lint/build/CI pass; no new permissions/deps; no HTTP/UI removal.
- [ ] Emulator verification with private assets passes and records emulator-only timings/PSS; physical ARM64 phone benchmark performed and reported separately before any phone viability/performance claim.
- [ ] Licences/private assets: all 27 portraits/ArcFace/CrossFace/YuNet-WIDER/GHOST caveats acknowledged; private-only handling; no public distribution/weights/APK; if strict written clearance required, NO-GO until obtained.
- [ ] Final Phase 5.2.2 report honest PASS/PARTIAL/BLOCKED/FAIL with evidence; stop before next phase.

---

## Evidence file index (primary URLs, accessed 2026-12-15 unless stated)

- GHOST repository `https://github.com/ai-forever/ghost` (main commit `44e58aad8600ee83ad4c8213aaa9698ccaf66c1c`, 2025-02-25): `inference.py`, `utils/inference/image_processing.py`, `utils/inference/core.py`, `utils/inference/video_processing.py`, `utils/inference/masks.py`, `insightface_func/face_detect_crop_single.py`, `insightface_func/face_detect_crop_multi.py`, `coordinate_reg/image_infer.py`, `network/AEI_Net.py`, `train.py`, `preprocess_vgg.py`, `utils/training/Dataset.py`, `utils/training/image_processing.py`, `utils/training/losses.py`, `download_models.sh`, `README.md`, `LICENSE`.
- GHOST releases: `https://github.com/ai-forever/ghost/releases/tag/sber-swap-v2.0` (`G_unet_1block.pth` 513,995,014 B), `.../releases/tag/arcface` (`backbone.pth` 261,223,796 B, `iresnet.py` 7,336 B), `.../releases/tag/antelope` (`scrfd_10g_bnkps.onnx` 16,923,827 B, `glintr100.onnx` 260,665,334 B). GHOST issues `#25` (ArcFace dataset), `#88` (licence/commercial/ArcFace comments), `#109` (arcface model missing).
- InsightFace alignment source: `https://github.com/deepinsight/insightface/blob/master/python-package/insightface/utils/face_align.py` (`arcface_dst`, `estimate_norm`, `norm_crop`); model policy/README per Phase 4.1/4.2.
- FaceFusion repository `https://github.com/facefusion/facefusion` master: `facefusion/processors/modules/face_swapper/core.py`, `facefusion/face_recognizer.py`, `facefusion/face_helper.py`, `facefusion/face_detector.py`, `facefusion/face_masker.py`, `facefusion/vision.py`, `facefusion/choices.py`; docs `https://docs.facefusion.io/introduction/licenses`; assets `facefusion-assets` release `models-3.0.0/ghost_1_256.onnx` / `.hash`, `models-3.4.0/crossface_ghost.onnx` (22,083,800 B, `.hash` `6cabb296`).
- OpenCV YuNet: `https://github.com/opencv/opencv_zoo/tree/main/models/face_detection_yunet` (`README.md`, `LICENSE`, `demo.py`); `https://github.com/opencv/opencv/blob/4.x/modules/objdetect/src/face_detect.cpp`; `https://github.com/opencv/opencv/blob/4.x/modules/objdetect/include/opencv2/objdetect/face.hpp`; OpenCV 4.x LICENSE; `https://github.com/ShiqiYu/libfacedetection.train` (commit `a61a428…`, README); WIDER FACE official page per Phase 4.1.
- ONNX Runtime: `https://github.com/microsoft/onnxruntime` v1.28.0 LICENSE; cached Gradle AAR `onnxruntime-android-1.28.0` (manifest/no telemetry verified in Phase 4.1/5.1.1); `javap` checked `OrtSession.run(Map, Set)` and `SessionOptions.setCPUArenaAllocator` in 1.28.0 runtime JAR; docs `https://onnxruntime.ai/docs/performance/tune-performance/threading.html` and `.../memory.html`.
- Local evidence: `docs/PHASE4.1-MODEL-LEGAL-REVIEW.md`, `docs/PHASE4.2-PERSONAL-USE-MODEL-RESEARCH.md`, `docs/PHASE4-FEASIBILITY-REPORT.md`, `docs/PHASE5.1-ONNX-GHOST-POC.md`, `docs/PHASE5.1.1-GHOST-MODEL-ACQUISITION.md`; original web `/home/vaca/proyectos/kirkify.me-main/kirkifier.py`, README, effect dirs; private model `~/models/kirkify/ghost/ghost_1_256.onnx`.
