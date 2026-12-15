# Phase 5.1.1 — GHOST 1-Block Model Acquisition and Android Preparation

**Date:** 2026-12-15
**Scope:** source/provenance research, acquisition of the owner-private `ghost_1_256.onnx` model outside Git, SHA-256/integrity verification, ONNX/operator/input-output contract inspection, Android private-asset preparation, and real ONNX Runtime Android CPU inference on the available emulator. **No Phase 5.2 work:** no YuNet, face detection, alignment, embedding generation, blending, full face swap, 13 effects, HTTP removal, UI implementation or app pipeline changes.
**Base Android commit:** `18e1f5e30b00b32904ddcc364c53d0907b55eff0` (`Add Phase 5.1 local ONNX Runtime and GHOST PoC`).
**Model location (private, persistent, outside Git/workspace):** `~/models/kirkify/ghost/ghost_1_256.onnx` (resolved on this machine to `/home/vaca/models/kirkify/ghost/ghost_1_256.onnx`; directory mode 700, file mode 600).
**Original web repo:** `/home/vaca/proyectos/kirkify.me-main` remains untouched at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`.

**Evidence labels:** **[V] Verified**, **[DT] Third-party documented**, **[E] Inference/Estimate**, **[P] Pending**.

---

## A. Objective and result

Obtain and verify a real private GHOST 1-block ONNX model for the existing isolated ONNX Runtime Android PoC, without adding weights to Git/CI or implementing face-swap processing.

**Result: PASS for acquisition, verification, Android preparation, and real emulator CPU inference with synthetic tensors.**
- Acquired FaceFusion `ghost_1_256.onnx` (514,902,950 bytes) into private persistent storage outside the repo.
- Verified file size, CRC32 matching FaceFusion's `ghost_1_256.hash` (`53447f7f`), SHA-256 `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`.
- Inspected real ONNX graph: IR 7, opset 15, producer PyTorch 2.0.1, 333 nodes, 128,561,501 parameters, 2 float inputs (`target [1,3,256,256]`, `source [1,512]`), 9 float outputs (`0` is `[1,3,256,256]`; `1`–`8` are intermediate feature outputs).
- Local host ONNX Runtime reference inference succeeded (all outputs finite).
- Built a local private debug APK via `-PkirkifyGhostModelPath=...` (no path in versioned code, no weights in Git/CI), extracted the model into app-private `filesDir/models/ghost_1_256.onnx`, verified SHA-256 in-app, loaded ORT 1.28.0 CPU session, inspected real metadata, and executed real inference on the API 36 x86_64 emulator: all 9 outputs finite, first inference ~415 ms (first clean run), repeats 372/377/383 ms (median 377 ms) in one run and 364/366/750 ms (median 366 ms) in another; PSS increased to ~948–973 MB after inference (emulator only, not a phone benchmark).
- All 4 GhostOnnxInstrumentedTest tests pass when the model is bundled; full emulator suite 9/9 passed with model.
- **Not claimed:** face-swap visual output, preprocessing correctness, identity embedding compatibility, alignment/blending, ARM64 physical-device speed/memory/thermal, or Phase 5.2 implementation. No face-swap pipeline was added.

---

## B. Initial repository state verified

- `main` at `18e1f5e30b00b32904ddcc364c53d0907b55eff0`, clean before Phase 5.1.1 changes. `docs/PHASE5.1-ONNX-GHOST-POC.md` reported PARTIAL: runtime/integrity foundation verified, real GHOST model load/metadata/inference blocked because no owner model was present. **[V]**
- Existing isolated code in `core/inference`: `Sha256.kt`, `GhostModelSpec.kt`, `GhostModelStore.kt`, `GhostModelPreparation.kt`, `GhostMetadata.kt`, `OnnxRuntimeHost.kt`, `GhostOnnxEngine.kt`, `GhostPocError.kt`; local Gradle injection via `kirkifyGhostModelPath` or `KIRKIFY_GHOST_MODEL_PATH`; ONNX Runtime Android 1.28.0 (MIT, no telemetry/provider/extra permissions); debug ABI filters arm64-v8a + x86_64, release arm64-v8a. **[V]**
- Original web repo untouched at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`. **[V]**
- No model existed locally in prior Phase 5.1 search; before acquisition, `~/models/kirkify/ghost/` did not exist. **[V]** (then created in §D).

---

## C. Source, provenance and licence research

### C.1 Official GHOST original model (`G_unet_1block.pth`)

| Fact | Evidence |
|---|---|
| Official repo | `https://github.com/ai-forever/ghost` (formerly `sberbank-ai/sber-swap`); root `LICENSE` Apache-2.0; GitHub license metadata `apache-2.0`. **[V]/[DT]** |
| Original 1-block generator release | Release tag `sber-swap-v2.0`, asset `G_unet_1block.pth`, size **513,995,014 bytes**; GitHub API asset URL `https://github.com/ai-forever/ghost/releases/download/sber-swap-v2.0/G_unet_1block.pth`; release body: “Generator model with unet backbone and Discriminator model for 1, 2, 3 blocks in AAD ResBlock.” **[V] remote metadata** |
| Download link works | HTTP HEAD follows redirect to `release-assets.githubusercontent.com` and reports HTTP 200, `content-length: 513995014`, `last-modified: Wed, 12 Jan 2022 04:55:41 GMT`. Original `.pth` was **not** downloaded in this phase; only metadata checked. **[V]** |
| Author download script | `download_models.sh` downloads `weights/G_unet_1block.pth` (and 2/3 blocks), `D_unet_*`, `arcface/backbone.pth`, `antelope` detector models, `WFLW_4HG.pth`, `10_net_G.pth`. Original GHOST inference uses `AEI_Net` generator with `--backbone unet --num_blocks` and `netArc` ArcFace embedding. **[DT]** |
| Publisher / organization | ai-forever (Sber AI / Sberbank AI; earlier release URLs `sberbank-ai/sber-swap` redirect to same repo/API record). **[DT]/[V]** |
| Model licence statement | Issue `https://github.com/ai-forever/ghost/issues/88` (“what is a model license?”), collaborator/first author `AlexanderGroshev`, 2024-01-15: “The model license is Apache 2.0. Commercial use is permitted under the Apache 2.0 license.” **[DT]** |
| Residual legal caveats (from Phase 4.1/4.2, unchanged) | Repo contains 9 NVIDIA-derived source files headed CC BY-NC-SA 4.0; questions about this and ArcFace weight permission in issue #88 were not answered on fetched page. Training used VGGFace2 (archived CC BY/CC BY-SA terms), CelebA-HQ (CelebA non-commercial research/derived-data terms), WFLW via eye-loss detector (archived page says academic usage only); ArcFace/Antelope are InsightFace non-commercial research models. Private personal use was classified **APTO CON CONDICIONES** in Phase 4.2; no rightsholder contacted. **[DT]/[P]** |

### C.2 FaceFusion ONNX conversion (`ghost_1_256.onnx`)

| Fact | Evidence |
|---|---|
| Source asset | `https://github.com/facefusion/facefusion-assets/releases/download/models-3.0.0/ghost_1_256.onnx`; size **514,902,950 bytes**; HTTP HEAD follows redirect, HTTP 200, `last-modified: Thu, 03 Oct 2024 15:44:44 GMT`. **[V]** |
| FaceFusion model metadata | `facefusion/processors/modules/face_swapper/core.py` entry `ghost_1_256`: vendor `ai-forever`, license `Apache-2.0`, year 2022; type `ghost`; template `arcface_112_v1`; size `(256, 256)`; mean `[0.5, 0.5, 0.5]`; standard_deviation `[0.5, 0.5, 0.5]`; precision default FP32; companion files `ghost_1_256.hash` and `crossface_ghost.onnx` (embedding converter). **[DT]/[V code]** |
| FaceFusion licence docs | https://docs.facefusion.io/introduction/licenses : GHOST — Vendor `ai-forever`, Converter `netrunner.exe`, License `Apache 2.0`, Year 2022; CrossFace — Vendor FaceFusion, License OpenRAIL-M; ArcFace — InsightFace Non-Commercial; FaceFusion itself OpenRAIL-AS. **[DT]** |
| Hash verification | FaceFusion `ghost_1_256.hash` contains `53447f7f` (8 hex chars); computed zlib CRC32 of downloaded file = `0x53447f7f` — matches FaceFusion asset check. File size matches 514,902,950 bytes. SHA-256 computed locally (FaceFusion does not publish full SHA-256): `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`. **[V]** |
| Conversion provenance | FaceFusion docs identify converter `netrunner.exe`; original GHOST generator is `G_unet_1block.pth` (513,995,014 bytes), and FaceFusion's 2/3-block assets are 738,727,769/855,514,631 bytes vs original 737,523,486/961,051,894 bytes; `ghost_1_256.onnx` size (~515 MB) corresponds to 1-block generator; graph node names include `encoder.deconv*` and `generator.AADBlk1..8`; input contains 512-d source embedding and 256×256 target. Real graph inspected in §E. **[V]/[DT]/[E]** |
| Conditions / private-use assessment | For this private, personal, non-commercial owner-only PoC, model vendor statement (issue #88 Apache-2.0/commercial permitted) + FaceFusion metadata Apache-2.0 make private use reasonably supported; residual NVIDIA CC BY-NC-SA/dataset/ArcFace conditions from Phase 4.2 remain unresolved and apply if ever published/shared/commercialized. Model is kept private outside Git; this report/phase does not assert public redistribution clearance. No rightsholder contacted. **[DT]/[P]** |
| Copying among owner's devices / secrets | Model remains in owner Private home dir with mode 600; not stored in Git, LFS, CI artifacts, releases, public APK, or chat output as binary; no API keys/tokens/secrets involved. `.gitignore`/build-only staging prevents accidental commits; private local build APK (if retained) must also stay private. **[V] process/architecture** |

**Acquisition decision:** use FaceFusion `ghost_1_256.onnx` rather than converting `G_unet_1block.pth` locally. Reasons: already ONNX (matches Android PoC), accepted by ORT Android 1.28.0 CPU (verified in §G), size/CRC32 match FaceFusion metadata, and no PyTorch conversion tooling/dependencies added. Original `.pth` provenance/identity was verified remotely but not downloaded (avoid duplicate 514 MB and no conversion in Phase 5.1.1). **[V]/[E]**

---

## D. Acquisition and persistent private storage

**Directory/file:**
```text
~/models/kirkify/ghost/ghost_1_256.onnx       (persistent, outside repo; mode 600; dir mode 700)
```

**Commands executed:**
```bash
mkdir -p ~/models/kirkify/ghost
chmod 700 ~/models ~/models/kirkify ~/models/kirkify/ghost
cd ~/models/kirkify/ghost
curl -fL --retry 3 --retry-delay 2 --proto '=https' \
  -o ghost_1_256.onnx.part \
  'https://github.com/facefusion/facefusion-assets/releases/download/models-3.0.0/ghost_1_256.onnx'
mv ghost_1_256.onnx.part ghost_1_256.onnx
chmod 600 ghost_1_256.onnx
sha256sum ghost_1_256.onnx
# 4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924
stat -c '%s %a %n' ghost_1_256.onnx
# 514902950 600 /home/vaca/models/kirkify/ghost/ghost_1_256.onnx
```
- Download wrote to `.part` and only renamed after successful completion; size 514,902,950 matches expected; SHA-256 recorded. **[V]**
- `zlib.crc32` = `0x53447f7f` matches FaceFusion `ghost_1_256.hash` (`53447f7f`). **[V]**
- No model file exists inside `/home/vaca/proyectos/kirkify-android` source tree or Git history; Git status checked before/after (model only outside repo). Build-time generated asset under ignored `app/build/` is temporary and removed/cleaned after verification (see §I). **[V]**

---

## E. Real GHOST model technical verification

### E.1 ONNX graph inspection (local Docker `onnx` 1.23.2 / inspected read-only)

```text
file: ~/models/kirkify/ghost/ghost_1_256.onnx
size: 514,902,950 bytes
sha256: 4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924
crc32: 53447f7f
IR: 7; opset: [('', 15)]; producer: pytorch 2.0.1; metadata: none; doc: none
inputs:
  target: float32 [1, 3, 256, 256]
  source: float32 [1, 512]
outputs:
  0: float32 [1, 3, 256, 256]      (primary swapped 256px face crop per FaceFusion output[0])
  1: float32 [1, 1024, 2, 2]       (intermediate feature)
  2: float32 [1, 2048, 4, 4]
  3: float32 [1, 1024, 8, 8]
  4: float32 [1, 512, 16, 16]
  5: float32 [1, 256, 32, 32]
  6: float32 [1, 128, 64, 64]
  7: float32 [1, 64, 128, 128]
  8: float32 [1, 64, 256, 256]
nodes: 333; initializers: 215; parameters: 128,561,501
operators:
  Conv 59, LeakyRelu 13, ConvTranspose 7, BatchNormalization 6, Concat 6,
  Resize 8, Reshape 27, InstanceNormalization 8, Gemm 26, Mul 52, Add 47,
  Shape 8, Expand 26, Sigmoid 13, Sub 13, Relu 13, Tanh 1
notable node names: encoder.deconv1..3, generator.AADBlk1..8/add_blocks,
  generator.Resize, generator.up1; Resize mode=linear, align_corners.
```
**[V]** (non-destructive read of private model via read-only container mount; no external downloads during inspection).

### E.2 Interpretation

- Model is a valid PyTorch-exported ONNX generator: 256×256 target crop, 512-dimensional source identity embedding, U-Net/AAD decoder architecture with 8 output feature tensors; `output 0` is the face image tensor `[1,3,256,256]`, outputs `1`–`8` are intermediate feature maps. FaceFusion `forward_swap_face` selects `run(...)[0][0]` (first output) and applies mean/std `[0.5]` normalization on inputs/outputs (metadata). **[V]/[DT]**
- All operators are standard ONNX opset 15 and executed successfully with ONNX Runtime CPU on host (1.19.2) and Android (1.28.0 emulator) — compatibility verified functionally for this path. **[V]**
- **Preprocessing/embedding contract (Phase 5.2 work, not implemented here):** FaceFusion metadata documents target template `arcface_112_v1`, crop size 256×256, BGR→RGB /255, mean/std `[0.5,0.5,0.5]`; `source` is a 512-d identity embedding; FaceFusion's `ghost` path converts its ArcFace w600k embedding via `crossface_ghost.onnx` before inference (CrossFace is OpenRAIL-M), whereas original GHOST used its `arcface/backbone.pth` iresnet100 embedding. Exact expected embedding space, alignment warp, normalization, and blending are **not validated** and are not implemented in Phase 5.1.1. The synthetic input vectors used here verify runtime/operators only, not visual identity swap. **[DT]/[P]**

### E.3 Host reference inference (not Android benchmark)

Ran in local Docker `kirkify.me:latest` using `onnxruntime 1.19.2` CPU EP with deterministic random float32 `target` `[1,3,256,256]` and `source` `[1,512]`:
- Inputs/outputs match Android metadata.
- All 9 outputs finite; output `0` range approx `[-1.0, 1.0]`, mean ~0.254 (host synthetic test); output shapes match §E.1.
- Host inference ≈ 616 ms (container CPU, x86_64 host; **not** a phone/emulator benchmark). **[V] host reference**

---

## F. Android preparation and private model wiring

- Existing local Gradle model injection design used (no code/config change needed to acquire model): local build property `-PkirkifyGhostModelPath=~/models/kirkify/ghost/ghost_1_256.onnx` (resolved) supplied the private file. Gradle computed size/SHA-256 from the private file, generated BuildConfig:
  - `GHOST_MODEL_BUNDLED=true`
  - `GHOST_MODEL_SHA256=4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`
  - `GHOST_MODEL_SIZE=514902950L`
- Generated asset path only under ignored `app/build/generated/privateModelAssets/private-models/ghost_1_256.onnx` (verified SHA matches source); source repo remains weight-free. Debug local APK built with model: `app/build/outputs/apk/debug/app-debug.apk` = 394,600,399 bytes, sha256 `071fae726b82a5c1b89a734ba366d9f6a9580ff125377c27a1de9d2ecb610297` (private local artifact, **not committed**; removed during final cleanup).
- Android runtime `GhostModelPreparation.prepareBundledModel` copied bundled asset into app-private `filesDir/models/ghost_1_256.onnx`, verified size/SHA-256 (1,083–1,256 ms on emulator), and did not use any network/download/service.
- No new permissions/providers introduced; merged debug/release manifest remains existing `INTERNET` + AndroidX receiver permission only; ORT 1.28.0 telemetry-free. Existing Phase 2 HTTP layer/INTERNET unchanged per scope. **[V]**
- Code robustness fix made during real testing: `GhostInferenceOutput.toString`/`GhostInferenceResult.toString` now summarize shape/value count instead of dumping millions of floats; test assertion messages no longer eagerly stringify large FloatArray-bearing results (a real run hit `OutOfMemoryError` in test string interpolation, not in model inference; fixed and rerun clean with 4/4 tests passing). **[V]**

---

## G. Real Android ONNX Runtime results (emulator)

**Environment:** `appium_api36(AVD) - 16` — Google `sdk_gphone64_x86_64`, Android 16/API 36, x86_64 emulator (reports ABIs `x86_64, arm64-v8a`), 4 GB RAM emulator config; airplane mode enabled (`settings get global airplane_mode_on = 1`); ONNX Runtime Android **1.28.0** CPU EP; private model `ghost_1_256.onnx` bundled in local debug APK via local Gradle property. **All values below are emulator-only, not physical-device performance evidence.** **[V] emulator**

**BuildConfig model injection verified:** `GHOST_MODEL_BUNDLED=true`, SHA `4eac2802…b3e924`, size `514902950L`.

**Load/integrity results (from GhostOnnxPoC logcat):**
- Model size = 514,902,950; SHA-256 computed in app = `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924` (matches owner file and BuildConfig).
- Integrity check (copy/extract + SHA) = **1,083 ms** (first clean run) / **1,256 ms** (full-suite run).
- Session creation (`env.createSession` CPU) = **1,503 ms** / **2,008 ms**; total load (integrity + session) = **2,609 ms** / **3,327 ms**.
- Producer `pytorch`, graph `torch_jit`; model metadata no extra custom metadata.
- Real metadata observed in Android:
  - input `source`: FLOAT/FLOAT `[1, 512]`
  - input `target`: FLOAT/FLOAT `[1, 3, 256, 256]`
  - outputs `0` `[1, 3, 256, 256]`, `1` `[1, 1024, 2, 2]`, `2` `[1, 2048, 4, 4]`, `3` `[1, 1024, 8, 8]`, `4` `[1, 512, 16, 16]`, `5` `[1, 256, 32, 32]`, `6` `[1, 128, 64, 64]`, `7` `[1, 64, 128, 128]`, `8` `[1, 64, 256, 256]` — all FLOAT/FLOAT.
- Note input order returned by ORT Java is alphabetical/sorted by our metadata mapper (`source` then `target`); model expects named tensors, not positional order; engine passes names.

**Real inference executed (synthetic finite float32 tensors; no image/face-swap preprocessing, no photos):**
- Inputs: target `[1,3,256,256]` synthetic deterministic finite values `((index % 17) - 8)/100` (196,608 floats); source `[1,512]` same formula.
- First run clean: **415 ms**; repeat runs: **372, 377, 383 ms** → median **377 ms** (emulator).
- Full-suite run: first run **731 ms**; repeats **364, 366, 750 ms** → median **366 ms** (emulator; variability visible).
- Outputs: all 9 outputs finite (`nonFinite=0`); output `0` shape `[1,3,256,256]`, values=196,608, min=-0.4487592, max=0.97478664; outputs `1`–`8` finite with expected shapes (max values e.g. output 4 max ~7.77, output 8 has 4,194,304 values). No NaN/Inf; no crash; session close + post-close `SessionClosed` verified in test.
- **PSS memory on emulator:** 101,997 KB before load → 661,073 KB after load → 948,039 KB after inference (first clean run); full-suite: 127,180 KB → 687,628 KB → 972,984 KB. This is ~0.5 GB model weights plus ORT/runtime/input/output buffers on emulator; **not** a phone RAM viability measurement.
- Emulator runtime init in separate test reported 0–90 ms; ORT version 1.28.0; providers `[CPUExecutionProvider, NnapiExecutionProvider, WebGpuExecutionProvider, XnnpackExecutionProvider]`; engine registers CPU default only.

**Tests executed with model bundled:**
- `./gradlew :app:connectedDebugAndroidTest -PkirkifyGhostModelPath=/home/vaca/models/kirkify/ghost/ghost_1_256.onnx -Pandroid.testInstrumentationRunnerArguments.class=com.ghostalex07.kirkify.GhostOnnxInstrumentedTest` — **4 tests, 0 failures, 0 skipped**.
- Full suite with model: `./gradlew :app:connectedDebugAndroidTest -PkirkifyGhostModelPath=/home/vaca/models/kirkify/ghost/ghost_1_256.onnx` — **9 tests, 0 failures, 0 skipped** (all existing device tests + 4 Ghost PoC tests pass).
- First real-model attempt revealed a test-only `OutOfMemoryError` caused by `$result` string interpolation dumping large output arrays into an assertion message; fixed via concise `toString` in `GhostInferenceOutput`/`GhostInferenceResult` and failure-only error interpolation in test; clean rerun passes. No model-inference failure occurred.

---

## H. Commands and evidence summary

```text
# Private model acquisition / verification (outside repo):
mkdir -p ~/models/kirkify/ghost && chmod 700 ...
curl -fL --retry 3 --retry-delay 2 --proto '=https' \
  -o ~/models/kirkify/ghost/ghost_1_256.onnx.part \
  'https://github.com/facefusion/facefusion-assets/releases/download/models-3.0.0/ghost_1_256.onnx'
mv ...part ...onnx && chmod 600 ...onnx
sha256sum -> 4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924
crc32 -> 53447f7f (matches FaceFusion ghost_1_256.hash)

# ONNX graph + host reference:
docker run --rm -v ~/models/kirkify/ghost:/m:ro ... onnx.load/onnxruntime CPU

# Android real model test (private local build):
./gradlew :app:connectedDebugAndroidTest \
  -PkirkifyGhostModelPath=~/models/kirkify/ghost/ghost_1_256.onnx \
  -Pandroid.testInstrumentationRunnerArguments.class=com.ghostalex07.kirkify.GhostOnnxInstrumentedTest
./gradlew :app:connectedDebugAndroidTest \
  -PkirkifyGhostModelPath=~/models/kirkify/ghost/ghost_1_256.onnx
```
- Both Android runs passed (4/4 and 9/9); emulator airplane mode on; logs captured from `adb logcat -s GhostOnnxPoC:I`. **[V] emulator**
- No model file was committed; final cleanup removed generated private model asset/private debug APK from `app/build/` via `./gradlew clean` and rebuilt weight-free: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease` succeeded (164 JVM tests, 0 failures; lint only the 4 pre-existing/intentional warnings; weight-free debug APK 78,507,854 bytes, release 30,256,065 bytes; `find` confirms no `.onnx`/`.pth`/`ghost_1_256` file in repo). Private persistent copy remains at `~/models/kirkify/ghost/ghost_1_256.onnx`, mode 600. **[V]**

---

## I. Status: PASS (acquisition/verification/PoC) / not Phase 5.2

- **PASS:** private GHOST 1-block ONNX model acquired, persistent outside repo, integrity verified (size + CRC32 + SHA-256); real graph/opset/operator/IO contract inspected; real ORT Android 1.28.0 CPU load/metadata/inference with synthetic tensors on API 36 x86_64 emulator; 4/4 Ghost tests and 9/9 full device tests pass with model; airplane mode; no model in Git/CI; no new network/telemetry; no app UI/HTTP/pipeline changes; no Phase 5.2 implementation.
- **Not done / remains Phase 5.2 (requires explicit authorization):** target face crop acquisition/preprocessing, 5-point alignment, source identity embedding generation/selection (GHOST-compatible ArcFace/CrossFace path), output normalization (mean/std), blending/paste-back, multi-face, 13 effect assets/embeddings, real visual face-swap validation, physical ARM64 phone benchmarks (load/RAM/latency/thermal/battery), full app integration. Emulator x86_64 results are functional proof only, not phone performance claims. Model privacy/licence caveats from Phase 4.2 remain: keep private; do not publish weights/APK; no public/commercial redistribution or public weights sharing. **[P]/[DT]**
