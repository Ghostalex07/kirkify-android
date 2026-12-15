# Phase 4 — Feasibility Research: Fully Local, Offline Android Face Processing

**Date:** 2026-12-15
**Phase:** 4 — research and design only. No engine implementation, no ONNX Runtime dependency, no model weights added or downloaded, no Android configuration/code changed, no web-repository change, no Phase 5 implementation.
**Android repository:** `/home/vaca/proyectos/kirkify-android` @ `05f951c` (`Add Phase 3 local photo flow and preview`)
**Original web repository (read-only):** `/home/vaca/proyectos/kirkify.me-main` @ `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6` (`Replace Willyrex photo and add four source images [skip ci]`)
**Decision at a glance:** **PARTIAL / conditionally GO for a Phase 5 proof of concept, with two hard licensing gates before any Android implementation is released.** The current models (`inswapper_128.onnx`, `buffalo_l`) do **not** have redistribution permission for a distributed Android APK. A legally-cleared path is not yet proven end-to-end, but one candidate swap model family (GHOST, repository/release Apache-2.0, independently labelled Apache-2.0 by FaceFusion) and one clearly MIT-licensed detector (OpenCV Zoo YuNet) exist; both still require a written legal/provenance review, and the 27 original effect portrait JPEGs have unresolved rights.

**Evidence labels used throughout:**

| Label | Meaning |
|---|---|
| **[V] Verificado** | Verified directly in the repository, local model files, local Docker image, or local tool output on 2026-12-15. |
| **[DT] Documentado por terceros** | Stated by an official/primary third-party source (official docs, repository README/LICENSE, model card, Maven metadata) and not independently legally adjudicated. |
| **[I] Inferido** | Technical inference from inspected evidence; not directly measured or legal advice. |
| **[PT] Pendiente de prueba** | Must be measured or verified by execution/legal review in a later phase. |
| **[NV] No verificable** | Cannot be verified from available evidence in this research session. |

---

## A. Executive summary

**Overall verdict: PARTIAL — technically plausible with a different model stack; NOT legal to ship with the current model stack as-is.**

1. **[V]** The current Android app (Phase 3) already handles photo selection, camera capture, EXIF orientation, HEIC on API 28+, downscaling to 2560 px, JPEG re-encoding, metadata stripping, private temp storage and cleanup. It has **no** inference engine, no model files, no source-face images and no audio. Its release APK is 1,548,154 bytes (unsigned) and its only declared permission is `INTERNET`.
2. **[V]** The web service is a single Express route (`POST /api/upload`) that writes a temporary upload, sends one JSON line to a persistent Python 3.11 worker, which runs InsightFace `buffalo_l` detection + recognition at startup for the 13 effect source faces and `inswapper_128.onnx` on every target face, pastes each 128 px swap back into the full image, writes a JPEG, and serves it for about one hour.
3. **[V]** All 13 effects are the **same pipeline** with different source face image sets (27 JPEGs total, 8,877,294 bytes) and labels/thumbnails (13 JPEGs, 125,360 bytes). None uses a separate model, embedding class or graphic overlay. They can be represented as one configuration table plus per-source identity embeddings. No effect needs a duplicate implementation.
4. **[V]** Locally non-destructively inspected model facts: `inswapper_128.onnx` is 554,253,681 bytes, ONNX opset 11, IR 6, 138,554,907 parameters, inputs `target [1,3,128,128]` and `source [1,512]`, output `[1,3,128,128]`, 238 nodes using only standard ONNX ops. `buffalo_l` files present in the Docker image total 341,268,726 bytes, but the worker uses only `det_10g.onnx` (16,923,827 bytes) and `w600k_r50.onnx` (174,383,860 bytes); the alignment/attribute models are not used for the swap.
5. **[V]/[DT] HARD BLOCKER — current models cannot be bundled without permission.** InsightFace's README states that its **code** is MIT, but that its training data and models are **non-commercial research only**, and its 2025-11-24 update explicitly says to contact InsightFace for licensing of `inswapper` series and for `buffalo_l`. The web repository's own `LICENSE.md` is MIT for the repository code and does not grant weight rights; `inswapper_128.onnx` is downloaded from a public file host, not an official licence grant. **Bundling `inswapper_128.onnx` or `buffalo_l` in a distributed APK without written permission is blocked.**
6. **[DT]/[PT] Candidate alternative found, not yet legally cleared.** FaceFusion's current model set labels `ghost_1_256.onnx`, `ghost_2_256.onnx`, `ghost_3_256.onnx` as `vendor: ai-forever`, `license: Apache-2.0`; the GHOST repository (`ai-forever/ghost`, formerly `sberbank-ai/sber-swap`) is Apache-2.0 and its releases host the trained weights. FaceFusion's asset release lists `ghost_1_256.onnx` at 514,902,950 bytes, 256×256 input plus a 512-dimensional identity embedding. **Caveat [PT]:** GHOST's README describes training on VGGFace2, and we could not verify VGGFace2's current licence terms in this session; a legal review must confirm that Apache-2.0 covers the distributed weights and that training-data restrictions do not prevent app distribution. If that review fails, no clearly redistributable face-swap model for Android was found.
7. **[V]/[DT] Detector replacement is clear.** OpenCV Zoo `face_detection_yunet` is explicitly **MIT**-licensed in its model directory, about 232 KB, and outputs face boxes plus 5 landmarks, which is exactly the 5-point input needed by both `inswapper` and GHOST templates. OpenCV Zoo SFace (`face_recognition_sface`, 38,696,353 bytes) is explicitly **Apache-2.0** if runtime embeddings are ever needed for arbitrary user-supplied source faces; for the fixed 13 effects, source embeddings can instead be precomputed at build time (about 55,296 bytes for 27 × 512 float32 vectors) **if** the embedder licence and embedding compatibility are cleared.
8. **[DT] ONNX Runtime Android is viable for the runtime layer.** `com.microsoft.onnxruntime:onnxruntime-android` 1.32.0 is published on Maven Central (AAR 59,335,382 bytes, all ABIs), with Java/Kotlin APIs for CPU, XNNPACK and NNAPI, session options for threads/optimisation, and model loading by file path, byte array or `ByteBuffer`. Official docs state CPU is always available, XNNPACK is recommended first for non-quantised models, NNAPI is device/model-specific, NNAPI requires Android 8.1+ (API 27) and was deprecated in Android 15. **[PT]** Exact Android execution of `inswapper_128`/GHOST ops, memory, latency, FP16 behaviour and NNAPI partitioning have not been run on Android; no benchmark numbers are claimed.
9. **[V]/[DT]** Official Play limits as of this research: base module 500 MB compressed download; individual asset packs 1.5 GB; cumulative modules + install-time asset packs 4 GB; on-demand/fast-follow asset packs 30 GB; total 34 GB; legacy Play APK limit 100 MB; apps over 200 MB show a non-blocking mobile-data warning. `inswapper_128.onnx` gzip-compressed at level 1 measured 515,804,886 bytes (it barely compresses). A GHOST fp32 APK/AAB would therefore be large (roughly 0.5 GB plus runtime/app before compression of the model is measured); an fp16/quantised model could reduce that only if CPU/quality/operator compatibility is proven **[PT]**.
10. **Recommended direction [I]:** if the user accepts a different swap model and the legal review clears GHOST + effect assets, proceed to Phase 5 with a **local ORT Android CPU proof of concept** (YuNet MIT + GHOST candidate + Kotlin alignment/post-processing + precomputed source embeddings), packaged as a compressed archive extracted to private storage with SHA-256 verification. **Do not** ship or integrate `inswapper_128`/`buffalo_l` without written InsightFace permission. If the user requires exact inswapper visual parity or rejects GHOST's legal provenance, the requirement must be reconsidered (obtain a commercial/redistribution licence from InsightFace, keep a server, or change the feature).

---

## B. Real state of both repositories

### B.1 Android repository

| Item | Evidence |
|---|---|
| Commit / branch | `05f951c` on `main`; working tree clean before this report. **[V]** |
| Module structure | Single module `:app`, package `com.ghostalex07.kirkify`, manual DI (`DefaultAppContainer`), no Hilt/Room/WorkManager. **[V]** |
| Toolchain | AGP 9.5.3, Kotlin/Compose plugin 2.5.0, Compose BOM 2026.12.00, JDK 21 / JVM target 17, Gradle wrapper. **[V]** (`gradle/libs.versions.toml`, `app/build.gradle.kts`) |
| SDK levels | `minSdk 26`, `compileSdk 37.2`, `targetSdk 37`. **[V]** |
| Dependencies | AndroidX core/splash/ExifInterface/lifecycle/activity/navigation, Compose UI/Material3, coroutines, kotlinx.serialization, OkHttp 5.5.1; no ONNX Runtime, no ML library, no model asset. **[V]** (`app/build.gradle.kts`, `gradle/libs.versions.toml`) |
| Current APK artifacts on disk | Debug: 14,931,885 bytes, sha256 `960b509c...b429a24`; release (unsigned): 1,548,154 bytes, sha256 `ec9db8aa...b398dd7`. **[V]** |
| Manifest | `android.permission.INTERNET` plus AndroidX-internal dynamic receiver permission; no camera/storage/location/mic/contacts/notifications; `allowBackup=false`; non-exported FileProvider; camera intent query. **[V]** (`app/src/main/AndroidManifest.xml`) |
| Photo flow | Gallery via Photo Picker and system camera via FileProvider; `AndroidPhotoPreparer` detects JPEG/PNG/WebP/HEIC-HEIF, rejects 250 MP/32,000 px side, samples to 2560 px longest side, applies all 8 EXIF orientations, converts HEIC on API 28+ when platform decoder supports it, JPEG quality ladder 90→60 with resizing fallback to fit 10 MiB, strips metadata, writes private cache JPEG, deletes temp/partials in `finally`; preview decoder caps at 1280 px. **[V]** (`data/photo/AndroidPhotoPreparer.kt`, Phase 3 report) |
| Effects | 13 IDs in `EffectCatalog`: `kirk, beast, tamames, speed, willyrex, netanyahu, vegeta777, vinicius, yamal, rosalia, elonmusk, rubius, listo`. Tiles use original procedural `FaceMark`, not portraits. **[V]** (`domain/model/EffectCatalog.kt`, ADR-0002) |
| Current processing | None. Preview shows a non-clickable “Process with `<effect>` · PHASE 4” placeholder. UI never calls the network. **[V]** (`presentation/casting/CastingScreen.kt`, `CastingViewModel.kt`) |
| Retained HTTP layer | `core/network` (OkHttp factory/logging/cancellation), `core/server` (ServerConfig with release base URL empty), `data/remote` (KirkifyApi/DTOs/mappers), `data/repository/HttpUploadRepository` + stubs. Not used by UI. **[V]** |
| Recorded verification (Phase 3) | 134 JVM unit tests and 5 instrumented tests passed; lint clean; debug/release assemble succeeded. Not re-run in Phase 4. **[V]** (Phase 3 report) |
| ADRs | 0001–0014 accepted. ADR-0003 (“Keep processing remote”) is the decision Phase 4 now re-evaluates; ADR-0005 forbids fake progress; ADR-0006/0010 define permission/network/secrets posture; ADR-0013/0014 define photo preparation and temp lifecycle. **[V]** |

### B.2 Original web repository (read-only)

| Item | Evidence |
|---|---|
| Commit / status | `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`; working tree clean, not modified in Phase 4. **[V]** |
| Node | `engines.node >=20`, `.nvmrc` 24; deps `express ^5.3.0`, `multer ^2.5.0`; dev eslint only. **[V]** (`package.json`) |
| Python | 3.11; pins: numpy 1.26.4, opencv-python-headless 4.11.0.86, onnxruntime 1.19.2, onnx 1.23.2, insightface 0.7.3, scipy 1.17.1, albumentations 2.0.8, Pillow 10.4.0. **[V]** (`requirements.txt`) |
| Runtime architecture | `server.js` composition root; `src/app.js` Express app; `src/engine.js` persistent Python child JSON-lines; `src/routes/upload.js`; middleware security/request-context/rate-limit/upload; `src/maintenance.js` cleanup; `src/upload-gate.js`; `src/errors.js`. **[V]** |
| Effects | 13 effect directories with 27 source JPEGs, total 8,877,294 bytes; 13 thumbnail JPEGs in `public/effects/`, total 125,360 bytes. **[V]** (`kirks/`, `beasts/`, … `public/effects/`) |
| Models | `buffalo_l` downloaded at Docker build time from InsightFace (`det_10g.onnx`, `w600k_r50.onnx`, plus unused `2d106det.onnx`, `1k3d68.onnx`, `genderage.onnx`); `inswapper_128.onnx` downloaded from `https://bk4vz20t6s.ufs.sh/...` with pinned sha256 `e4a3f08c753cb72d04e10aa0f7dbe3deebbf39567d4ead6dce08e98aa49e16af`. **[V]** (`Dockerfile`, `kirkifier.py`, local Docker image `kirkify.me:latest`) |
| Local Docker image inspection | `kirkify.me:latest` exists locally. Read-only inspection confirmed model sizes and hashes; no model was downloaded or modified during Phase 4. **[V]** |
| Web assets/rights caveats | `LICENSE.md` MIT (Copyright 2025 Dylan Oonk) covers repository code only. README says `beasts/*.jpg` are from Wikimedia Commons (CC BY-SA attribution required if redistributed) and audio is YouTube-sourced and “not recommended for a public repo”. Other portraits' provenance is undocumented. **[V]** (`README.md`) |
| Test status | Phase 0 recorded 79/79 Node tests, lint and Python compile passing; Phase 4 did not re-run them (read-only research). **[V]/[PT]** |

---

## C. Complete original pipeline (request to final image)

**Evidence for this section:** directly inspected `kirkifier.py`, `src/routes/upload.js`, `src/engine.js`, `src/app.js`, `src/config.js`, `src/errors.js`, `src/upload-gate.js`, `src/middleware/*`, `src/lib/*`, `src/maintenance.js`, `server.js`, `public/script.js`, `public/index.html`, and installed `insightface 0.7.3` source inside `kirkify.me:latest`. All steps below are **[V]** unless marked.

```text
Browser (public/script.js)
  │  pick JPEG/PNG/WebP/HEIC; HEIC → canvas JPEG (max side 3000, q=0.92)
  │  POST /api/upload multipart: image + effect
  ▼
Express 5 (src/app.js → routes/upload.js)
  │  security headers/CSP/HSTS; request-id; in-memory rate limit; upload gate
  │  multer disk write to uploads/temp/<hex>.upload (≤10 MiB, 1 file)
  │  magic-byte check JPEG/PNG/WebP; effect default 'kirk' + allow-list
  │  outputPath = uploads/output/<prefix>_<uuid>.jpg
  ▼  JSON line on stdin
Python worker kirkifier.py (single process, jobs sequential)
  │  validate request_id UUID, path confinement, effect, target exists
  │  read target dimensions (Pillow header), decode with cv2.imread
  │  reject >30 MP, downscale longest side to ≤3000 (INTER_AREA)
  │  detector.get(image, max_num=10) → 0..10 faces with bbox + 5 keypoints
  │  no faces → NO_FACES_DETECTED
  │  choose ONE random source face for the effect
  │  for each target face, sequentially:
  │     align target 5 kps → 128×128 (face_align.norm_crop2)
  │     latent = normalize(source.normed_embedding @ emap[512,512])
  │     inswapper_128.onnx(target[1,3,128,128], source[1,512]) → [1,3,128,128]
  │     paste_back with mask/diff threshold + erosion/blur into current image
  │  cv2.imwrite JPEG to outputPath
  ▼  JSON line on stdout {"status":"ok","request_id":...} or {"error":"CODE",...}
Express responds {success:true,outputPath,originalName}; temp deleted in finally
Browser shows result from GET /uploads/output/<file>; cleanup deletes >1 h files
```

### C.1 HTTP/front-end details

1. Browser accepts JPEG/PNG/WebP and HEIC/HEIF; rejects >10 MiB; HEIC is converted client-side with `Image` + canvas, max side 3000, JPEG quality 0.92, then rechecked against 10 MiB. **[V]** (`public/script.js`)
2. Browser upload timeout is 45 s via `AbortController`; sends multipart `image` and optional `effect`; requires HTTP success, `payload.success === true`, and `outputPath` matching `/^\/uploads\/output\/[A-Za-z0-9._-]+$/`. **[V]**
3. Server security middleware sets CSP, `nosniff`, `DENY`, COOP/CORP, Permissions-Policy, Referrer-Policy; HSTS when secure. No CORS (same-origin web only). **[V]** (`src/middleware/security.js`)
4. Rate limit is in-memory fixed window: default 10 requests/60 s per IP (IPv6 bucketed by /64), returns 429 with `Retry-After`. Upload gate rejects when worker not ready, >2 concurrent per IP, >8 active uploads, or >4 pending requests (503 + `Retry-After: 5`). **[V]** (`src/middleware/rate-limit.js`, `src/upload-gate.js`)
5. Multer writes temp files with random 16-byte hex names plus `.upload`, limits file size 10 MiB, 1 file, 4 fields, 8 parts, field size 1024; MIME allow-list JPEG/JPG/PNG/WebP (HEIC rejected). Route then detects real type by magic bytes. **[V]** (`src/middleware/upload.js`, `src/lib/image-type.js`, `src/routes/upload.js`)
6. Effect is trimmed/lower-cased; absent or empty → `kirk`; any value outside the 13 IDs → 400. Output prefix mapping: `kirk`→`kirkified`, `beast`→`mrbeastified`, others `<id>ified` (e.g. `tamamesified`, `listoified`). **[V]**
7. Success response omits error code: `{success:true, outputPath, originalName}`. Errors serialize only `{success:false, error: "<human message>"}`; internal `AppError` codes are not sent. Status mapping: 400 missing/invalid file/effect, 413 too large, 415 unsupported/not an image, 422 `NO_FACES_DETECTED`, 500 `PROCESSING_FAILED`/internal, 503 engine not ready/exited/restarting/busy, 504 timeout, 429 rate limit, 404 not found. **[V]** (`src/errors.js`, `src/routes/upload.js`)
8. Temp upload is always unlinked in `finally`. Failed non-timeout outputs are deleted; timeout outputs get a 60 s grace deletion timer. Maintenance runs at startup and every 10 min, deleting temp/output files older than 1 h. **[V]** (`src/routes/upload.js`, `src/maintenance.js`)
9. Output static route is `/uploads/output` only, private cache 1 h, no auth; temp directory is never static. No accounts, history, polling or deletion API. **[V]**

### C.2 Worker protocol and lifecycle

- `server.js` spawns `python3 kirkifier.py`, pipes stdin/stdout JSON lines; stderr is logged only. Handshake is `{"status":"ready"}`. Request line: `{"request_id":"<uuid>","target_path":"...","output_path":"...","effect":"..."}`. Success line: `{"status":"ok","request_id":"..."}`; error line: `{"error":"<CODE>","request_id":"..."}`. **[V]** (`src/engine.js`, `kirkifier.py`)
- Default engine request timeout 30 s; late-response grace 30 s, then worker considered stuck and killed; unexpected exit restarts with exponential backoff (1 s doubling to 30 s, max 5 attempts before process shutdown). Pending queue max 4; worker processes one request at a time. **[V]** (`src/engine.js`, `server.js`, `src/config.js`)
- Worker validates `request_id` matches 36-char hex/UUID pattern, confines target to `uploads/temp` and output to `uploads/output` using resolved paths, validates effect allow-list, and checks target file exists. Unknown errors become `PROCESSING_FAILED`. **[V]** (`kirkifier.py`)

### C.3 Image processing and face swap details

1. `read_target_image`: reads dimensions with Pillow header first, rejects `IMAGE_TOO_LARGE` if >30 MP or non-positive, then `cv2.imread` (which applies EXIF orientation); rejects if still >30 MP; downscales longest side to ≤3000 with `INTER_AREA`; rejects unreadable with `INVALID_IMAGE`. **[V]**
2. Detection: `detector.get(image, max_num=10)` runs `buffalo_l` SCRFD `det_10g.onnx` with `det_size=(640,640)`, default detection threshold 0.5 and NMS 0.4; returns boxes + 5 keypoints. If empty → `NO_FACES_DETECTED`. **[V]** (`kirkifier.py`, installed `insightface/app/face_analysis.py`, `retinaface.py`)
3. Source faces: at startup, a second `FaceAnalysis` (`allowed_modules=["detection","recognition"]`) loads `det_10g.onnx` + `w600k_r50.onnx`; for each effect directory, sorted files matching `<prefix>_*.jpg`, up to `MAX_SOURCE_IMAGES=5`, are decoded, run through `get(image, max_num=1)`, and the first detected `Face` (including raw 512-d embedding) is stored. `kirk` must have at least one usable face or startup fails; each other effect's failure is swallowed and leaves an empty list. Then the recognizer is deleted. **[V]**
4. Per request, one source face is chosen uniformly at random from that effect's list and applied to **all** detected faces. There is no per-face source selection or face ordering in the request protocol. **[V]**
5. `INSwapper.get(result, face, source_face, paste_back=True)`:
   - Aligns target crop: `face_align.norm_crop2(img, target_face.kps, 128)`; 5-point similarity transform to ArcFace 5-point template, scaled 128/112 with `diff_x = 8.0` (because 128 % 128 == 0 rather than %112), warped with `cv2.warpAffine(..., borderValue=0.0)`. **[V]**
   - Input blob: `cv2.dnn.blobFromImage(aimg, 1/255.0, (128,128), (0,0,0), swapRB=True)` → float32 NCHW RGB in [0,1]. **[V]**
   - Source embedding: `source_face.normed_embedding` (raw `w600k_r50` 512-d embedding divided by L2 norm), multiplied by the model's last initializer `buff2fs` (512×512 float32, `emap`), then L2-normalised. **[V]**
   - Inference: `target [1,3,128,128]` and `source [1,512]` → output `[1,3,128,128]`. **[V]**
   - Post-process: transpose to NHWC, multiply 255, clip [0,255], cast uint8, BGR. **[V]**
   - Paste-back: computes `fake_diff = abs(bgr_fake - aimg).mean(axis=2)` (float32), zeros a 2-px border; inverts the alignment affine; warps `bgr_fake`, a full-white mask, and `fake_diff` back to the full target image (border 0); warps mask >20 → 255; thresholds `fake_diff` at `<10` → 0, `>=10` → 255; takes mask bounding indices to compute `mask_h`, `mask_w`, `mask_size = int(sqrt(mask_h*mask_w))`; erodes white mask with a square `k=max(mask_size//10,10)` kernel; dilates diff with 2×2; Gaussian-blurs mask with odd kernel from `max(mask_size//20,5)`, and diff with 5×5; divides both by 255; merges `mask * bgr_fake + (1-mask) * target` as float32 then uint8. **[V]** (`insightface/model_zoo/inswapper.py`)
   - Sequential multi-face loop writes the previous result back into `result` before the next face. **[V]** (`kirkifier.py`)
6. Output: `cv2.imwrite(output_path, result)` JPEG; failure → `WRITE_FAILED`. No explicit quality param (OpenCV default). **[V]**
7. Error codes emitted by worker: `INVALID_IMAGE`, `IMAGE_TOO_LARGE`, `NO_FACES_DETECTED`, `WRITE_FAILED`, `INVALID_PATH`, `INVALID_REQUEST_ID`, `INVALID_EFFECT`, `TARGET_NOT_FOUND`, otherwise `PROCESSING_FAILED`. **[V]**

---

## D. Server-dependency audit and Android feasibility mapping

**Difficulty** is the researcher's qualitative estimate **[I]** (Low / Medium / High), not measured.

| Original component | Function / technology | Android feasibility | Adaptation needed / replacement | Difficulty | Risk |
|---|---|---|---|---|---|
| `public/` frontend (HTML/CSS/vanilla JS) | Pick file, HEIC→JPEG canvas, preview, effect deck, upload, before/after result, URL share/download, audio | UI already reimplemented in Compose Phases 1–3; result UI missing | Keep Compose UI; add progress/cancel/result/save/share; do not port web audio; replace URL share with file share | Low | Play/privacy policy for face swap |
| Express 5 HTTP server / static serving / security headers / CORS / rate limit / upload gate / health | Server APIs and anti-abuse | Not needed on-device; in-process pipeline has no remote clients | Delete HTTP stack and server config rather than keep dead backend; replace gate with single local processing job/mutex | Low | Keeping dead network code invites permission/attack surface |
| `multer` + temp upload + magic bytes + filename sanitization | Receive upload, validate format/size | Already replaced by Android Photo Picker/camera + `PhotoPreparer` (JPEG decode/encode/limits) | Reuse Phase 3 prepared JPEG; no multipart/network | Low | None beyond existing photo flow |
| Node `KirkEngine` JSON-lines child supervision, timeouts, restart backoff | Worker lifecycle | No child process; Kotlin coroutine/executor + native ORT session | Replace with `LocalInferenceRuntime` + `ProcessingCoordinator` (single job, typed errors, cancellation, session lifecycle) | Medium | Cancellation mid-native-run, model load crash, memory |
| Python `kirkifier.py` path confinement, effect dispatch, random source, multi-face loop | Pipeline orchestration | Port logic to Kotlin | `EffectRepository` config-driven; `FaceProcessingPipeline`; sequential faces; checks between stages | Medium | Parity of ordering/thresholds; performance |
| Python image decode/EXIF/resize/limits (`cv2.imread/PIL`) | Target image preparation | Already ported to `AndroidPhotoPreparer` (JPEG upright max 2560, limits) | Reuse Phase 3 `PreparedPhoto`; optional adjust max side/face limit per device | Low | 2560 vs 3000 px difference; HEIC API26–27 limitation already documented |
| InsightFace `FaceAnalysis` detector `buffalo_l` `det_10g.onnx` (SCRFD 10G, 640×640, 5 kps) | Detect faces + landmarks for target | ORT Android can run ONNX, **but licence forbids bundling buffalo_l without permission** | Replace with MIT OpenCV Zoo YuNet (232,589 bytes, dynamic-input variant 2026may or fixed 2023mar) or another cleared detector; replicate NMS/top-10 selection | Medium | Licence of buffalo_l; YuNet small/dense-face accuracy; exact parity not guaranteed |
| InsightFace recognizer `w600k_r50.onnx` | Only used at startup to compute 27 source face embeddings | Not needed at runtime for the fixed 13 effects if embeddings are precomputed; model licence non-commercial | Precompute embeddings at build time with a cleared embedder; bundle ~55 KB vectors; if arbitrary user source faces are added later, need a cleared embedder (e.g. SFace Apache-2.0) and compatible embedding space | Medium | Embedding compatibility; licence of build-time embedder |
| 5-point alignment (`face_align.estimate_norm`, `norm_crop2`) | Similarity warp of 5 kps to ArcFace template | Pure math, reimplementable in Kotlin/Android | `FaceAlignmentEngine`: exact template coordinates, similarity solve, affine warp (border 0 for inswapper; border replicate for FaceFusion/GHOST template if matching GHOST), test against Python/OpenCV reference | Medium | Numerical/pixel parity; rotation/scale for extreme poses |
| `inswapper_128.onnx` inference | Identity swap on 128×128 crop | Technically ONNX Runtime Android CPU likely supports opset-11 standard ops, **but licence blocks distribution** | If written InsightFace licence obtained: ORT Android session + pre/post; otherwise substitute a cleared swap model (GHOST candidate) | High | Model licence BLOCKER; size 554 MB; performance unknown; 128 px output limits detail |
| `inswapper.py` pre/post + `paste_back` | Blob normalize, `emap`, normalize latent, transpose/clip, mask/diff warp, erode/dilate/Gaussian blur, alpha blend | Kotlin/Android bitmap/float arrays; heavy full-image float buffers if naive | `FaceSwapEngine` + `FaceBlendEngine`; operate in face ROI to bound memory; reproduce exact kernels or validated alternative mask/blend; typed errors | High | Visual parity, memory (several full-res float buffers), CPU cost of full-image Gaussian blur |
| GHOST alternative (`ghost_1_256.onnx`) | 256×256 swap conditioned on 512-d identity embedding | ORT Android candidate; licence/provenance legal review pending; **not inspected locally (no download)** | `FaceSwapEngine` with GHOST input/output contract; source identity embeddings precomputed; paste-back/mask logic based on verified reference implementation; benchmark CPU | High | 515 MB fp32; CPU latency/memory unknown; training-data/licence caveat; output differs from inswapper |
| Effect source loading/detection | 27 face images → embeddings, random per request | Source JPEGs themselves are rights-constrained; embeddings are tiny | `EffectRepository`/`EffectSpec` with 13 IDs, per-effect list of precomputed embeddings, uniform random choice per request; optional cleared artwork | Low–Medium | Portrait copyright/publicity rights; embedding provenance |
| Output JPEG + cleanup/maintenance | Write result and delete after retention | Android cache + cleanup already patterned in Phase 3 | `ResultStore` private cache JPEG, cleanup on replace/onCleared/orphan cleanup; user save/share via MediaStore/FileProvider | Low | Privacy/temp leaks |
| Error handling (`AppError`/`UploadError`) | HTTP status + human message | Replace with typed local errors | `ProcessingError` sealed interface; map model integrity/missing/OOM/no-face/cancel; never log paths/EXIF | Low | Missing error states if not enumerated |
| Docker / Fly / deployment / secrets | Build/host models | Not applicable; delete concept from Android | No server, no Fly, no hosting, no URL, no secrets; models packaged locally | Low | Distribution/size only |
| Audio / website metadata / privacy HTML | Website entertainment | Out of scope; audio rights caveat | Do not port audio; update in-app privacy copy for local processing | Low | Audio rights if ever considered |

**Conceptually reusable (algorithms/specs):** effect catalog/IDs, random-source-per-request semantics, max-faces limit, image limits/downscale semantics, 5-point template alignment math, inswapper/GHOST numerical pre/post-processing, paste-back/mask logic, error semantics, privacy/cleanup rules. **Must be reimplemented in Kotlin/Android:** engine supervision/orchestration, ONNX Runtime inference calls, tensor creation/normalization, image warping/blending/erosion/dilation/Gaussian blur, model storage/checksum/extraction, local result storage, UI progress/cancel/result/share. **Must be replaced or licensed:** `inswapper_128.onnx`, `buffalo_l`, effect portrait assets.

---

## E. Current model analysis

### E.1 `inswapper_128.onnx` (local Docker image, sha256 `e4a3f08c…`)

All facts below were verified by loading the ONNX graph locally with `onnx 1.23.2` / `onnxruntime 1.19.2` inside `kirkify.me:latest` (no download). **[V]**

| Property | Verified value |
|---|---|
| File size / hash | 554,253,681 bytes; sha256 `e4a3f08c753cb72d04e10aa0f7dbe3deebbf39567d4ead6dce08e98aa49e16af` |
| Format | ONNX IR 6, opset 11 (`ai.onnx`), producer `pytorch 1.12.1`; no metadata/licence fields embedded |
| Inputs | `target`: float32 `[1,3,128,128]`; `source`: float32 `[1,512]` |
| Output | `output`: float32 `[1,3,128,128]` |
| Graph size | 238 nodes, 76 initialisers, 138,554,907 parameters (mostly float32) |
| Operators | 20×Conv, 14×Pad (all `mode=reflect`), 7×LeakyRelu, 24×ReduceMean, 12×Sub, 36×Mul, 31×Add, 12×Sqrt, 13×Div, 12×Gemm, 24×Unsqueeze, 24×Slice, 6×Relu, 2×Resize, 1×Tanh (sum 238) |
| Notable attributes | `Resize` uses `mode=linear`, `coordinate_transformation_mode=pytorch_half_pixel`; `ReduceMean` axes `[2,3]`; largest initialisers are 1024×1024×3×3 style conv weights; last initialiser `buff2fs` is 512×512 float32 (`emap`, range approx -0.84..0.78) |
| Architecture inference | Graph shows a style-based encoder/decoder with AdaIN-like normalisation (`ReduceMean/Sub/Div/Sqrt`) and 1024-channel conv blocks, conditioned by a 512-d linear projection of the source embedding. This is an inference from graph structure, not an official architecture paper. **[I]** |
| Native preprocessing | crop 128×128 from 5 kps via ArcFace template with `diff_x=8`, BGR→RGB, /255, NCHW, source embedding × `emap` then L2-normalise. **[V]** |
| Native postprocessing | denormalise ×255/clip, paste back to full image with diff threshold 10, mask erosion/blur and diff dilation/blur. **[V]** |

**Android feasibility / limitations [I]/[PT]:**
- All operators are standard ONNX opset 11 and ORT's compatibility table states support for opsets 7+; a CPU EP run is the reference path to test. **[DT]/[PT]**
- 554 MB fp32 weights plus runtime/arenas/intermediates is a high memory burden for low-RAM Android devices; no Android measurement exists. **[I]/[PT]**
- NNAPI documentation lists `Pad` only for constant mode, while this graph has 14 reflect-mode `Pad` nodes; NNAPI will therefore partition/fallback or leave those nodes to CPU. **[DT]/[I]** XNNPACK explicitly supports Conv/Gemm/Resize/MatMul, not all graph ops (e.g. Pad/ReduceMean/LeakyRelu are not in its published op table), so mixed CPU/XNNPACK execution is expected. **[DT]/[I]**
- The model outputs only 128×128 face content; high-resolution target photos will show limited detail. This is inherent in the original model, not an Android bug. **[I]**
- Quantisation/FP16: ORT docs say FP16 conversion can halve size and is applicable on some GPUs, but CPU-mixed-precision tooling notes that CPU ORT does not support float16 ops; int8 quantisation can reduce size ~4× but may reduce accuracy and requires calibration. A third-party FaceFusion asset `inswapper_128_fp16.onnx` is 277,680,829 bytes, but no evidence yet shows it runs fast/correctly on Android CPU. Do not assume a 2×/4× size or speed win without a Phase 5 test. **[DT]/[PT]**
- **Distribution is blocked by licence** (Section H), regardless of technical feasibility.

### E.2 InsightFace `buffalo_l`

Files in local Docker image under `/opt/insightface/models/buffalo_l/` (read-only inspection): **[V]**

| File | Size (bytes) | Used by `kirkifier.py`? | Inspected I/O / ops |
|---|---:|---|---|
| `det_10g.onnx` | 16,923,827 | Yes, for target detection and source face detection | ONNX opset 11, IR 6, 4,225,830 params, input `input.1 [1,3,?,?]` float32 dynamic H/W; 9 outputs (3 scores, 3 bboxes, 3 × 5-kps groups at strides 8/16/32); 158 nodes (58 Conv, 36 Relu, 16 Add, 3 AveragePool, Resize, Shape/Gather/Slice, etc.). SCRFD 10G-family detector. |
| `w600k_r50.onnx` | 174,383,860 | Yes, only at startup to compute source embeddings | ONNX opset 11, IR 6, 43,590,976 params, input `input.1 [1,3,112,112]` float32, output `683 [1,512]`; 130 nodes (53 Conv, 25 PRelu, 26 BatchNorm, 24 Add, Gemm). ArcFace ResNet50-W600K recogniser. |
| `2d106det.onnx` | 5,030,888 | No | Landmark model, opset 12, 1.25M params, input `[None,3,192,192]`, output `[1,212]`. Loaded only if `landmark` module allowed. |
| `1k3d68.onnx` | 143,607,619 | No | 3D landmark model, opset 12, 35.9M params, input `[None,3,192,192]`, output `[1,3309]`. |
| `genderage.onnx` | 1,322,532 | No | Attribute model, opset 12, 0.325M params, input `[None,3,96,96]`, output `[1,3]`. |

- Total `buffalo_l` directory = 341,268,726 bytes; plus inswapper = 895,522,407 bytes model data baked into the Docker image. **[V]**
- Target alignment uses only the 5 keypoints emitted by `det_10g`; `2d106det`/`1k3d68` are not used by `kirkifier.py`. **[V]**
- **Mobile alternatives:** OpenCV Zoo YuNet is a 232,589-byte (2023mar) / 229,738-byte (2026may dynamic) MIT face detector with 5 landmarks and documented WIDER Face AP (0.8844 easy / 0.8656 medium / 0.7503 hard for 2023mar table). **[DT]** It is the strongest clearly licensed replacement found. SFace (Apache-2.0, 38,696,353 bytes full precision or 10,667,852 bytes block-quantised) is a MobileFaceNet verification model with 5-landmark warping, but its 128-d embedding space is **not** the 512-d ArcFace space used by `inswapper_128` or GHOST; do not assume drop-in compatibility. **[DT]/[I]** For the fixed 13 effects, the source embedding problem can be moved offline; for target detection only boxes + 5 landmarks are needed.

### E.3 GHOST candidate (alternative swap model)

Evidence **[DT]** from GitHub API/raw README/LICENSE, GitHub release metadata, FaceFusion `face_swapper/core.py`, and FaceFusion assets release metadata (no weights downloaded):

| Item | Evidence |
|---|---|
| Repository | `ai-forever/ghost` (README refers to `sberbank-ai/sber-swap`); GitHub license field `Apache-2.0`; README includes an ethics statement (not a licence term) |
| Weights in original releases | `sber-swap-v2.0`: `G_unet_1block.pth` 513,995,014 bytes, `G_unet_2blocks.pth` 737,523,486 bytes, `G_unet_3blocks.pth` 961,051,894 bytes; also discriminators, super-res, AWL detector, ArcFace `backbone.pth` 261,223,796 bytes, antelope detector weights (InsightFace-based, non-commercial caveat). |
| FaceFusion ONNX assets | `ghost_1_256.onnx` 514,902,950 bytes; `ghost_2_256.onnx` 738,727,769; `ghost_3_256.onnx` 855,514,631; metadata vendor `ai-forever`, **license `Apache-2.0`**, year 2022. |
| FaceFusion I/O logic (documented in `face_swapper/core.py`) | Model type `ghost`, template `arcface_112_v1`, size 256×256, mean `[0.5,0.5,0.5]`, std `[0.5,0.5,0.5]`; inputs: `target` crop 256×256 (BGR→RGB, /255, normalized, NCHW float32) and `source` 512-d embedding; FaceFusion converts its ArcFace w600k embedding via `crossface_ghost.onnx` (22,083,800 bytes) before weighting/normalizing; output crop normalized back to BGR. |
| Architecture | One-shot GAN face swap, U-Net generator with 1/2/3 AAD ResBlk blocks; image-to-image with identity embedding. **[DT]** (README/paper/code naming) |
| Quality | Published as a high-fidelity one-shot method for image/video; **no independent Android visual comparison against inswapper was performed [PT]**. |
| Android compatibility | ONNX ops not locally inspected (weight download forbidden in Phase 4). Standard opset likely but must be verified. Size ~515 MB fp32; CPU runtime/memory likely heavy **[I]/[PT]**. |
| Conversion needs | FaceFusion already supplies ONNX for `ghost_1_256`; original PyTorch weights would need export. Prefer the ONNX only after licence/provenance sign-off and SHA verification. |
| Restrictions | Repo/weights Apache-2.0 per repo/metadata; **training data caveat**: README's training instructions download VGGFace2. Whether VGGFace2 terms constrain redistribution of derived weights is **not legally established [PT]**. If using FaceFusion's `crossface_ghost.onnx` or non-commercial ArcFace w600k embedder, those activations bring separate licence issues; avoid them by precomputing embeddings at build time with a cleared pipeline (requires legal sign-off). |
| If using fixed effects | Precompute 512-d GHOST-compatible embeddings for the 27 original source faces; then neither `crossface_ghost` nor a face-recognition model is needed on device **[I]** (compatibility to be proven with the chosen reference implementation in Phase 5). |

### E.4 Other alternatives examined (no weight download)

| Model/repo | Exact model / licence evidence | Size / architecture / I/O | Android / conversion | Restrictions / verdict |
|---|---|---|---|---|
| SimSwap (`neuralchen/SimSwap`) | `LICENSE` file is **CC BY-NC 4.0**; README says “technical and academic use only” and VGGFace2-HQ dataset “for research purpose” **[DT]** | FaceFusion asset `simswap_256.onnx` 220,368,724 bytes; `simswap_unofficial_512.onnx` 239,249,034 bytes; 256/512 crop + embedding, template `arcface_112_v1` **[DT]** | ONNX already exists; needs FaceFusion `crossface_simswap`/an ArcFace embedder; small enough ~220 MB fp32 but non-commercial; performance unmeasured | **Non-commercial / academic only** — not suitable for a commercial app; even personal distribution wording is restrictive |
| FaceDancer (`felixrosberg/FaceDancer`) | Repo **CC BY-NC-SA 4.0**; HF `felixrosberg/FaceDancer` gated terms explicitly say models/weights cannot be used commercially, including produced images; ArcFace HF model is MIT **[DT]** | TensorFlow `.h5` configs A–E; 256/512-ish; needs ArcFace-Res50 and RetinaFace; no ONNX prebuilt found | TensorFlow→ONNX conversion nontrivial; likely heavy; no Android evidence | **Non-commercial + no commercial outputs** — exclude |
| E4S (`e4s2022/e4s`) | Repository **MIT**; pretrained RGI checkpoint from Google Drive with no explicit weight licence; depends on face-parser, FaceVid2Vid, GPEN, RetinaFace, StyleGAN2 checkpoints with separate/unclear licences **[DT]** | PyTorch; StyleGAN2/RGI + GPEN + face parser pipeline; no ONNX; not inspected weights | Very heavy multi-stage pipeline, conversion to Android ONNX unrealistic for current scope **[I]** | Weight licence and dependency licences **unclear** — exclude unless clarified |
| FaceFusion model set (`facefusion/facefusion`) | Current repo licence `LICENSE.md` is marked `OpenRAIL-AS` (Copyright 2026 Henry Ruhs); model metadata labels each model separately: `ghost_*` Apache-2.0; `inswapper_128`/`inswapper_128_fp16` Non-Commercial; `simswap_*` Non-Commercial; `blendswap_256` Non-Commercial; `hiface_unofficial_256` Unknown; `hyperswap_1a/b/c_256` ResearchRAIL; `uniface_256` Unknown; `alphaface_256` Non-Commercial; detectors `retinaface`/`scrfd` Non-Commercial, `yolo_face` GPL-3.0, `yunet` MIT; landmarkers `2dfan4` MIT, `hrffa` MIT, `peppa_wutz` Apache-2.0, `fan_68_5` OpenRAIL-M **[DT]** | Asset sizes: alphaface 555,624,110 (v3.9.0); hififace? not retrieved; hyperswap unknown; uniface 406,964,143; yunet 232,475; etc. **[DT]** | `ghost_1_256` is the only face-swap model carrying an explicit Apache-2.0 label in the set | Use only as evidence/metadata; do not copy FaceFusion code/model assets without reviewing their own terms |
| MobileFaceSwap (`Seanseattle/MobileFaceSwap`) | Repository **Apache-2.0**, but README currently says only “Code will be released soon” and has no code/weights **[V via GitHub]** | Paper “lightweight framework for video face swapping (AAAI 2022)”; no downloadable model verified | No usable artifact | **No verified weights** — cannot use |
| `uniface_256` | FaceFusion metadata vendor `xc-csc101`, licence **Unknown**, 406,964,143 bytes, template `ffhq_512`, takes source face image (no embedding network) **[DT]** | Potentially useful size/IO but licence unknown | ONNX exists; licence unknown | **Unknown licence** — exclude |
| `hyperswap_*_256` | Vendor FaceFusion, licence **ResearchRAIL**, fp16 ONNX, 256×256, arcface_128 template **[DT]** | Likely ~? (not retrieved); research licence | ONNX exists but research-only | **Not redistributable commercially** |
| `hififace_unofficial_256` / `blendswap_256` / `alphaface_256` | FaceFusion metadata: licence **Unknown** / **Non-Commercial** / **Non-Commercial** **[DT]** | 256×256 ONNX | ONNX exists | **Excluded** |
| `bytedance/DreamID-V` (diffusion) | Apache-2.0 repository; diffusion transformer / Wan-2.1 based; requires GPU/multi-GPU inference scripts, large checkpoints **[DT]** | Video/image diffusion, not ONNX mobile; many GB **[DT]/[I]** | Not feasible on Android CPU/mobile in this scope | Exclude for on-device Phase 5; not a mobile-designed swap model |
| 3D/dlib geometric swaps (e.g. `MarekKowalski/FaceSwap` MIT, `hrastnik/FaceSwap` MIT) | MIT code; traditional landmark/triangle warping, not neural identity swap **[DT]** | Lightweight but not equivalent visual quality/effects | Can run on Android if ported, but fails “retain effects” meaningfully | Only a non-equivalent fallback; not recommended |

**Finding:** No verified, mobile-designed, lightweight, clearly redistributable face-swap model with a demonstrated APK licence was found. GHOST `1-block` is the only neural face-swap model found with explicit Apache-2.0 repo/release and independent Apache-2.0 metadata, subject to the training-data legal caveat. **If the user's legal standard requires unambiguous commercial redistribution including training data, no compliant face-swap model has been verified in this session.**

---

## F. ONNX Runtime Android compatibility

### F.1 Official package and APIs

- **Artifact [DT]:** `com.microsoft.onnxruntime:onnxruntime-android`; Maven Central metadata fetched 2026-12-15 lists latest/release **1.32.0** (published 2026-11-13), AAR size **59,335,382 bytes**; Javadoc/source jars exist. Official install docs say to add `implementation 'com.microsoft.onnxruntime:onnxruntime-android:latest.release'` from `mavenCentral()`. **[DT]** (Maven metadata, ORT install docs)
- **Java/Kotlin API [DT]:** package `ai.onnxruntime`. Javadoc confirms:
  - `OrtEnvironment.getEnvironment()`; `createSession(String path, SessionOptions)`, `createSession(byte[] model, SessionOptions)`, `createSession(ByteBuffer, SessionOptions)`.
  - `OrtSession.run(Map<String, OnnxTensor>)` returns an `AutoCloseable` `Result`; `OnnxTensor.createTensor(env, FloatBuffer, long[] dims)` etc.
  - `OrtSession.SessionOptions`: `addCPU(boolean useArena)`, `addXnnpack(Map<String,String> providerOptions)`, `addNnapi(EnumSet<NNAPIFlags> flags)`, `setIntraOpNumThreads`, `setInterOpNumThreads`, `setOptimizationLevel`, `setMemoryPatternOptimization`, `setExecutionMode`, `addConfigEntry`, `setSessionLogLevel/Verbosity`; options must not be closed before sessions that use them; session options order determines EP priority; CPU is fallback by default.
  - `addQnn` exists in the Java API too (Snapdragon/QNN provider), but wasn't evaluated for this project; no blanket accelerator claim.
- **Loading models from assets/private storage [V API]/[I]:** Java API accepts a file path, `byte[]` or `ByteBuffer`. Assets inside an APK are not ordinary file paths unless extracted or stored uncompressed; loading a ~515 MB model as `byte[]` duplicates it in heap/native memory, so copying it once to app-private `filesDir` and passing the path (or a memory-mapped/direct buffer if validated) is the safer design. Exact `ByteBuffer` direct-memory behaviour and loading time are **[PT]**.
- **Runtime lifecycle [DT]:** create one `OrtEnvironment`, one session per model, reuse sessions across jobs (models are immutable/thread-safe for concurrent `run` subject to runtime, but we will run sequentially to bound memory); close `Result`, `OnnxTensor`, `OrtSession` and `SessionOptions` deterministically in `finally`/`use` blocks.

### F.2 Execution providers (official docs as of 2026-12-15)

| Provider | Official documentation | Relevance to this project |
|---|---|---|
| CPU (default) | “All targets have support for CPU and this is the default.” Thread knobs `intra_op_num_threads` (default physical cores), `inter_op_num_threads`, sequential vs parallel execution, graph optimisations, spinning config. | **Mandatory reference path.** Functional correctness, parity tests and baseline benchmarks must run on CPU EP first. |
| XNNPACK | Prebuilt `onnxruntime-android` includes XNNPACK EP. Official docs recommend registering explicitly; recommended config: disable ORT intra-op spinning (`session.intra_op.allow_spinning=0`), set XNNPACK `intra_op_num_threads` to physical cores, `setIntraOpNumThreads(1)`. Published supported-op table: Conv 2D, ConvTranspose 2D (since 1.14), AveragePool/MaxPool 2D, Softmax (opset <13 or opset13 last axis), QLinearConv, Resize bilinear, Gemm 2D, MatMul 2D, QLinear variants. | Primary CPU acceleration candidate. For inswapper/GHOST, Conv/Gemm/Resize nodes can offload; unsupported nodes (Pad, ReduceMean, LeakyRelu, etc.) stay on CPU EP. Performance benefit is model/device-specific **[PT]**. |
| NNAPI | Requires Android 8.1+ (API 27); recommended Android 9+; prebuilt package supports it; Java `addNnapi` / flags. Published supported ops include Conv 2D, Gemm, Pad **only constant mode**, Resize 2D, Add/Mul/Sub/Div, etc. Flags: `USE_FP16`, `USE_NCHW` (API 29+), `CPU_DISABLED` (API 29+), `CPU_ONLY` (API 29+). Android developer docs state **NNAPI is deprecated** in Android 15 (API 35), majority of future devices expected to use CPU backend, and recommend migration for performance-critical workloads. | Optional experiment only. `inswapper_128` uses reflect-mode Pad (not in supported table), so NNAPI will partition/fallback or reject nodes. Device/OEM drivers vary; do not require NNAPI for installation or launch. |
| GPU/CUDA/CoreML/DirectML/QNN | CUDA/CoreML are not Android; QNN is Qualcomm-specific and not in the default cross-device path; WebGPU is not a mobile Android native EP here. | Not required. Avoid claiming acceleration through unverified providers. |

### F.3 Model/operator compatibility and fallback

- **Host-side graph verification [V]:** `inswapper_128.onnx` uses opset 11 and only standard ONNX operators (`Conv`, `Pad`, `Resize`, `Gemm`, `ReduceMean`, `LeakyRelu`, `Relu`, `Tanh`, etc.). `det_10g.onnx` opset 11 and `w600k_r50.onnx` opset 11 likewise use standard operators. ORT compatibility docs say ORT supports ONNX opsets from v7 onward; **[DT]** exact Android CPU kernel execution is **[PT]**.
- **Per-provider assignment [DT]/[I]:** CPU EP implements standard ops; XNNPACK offloads supported compute-heavy ops and leaves others to CPU; NNAPI `Pad` only constant-mode → reflect Pads fall back; unsupported ops force partitions and may slow execution. ORT session logs/profiling should be captured in Phase 5 to verify actual node assignment rather than assuming acceleration.
- **GHOST / YuNet ONNX operators [PT]:** not downloaded/inspected in Phase 4 due the no-weights constraint; Phase 5 must inspect the ONNX graphs and confirm CPU EP compatibility, I/O names/shapes/dtypes and opset before committing to the model.
- **Android version matrix:** official ORT compatibility page says Android tested with API 28 (Android 9) and may be compatible with API 21+; the app's `minSdk 26` is within the stated may-be-compatible range but **not explicitly tested** by ORT docs; NNAPI starts API 27; the emulator in this environment is API 36. **[DT]/[PT]**
- **ABIs [DT]/[PT]:** prebuilt AAR contains native libraries for multiple ABIs (AAR is 59.3 MB compressed). Release should filter to `arm64-v8a` for phones (and optionally include `x86_64` only in debug/emulator variants) after measuring per-ABI APK size; 32-bit `armeabi-v7a` is a memory/OOM risk for 500 MB models and should not be a target without a benchmark. ORT docs show custom minimal builds can shrink the ARM64 `.so` substantially (1.18.0 example: prebuilt `libonnxruntime.so` arm64 16,276,832 bytes vs custom ResNet50 build 3,962,832 bytes; AAR 24,415,212 vs 7,532,309). Current 1.32 per-ABI size is **[PT]**.
- **FP16/quantisation [DT]/[PT]:** ORT docs state FP16 conversion can decrease size up to half and improve performance on some GPUs, with possible accuracy loss; mixed-precision tooling notes CPU ORT does not support float16 ops. Quantisation docs describe int8 QDQ/QOperator and static/dynamic methods, recommended static for CNNs, with calibration and accuracy review. Neither has been tested here on Android for inswapper or GHOST; **do not promise reduced size or fixed 2×/4× speedups**.
- **Memory/threading [DT]:** ORT docs warn memory consumption depends on sessions/arena allocators; docs describe shared arenas for multiple sessions, avoid thread-pool contention with XNNPACK, and thread-pool spinning consuming CPU/power. On Android, keep one swap session, one detection session, sequential jobs, no concurrent sessions, disable spinning for thermal/battery tests, and tune thread count via benchmark.

---

## G. Inference alternatives compared

Scores are qualitative researcher judgements **[I]** (5 = best, 1 = worst) to structure the decision; they are **not** measurements.

| Strategy | Viability | Quality vs original | Mobile performance | Size | Compatibility | Complexity | Licence | Maintenance | Offline | Verdict |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| 1. Port current InsightFace/Python/InSwapper stack directly to Android | 1 | 5 | 1 | 1 | 1 | 5 | 1 | 1 | 2 | **NO** — Python stack not native; weights legally blocked; huge. |
| 2. Run current ONNX models (inswapper + buffalo_l/det) with ORT Android | 3 (technically likely) | 5 | 2 (unknown, heavy) | 1 (896 MB fp32) | 3 | 3 | **1 (blocked)** | 2 | 5 | **NO-GO for distribution** without written InsightFace permission; technically only a CPU feasibility experiment at best. |
| 3. Substitute clearly redistributable models: YuNet MIT + GHOST candidate + precomputed embeddings | 4 (conditional on legal) | 3–4 (different model/256 px; must visual-compare) | 2 (515 MB fp32, unknown) | 2 (~515 MB fp32; fp16/quant pending) | 4 | 4 | 3 (Apache-2.0 evidence, training-data caveat) | 3 | 5 | **Only viable candidate path for Phase 5 PoC**, gated on legal/provenance sign-off and benchmark. |
| 4. Mobile-designed face-swap model | 1 | ? | ? | ? | ? | ? | ? | ? | ? | **Not available**: MobileFaceSwap has no code/weights; other small models non-commercial/unknown. |
| 5. Reimplement pipeline in Kotlin/Android (detection/alignment/pre-post/blending) | 4 (with ORT + cleared models) | 4 (if math parity) | 3 (depends on model/runtime) | 4 (app code small; model dominates) | 5 | 3 | 5 (our code) | 4 | 5 | **Required regardless**; pure traditional geometric warp is not equivalent to neural swap and cannot honestly claim retained effects. |

**Combined recommendation:** strategy **3 + 5** (Kotlin pipeline + ORT Android + cleared detector/swap model). Strategy 2 is blocked by licence; strategy 4 has no verified artifact; strategy 5 alone does not preserve the original neural effect.

---

## H. Licensing / redistribution audit (not legal advice)

This section separates code licence, weight licence, training data, redistribution, personal use and commercial use. A repository MIT licence does **not** automatically license binaries/weights or training data.

### H.1 Original web repository and its assets

| Item | Evidence | Redistribution permission |
|---|---|---|
| Web code (`server.js`, `src/`, `public/script.js`, `kirkifier.py`, etc.) | `LICENSE.md`: MIT, Copyright (c) 2025 Dylan Oonk. **[V]** | MIT permits reuse/redistribution of the code with notice, subject to third-party components. Does not grant model or portrait rights. |
| `inswapper_128.onnx` | Download URL in `Dockerfile` is `https://bk4vz20t6s.ufs.sh/...` with pinned sha256; no licence file or grant in repo. **[V]** | **No verified permission.** Hosted third-party file; provenance not established by repo. Must not bundle. |
| `buffalo_l` model files | Downloaded by InsightFace Python library from InsightFace release; licence governed by InsightFace model policy (below). **[V]/[DT]** | **No permission for non-commercial-only models in a distributed app**; written licence required. |
| 27 effect source JPEGs (`kirks/`, `beasts/`, …) | Committed in web repo; README says `beasts/*.jpg` are Wikimedia Commons CC BY-SA and require attribution if redistributed; no provenance/licences documented for the other 11 effects. **[V]** | **Blocked/unverified** for all 13 effects; copyright and likeness/publicity rights belong to photographers/subjects, not the web repo's MIT code licence. Need asset-by-asset clearance or owner-provided rights; attribution may be required. |
| 13 effect thumbnail JPEGs (`public/effects/`) | Committed; likely derived portraits; no separate licence. **[V]** | Same rights issue; current Android procedural `FaceMark` artwork is original and avoids this, but does not show the real effect faces. |
| Audio (`public/audio/*.mp3`, `bg.mp3`) | README: “YouTube-sourced and is **not recommended for a public repo**”; rights remain with creators. **[V]** | Do not redistribute; not part of Android scope. |
| `inswapper`/buffalo code (InsightFace library) | InsightFace README: code MIT; training data/annotation/models non-commercial research only; auto-download follows same policy; 2025-11-24 update says contact InsightFace for inswapper series and buffalo_l licensing. **[DT]** | Code MIT (with copyright notice); models/weights **not** licensed for app redistribution; contact `contact@insightface.ai` / `recognition-oss-pack@insightface.ai` (addresses stated in README). |

### H.2 InsightFace model policy (current official text)

From `deepinsight/insightface` README (fetched 2026-12-15): **[DT]**

- “The code of InsightFace is released under the MIT License. There is no limitation for both academic and commercial usage.”
- “The training data containing the annotation (and the models trained with these data) are available for non-commercial research purposes only.”
- “Both manual-downloading models from our github repo and auto-downloading models with our python-library follow the above license policy (which is for non-commercial research purposes only).”
- 2025-11-24 update: “For inswapper series face swap models (e.g., inswapper_128.onnx/inswapper-512-live), please contact contact@insightface.ai for licensing and additional support.” and “For open-sourced face recognition models (e.g., buffalo_l package), please contact recognition-oss-pack@insightface.ai for licensing.”
- InsightFace Model Zoo README: “**ALL models are available for non-commercial research purposes only.**” `buffalo_l` model package table describes it as SCRFD-10GF + ResNet50@WebFace600K + alignment/attributes, 326 MB.

**Conclusion for `inswapper_128`:** **[DT]/[V]** There is no verified legal basis to bundle `inswapper_128.onnx` in a distributed APK, whether free or paid, without obtaining explicit permission from InsightFace. Even if the app were non-commercial, “research purposes only” is narrower than consumer app distribution; do not rely on an inferred non-commercial exception. This is a **blocking** issue for porting the exact original model. Same for `buffalo_l`.

### H.3 Candidate model and detector licences

| Component | Official evidence | Code licence | Weight/model licence | Training data / caveats | Redistribution in APK? | Commercial? |
|---|---|---|---|---|---|---|
| OpenCV Zoo YuNet (`face_detection_yunet_2023mar/2026may.onnx`) | Model directory `LICENSE` = MIT; model README: “All files in this directory are licensed under MIT License.” **[DT]** | MIT | MIT (files in directory explicitly covered) | Training data/provenance not documented in model README; no restriction in MIT file. **[DT]/[PT]** | Yes, with MIT notice | Yes, with MIT notice |
| OpenCV Zoo SFace (`face_recognition_sface_2021dec.onnx` etc.) | Model directory `LICENSE` = Apache-2.0; model README says all files licensed Apache 2.0. **[DT]** | Apache-2.0 | Apache-2.0 (files in directory) | Original SFace repo mentioned; training data not detailed here **[PT]** | Yes, with Apache-2.0 notices/NOTICE if required | Yes |
| GHOST (`ai-forever/ghost`, `ghost_1_256.onnx`) | GitHub API licence `apache-2.0`; repo `LICENSE` Apache-2.0; release assets in `sberbank-ai/sber-swap` releases; FaceFusion `face_swapper/core.py` metadata labels `ghost_1_256/2/3` as Apache-2.0 **[DT]** | Apache-2.0 | Documentary evidence points to Apache-2.0 for repo/weights; **not independently confirmed by a lawyer** | README training instructions use VGGFace2; VGGFace2 terms could not be fetched/verified here — must verify whether training-data terms affect weight redistribution **[PT]**; README ethics statement asks not to use for harmful/without-consent purposes (project stance, not standard licence text) | **Conditional** — only after written legal sign-off on weight/training-data provenance; include Apache notices | **Conditional** — same caveat |
| FaceDancer | Repo and HF `felixrosberg/FaceDancer` licence CC BY-NC-SA 4.0; HF card gated terms: no commercial use of models/weights **or produced images**, cite paper, share contact info/approval **[DT]** | CC BY-NC-SA 4.0 | CC BY-NC-SA 4.0 + extra gated terms | Non-commercial; gated access | Non-commercial only; not suitable for commercial app; produced images restricted | **No** |
| SimSwap | Repo `LICENSE` CC BY-NC 4.0; README “technical and academic use only” and VGGFace2-HQ dataset “for research purpose” **[DT]** | CC BY-NC 4.0 | Not separately stated beyond repo licence; README restricts use | VGGFace2 training data; non-commercial | Non-commercial only (and wording suggests academic restrictions) | **No** |
| E4S | Repo `LICENSE` MIT; weights Google Drive link no explicit licence; dependencies (StyleGAN2, GPEN, FaceVid2Vid, RetinaFace, parser) separate licences **[DT]** | MIT | **Unclear** for checkpoint and dependencies | Heavy multi-stage; training data undocumented in inspected docs | **No until clarified** | Unclear |
| FaceFusion code/assets | Repo `LICENSE.md`: “OpenRAIL-AS license” header (only short header in fetched file); model metadata per model (see E.4) **[DT]** | OpenRAIL-AS (terms not fully inspected) | Per model; only GHOST labelled Apache-2.0; many non-commercial/unknown/ResearchRAIL | Do not infer FaceFusion's licence for third-party weights | Only components with explicit compatible licence and review | Generally restrictive; review |
| `uniface_256` | FaceFusion metadata licence `Unknown` **[DT]** | N/A | Unknown | Not cleared | **No** | Unknown |
| Hyperswap | FaceFusion metadata licence `ResearchRAIL` **[DT]** | N/A | ResearchRAIL | Research restrictions | **No** | No |
| MobileFaceSwap | Repo Apache-2.0; no code/weights published at inspection time **[V]** | Apache-2.0 (stub) | None available | N/A | No artifact | N/A |
| Effect source portraits/thumbnails | Web repo has no licences except README Wikimedia CC BY-SA footnote for `beasts/*.jpg`; others undocumented **[V]** | Not applicable | Copyright in photos; likeness/publicity rights of individuals | Attribution required if CC BY-SA applies; others need clearance **[PT]** | **Blocked/PT** until rights cleared | Same |

### H.4 Required licence gates before any public/internal distributed build

1. **Gate L1 (hard):** Do not include `inswapper_128.onnx`, `buffalo_l`, or any InsightFace model unless written redistribution/commercial permission is obtained and filed in the project.
2. **Gate L2 (hard for GHOST path):** Obtain legal sign-off that the selected GHOST ONNX weights (e.g. `ghost_1_256.onnx` from FaceFusion assets or converted from the ai-forever release) are distributable under Apache-2.0/its actual licence, including treatment of VGGFace2 training data and any FaceFusion conversion/asset terms. If rejected, stop and reconsider requirements; no alternative compliant model was verified.
3. **Gate L3 (hard for all 13 effects):** Document rights for each of the 13 effect source face image sets (copyright/photographer, subject consent/publicity, CC BY-SA attribution obligations) or replace the source assets with appropriately licensed/user-supplied faces while preserving effect identities only if legally possible. Do not redistribute the web repo's portrait JPEGs blindly.
4. **Gate L4 (build-time embeddings):** If embeddings are precomputed, document which model computed them and its licence; avoid using non-commercial `w600k_r50`/`crossface_ghost` to generate distributed embeddings unless cleared. Using GHOST's own ArcFace backbone from the sber-swap release still needs provenance review. **[PT]**
5. **Gate L5:** Include third-party notices for ORT (MIT), YuNet (MIT), GHOST (Apache-2.0 if used) and any Android/Exif/Compose licences; verify no `INTERNET` permission and no network dependency.

---

## I. The 13 effects: configuration vs duplicate implementations

**All 13 effects are the same face-swap pipeline with different source-face asset sets.** There is no effect-specific model, filter, overlay, embedding model or graphic asset beyond the source face photos and thumbnail in the original pipeline. **[V]** (`kirkifier.py`, `src/routes/upload.js`, `public/effects/`)

| Effect ID | Web directory/prefix | Source JPEGs | Source bytes | Web thumbnail | On-device resources needed | Rights note |
|---|---|---|---:|---|---|---|
| `kirk` | `kirks/kirk_*.jpg` | 3 | 4,001,377 | `public/effects/kirk.jpg` | Config entry + 3 identity embeddings (~6 KB) [+ optional cleared source/thumb] | Not documented in repo |
| `beast` | `beasts/beast_*.jpg` | 3 | 829,132 | `public/effects/beast.jpg` | Config + 3 embeddings (~6 KB) | README: Wikimedia Commons CC BY-SA (attribution required if redistributed) **[V]** |
| `tamames` | `tamames/tamames_0.jpg` | 1 | 71,291 | `tamames.jpg` | Config + 1 embedding (~2 KB) | Not documented |
| `speed` | `speed/speed_*.jpg` | 3 | 623,655 | `speed.jpg` | Config + 3 embeddings | Not documented |
| `willyrex` | `willyrex/willyrex_*.jpg` | 5 | 1,141,787 | `willyrex.jpg` | Config + 5 embeddings | Not documented |
| `netanyahu` | `netanyahu/netanyahu_*.jpg` | 3 | 541,492 | `netanyahu.jpg` | Config + 3 embeddings | Not documented |
| `vegeta777` | `vegeta777/vegeta777_0.jpg` | 1 | 166,023 | `vegeta777.jpg` | Config + 1 embedding | Not documented |
| `vinicius` | `vinicius/vinicius_*.jpg` | 3 | 619,685 | `vinicius.jpg` | Config + 3 embeddings | Not documented |
| `yamal` | `yamal/yamal_0.jpg` | 1 | 128,600 | `yamal.jpg` | Config + 1 embedding | Not documented |
| `rosalia` | `rosalia/rosalia_0.jpg` | 1 | 575,558 | `rosalia.jpg` | Config + 1 embedding | Not documented |
| `elonmusk` | `elonmusk/elonmusk_0.jpg` | 1 | 123,139 | `elonmusk.jpg` | Config + 1 embedding | Not documented |
| `rubius` | `rubius/rubius_0.jpg` | 1 | 17,617 | `rubius.jpg` | Config + 1 embedding | Not documented |
| `listo` | `listo/listo_0.jpg` | 1 | 37,938 | `listo.jpg` | Config + 1 embedding | Not documented |
| **Total** | 13 effects | **27** | **8,877,294** | **125,360 bytes total** | **27 × 512 float32 = 55,296 bytes embeddings** (for a 512-d identity model) | All need clearance |

**Original behavior [V]:** each request chooses one source face uniformly at random from the selected effect's list (max 5 loaded per effect; 27 total across effects), and applies that single source face to all faces in the target photo. Loading happens once at worker startup.

**Proposed on-device configuration [I]:** one `EffectSpec` config per ID:
```text
EffectSpec(
  id, displayName,
  identityEmbeddings: List<FloatArray>   // one per source face, 512 floats (GHOST path)
  // optional cleared source/thumbnail asset refs for UI
)
```
No per-effect engine code. `EffectRepository` validates IDs against `EffectCatalog`, supplies embeddings to `FaceSwapEngine`, and selects one embedding per request with the same random semantics. If the alternative model needs a different embedding dimension/compatibility, `EffectSpec` carries the model ID/embedding version and the model repository checks the manifest. **None of the 13 effects is technically impossible with the alternative swap model**, but:
- visual output will **not** be pixel-identical to `inswapper_128` (different model/resolution); exact fidelity must be accepted or `inswapper` licensed **[PT]**;
- source portrait rights (Gate L3) affect whether the named effects can legally ship; replacing portraits changes the effect identity/meaning, so cannot be presented as the same effect.

---

## J. Proposed fully local Android architecture

Keep the existing single Android module; add focused packages, avoid micro-fragmentation. The architecture below is a **proposal**, not implemented in Phase 4.

### J.1 Component responsibilities

| Component / package | Responsibility | Key inputs/outputs | Notes |
|---|---|---|---|
| `domain/processing` (new domain types) | Model-free types: `PreparedProcessingInput` (from Phase 3 `PreparedPhoto` path, width, height), `DetectedFace` (bbox, score, 5 landmarks), `FaceSwapResult`/result path, `EffectSpec`, `ProcessingError` sealed interface, `ProcessingProgress` stages/face index | Typed errors: `NoFacesDetected`, `InvalidInput`, `ModelUnavailable`, `ModelIntegrityFailure`, `ModelLoadFailure`, `InferenceFailure`, `OutOfMemory`, `EffectUnavailable`, `EncodeFailure`, `Cancelled` (or cancellation exception) | No Android/ORT types in pure domain; no raw exception/message to UI; no sensitive data |
| `core/inference/LocalInferenceRuntime` | Own `OrtEnvironment`, build `SessionOptions` per config (CPU default; optional XNNPACK/NNAPI experiment flags), thread counts, optimisation, load session from verified file path, close resources, expose `run` with `FloatBuffer`/direct buffers | `LocalInferenceRuntime.openSession(ModelDescriptor)` → `InferenceSession`; `InferenceSession.run(Map<String, Tensor>)` | CPU EP mandatory reference; single-threaded job; session init off main; do not load model on UI thread |
| `core/model/ModelRepository` + `ModelManifest` | Know available model specs/version/sha256/size/input-output metadata; check private storage; extract/copy packaged archive atomically; verify SHA-256; mark ready; delete stale versions; expose `ModelHandle` | Manifest JSON/assets; `ModelHandle(path, descriptor)`; typed failures | Separate packaging/storage from inference; no remote download |
| `domain/effects/EffectRepository` (+ `EffectSpec`) | 13 effect configs, labels/art refs, precomputed source embeddings, random single source selection per request | `EffectSpec`; `selectSourceEmbedding(effectId)` | Single source of truth shared with `EffectCatalog`; no 13 pipelines |
| `data/inference/FaceDetectionEngine` | YuNet ORT session; preprocess target (resize/letterbox? exact YuNet preprocessing from official demo), run, decode boxes/5 landmarks/scores, NMS, sort/top-N (match original max 10 and center/area tie-breaking semantics as closely as reasonable), return `List<DetectedFace>` | Prepared bitmap/array → detections | Verify YuNet input layout/normalization and fixed/dynamic shape; no buffalo_l |
| `data/inference/FaceAlignmentEngine` | Solve 5-point similarity transform from landmarks to target template (`inswapper` 128 arcface shifted template or GHOST/FaceFusion `arcface_112_v1` scaled to 256; verify exact reference); warp crop (bilinear/area) with specified border; return crop + inverse affine parameters | Image + landmarks → aligned crop + transform | Pure Kotlin/Android math; test against Python/OpenCV reference; no skimage dependency |
| `data/inference/FaceSwapEngine` | Preprocess crop (BGR/RGB, mean/std, NCHW), feed source embedding tensor + crop to ORT session, postprocess output crop | Aligned crop + embedding → 256/128 RGB crop | Model-specific adapter behind interface; no model assumption in UI; one active swap model |
| `data/inference/FaceBlendEngine` | Composite swapped crop back into full image with mask/feather/diff threshold/erosion/Gaussian blur; ROI-bounded to limit memory; optionally reproduce inswapper paste-back or validated GHOST blend | Full image, swapped crop, alignment transform → updated image | Central source of memory/CPU risk; implement in ROI first, validate visual parity; recycle buffers |
| `data/processing/LocalPhotoProcessor` (or `LocalProcessingRepository`) | Orchestrates: read prepared JPEG off-main → decode to RGBA/RGB array → detect → if zero `NoFacesDetected` → choose one source embedding → for each face (max N, sequential): align → swap → blend → check cancellation/progress after each face → encode JPEG (stripped metadata) to private cache → return result handle; `finally` release native/bitmap/array objects | `PreparedPhoto` + `Effect` + cancellation/progress → `ProcessingOutcome.Success(resultFile)` / `Failure(ProcessingError)` | Replaces remote `UploadRepository` contract; one job at a time via `Mutex`; no upload; no HTTP |
| `data/result/ResultStore` | Manage `cacheDir/results/result_<uuid>.jpg`; atomic write; cleanup old/orphan/onCleared; expose file path/URI for preview/share/save; metadata-free JPEG | Result file, cleanup methods | Save/share through MediaStore/FileProvider in Phase 8/9; no server URL |
| `presentation/casting/CastingViewModel` (updated) | Inject `PhotoPreparer`, `CameraCaptureStore`, `LocalPhotoProcessor`, `EffectRepository`; states `Idle`, `PreparingImage`, `Preview`, `Processing(stage/facesDone)`, `Result(resultPath)`, `Error(typed)`, cancel; generation counter like Phase 3; no network states | StateFlow UI state, one-shot effects | Remove `Uploading`, `Offline`, `BackendUnavailable`/server config from UI; do not fake progress/result |

### J.2 Boundaries and flow

```text
Compose UI (CastingScreen/Result UI)
      │ calls ViewModel, never runtime/ORT directly
CastingViewModel
      │ LocalPhotoProcessor (domain port) + EffectRepository + PhotoPreparer
LocalPhotoProcessor (Dispatchers.Default / dedicated inference executor)
      ├─ decode PreparedPhoto (cacheDir/prepared/prepared_*.jpg)
      ├─ FaceDetectionEngine (ORT session: YuNet)
      ├─ EffectRepository.selectSourceEmbedding(effectId)  // random, precomputed 512-d
      ├─ for each face (max 10, sequential, cancellation check):
      │    ├─ FaceAlignmentEngine (5-point similarity + warp)
      │    ├─ FaceSwapEngine (ORT session: cleared swap model)
      │    └─ FaceBlendEngine (ROI paste/mask/feather)
      └─ ResultStore.encodeJpeg(metadata-free) → ProcessingResult
ModelRepository (core) ── verifies SHA-256/extracts to filesDir/models/<version>/
LocalInferenceRuntime (core) ── owns OrtEnvironment + sessions, CPU first, optional XPP/NNAPI flags
```

- **Prepared-image input [V existing]:** Phase 3 `PreparedPhoto.localPath` is an upright metadata-stripped JPEG, ≤2560 px longest side, ≤10 MiB, private cache. The processor should accept that path (not re-read the original URI) and decode once off-main; avoid copying full-resolution `ByteArray` through multiple layers. Consider lower max side or face cap on low-RAM devices after benchmark; must document any deviation from original 3000 px/10 faces.
- **Multi-face memory control:** one image decode + one input tensor at a time; process faces sequentially (as original); cap faces (original 10; benchmark 1/2/5/10); reuse aligned crop buffers; release `OnnxTensor`/`Result`/temporary Bitmap per face in `finally`; blend inside face bounding ROI rather than allocating multiple full-resolution float arrays (validate visual result); never hold two swap sessions or two large results concurrently.
- **Integration/blending:** swap engine returns crop; blend engine applies inverse affine + mask; output remains full target resolution (capped by prepared input). No full-image neural upscaling unless a later phase explicitly adds it.
- **Typed errors:** all failures map to a sealed `ProcessingError`/outcome; `CancellationException` is rethrown, never shown as failure; OOM (`OutOfMemoryError`) caught at stage boundary and mapped to a retryable/device-limit error while still releasing resources; model missing/corrupt → `ModelUnavailable`/`ModelIntegrityFailure`; no face → `NoFacesDetected` (matches original); invalid image → Phase 3 typed error or pipeline typed error.
- **Cancellation/background:** processing runs off main (`Dispatchers.Default`/bounded executor); ViewModel cancels job on new selection/clear; pipeline checks cancellation before/after each stage and between faces; ORT Java `run` is blocking/native and offers no verified mid-run cancellation API, so worst-case cancellation latency is one inference call — document this **[I]/[PT]**; close session only after call returns. No WorkManager required for foreground single-shot processing; if backgrounding is required, a foreground service would be needed (out of scope).
- **Model/runtime separation:** `ModelRepository` deals with files/checksums/versions; `LocalInferenceRuntime` deals with ORT env/options/sessions; engines deal with tensor shapes/pre/post; `LocalPhotoProcessor` deals with user-level orchestration and errors. No effect-specific engine classes.
- **Proposed ADRs (proposals only, not implemented):**
  - **ADR-0015 (Proposed):** Replace remote processing with local ONNX Runtime inference and a Kotlin pipeline; supersede ADR-0003 when implemented.
  - **ADR-0016 (Proposed):** Remove Phase 2 HTTP stack, server config, OkHttp dependency, network security config and `INTERNET` permission rather than keep dead backend code.
  - **ADR-0017 (Proposed):** Package models as a verified archive extracted to private storage (`filesDir/models/<version>/`) with SHA-256 manifest, atomic install and stale-version cleanup; no on-demand download.
  - **ADR-0018 (Proposed):** Effect catalog is configuration: 13 `EffectSpec`s + precomputed source embeddings; no per-effect model/pipeline.
  - **ADR-0019 (Proposed):** Licensing gate is part of model onboarding: only models with recorded licence evidence and checksums may enter `ModelRepository`.

---

## K. Model packaging evaluation

Assumptions/evidence: current release APK 1,548,154 bytes **[V]**; ORT 1.32.0 AAR 59,335,382 bytes compressed on Maven Central **[V]**; inswapper fp32 554,253,681 bytes, gzip -1 515,804,886 bytes **[V local measurement]**; buffalo needed files gzip -1 176,871,068 bytes for 191,307,687 raw **[V local measurement]**; GHOST `ghost_1_256.onnx` 514,902,950 bytes **[DT]**, gzip size not measured **[PT]**; YuNet 232,589 bytes / FaceFusion 232,475 bytes **[V]/[DT]**; embeddings 55,296 bytes **[I arithmetic]**; Play limits from official Play Console Help fetched 2026-12-15 **[DT]**.

| Option | How it works | Install/offline behaviour | Size / disk / time considerations | Checksums/versioning/updates | Play constraints | Verdict |
|---|---|---|---|---|---|---|
| **A. Assets directly in APK/AAB base** | Put ONNX files under `assets/`; ORT can read via extracted file or byte array/ByteBuffer | Works offline after install; no runtime download | Base APK contains compressed models; extraction duplicates model on internal storage if using path-based ORT loading (APK compressed copy + extracted copy). GHOST fp32 ~515 MB raw; compressed unknown but ONNX weights are poorly compressible (inswapper only ~7% smaller), so base module likely near/over Play 500 MB compressed limit; >200 MB triggers mobile-data warning. FP16 ~278 MB would fit base limit better, but CPU FP16 pending. | APK signing + manifest; version tied to app version; no extraction marker needed if using stream, but large byte[] memory risk | Play base module limit 500 MB compressed download; legacy APK on Play 100 MB; direct sideload APK no Play size restriction but large download | **Not recommended for fp32**; potentially acceptable only after fp16/quantisation proof and Play/size review; direct sideload APK possible but awkward |
| **B. Play Asset Delivery (install-time pack)** | Model in install-time asset pack; Play delivers split APK with app install; fast-follow/on-demand modes also exist | Install-time: arrives with install; works offline after install (Play itself requires connection to install an app). Fast-follow: downloaded automatically after install, may need network; on-demand: runtime fetch → violates install-offline requirement | Individual asset pack limit 1.5 GB compressed, cumulative modules+install-time packs 4 GB, on-demand/fast-follow 30 GB, total 34 GB. Asset pack is split APK; app accesses assets; no extra runtime download for install-time. | Play updates asset packs with app; version is bundle version; app verifies SHA-256 after install if desired; Play signature protects | **Play distribution only** (not applicable to direct APK/GitHub release); adds Play Asset Delivery library/Android dependency; may still be no `INTERNET` permission needed for install-time, but verify **[PT]** | **Viable for Play-only distribution** if Google Play is chosen and size >base limit; not viable for direct APK |
| **C. Compressed archive in APK extracted to private storage on first run** | Bundle model archive (e.g. zip) in assets/APK; first launch copies/extracts to `filesDir/models/<version>/`, verifies SHA-256, atomic rename, sets ready marker; then ORT loads file path | Works completely offline immediately after install/sideload; first run needs free space and time; no network; airplane mode fine | APK carries compressed archive (~516 MB for inswapper; GHOST compression **[PT]**), installed storage has extracted model (~515 MB GHOST fp32) → total disk roughly APK+extracted (~1 GB for fp32), plus app/ORT. First-run copy/extract time on flash storage unmeasured **[PT]**; can run during first processing with progress, or lazily. | Best versioning/checksum control: manifest contains model name/version/sha256/size; atomic temp dir → rename; verify before every app version/update; delete stale model dirs; APK signature + runtime SHA checks | Works for direct APK **and** Play if base limit fits; base module limit still applies to archive size if Play | **Recommended default for direct offline APK/GitHub distribution** (Phase 5/9) if model size accepted; plan storage check/free-space error UI |
| **D. Download on demand** | App downloads model from host on first use | Requires network; fails airplane-mode install requirement unless model not needed; needs hosting/internet | No APK size burden but runtime sizes/network/servers | Remote versioning/checksum | Play data safety / network permission | **Discard per explicit requirement** |

**Additional packaging notes [I]/[PT]:**
- Use only `arm64-v8a` in release APK/AAB (plus `x86_64` debug if emulator tests needed) to avoid shipping all ORT ABIs; measure exact per-ABI APK size before deciding split/ABI filters.
- Model manifest should include: `modelId`, `version`, `sha256`, `sizeBytes`, `inputNames/shapes/dtypes`, `embeddingVersion`, `licenseNoticeAsset`. Model assets are read-only and never modified.
- First-run extraction should check available storage before copying, write to temp path, verify SHA-256, atomically rename; on failure delete partial and return typed `ModelUnavailable`/`ModelIntegrityFailure`. Deletion of old version on app update after successful replacement.
- Keep model files out of Android backup (`allowBackup=false` already; model extraction in no-backup/files dir is fine; re-extract after reinstall).
- If fp16/quantised models are later produced, apply the same manifest/verification and re-run visual parity/quality/benchmark; do not substitute silently.

---

## L. Size estimates (real model data; no invented weights)

**Measured facts [V]:** current Android release APK 1,548,154 bytes (1.5 MB); debug APK 14,931,885 bytes; ORT 1.32.0 Maven AAR 59,335,382 bytes; inswapper 554,253,681 bytes fp32, gzip -1 515,804,886 bytes; `det_10g.onnx` 16,923,827 + `w600k_r50.onnx` 174,383,860 = 191,307,687 bytes raw, 176,871,068 bytes gzip -1; source effect JPEGs 8,877,294 bytes; effect thumbnails 125,360 bytes; source embeddings (27 × 512 × 4) 55,296 bytes.

**Third-party documented [DT]:** GHOST ONNX assets `ghost_1_256` 514,902,950 / `ghost_2` 738,727,769 / `ghost_3` 855,514,631 bytes; FaceFusion `crossface_ghost` 22,083,800 bytes; FaceFusion `inswapper_128_fp16` 277,680,829 bytes; YuNet 232,475 bytes (FaceFusion asset) / 232,589 bytes (OpenCV Zoo LFS pointer); SFace full 38,696,353 bytes / quantised 10,667,852 bytes; ORT 1.18 docs example AAR 24,415,212 bytes and ARM64 `.so` 16,276,832 bytes prebuilt vs 3,962,832 custom ResNet50.

**Arithmetic estimates [I] — NOT Android measurements [PT]:**

| Scenario | Model files raw | Compressed model contribution (measured only where noted) | Estimated installed size / APK notes |
|---|---:|---|---|
| Baseline current app (no models) | 0 | 1,548,154-byte release APK **[V]** | ~1.5 MB APK; no ML runtime |
| Current stack port (BLOCKED legally): inswapper fp32 + det_10g + w600k_r50 | 554,253,681 + 191,307,687 = **745,561,368 bytes (~711 MiB)** | inswapper gzip 515,804,886 + buffalo gzip 176,871,068 = 692,675,954 bytes (~661 MiB) measured at gzip -1; actual APK zip may differ | Plus ORT (~59 MB AAR includes all ABIs; arm64 slice smaller, exact 1.32 per-ABI **[PT]**) + app (~few MB) → roughly **0.76 GB uncompressed model files / ~0.7 GB+ compressed** before runtime; not distributable legally anyway |
| Current stack with third-party fp16 inswapper (if legally permitted + CPU-compatible **[PT]**): + det + rec | 277,680,829 + 191,307,687 = **468,988,516 bytes (~447 MiB)** | fp16 compression not measured **[PT]** | Still >200 MB; Play warning; CPU FP16 support unverified; blocked legally |
| Candidate GHOST fp32 (1-block) + YuNet + 27 embeddings | 514,902,950 + 232,589 + 55,296 = **515,190,835 bytes (~491 MiB)** | GHOST gzip not measured **[PT]**; likely poor compressibility like other float ONNX weights **[I]** | Plus ORT per-ABI + app (roughly 20–80 MB range depending ABI/build **[PT]**) → estimated **~0.54–0.60 GB** installed if package C extracts model (APK + extracted model means device needs roughly **~1.05 GB free/during install** for fp32 if extraction duplicates storage); fewer source assets not shipped (embeddings only). |
| Candidate GHOST with hypothetical fp16 conversion | theoretical ~257,451,475 + 232,589 + 55,296 ≈ **~258 MB** | not produced/tested **[PT]** | Must verify CPU EP FP16/quality/Android support; do not plan on it until tested |
| Candidate GHOST with hypothetical int8 quantisation | theoretical ~129 MB | not produced/tested **[PT]** | Quality and operator compatibility unknown; calibration required; do not plan on it until tested |
| Add cleared source portraits/thumbnails (if kept) | +8,877,294 source JPEGs +125,360 thumbnails (or resized/compressed) | **[V]** | ~9 MB; model packaging dominated by weights |

**Custom ORT build note:** official docs show custom Android builds can reduce runtime size from ~24.4 MB AAR / 16.3 MB ARM64 `.so` to ~7.5 MB AAR / 3.96 MB `.so` for a ResNet50 op-set model (v1.18.0 example). A custom build for the chosen opset could save ~10–20 MB compared with prebuilt, but adds NDK/build maintenance; not necessary for Phase 5 PoC. **[DT]**

---

## M. Device compatibility

| Dimension | Assessment | Status |
|---|---|---|
| `minSdk 26` (Android 8.0) | App minSdk is 26. ORT docs say Android tested API 28 (Android 9) and may be compatible API 21+; NNAPI requires API 27 (8.1) and is recommended API 28+. CPU/XNNPACK path still needs an actual API 26/27/28 device/emulator test. | **[DT]/[PT]** |
| Android 15+ | NNAPI deprecated in Android 15 (API 35); SQLite/CPU/XNNPACK path remains the portable route. Do not depend on NNAPI for core functionality. | **[DT]** |
| ABI | Recommend `arm64-v8a` only for production; `x86_64` only for emulator/debug; avoid `armeabi-v7a` (32-bit address space + 515–554 MB model + runtime strongly risks OOM). Prebuilt ORT AAR includes native libs; verify per-ABI sizes. | **[I]/[PT]** |
| RAM / memory | A 515–554 MB fp32 model plus ORT runtime, weight buffers, activations, Bitmap (~20 MB at 2560×1920 ARGB), masks/ROI buffers and output encoding will likely exceed a 2 GB device's comfortable app budget; 4 GB/6 GB may work but must be measured. Catch `OutOfMemoryError`, preflight model size, avoid concurrent sessions, cap faces, consider lower prepared max side. Low-RAM devices may need to be unsupported or use a smaller/fp16/quantised model after verification. | **[I]/[PT]** |
| CPU / accelerators | CPU EP is reference (all targets); XNNPACK is CPU acceleration candidate; NNAPI relies on vendor GPU/NPU drivers and model partitioning, reflects reflect-Pad incompatibility in inswapper; OEM/NPU differences (Qualcomm/Exynos/MediaTek/Google Tensor) untested. QNN not in scope. | **[DT]/[PT]** |
| Thermal / battery | Sustained 10–60 s native CPU inference will heat/throttle on phones; ORT docs note spinning threads consume extra CPU/power and address power in tuning docs; disable spinning for Android thermal/battery test; no measurements. | **[DT]/[I]/[PT]** |
| Faces per photo | Original default max 10; algorithm loops sequentially, so latency grows with face count; memory can stay bounded if crops/buffers are recycled. For usability/low-RAM devices decide whether to keep 10 or cap (e.g. benchmark 1/2/5/10); any cap is a product deviation to document. | **[V]/[PT]** |
| Input resolution | Original server caps target longest side at 3000; Android Phase 3 caps prepared JPEG at 2560 (product decision already in ADR-0013). Detection downscales to model input (YuNet input config to verify); swap crop is 128/256 so large originals mostly affect blend/encode memory. Keep 2560 unless benchmark motivates per-device cap. | **[V]/[PT]** |
| Separate technical compatibility vs acceptable performance | **Technical compatibility** = ORT Android loads/runs model on CPU without unsupported ops/crash; **acceptable performance** = per-photo latency, peak memory, thermal/battery within owner-approved budgets on chosen minimum device. The first is plausible for CPU/XNNPACK standard ops; the second is entirely unmeasured and cannot be guaranteed before Phase 5/9 benchmarks. | **[I]/[PT]** |

---

## N. Performance and benchmark plan (no numbers invented)

**Measured Android performance:** none in Phase 4. **No latency, memory or thermal numbers are claimed.** Existing original web defaults are configuration facts only: worker request timeout 30 s (`src/engine.js`), browser upload timeout 45 s, HTTP request timeout 60 s, max side 3000, max faces 10.

**Benchmark protocol to execute in Phase 5/9:**
1. **Devices/builds:** at least one emulator (existing API 36 Pixel 7 AVD) for correctness plus physical ARM64 phones covering: low/mid/high RAM, Android 8/9 (API 26–28), Android 10–13, Android 15+, distinct OEMs if available (Pixel, Samsung, Xiaomi/MediaTek). Record exact model, SoC, RAM, Android build, ABI, free storage.
2. **ABI/runtime variants:** release `arm64-v8a`; `LocalInferenceRuntime` provider configurations: (a) CPU default, (b) XNNPACK recommended config (intra=1, XNNPACK threads=physical cores, spinning off), (c) NNAPI options only as experiment (with/without CPU fallback/FP16 if API allows; expect partitioning on reflect Pad). Thread counts 1, 2, physical cores; compare CPU vs XNNPACK vs NNAPI. Never call NNAPI mandatory.
3. **Phases timed separately (ms, median & p95, warm runs):**
   - cold app/model extraction/copy (first run) and SHA-256 verification;
   - session creation (detector, swap model) and first inference (JIT/optimisation warm-up);
   - photo decode (prepared JPEG) + orientation already applied;
   - detection (YuNet) + NMS/top-N;
   - per-face alignment + warp;
   - per-face swap inference (ORT `run`);
   - per-face blend/paste-back (ROI);
   - JPEG encode/write result;
   - total end-to-end for faces = 0, 1, 2, 5, 10 and prepared image longest sides = 1280, 1920, 2560 (or owner-approved set);
   - cancellation latency: request cancel between faces and during a face inference; confirm no crash/leak and temp cleanup.
4. **Memory:** peak total PSS/RSS, Java heap, native RSS, graphics, via `dumpsys meminfo <pkg>`, `/proc/<pid>/status`, Android Studio profiler; record before load, after session load, during detection, during swap, after result encode; repeat 3 times; test low-memory/OOM path with simulated tight heap/process death; confirm cleanup returns to baseline (or session retained for reuse). Record installed storage / APK/AAB size / extracted model size / first-run free-space needs.
5. **Thermal/battery:** 10–20 sequential jobs on a mid-range physical device; log battery temperature/SoC thermal status (`dumpsys thermalservice`/battery stats), CPU time, throttling and battery delta; compare spinning on/off and CPU/XNNPACK; note device-dependent results.
6. **Airplane mode:** enable airplane mode + disable Wi-Fi/mobile data after install; run full flow; assert no network permission/sockets; model extraction and inference work offline.
7. **Correctness/quality:** compare YuNet detections/landmarks against reference implementation on fixed fixtures; compare alignment affine/warp outputs against Python/OpenCV; compare ONNX swap output on same crop/embedding against desktop CPU reference (tolerance defined in Phase 5, e.g. max/mean absolute error for tensors and image PSNR/SSIM for final image after blend); visual QA on synthetic/test portraits and, only after asset rights clearance, a small sample of 13 effect source faces; measure crash/OOM rate.
8. **Reporting:** store raw JSON/CSV results + device metadata in docs/artifacts (no personal photos); distinguish **measurement** from **estimate**; define pass/fail thresholds only after baseline data and owner review.

---

## O. Privacy / offline design

| Requirement | Design/evidence | Status |
|---|---|---|
| No server/Internet/hosting/Fly/VPS/subscription/third-party photo upload | All processing on device; remove HTTP use; delete Phase 2 stack; no runtime downloads; no accounts/subscriptions; no hosting. | Proposed Phase 9; Phase 3 already makes no upload |
| Install and work in airplane mode | Package C (model archive inside APK extracted to private storage first run) works offline after sideload/install; Play install-time asset pack only for Play distribution; no on-demand model download. Airplane-mode integration test required. | **[I]/[PT]** |
| No `INTERNET` permission | Remove `android.permission.INTERNET` from manifest and all OkHttp/network code; remove network security config (or leave cleartext denied, but no permission is stronger); verify with `aapt2 dump badging` in tests/CI. | Proposed; current app still has INTERNET |
| No HTTP/telemetry/analytics/ads/crash SDK | Remove `core/network`, `core/server`, `data/remote`, `HttpUploadRepository`, `HttpBackendStatusRepository`, `ServerConfig`, OkHttp dependency, kotlinx.serialization if no longer used; no analytics/ad/telemetry deps; no remote config. | Proposed; decide to **delete** dead backend code rather than keep a seam per requirement |
| Private temp storage/cleanup | Prepared JPEGs in `cacheDir/prepared/` (Phase 3); processing uses private cache; results in `cacheDir/results/`; pipeline deletes temp/partial in `finally`; ViewModel discards prior result/photo on replace and `onCleared`; startup `cleanupOrphans`/abandoned cleanup; user save/share copies to MediaStore/FileProvider only on explicit action. | Existing pattern + extension |
| Model integrity | Bundled manifest with model ID/version/SHA-256/size; extraction to temp + atomic rename + checksum verify; never load unverified partial file; stale version cleanup; APK signature is first line of defense. | Proposed `ModelRepository` |
| No sensitive logs | Do not log paths/URIs/source filenames/image bytes/EXIF/landmarks/embeddings/results; log only stage/code/duration counts if needed; debug logs off in release; no crash reporter; existing Phase 3 logging discipline continues. | Existing pattern + enforce in tests |
| Backup/data extraction | Already `allowBackup=false` + backup/data-extraction rules exclude app data; keep for models/results. | **[V]** existing |
| Storage/no shared media | Processing files only in app-private cache/files; user explicitly saves result via MediaStore/FileProvider; no media scan of private temp. | Existing pattern |
| Privacy copy / About | Current About mentions remote backend/Phase 2; must update to local processing, no server, permissions, model licences, data stays on device. | Phase 8/9 |
| Model distribution/rights | Only models whose licence gate approved are packaged; include notices; no download-on-demand host. | Gate L1–L4 |

**Decision on Phase 2 HTTP layer:** **delete it** in the implementation phase rather than keep a dead seam. It has no user-visible purpose in a fully local app, keeps `INTERNET` permission and network dependencies, invites privacy review failures, and contradicts ADR-0003 being superseded. Retain `PhotoPreparer`/`CameraCaptureStore`; introduce a local processing domain port (`LocalPhotoProcessor`/`PhotoProcessor`) and update tests accordingly. ADR-0003 and relevant Phase 2 docs remain historical; mark superseded by proposed ADR when implemented.

---

## P. Risks, blockers and pending decisions

| ID | Type | Description | Evidence | Mitigation / decision |
|---|---|---|---|---|
| **B1** | **BLOCKER** | `inswapper_128.onnx` has no verified redistribution/commercial licence; InsightFace explicitly directs inswapper licensing to contact@insightface.ai; original file hosted on a third-party UFS link with only a hash pin. | **[V]/[DT]** | Do not bundle; either obtain written InsightFace licence or use GHOST candidate after legal sign-off. |
| **B2** | **BLOCKER** | `buffalo_l` models are non-commercial research-only per InsightFace README/Model Zoo; cannot bundle. | **[DT]** | Replace with YuNet MIT + precomputed embeddings (GHOST path); do not ship buffalo_l. |
| **B3** | **BLOCKER** | 27 source portrait JPEGs (13 effects) have unresolved copyright/likeness rights; only `beasts/*.jpg` have a documented Wikimedia CC BY-SA note (attribution required); other provenance undocumented. | **[V]** | Clear rights asset-by-asset or obtain owner-provided licensed images; keep procedural artwork if portraits cannot be cleared (but then named effect faces are not shown). |
| **B4** | **LEGAL CAVEAT / potential blocker** | GHOST weights are Apache-2.0 per repo/FaceFusion metadata, but trained on VGGFace2 and we did not verify dataset terms; hidden third-party/derivative rights risk. | **[DT]/[PT]** | Written legal review before distribution; if rejected, no compliant swap model found → reconsider requirements. |
| **B5** | **LEGAL CAVEAT** | Build-time embeddings generated with non-commercial ArcFace/`crossface_ghost` would carry licence issues; shipping GHOST's ArcFace backbone is 261 MB. | **[DT]/[PT]** | Use a legally cleared embedder/build process; document provenance; avoid w600k/crossface unless licensed; embeddings compatibility test. |
| **R1** | High technical | GHOST 515 MB fp32 model may OOM/slow/unusable on phones; CPU latency/thermal unknown; FP16 on CPU not supported per docs / untested; int8 quality unknown. | **[PT]** | Phase 5 CPU PoC + device benchmark; keep CPU reference; low-RAM limits; fp16/quantisation only after proof; consider lower scope/device floor. |
| **R2** | Product | Alternative model output differs visually from `inswapper_128` (256 px GHOST vs 128 px inswapper, different training). "All 13 effects retained" can mean IDs/identities/config, not pixel parity. | **[I]/[PT]** | Owner explicitly accepts output/model change before Phase 5; visual QA against reference; if exact inswapper output required → license InsightFace or keep server. |
| **R3** | Technical | ORT Android opset/kernel execution, 1.32 per-ABI size, API 26–28 compatibility, XNNPACK/NNAPI partitioning, model loading from large files/private storage, cancellation of blocking native `run`. | **[DT]/[PT]** | Phase 5/6 tests; CPU first; profile; single session; cooperative cancellation between faces; handle OOM; verify per-ABI ABI filters. |
| **R4** | Technical | Alignment/blending numerical parity and memory: inswapper paste-back uses full-image float arrays and Gaussian blur; porting exactly in Kotlin could be slow/memory-heavy; GHOST masking differs. | **[I]/[PT]** | ROI-based blend + reusable buffers; validate against reference with tolerances; visual QA; consider native optimization only if benchmark justifies. |
| **R5** | Technical | YuNet detector differences (small faces, multi-face top-10 selection, thresholds) vs SCRFD det_10g; embeddings compatibility; embedding dimension issues. | **[DT]/[PT]** | Phase 6 detector/landmark parity tests; replicate top-10 selection; use 5-kp templates; validate all effects. |
| **R6** | Distribution | Large APK/AAB (~0.5 GB+), first-run extraction/storage, Play 500 MB base/asset-pack rules, legacy APK 100 MB, >200 MB warning, unsigned release, signing key custody, Play policies for face swapping/real people. | **[DT]/[V]** | Package C for direct APK; PAD install-time only if Play; measure compressed sizes; signing in Phase 9; review Play policy/content rating/privacy policy; do not claim Play approval. |
| **R7** | Privacy/security | Leaving INTERNET/HTTP stack alive contradicts local-only promise; logs/temp leaks; model file tampering/corruption. | **[V]** | Remove network stack/permission; SHA-256 manifest; cleanup in finally; tests scanning manifest/logs. |
| **R8** | Product/UX | Result UI, save/share, before/after comparison not implemented; Phase 3 preview currently placeholder; process death loses in-memory result. | **[V]** | Phase 8 Compose integration + result store; keep temp cleanup; document reselect after process death. |
| **R9** | Existing limitation | HEIC unsupported on API 26–27 unless platform decoder; Phase 3 documented. | **[V]** | Keep documented limitation or add decoder dependency later; not Phase 4 scope. |
| **D1–D8** | Pending decisions | (D1) Accept GHOST alternative + visual change vs seek InsightFace licence / keep remote? (D2) Legal sign-off for GHOST/VGGFace2 and source portraits; (D3) Distribution: Play AAB vs direct APK; (D4) minimum RAM/Android version/device support and performance budget; (D5) keep max 10 faces/2560 px or per-device caps; (D6) fp16/quantisation/custom ORT build later; (D7) delete Phase 2 HTTP layer/INTERNET permission (recommended yes); (D8) keep procedural artwork vs licensed portraits. | — | Resolve before/at Phase 5 gate. |

---

## Q. Recommended technical decision and proposed ADRs

**Recommendation [I]:** **Conditional GO for Phase 5 proof of concept, NO-GO for shipping the current models.**

- **Do not** implement/port `inswapper_128.onnx` or `buffalo_l` into the Android app, and do not add their files/dependencies, until written permission is obtained. This respects both the mission's legal gate and the user requirement not to invent licence permission.
- **Proceed only to a Phase 5 PoC** on CPU EP using the candidate stack: **ORT Android (`onnxruntime-android`) + OpenCV Zoo YuNet (MIT) + GHOST `ghost_1_256.onnx` (Apache-2.0 repo/FaceFusion metadata; subject to legal sign-off, Gate L2) + Kotlin alignment/blend + precomputed 13-effect source embeddings (Gate L3/L4)**. The PoC must run offline, measure real size/memory/latency, verify operator/session compatibility, and compare output quality. If legal review rejects GHOST or the user requires exact inswapper parity, **NO-GO** for the fully local requirement with current assets; reopen the requirement (obtain InsightFace licence, revert to server, or change effects/model).
- Keep all 13 effects as **configuration** (`EffectSpec`), not duplicate implementations; retain original IDs/order/labels in `EffectCatalog`.
- Prefer package **C** (compressed model archive in APK → verified extraction to private storage first run) for a truly offline direct APK; package **B install-time PAD** only if Google Play distribution is chosen; discard **D** download-on-demand.
- Delete Phase 2 HTTP/server/network code and `INTERNET` permission in the implementation phase; do not preserve dead backend code.
- Add a mandatory **model onboarding/licence gate** (manifest + checksum + license evidence) so an unapproved model cannot be bundled accidentally.

**Proposed ADRs (clearly proposals, not implemented in Phase 4):**
- **ADR-0015 (Proposed):** Local on-device processing via ONNX Runtime Android + Kotlin pipeline; supersede ADR-0003.
- **ADR-0016 (Proposed):** Remove HTTP stack, server config, OkHttp/serialization network use, network security config and `INTERNET` permission.
- **ADR-0017 (Proposed):** Verified model packaging/extraction with SHA-256 manifest and private storage; no on-demand downloads.
- **ADR-0018 (Proposed):** Configuration-driven 13 effects with precomputed source embeddings.
- **ADR-0019 (Proposed):** Licence/checksum gate for model onboarding and third-party notices.

---

## R. Phased plan (no implementation in Phase 4)

Effort numbers are rough researcher estimates **[I]**, not commitments.

### Phase 4 — Feasibility research (this phase)
- **Objectives:** audit both repos, pipeline, models, licences, ORT Android, packaging/performance/offline architecture; decide go/no-go.
- **Deliverables:** this report `docs/PHASE4-FEASIBILITY-REPORT.md`; no code/deps/models changed; commit/push; CI check.
- **PASS:** report with evidence labels/references; repo unchanged except report; decision clear; legal blockers explicit.

### Phase 5 — ONNX Runtime proof of concept with legally usable model
- **Objectives:** prove ORT Android CPU path on a device/emulator with YuNet (MIT) and a legally approved swap ONNX (GHOST candidate only after Gate L2); measure actual size/memory/latency; verify model loading/checksum/cancellation basics.
- **Files/components:** likely new debug-only `core/inference/LocalInferenceRuntime.kt`, model manifest/checksum test harness, small ONNX inspection scripts (not committed weights); test fixture images synthetic; no app UI integration yet, no network.
- **PASS criteria:** legal sign-off recorded for chosen model (Gate L2/L4); model SHA-256 verified; CPU EP loads and runs both models on Android API 36 emulator and at least one physical ARM64 device; outputs match desktop/Python reference within agreed tolerance on fixed synthetic input; peak memory + cold load + per-stage latency recorded; app still has no network/permission changes beyond PoC harness if any; no OOM/crash; documentation of opset/operator support.
- **Tests:** manifest/checksum unit tests; ONNX session smoke test; input/output shape/dtype assertions; reference parity test; benchmark log script; airplane mode.
- **Risks:** licence review delay; model size 515 MB; ORT native load/memory; no acceptable latency/quality could trigger requirement renegotiation.
- **Dependencies:** Phase 4 legal decisions (B3/B4 resolved or explicitly accepted for internal PoC); model asset acquired externally with hash (not committed to git). **Do not** proceed with inswapper/buffalo_l.

### Phase 6 — Detection and alignment
- **Objectives:** implement/replace detector with YuNet (MIT) and 5-point landmark output; implement `FaceAlignmentEngine` templates for swap model; replicate multi-face selection/top-10 and no-face errors; parity with reference.
- **Files/components:** `data/inference/FaceDetectionEngine.kt`, `domain/processing/DetectedFace.kt`, `data/inference/FaceAlignmentEngine.kt`, `FaceDetectionError` mapping, tests/fixtures, model manifest update.
- **PASS criteria:** unit tests for YuNet pre/post/NMS/top-N and alignment templates; detections/landmarks match reference within tolerance on fixtures (single/multi/rotated/no-face/tiny-face); no buffalo_l dependency/assets; alignment crop matches Python/OpenCV reference for all 5-point poses; performance/memory benchmarks recorded; no network.
- **Tests:** JVM/Robolectric math tests; real ORT device test; multi-face fixture (1/2/5/10); malformed/empty images; cancellation; memory cleanup.
- **Risks:** YuNet accuracy/small faces vs SCRFD; input shape/preprocess mismatch; alignment interpolation differences; memory.
- **Dependencies:** Phase 5 runtime + approved model; legal clearance for source embedding path.

### Phase 7 — Swap and blending
- **Objectives:** implement `FaceSwapEngine` pre/post for approved model, `FaceBlendEngine` with validated mask/blend, multi-face sequential loop, source embedding selection, result JPEG, typed errors, cancellation/memory limits.
- **Files/components:** `data/inference/FaceSwapEngine.kt`, `FaceBlendEngine.kt`, `data/processing/LocalPhotoProcessor.kt`, `domain/processing/ProcessingError.kt`, `domain/effects/EffectRepository.kt`/`EffectSpec.kt`, `data/result/ResultStore.kt`, reference comparison tests.
- **PASS criteria:** end-to-end offline synthetic photo produces valid stripped JPEG for each of 13 effect IDs (with test embeddings or cleared source embeddings); 1/2/5/10 faces works within device memory limits; parity/visual QA recorded; cancellation between faces and cleanup verified; peak memory/latency recorded; no model/weights committed to git (or approved packaging artifact per policy); no network.
- **Tests:** pre/post unit tests; embedding/selection determinism/randomness; blend ROI vs reference tolerance; multi-face; no-face; OOM path; cancellation; temp cleanup; checksum failure.
- **Risks:** GHOST quality/memory on mobile; blending parity; embedding compatibility; cancellation latency of blocking ORT run; legal outcome.
- **Dependencies:** Phases 5–6; Gate L2/L4; source embedding generation procedure.

### Phase 8 — Compose integration and 13 effects
- **Objectives:** wire local processing into `CastingViewModel`/`CastingScreen`; real processing state/progress/cancel; result display/before-after/save/share; all 13 effects config and cleared artwork/embeddings; update About/privacy/notices; remove Phase 4 placeholder; remove server copy.
- **Files/components:** `presentation/casting/*`, `EffectCatalog`/`EffectRepository`, `AndroidPhotoPreparer` reuse, `ResultStore`, strings/About/Privacy, tests; UI state cleanup (remove Uploading/Offline/BackendUnavailable network semantics); asset manifest.
- **PASS criteria:** full flow gallery/camera → prepared preview → process → result → save/share on emulator/device; all 13 effect IDs selectable and process offline in airplane mode; progress is truthful/cancel works/typed errors shown; no INTERNET permission; no network libs/calls; lint/unit/instrumented tests pass; asset rights recorded (Gate L3); no fake placeholder.
- **Tests:** ViewModel/Compose Robolectric tests; process-death/config-change; cancel and errors; result cleanup; manifest/no-network test; device e2e across API levels; UI content update; no sensitive logs.
- **Risks:** UI/state complexity; result lifecycle/storage; share/save permissions; model extraction first-run UX; effect asset rights.
- **Dependencies:** Phase 7; asset rights clearance; product decision on effect artwork/portraits.

### Phase 9 — Optimization, tests, remove remote backend, distribution
- **Objectives:** optimize latency/memory/thermal (XNNPACK tuning, thread/spinning, ROI blend, possible fp16/quantisation/custom ORT build only if verified, ABI splits); remove all remote backend artifacts; finalize model packaging/versioning; harden tests/CI; document licences/privacy; prepare direct APK or Play AAB/signing as decided.
- **Files/components:** delete `core/network`, `core/server`, `data/remote`, `Http*Repository`, unused deps/permissions/XML; update `AppContainer`, About/tests; `ModelRepository` packaging/split config; benchmarks/tests; README/docs/NOTICE/privacy; CI checks (no INTERNET, checksums, tests, lint).
- **PASS criteria:** release manifest has no INTERNET/storage/network permission; release APK/AAB size/per-ABI measured; cold start/extraction verified offline; benchmark matrix across target devices with acceptable owner-approved latency/memory/thermal; full unit/instrumented/UI suite green; no sensitive logs; stale/orphan cleanup verified; licences/NOTICE complete; app installs and works in airplane mode; if Play distribution, size limits and data safety/policy reviewed; if direct APK, signed deliverable and checksum documented.
- **Tests:** regression full suite; manifest permission assertion; airplane-mode e2e; instrumented multi-API/OEM; benchmark stress/thermal/battery; model corruption/checksum failure; storage-full; process death; privacy/log audit; release build/lint.
- **Risks:** device fragmentation/OOM/thermal; Play size/policy; signing key custody; legal final review; performance target not met on low-end devices; need to limit supported devices or model complexity.
- **Dependencies:** Phases 5–8; owner decisions on distribution/signing/device floor; final legal clearance.

---

## S. Acceptance criteria for the first Phase 5 PoC

**Preconditions / gates:**
1. Written legal sign-off for the chosen swap model weights/provenance (GHOST candidate) and embedder/build embeddings; **no `inswapper_128.onnx`/`buffalo_l`**; no unapproved model files in repository.
2. YuNet MIT model asset with recorded hash; swap ONNX with recorded SHA-256 and licence evidence in a manifest/README; model files stay local/untracked unless distribution packaging is explicitly approved.
3. PoC has no network permission/calls; runs in airplane mode after install; no sensitive logs; private storage only.

**Functional PASS criteria:**
- ORT Android CPU EP (reference provider) loads detector and swap model from verified private-storage file path on at least the API 36 emulator and one physical ARM64 device; session init does not run on main thread; resources close cleanly.
- YuNet returns expected boxes + 5 landmarks on fixed single-face/multi-face/no-face fixtures; swap model runs with expected input names/shapes/dtypes; one-face and multi-face synthetic images produce non-empty valid JPEG outputs with stripped metadata.
- Numeric/visual parity on fixed reference inputs against desktop/Python reference within an agreed tolerance documented before the test (tensor output comparison for ONNX stages; visual QA for final blended image); no crash/OOM on the chosen test set.
- Cancellation between stages/faces and error paths (`NoFacesDetected`, missing/corrupt model, inference failure, OOM path) return typed errors and clean temp/partial files.
- All tests run via documented Gradle commands; no app release/feature fork is claimed complete in Phase 5.

**Measurement/reporting PASS criteria (data, not invented thresholds):**
- Record model/APK/install/extraction sizes, cold extraction/verification time, session create time, detection time, alignment time, swap time, blend time, encode time, total per stage, peak PSS/RSS/native memory, CPU/XNNPACK/NNAPI comparison where run, battery/thermal sample, and cancellation latency on the device matrix. The report must label measured vs estimated and identify any device where performance/memory is unacceptable.
- Storage-full, corrupt checksum, process-death, rotation, and airplane-mode cases verified.
- Decision gate: owner + legal sign-off jointly decide GO for Phase 6 only if licence gates L2/L4 and output quality/performance/memory on the minimum device meet agreed thresholds; otherwise NO-GO and reopen requirements.

---

## References (fetched/inspected 2026-12-15)

**Local repositories (read-only unless noted):**
- Android repo `/home/vaca/proyectos/kirkify-android` @ `05f951c`: `app/build.gradle.kts`, `gradle/libs.versions.toml`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/ghostalex07/kirkify/**`, `docs/architecture.md`, `docs/PHASE0-REPORT.md`–`PHASE3-REPORT.md`, `docs/decisions/0001`–`0014`.
- Web repo `/home/vaca/proyectos/kirkify.me-main` @ `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`: `LICENSE.md`, `README.md`, `Dockerfile`, `requirements.txt`, `package.json`, `server.js`, `src/**`, `kirkifier.py`, `public/**`, `kirks/**`, `beasts/**`, `tamames/**`…`listo/**`.
- Local Docker image `kirkify.me:latest` (read-only inspection): `/app/inswapper_128.onnx`, `/opt/insightface/models/buffalo_l/*.onnx`, installed `insightface 0.7.3` (`app/face_analysis.py`, `model_zoo/inswapper.py`, `model_zoo/arcface_onnx.py`, `model_zoo/retinaface.py`, `model_zoo/model_zoo.py`, `utils/face_align.py`, `app/common.py`). gzip compression measured inside container at level 1; no files changed.

**InsightFace official:**
- https://github.com/deepinsight/insightface
- https://raw.githubusercontent.com/deepinsight/insightface/master/README.md (code MIT statement; model/training-data policy; 2025-11-24 licensing update)
- https://raw.githubusercontent.com/deepinsight/insightface/master/model_zoo/README.md (“ALL models are available for non-commercial research purposes only”; buffalo_l table)
- `insightface 0.7.3` package source inspected in Docker image (listed above).

**ONNX Runtime official:**
- https://onnxruntime.ai/docs/tutorials/mobile/
- https://onnxruntime.ai/docs/install/#install-on-android
- https://onnxruntime.ai/docs/get-started/with-java.html
- https://onnxruntime.ai/docs/api/java/ai/onnxruntime/OrtEnvironment.html
- https://onnxruntime.ai/docs/api/java/ai/onnxruntime/OrtSession.SessionOptions.html
- https://onnxruntime.ai/docs/execution-providers/
- https://onnxruntime.ai/docs/execution-providers/Xnnpack-ExecutionProvider.html
- https://onnxruntime.ai/docs/execution-providers/NNAPI-ExecutionProvider.html
- https://onnxruntime.ai/docs/build/android.html
- https://onnxruntime.ai/docs/performance/model-optimizations/quantization.html
- https://onnxruntime.ai/docs/performance/model-optimizations/float16.html
- https://onnxruntime.ai/docs/performance/tune-performance/memory.html
- https://onnxruntime.ai/docs/performance/tune-performance/threading.html
- https://onnxruntime.ai/docs/reference/compatibility.html
- Maven Central metadata/artifact: https://repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/maven-metadata.xml and `.../1.32.0/` directory listing (version 1.32.0, AAR 59,335,382 bytes).

**Android official:**
- https://developer.android.com/ndk/guides/neuralnetworks (NNAPI deprecated warning; API 8.1+/deprecated in Android 15; operations)
- https://support.google.com/googleplay/android-developer/answer/9859372?hl=en (Play size limits: base 500 MB, feature 500 MB, individual asset packs 1.5 GB, modules+install-time 4 GB, on-demand/fast-follow 30 GB, total 34 GB, legacy APK 100 MB, >200 MB warning)
- https://developer.android.com/guide/app-bundle/app-bundle-format
- https://developer.android.com/guide/playcore/asset-delivery (install-time/fast-follow/on-demand delivery modes; asset packs hosted/served by Play; fast-follow/on-demand expanded in internal storage; treat as read-only)

**Alternative models/licences:**
- GHOST: https://github.com/ai-forever/ghost , `LICENSE`, `README.md`, releases via https://api.github.com/repos/ai-forever/ghost/releases and https://api.github.com/repos/sberbank-ai/sber-swap/releases (asset sizes); release download script `download_models.sh`.
- FaceFusion model metadata/assets: https://github.com/facefusion/facefusion (`LICENSE.md`, `facefusion/processors/modules/face_swapper/core.py`, `facefusion/face_detector.py`, `facefusion/face_recognizer.py`, `facefusion/face_landmarker.py`, `facefusion/face_helper.py`), https://api.github.com/repos/facefusion/facefusion-assets/releases/tags/models-3.0.0 , `models-3.4.0`, `models-3.9.0`.
- OpenCV Zoo YuNet: https://github.com/opencv/opencv_zoo/tree/main/models/face_detection_yunet (`README.md`, `LICENSE` MIT, LFS pointer sizes).
- OpenCV Zoo SFace: https://github.com/opencv/opencv_zoo/tree/main/models/face_recognition_sface (`README.md`, `LICENSE` Apache-2.0, LFS pointer sizes).
- SimSwap: https://github.com/neuralchen/SimSwap (`LICENSE` CC BY-NC 4.0, `README.md`).
- FaceDancer: https://github.com/felixrosberg/FaceDancer (`LICENSE` CC BY-NC-SA 4.0, `README.md`), https://huggingface.co/api/models/felixrosberg/FaceDancer (gated terms), https://huggingface.co/api/models/felixrosberg/ArcFace (MIT).
- E4S: https://github.com/e4s2022/e4s (`LICENSE` MIT, `README.md`, `INSTALLATION.md`).
- MobileFaceSwap: https://github.com/Seanseattle/MobileFaceSwap (`README.md`, `LICENSE` Apache-2.0).
- DreamID-V (examined/discarded): https://github.com/bytedance/DreamID-V .
- VGGFace2: https://www.robots.ox.ac.uk/~vgg/data/vgg_face2/ (licence/terms not verified in session; **[PT]**).

**Limitations of this Phase 4 research:**
- No Phase 5 execution, no Android ONNX Runtime/session run, no model download, no ONNX graph inspection of GHOST/YuNet/SFace/other alternatives, no Android performance/memory/thermal measurement, no legal advice.
- No Node/Python/Android test suite was re-run in Phase 4; recorded test results are from prior phase reports. Local model inspection and Docker read-only metadata inspection were performed on 2026-12-15.
- Third-party licence summaries are documentary findings from fetched public files; final legal decisions (especially GHOST/VGGFace2, FaceFusion asset terms and portrait rights) require owner/legal review.
