# Phase 5.2.2A — Original GHOST ArcFace Encoder Compatibility Gate

**Date:** 2026-12-15
**Phase:** 5.2.2A — isolated experimental compatibility proof only.
**Scope:** source audit of the original GHOST identity encoder, official encoder acquisition, exact original preprocessing reproduction, real embeddings, real `ghost_1_256.onnx` inference with those embeddings, visual validation, PyTorch reference comparison and optional FaceFusion comparison.

**Explicitly not done:** no Android production pipeline; no YuNet/MediaPipe; no blending implementation; no multi-face or 13-effect integration; no APK/Android code/dependency/manifest change; no HTTP removal; no ONNX Runtime Android change; no original web repository change; no model/embedding/photo upload to Git; no Phase 5.2.2B; **no final 27-effect embeddings generated**.

**Repository state at start:** Android `~/proyectos/kirkify-android` at `573f8fb739e09a0115dfc82985b6572bd3500e3f` (`Design local GHOST face processing pipeline`), clean before this phase's docs. Original web `~/proyectos/kirkify.me-main` at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`, read-only and untouched.

**Generic private paths used in this report:** `~/models/kirkify/ghost/ghost_1_256.onnx`, `~/models/kirkify/arcface/backbone.pth`, `~/models/kirkify/experiments/phase5.2.2a/` (source snapshots, experimental scripts, venv, private images/outputs/embeddings, reference weights). No weights, images, embeddings or personal absolute paths are included in versioned documentation.

**Evidence labels:** **[V] Verified**, **[DT] Third-party documented**, **[E] Estimate/inference**, **[P] Pending**. External sources checked **2026-12-15** unless noted.

---

## A. Executive summary

**Overall result for Phase 5.2.2A compatibility gate: PASS (isolated original encoder → GHOST ONNX compatibility demonstrated).** This is not a PASS for the full blending/Android pipeline, which remains out of scope and unimplemented.

What was verified:

1. Audited the official GHOST repository at commit `44e58aad8600ee83ad4c8213aaa9698ccaf66c1c` and confirmed how the original code instantiates and loads the identity encoder: `arcface_model.iresnet.iresnet100(fp16=False)` + `arcface/backbone.pth`, run in `eval()` mode, with exact source preprocessing in `inference.py` / `utils/inference/image_processing.py` / `utils/inference/core.py`.
2. **Critical source-audit correction:** GHOST's `requirements.txt` pins `insightface==0.2.1`. In that exact version, `face_align.estimate_norm(..., image_size=224, mode='None')` does **not** use the current-master single `arcface_dst * 2` template. It evaluates five pose templates (`src1..src5`, scaled to 224) and chooses the lowest total landmark reprojection error. All test faces selected pose index `2` (frontal `src3`), whose normalized coordinates match FaceFusion's `arcface_112_v1` template. This corrects the Phase 5.2.1 design assumption based on current InsightFace master code; the exact 0.2.1 source was copied from the official PyPI tarball and used unmodified for this experiment.
3. Downloaded the official GHOST release asset `arcface/backbone.pth` directly from GitHub (no login/manual acceptance; no mirror): **261,223,796 B**, SHA-256 **`a566a62357f0c55b679d9ff2f022a294486568be0c00665d39029d0e46a8109b`**. Stored privately at `~/models/kirkify/arcface/backbone.pth` (mode 600). Strictly loaded into release `iresnet.py` `iresnet100`: **925/925 keys matched**, 0 missing, 0 unexpected, 0 shape mismatch, **65,156,160 parameters**, no non-finite parameters.
4. Created an isolated venv; host had no NVIDIA GPU (`nvidia-smi` absent, no NVIDIA PCI device, `torch.cuda.is_available() == False`), so CPU fallback was used. Recorded versions: Linux Mint 22.3, Python 3.12.3, PyTorch 2.15.0+cpu, ONNX Runtime 1.32.0 CPU, OpenCV 5.1.0, NumPy 2.5.5, SciPy 1.18.1, scikit-image 0.26.0, Pillow 13.0.0, insightface 2.2 (only as installed package; original 0.2.1 `face_align.py`/`scrfd.py` copied from the official PyPI tarball and executed directly).
5. Used only verified **public-domain NASA portraits from Wikimedia Commons** (file-page metadata checked through the Wikimedia API; all `LicenseShortName=Public domain`, `UsageTerms=Public domain`, artist/credit NASA). Images remain private in `~/models/kirkify/experiments/phase5.2.2a/images/` and are **not** included in the report/repo. No unverified web portraits or the 27 effect portraits were used.
6. Generated real 512-d float32 embeddings with the original GHOST ArcFace path for all usable test images: all finite; raw L2 norms **19.308–21.866**; repeated runs max absolute difference **0.0**. Same-identity pair Mae Jemison `jemison_a` vs `jemison_b` cosine **0.8012**; different identities near zero/cross-identity range **-0.0777..0.1512**. No L2 normalization was applied before generator input (original code does not normalize `netArc` output in `inference.py`/`core.py`).
7. Prepared target crops with the actual original GHOST preprocessing/alignment and ran real `ghost_1_256.onnx` (ORT 1.32.0 CPU host Python) across **9 source→target combinations**: all **9 output tensors finite**, shapes exactly matching the model contract, primary output range **[-1.0, 0.9859]**; primary output–source identity cosine **0.8938–0.9354** vs output–target cosine **0.0219–0.1753** (same-identity control both 0.7934/0.9354). All 9 model outputs checked for finite values and shapes.
8. **Visual validation performed** on private montages/contact sheets: all 9 raw primary outputs show recognizable faces preserving the source identity and retaining target expression/orientation; no global color/channel anomaly. Limitations: raw 256×256 generator crops only (no mask/blending/paste-back), some hair/edge/skin smoothing/uncanny artifacts; subjective inspection, no formal human study.
9. **PyTorch reference comparison passed:** loaded official `G_unet_1block.pth` (official `sber-swap-v2.0` release, 513,995,014 B, SHA-256 `01dbe8d18edd1c947e9db3f5ca13910a9eb64b3c369013af7b216650f3fe6d96`) into unmodified GHOST `AEI_Net('unet', num_blocks=1, c_id=512)`, strict 223/223 state keys. On identical target/source inputs (PyTorch CPU float32 vs ONNX Runtime CPU float32), primary output max absolute error **3.34e-6..1.80e-5**, MAE **3.27e-7..4.90e-7**, relative L2 **8.57e-7..1.65e-6**, cosine **~0.999999999999**; ONNX outputs 1–8 match PyTorch attribute tensors with max abs error **1.37e-6..1.26e-5**. This confirms the ONNX export matches the original PyTorch model/weights and the original embedding route.
10. **FaceFusion comparison performed** only with verified official assets (CRC32 matches published `.hash`): FaceFusion ArcFace w600k `arcface_w600k_r50.onnx` 174,388,474 B, CRC32 `1f5fefb8` = published hash; CrossFace `crossface_ghost.onnx` 22,083,800 B, CRC32 `6cabb296` = published hash. Raw w600k embedding is not interchangeable with the original GHOST embedding (cosine to original -0.028..0.071); feeding raw w600k directly to `ghost_1_256.onnx` produces finite but semantically wrong outputs (output–source identity cosine -0.087..0.083; visually fails identity). CrossFace-converted embeddings are close to original space (cosine 0.866–0.947) and produce usable outputs (output–source cosine 0.816–0.906; visually preserves identity), but the **original GHOST ArcFace encoder remains the primary recommended path** because it matches the original code and avoids two extra private models with additional licence restrictions.
11. **Gate decision: PASS for original encoder compatibility.** Risks/limitations: CPU float32 experiment (no RTX 4060 Ti/CUDA; original code used GPU fp16), modern dependency versions vs 2021 requirements (exact original 0.2.1 face_align/SCRFD used), limited public-domain frontal test sets, raw crop visual only (no blend/paste-back), FaceFusion comparison used controlled SCRFD landmarks rather than full FaceFusion app, and legacy licence/dataset uncertainties remain. **STOP after this report; no Android/Phase 5.2.2B work without explicit authorization.**

---

## B. Repository initial state

| Item | Verified state |
|---|---|
| Android repo | `~/proyectos/kirkify-android`, `main`, HEAD `573f8fb739e09a0115dfc82985b6572bd3500e3f`; clean before Phase 5.2.2A docs. **[V]** |
| Original web repo | `~/proyectos/kirkify.me-main`, HEAD `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`, clean and read-only; no changes. **[V]** |
| Prior design | `docs/PHASE5.2.1-FACE-PIPELINE-DESIGN.md`: overall PARTIAL; identity-encoder compatibility undemonstrated; recommended original GHOST ArcFace offline precompute with compatibility gate. **[V]** |
| Existing private generator model | `~/models/kirkify/ghost/ghost_1_256.onnx`, 514,902,950 B, SHA-256 `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`, mode 600; unchanged in this phase. **[V]** |
| Android constraints | No changes to app code, Gradle, manifest, APK, ORT version, HTTP layer, tests or dependencies. **[V]** |

---

## C. Encoder source

### C.1 Official GHOST source audit (before downloading encoder)

Official repository: `https://github.com/ai-forever/ghost` (main commit `44e58aad8600ee83ad4c8213aaa9698ccaf66c1c`, 2025-02-25). Source snapshot fetched read-only into `~/models/kirkify/experiments/phase5.2.2a/src/ghost/src/` (no weights/images fetched with source):

- `inference.py`:
  - `from arcface_model.iresnet import iresnet100`;
  - `netArc = iresnet100(fp16=False); netArc.load_state_dict(torch.load('arcface_model/backbone.pth')); netArc.cuda(); netArc.eval()`;
  - source loop: `img = cv2.imread(source_path); img = crop_face(img, app, args.crop_size)[0]; source.append(img[:, :, ::-1])`;
  - `args.crop_size` default **224** (“Don't change this”); `args.backbone` unet, `--num_blocks` default 2, 1-block load option; `data_pix` source passed to `model_inference`.
- `utils/inference/image_processing.py`:
  - `crop_face(image_full, app, crop_size)`: `kps = app.get(image_full, crop_size)`, `M, _ = face_align.estimate_norm(kps[0], crop_size, mode='None')`, `cv2.warpAffine(image_full, M, (crop_size, crop_size), borderValue=0.0)`;
  - `normalize_and_torch(image)`: float32; if `image.max() > 1.` divide by 255; permute `(2,0,1)` and unsqueeze; `(image - 0.5)/0.5`.
- `utils/inference/core.py`:
  - `source_embeds.append(netArc(F.interpolate(source_curr, scale_factor=0.5, mode='bilinear', align_corners=True)))`;
  - no `F.normalize` on source embedding before `G(Xt, embed)`;
  - target path: `transform_target_to_torch` does BGR→RGB `[:, :, :, [2,1,0]]/255.`, `(x-0.5)/0.5`, permute NCHW; `resize_frames` uses `cv2.resize(crop_fr, (256,256))`; `faceshifter_batch` calls `G(target, source_emb)` and converts output `(Y*0.5+0.5)*255`, RGB→BGR, uint8.
- `utils/inference/video_processing.py`: target crop loop uses same `face_align.estimate_norm(..., mode='None')` and `warpAffine`; source target similarity selection uses `F.normalize` only for matching (not generator input).
- `insightface_func/face_detect_crop_multi.py`: loads ONNX models under `insightface_func/models/antelope` through `insightface.model_zoo.model_zoo.get_model`; `prepare(ctx_id, det_thresh=0.6, det_size=(640,640))`; `get` calls detector `detect(img, threshold=det_thresh, max_num=0, metric='default')` and returns list of 5-point `kps`; `crop_face` uses `kps[0]`.
- `network/AEI_Net.py` / `network/AADLayer.py`: generator `AEI_Net(backbone, num_blocks, c_id=512)`, `MLAttrEncoder` + `AADGenerator`, `forward(self, Xt, z_id) -> Y, attr`; `attr` is 8 feature tensors with shapes `[1,1024,2,2]`, `[1,2048,4,4]`, `[1,1024,8,8]`, `[1,512,16,16]`, `[1,256,32,32]`, `[1,128,64,64]`, `[1,64,128,128]`, `[1,64,256,256]`.
- `requirements.txt`: `insightface==0.2.1` (explicit pin), `torch==1.6.0+cu101`, `opencv-python`, `onnxruntime-gpu==1.4.0`, `scikit-image`, etc.
- `download_models.sh`:
  - `wget -P ./arcface_model https://github.com/sberbank-ai/sber-swap/releases/download/arcface/backbone.pth`
  - `wget -P ./arcface_model https://github.com/sberbank-ai/sber-swap/releases/download/arcface/iresnet.py`
  - `wget -P ./insightface_func/models/antelope https://github.com/sberbank-ai/sber-swap/releases/download/antelope/scrfd_10g_bnkps.onnx` (plus `glintr100.onnx`, generator weights; `sberbank-ai/sber-swap` URLs redirect to `ai-forever/ghost` release assets).
- `train.py` / `utils/training/Dataset.py`: training source embedding uses `F.interpolate(Xs_orig, [112,112], mode='bilinear', align_corners=False)` (note inference uses `scale_factor=0.5, align_corners=True`), `embed = netArc(...)`, `G(Xt, embed)`; training applies `ColorJitter` and `Resize((224,224))` / `(256,256)` augmentations, not used at inference.

**Key alignment correction discovered during this audit:** `insightface==0.2.1` (official PyPI tarball downloaded for inspection; SHA-256 `06ca7d174816ce517bcdad5e723125f1e8b5b89f1711e1608c5bc2bcd97d398e`) `face_align.estimate_norm` source:
```python
if mode == 'arcface':
    assert image_size == 112
    src = arcface_src
else:
    src = src_map[image_size]   # five pose templates
for i in range(src.shape[0]):
    tform.estimate(lmk, src[i]); ...
    error = sum Euclidean landmark error
choose lowest error -> M, min_index
```
`src_map[224] = src * 2`, where 112 templates are:
```text
src1: [51.642,50.115] [57.617,49.990] [35.740,69.007] [51.157,89.050] [57.025,89.702]
src2: [45.031,50.118] [65.568,50.872] [39.677,68.111] [45.177,86.190] [64.246,86.758]
src3: [39.730,51.138] [72.270,51.138] [56.000,68.493] [42.463,87.010] [69.537,87.010]  # frontal
src4: [46.845,50.872] [67.382,50.118] [72.737,68.111] [48.167,86.758] [67.236,86.190]
src5: [54.796,49.990] [60.771,50.115] [76.673,69.007] [55.388,89.702] [61.257,89.050]
```
`src3` normalized ×112 equals FaceFusion's `arcface_112_v1` template; all test images chose `min_index=2` (frontal). The earlier Phase 5.2.1 assumption (`arcface_dst * 2` from current InsightFace master) is **not** what original GHOST 0.2.1 executes with `mode='None'`; this report supersedes that detail.

Source file SHA-256 snapshot recorded privately (`logs/ghost_source_hashes.txt`): `inference.py` `0b946bcc…`, `train.py` `a440eb5b…`, `network/AEI_Net.py` `5e37fff0…`, `utils/inference/core.py` `13b7d6fb…`, `image_processing.py` `ea3fa2d4…`, `video_processing.py` `ea6bbb2f…`, `face_detect_crop_multi.py` `f99b1325…`, `network/AADLayer.py` `aa22a93d…`, `network/resnet.py` `bd898fbe…`.

### C.2 Encoder acquisition

| Field | Value |
|---|---|
| Asset | `arcface/backbone.pth` |
| Official URL | `https://github.com/ai-forever/ghost/releases/download/arcface/backbone.pth` (same asset as `download_models.sh`'s `sberbank-ai/sber-swap` redirect) |
| Release | `https://github.com/ai-forever/ghost/releases/tag/arcface` (“InsightFace arcface model”, published 2021-12-14T14:07:09Z) |
| HTTP | 302 → 200; `content-length: 261223796`; `last-modified: Tue, 14 Dec 2021 14:05:50 GMT` |
| Size | **261,223,796 bytes** |
| SHA-256 computed locally | **`a566a62357f0c55b679d9ff2f022a294486568be0c00665d39029d0e46a8109b`** |
| Stored path | `~/models/kirkify/arcface/backbone.pth` (dir 700, file 600; outside repo) |
| Login/manual acceptance | None required; direct public GitHub release asset. No mirror. |
| Companion code | `arcface/iresnet.py`, 7,336 B, SHA-256 `990006bfcd6583bdc9775045dfe02cbb10904018c0c34825f05d9cdd834fd388`; stored privately `~/models/kirkify/experiments/phase5.2.2a/src/arcface/iresnet.py`; identical to GHOST release asset. |
| Local retrieval date | 2026-12-15 |

Also downloaded private reference assets for the PyTorch and detector checks:
- `G_unet_1block.pth` from `https://github.com/ai-forever/ghost/releases/download/sber-swap-v2.0/G_unet_1block.pth`: HTTP 200, **513,995,014 B**, last-modified 2022-01-12, SHA-256 `01dbe8d18edd1c947e9db3f5ca13910a9eb64b3c369013af7b216650f3fe6d96`, stored `~/models/kirkify/experiments/phase5.2.2a/models/G_unet_1block.pth` mode 600.
- `scrfd_10g_bnkps.onnx` from `https://github.com/ai-forever/ghost/releases/download/antelope/scrfd_10g_bnkps.onnx`: HTTP 200, **16,923,827 B**, last-modified 2021-12-14, SHA-256 `5838f7fe053675b1c7a08b633df49e7af5495cee0493c7dcf6697200b85b5b91`, stored privately under experiment `src/ghost/src/insightface_func/models/antelope/` (needed solely for original GHOST preprocessing/alignment, not for encoder).

---

## D. Licence / provenance

**Not legal advice. No rightsholder or lawyer contacted. Intended use is private personal experiment on the owner's own machine/devices only; no publication/redistribution/resale.**

- **GHOST source code:** official repo root `LICENSE` is Apache License 2.0; source fetched from official repo commit `44e58aad…`. Code licence does **not** automatically grant checkpoint/dataset rights. **[DT]/[V]**
- **`arcface/backbone.pth` weight:** release tag `arcface` body says only “InsightFace arcface model”; no separate model card/licence file in the release. InsightFace model policy documented in Phase 4.1/4.2 states models/training data are non-commercial research only and directs licensing contact; GHOST issue #25 (“which dataset is used to train the arcface model?”) has no answer; GHOST issue #88 maintainer stated model license Apache 2.0 for the generator, but the later question about ArcFace model permission and the NVIDIA CC BY-NC-SA question are unanswered on the fetched issue (including a 2026-10-24 request for clarification). **Do not claim Apache-2.0 covers this checkpoint.** **[DT]/[P]**
- **`iresnet.py` code:** released as a GHOST release asset; code is an InsightFace-style IResNet implementation; treat code/weights separately; no separate licence file in the asset. GHOST repo Apache-2.0 notice retained as provenance, but no weight permission claim is inferred. **[DT]/[V]**
- **Training data / inherited restrictions:** ArcFace training data is not documented in the release; InsightFace policy applies; GHOST generator inherited dataset caveats (VGGFace2, CelebA-HQ, optional WFLW, NVIDIA CC BY-NC-SA files) remain from Phase 4.1/4.2 and are not waived by the generator maintainer statement. **[DT]/[P]**
- **Original `G_unet_1block.pth` / SCRFD scratch reference:** official GHOST release assets; same private-use and InsightFace/non-commercial caveats apply; downloaded only for isolated experimental comparison, never committed. **[DT]/[P]**
- **FaceFusion comparison assets (optional):**
  - `arcface_w600k_r50.onnx`, official FaceFusion assets release `models-3.0.0`, 174,388,474 B, CRC32 `1f5fefb8` matches published `.hash`, SHA-256 `f1f79dc3b0b79a69f94799af1fffebff09fbd78fd96a275fd8f0cbbea23270d1`; FaceFusion metadata/vendor InsightFace, license **Non-Commercial**. **[V metadata]/[DT]**
  - `crossface_ghost.onnx`, official FaceFusion assets release `models-3.4.0`, 22,083,800 B, CRC32 `6cabb296` matches published `.hash`, SHA-256 `9ec5862d9ff1f723a7380ea89baf87cddec9c56670d4db766702657939284957`; FaceFusion docs list CrossFace vendor FaceFusion, license **OpenRAIL-M**. **[V metadata]/[DT]**
  - Both stored privately under `~/models/kirkify/experiments/phase5.2.2a/models/facefusion/` mode 600; comparison only; not used by Android, not silently substituted for original encoder.
- **Test images:** all downloaded test images are Wikimedia Commons files with API-verified **Public domain** license/usage terms and NASA author/credit; provenance table in §I. No images are included in the repo or report. **[V]/[DT]**
- **Conclusion:** private personal experimental research may proceed only under acceptance of unresolved ArcFace/dataset/InsightFace terms and private-only handling; no public/commercial/redistribution permission is asserted; if strict written clearance is required, this gate should be treated as **blocked on legal permission** rather than approval.

---

## E. Architecture / checkpoint

- File: PyTorch `collections.OrderedDict` state_dict (925 keys), loaded CPU with `torch.load(..., map_location='cpu', weights_only=True)`. Top-level keys begin `conv1.weight`, `bn1.weight`, `bn1.bias`, `bn1.running_mean`, `bn1.running_var`, `bn1.num_batches_tracked`, `prelu.weight`; ends `bn2.*`, `fc.weight`, `fc.bias`, `features.weight`, `features.bias`, `features.running_mean`, `features.running_var`, `features.num_batches_tracked`. **[V]**
- Model class: unmodified `iresnet.py` from official GHOST release; `iresnet100(fp16=False)`:
  - `IResNet` with `IBasicBlock` residual blocks, layers `[3, 13, 30, 3]` (4 stages);
  - stem `conv1` 3→64 3×3 stride 1 pad 1, `bn1`, `PReLU`; stages 64/128/256/512 channels; `bn2`; flatten; `fc` Linear `512*7*7 = 25088 → 512`; `features` `BatchNorm1d(512)`; no explicit L2 normalization in `forward`.
  - Parameters: **65,156,160** (all finite); `strict=True` load result: all 925 keys matched, no missing/unexpected/shape mismatch. **[V]**
- Runtime mode: `.eval()`; input expected `[N,3,112,112]` float32 (or half on original GPU; this experiment used CPU float32); output `[N,512]` raw `features` BatchNorm output. **[V]**
- Implementation detail: `iresnet.py` forward uses `torch.cuda.amp.autocast(self.fp16)` with `fp16=False`; on CPU PyTorch 2.15 emitted a deprecation warning but executed correctly; no code modification to `iresnet.py`. **[V]**
- Reference generator architecture: strict-loaded `AEI_Net('unet', num_blocks=1, c_id=512)` from official GHOST code, 223 state keys, **128,469,133 parameters**; ONNX model has 128,561,501 initializer parameters (includes buffers/constants; graph nodes/weights correspond and outputs match PyTorch within ~1e-5). **[V]/[E]**

---

## F. Original preprocessing

### F.1 Detection and alignment (original GHOST path)

Implemented using exact official InsightFace 0.2.1 source from PyPI tarball (`face_align.py` SHA-256 `53c3b3c5…`; `scrfd.py` SHA-256 `48752577…`; tarball SHA-256 `06ca7d17…`) and original `scrfd_10g_bnkps.onnx`:

1. Original GHOST `Face_detect_crop` equivalent: load `scrfd_10g_bnkps.onnx` via original 0.2.1 `SCRFD`, `prepare(ctx_id=-1, input_size=(640,640))`, detection threshold **0.6**, `max_num=0`, `metric='default'`; SCRFD uses `cv2.dnn.blobFromImage(img, 1.0/128, input_size, (127.5,127.5,127.5), swapRB=True)` and 5 keypoints per face.
2. `crop_face` exact logic from GHOST `image_processing.py`/`face_detect_crop_multi.py`: `kps = detector.get(img)`; take `kps[0]`; `M, pose_index = face_align.estimate_norm(kps[0], 224, mode='None')` from original 0.2.1 implementation (5 pose templates `src_map[224]`, similarity fit, minimum total Euclidean landmark error); `align_img = cv2.warpAffine(img, M, (224,224), borderValue=0.0)` (OpenCV default bilinear, border value 0). **[V]**
3. Test result: every used test image had 1 detected face; all selected **pose index 2** (frontal `src3`). (Aldrin Gemini XII grayscale image had no detected face and was excluded, not force-aligned.) **[V]**
4. Impact of corrected 0.2.1 source: for frontal pose, `src3` scaled to 224 has same normalized reference geometry as FaceFusion `arcface_112_v1` scaled to 256; differences vs FaceFusion direct 256 crop are border handling/interpolation/resolution (original 224→256 bilinear vs FaceFusion 256 direct `BORDER_REPLICATE`/`INTER_AREA`), not frontal template geometry. Side-profile template selection (`src1/src2/src4/src5`) was not exercised by the available frontal public-domain images and remains to be validated with authorized profile test images. **[V]/[P]**

### F.2 Source embedding preprocessing (exact original code)

`inference.py` source path:
1. `cv2.imread(source_path)` → BGR uint8.
2. `crop_face(img, app, crop_size=224)[0]` as above → 224×224 BGR aligned crop.
3. `source.append(img[:, :, ::-1])` → **RGB uint8** 224×224.
4. `normalize_and_torch` (device changed from `.cuda()` to CPU only for this experiment):
   - `torch.tensor(image.copy(), dtype=torch.float32)`;
   - if `image.max() > 1.`: `image = image/255.`;
   - `image.permute(2,0,1).unsqueeze(0)`;
   - `(image - 0.5)/0.5` → NCHW `[1,3,224,224]` RGB [-1,1].
5. `core.py`: `F.interpolate(source_curr, scale_factor=0.5, mode='bilinear', align_corners=True)` → `[1,3,112,112]`.
6. `netArc` (`iresnet100`, eval, CPU float32, no half cast) → output `[1,512]` raw feature vector. **No L2 normalization before passing to generator.** **[V]**

### F.3 Target preprocessing (exact original code)

`inference.py`/`video_processing.py`/`core.py` target path:
1. Same detector/alignment on target image → 224×224 BGR crop (`crop_face` output; no RGB conversion at this stage).
2. `resize_frames(crop_frames, new_size=(256,256))`: `cv2.resize(crop_fr, (256,256))` default `INTER_LINEAR` → 256×256 BGR uint8.
3. `transform_target_to_torch` (device changed to CPU only): `target[:, :, :, [2,1,0]] / 255.` (BGR→**RGB**), `(x - 0.5)/0.5`, `permute(0,3,1,2)` → `[1,3,256,256]` float32 RGB [-1,1]. Original GPU code casts `half=True`; ONNX model and host PyTorch reference are float32. **[V]**

### F.4 Original-model precision note

Original `inference.py` casts `G = G.half()` and `source_embed = source_embed.half()` on CUDA. This host experiment has no CUDA GPU; PyTorch reference was run float32 CPU, and ONNX runtime CPU is float32. The comparison is therefore a float32 PyTorch-reference vs float32 ONNX check; it validates weights/graph/route, not exact GPU fp16 numerical equivalence. **[V]/[P]**

---

## G. Normalization

- **Source embedding:** no L2 normalization in original GHOST `inference.py`/`core.py` before `G`; raw `features` output norms are ~19–22 (not unit norm). Do not normalize or alter distribution to force results; `F.normalize` appears only for target-similarity matching in video processing (not generator source path). This experiment passed raw vectors. **[V]**
- **Target image:** RGB `(x/255 - 0.5)/0.5 = x/127.5 - 1` in `[1,3,256,256]` NCHW. **[V]**
- **Output:** model output 0 RGB normalized `[-1,1]`; original `faceshifter_batch` computes `(Y*0.5 + 0.5)*255`, converts RGB→BGR, casts uint8; FaceFusion GHOST does `Y*std + mean` (`*0.5+0.5`), clip [0,1], RGB→BGR ×255. Experiment used this direct conversion for PNG inspection; no arbitrary contrast/color modifications. **[V]**
- **Embedding repeated-run determinism:** CPU eval mode repeated embedding computation max absolute difference **0.0** for every image; no nondeterministic/dropout/BN training behavior. **[V]**

---

## H. Experimental implementation

All experimental files remain private outside the Android repo under `~/models/kirkify/experiments/phase5.2.2a/`:

```text
~/models/kirkify/arcface/backbone.pth                     # original encoder weight (mode 600)
~/models/kirkify/experiments/phase5.2.2a/
  src/ghost/src/                                          # official GHOST source files snapshot (commit 44e58aad...)
  src/arcface/iresnet.py                                  # official GHOST release code
  src/insightface_0.2.1/{face_align.py,scrfd.py}          # official PyPI insightface 0.2.1 source
  src/ghost/src/insightface_func/models/antelope/scrfd_10g_bnkps.onnx
  models/G_unet_1block.pth                                # original PyTorch reference generator (private)
  models/facefusion/{arcface_w600k_r50,crossface_ghost}.onnx # optional comparison assets (private)
  venv/                                                   # isolated Python environment
  scripts/{common.py,compute_embeddings.py,run_ghost_tests.py,run_pytorch_reference.py,run_facefusion_comparison.py,compare_all_outputs.py}
  images/                                                 # authorized public-domain test images (private, not committed)
  embeddings/                                             # private .f32 embeddings/crops (not committed)
  outputs/                                                # private PNG outputs/montages/contact sheets (not committed)
  logs/                                                   # hashes/version/provenance/results JSON logs (private)
```

**Host environment verified:**

```text
Linux Mint 22.3 (kernel 6.8.0-155-generic, x86_64)
CPU: AMD Ryzen 5 PRO 5675U with Radeon Graphics, 12 threads; RAM 30 GiB
GPU: nvidia-smi not present; lspci shows no NVIDIA device; torch.cuda.is_available() == False
Python 3.12.3
PyTorch 2.15.0+cpu (torch.version.cuda=None)
ONNX Runtime 1.32.0 (CPUExecutionProvider; host experiment only; Android 1.28.0 untouched)
OpenCV 5.1.0, NumPy 2.5.5, SciPy 1.18.1, scikit-image 0.26.0, Pillow 13.0.0, onnx 1.23.2
insightface package 2.2 installed, but original GHOST path executes copied official 0.2.1 face_align.py/scrfd.py
```

**Isolation commands (summarized):**

```bash
python3 -m venv ~/models/kirkify/experiments/phase5.2.2a/venv
~/models/kirkify/experiments/phase5.2.2a/venv/bin/python -m pip install \
  --index-url https://download.pytorch.org/whl/cpu torch
~/models/kirkify/experiments/phase5.2.2a/venv/bin/python -m pip install \
  numpy opencv-python-headless scikit-image scipy pillow onnxruntime insightface onnx
# original GHOST source snapshot fetched via raw.githubusercontent.com at commit 44e58aad...
# original assets downloaded with curl from official github.com/ai-forever/ghost releases
# official insightface==0.2.1 source downloaded via pip download --no-deps --no-binary=:all:
```

**Device-only adaptation in experimental script:** original `inference.py`/`image_processing.py` call `.cuda()`; no CUDA existed, so `common.py` uses CPU tensors and preserves all other Python operations/order algebraically exactly (`float32`, same normalization, same interpolation arguments, same no-L2 route). `iresnet.py` and GHOST `network/AEI_Net.py` are used unmodified from official files. `Face_detect_crop` wrapper was mirrored minimally around original 0.2.1 `SCRFD.detect(..., threshold=0.6, max_num=0, metric='default')` + `kps[0]` + exact `face_align.estimate_norm`/`crop_face` lines; no approximate ArcFace implementation was substituted. **[V]**

**Reproduction script order used:**

```text
1. common.py                # loads original 0.2.1 face_align/SCRFD, original iresnet/generator
2. compute_embeddings.py    # detect/align every image, exact source embedding, stats, raw .f32
3. run_ghost_tests.py       # target preprocessing, real GHOST ONNX all 9 outputs, 9 combinations
4. run_pytorch_reference.py # original AEI_Net + G_unet_1block.pth vs ONNX, embedding consistency
5. compare_all_outputs.py   # ONNX outputs 0..8 vs PyTorch Y/attr 0..7
6. run_facefusion_comparison.py # optional controlled FaceFusion raw + CrossFace comparison
```

---

## I. Test images / provenance (no images included)

All images were downloaded as small Wikimedia Commons thumbnails into private `~/models/kirkify/experiments/phase5.2.2a/images/` (mode 600); no images were committed or included in this report. Provenance was verified using `https://commons.wikimedia.org/w/api.php?action=query&prop=imageinfo&iiprop=url|extmetadata&iiurlwidth=512&titles=...` on 2026-12-15; every file reported `LicenseShortName=Public domain`, `UsageTerms=Public domain`, `Artist=NASA` (or NASA credit). Metadata snapshot stored privately `logs/test_image_provenance.json`.

| Local private name | Wikimedia file title | Licence / author | Description URL | Downloaded bytes / SHA-256 (private) | Use |
|---|---|---|---|---|---|
| `jemison_a.jpg` | `File:Mae Jemison.jpg` | Public domain / NASA | `https://commons.wikimedia.org/wiki/File:Mae_Carol_Jemison.jpg` | 212,256 / `557d4e97…` | source identity 1; target control |
| `jemison_b.jpg` | `File:Mae Jemison - Official portrait of 1987 astronaut candidate.jpg` | Public domain / NASA | `https://commons.wikimedia.org/wiki/File:Mae_Jemison_-_Official_portrait_of_1987_astronaut_candidate.jpg` | 186,717 / `620342c6…` | same identity 1 second image; target control |
| `jemison_c.jpg` | `File:Mae Carol Jemison.jpg` | Public domain / NASA | `https://commons.wikimedia.org/wiki/File:Mae_Carol_Jemison.jpg` | 212,256 / `557d4e97…` | duplicate of `jemison_a` (identical SHA); not separately used |
| `aldrin_a.jpg` | `File:Buzz Aldrin.jpg` | Public domain / NASA | `https://commons.wikimedia.org/wiki/File:Buzz_Aldrin.jpg` | 246,888 / `d832d747…` | source identity 2 |
| `aldrin_b.jpg` | `File:Aldrin Gemini XII 3.jpg` | Public domain / NASA | `https://commons.wikimedia.org/wiki/File:Aldrin_Gemini_XII_3.jpg` | 170,125 / `1b428021…` | excluded: SCRFD detected no face |
| `hadfield_a.jpg` | `File:Chris Hadfield.jpg` | Public domain / NASA | `https://commons.wikimedia.org/wiki/File:Chris_Hadfield.jpg` | 205,357 / `b146202a…` | source identity 3 |
| `williams_target.jpg` | `File:Sunita Williams.jpg` | Public domain / NASA | `https://commons.wikimedia.org/wiki/File:Sunita_Williams.jpg` | 238,875 / `1a07472a…` | target A |
| `glenn_target.jpg` | `File:John Glenn.jpg` | Public domain / NASA | `https://commons.wikimedia.org/wiki/File:John_Glenn.jpg` | 230,035 / `fec57514…` | target B |
| `whitson_target.jpg` | `File:Peggy Whitson.jpg` | Public domain / NASA | `https://commons.wikimedia.org/wiki/File:Peggy_Whitson.jpg` | 234,295 / `5405e342…` | target C |

No `Downloads/` private user images, no 27 effect portraits, no other third-party photos used. Verified licence metadata is public-domain NASA works via Wikimedia; no model releases/personality rights claims are inferred for any future public use (private experiment only).

---

## J. Embeddings / statistics

Saved privately as raw little-endian float32 512 values (`embeddings/<name>.f32`, 2,048 bytes each), plus `logs/embedding_stats.json`. Dimensions: `[1,512]`, dtype float32, all finite; raw L2 norms not normalized. Determinism repeat max absolute difference **0.0** for all.

| Image | Pose index (0.2.1) | Norm L2 | Min | Max | Mean | Std |
|---|---:|---:|---:|---:|---:|---:|
| `jemison_a` | 2 (frontal) | 21.8669 | -2.4777 | 2.4932 | 0.03142 | 0.9659 |
| `jemison_b` | 2 (frontal) | 19.3084 | -2.4631 | 2.5376 | 0.00710 | 0.8533 |
| `jemison_c` | 2 (frontal) | 21.8669 | -2.4777 | 2.4932 | 0.03142 | 0.9659 |
| `aldrin_a` | 2 (frontal) | 20.2040 | -2.5579 | 2.5598 | 0.00362 | 0.8929 |
| `hadfield_a` | 2 (frontal) | 19.7359 | -2.6778 | 2.2631 | 0.00041 | 0.8722 |
| `williams_target` | 2 (frontal) | 20.3720 | -2.6053 | 2.4241 | -0.11258 | 0.8933 |
| `glenn_target` | 2 (frontal) | 21.7254 | -2.7306 | 2.9437 | 0.03664 | 0.9594 |
| `whitson_target` | 2 (frontal) | 20.3414 | -2.3253 | 2.6785 | -0.02275 | 0.8987 |

Cosine similarity checks: same identity `jemison_a`–`jemison_b` = **0.8012**; duplicate `jemison_a`–`jemison_c` = 1.0; different identities all near zero/orthogonal in this small set (range **-0.0777..0.1512**, e.g., `aldrin_a`–`jemison_a` -0.0641, `hadfield_a`–`jemison_a` 0.0019, `glenn_target`–`jemison_b` 0.0431, `aldrin_a`–`williams_target` 0.1512). This is consistent with a functioning ArcFace encoder; small sample not a biometric benchmark.

---

## K. GHOST tests

Host Python ORT 1.32.0 CPU (CPUExecutionProvider), model unchanged `~/models/kirkify/ghost/ghost_1_256.onnx` (size 514,902,950; SHA-256 `4eac2802…b3e924`). Inputs for each test are real embeddings from §J and real target preprocessing from §F.3; 9 source→target combinations covering same identity variants, different identities, three target images and one same-identity control. All 9 outputs (0..8) were returned and checked for NaN/Inf, shape, dtype and range.

Model contract observed:
```text
inputs: target float32 [1,3,256,256], source float32 [1,512]
outputs: 0 float32 [1,3,256,256]
         1 [1,1024,2,2]   2 [1,2048,4,4]   3 [1,1024,8,8]
         4 [1,512,16,16]  5 [1,256,32,32]  6 [1,128,64,64]
         7 [1,64,128,128] 8 [1,64,256,256]
```

| Test (`source -> target`) | All outputs finite | Output 0 min..max | Output 0 mean ± std | Cosine output emb ↔ source emb | Cosine output emb ↔ target emb |
|---|---|---:|---:|---:|---:|
| `jemison_a -> williams_target` | true | -0.9992..0.9679 | -0.2983 ± 0.4897 | **0.9221** | 0.0434 |
| `jemison_b -> williams_target` | true | -0.9990..0.9859 | -0.2985 ± 0.4914 | **0.8959** | 0.0693 |
| `jemison_a -> glenn_target` | true | -0.8732..0.9091 | 0.0942 ± 0.3386 | **0.9203** | 0.0219 |
| `jemison_b -> whitson_target` | true | -1.0000..0.9688 | -0.1954 ± 0.5082 | **0.9042** | 0.1375 |
| `aldrin_a -> williams_target` | true | -0.9999..0.9109 | -0.2992 ± 0.4406 | **0.8998** | 0.1708 |
| `aldrin_a -> glenn_target` | true | -0.9280..0.9385 | 0.1043 ± 0.3283 | **0.8938** | 0.1753 |
| `hadfield_a -> williams_target` | true | -1.0000..0.9139 | -0.2947 ± 0.4679 | **0.9234** | 0.0459 |
| `hadfield_a -> whitson_target` | true | -1.0000..0.9599 | -0.1885 ± 0.5034 | **0.9108** | 0.0956 |
| `jemison_a -> jemison_b` (same identity control) | true | -1.0000..0.8306 | -0.2788 ± 0.4042 | **0.9354** | 0.7934 |

All-output range summary across the 9 runs:
- output 0: `[1,3,256,256]`, finite all, min -1.0000, max 0.9859, abs max 1.0000.
- output 1: `[1,1024,2,2]`, finite all, -0.0825..1.6136.
- output 2: `[1,2048,4,4]`, finite all, -0.3750..3.8275.
- output 3: `[1,1024,8,8]`, finite all, -0.5107..6.4788.
- output 4: `[1,512,16,16]`, finite all, -0.5933..7.7889.
- output 5: `[1,256,32,32]`, finite all, -0.3995..3.7375.
- output 6: `[1,128,64,64]`, finite all, -0.2826..2.7603.
- output 7: `[1,64,128,128]`, finite all, -0.1332..1.2172.
- output 8: `[1,64,256,256]`, finite all, -0.1217..1.0699.

Primary outputs and montages were saved only privately under `~/models/kirkify/experiments/phase5.2.2a/outputs/` (no results in repo). Output embedding cosine metrics use the original ArcFace encoder on the 224-resized output RGB as an analytical identity shift measure (not production code). Same-identity control has high target similarity as expected; different-identity swaps strongly favor source identity over target identity.

---

## L. Numeric results

### L.1 Embedding routing / determinism

- Strict checkpoint load: 925/925 keys matched; 65,156,160 parameters; no non-finite weights.
- Embedding repetition: max absolute difference **0.0** across all 8 usable images.
- Output–source vs output–target cosine separation: output–source **0.8938–0.9354**; output–target **0.0219–0.1753** for different identities; same-identity control target 0.7934.

### L.2 PyTorch reference vs ONNX Runtime (primary output)

Official generator `AEI_Net('unet', num_blocks=1, c_id=512)` + official `G_unet_1block.pth` (strict 223 keys, 128,469,133 parameters) run CPU float32 on same target tensor and same original embedding as ORT 1.32.0 CPU float32.

| Test | Max abs error | MAE | Relative L2 difference | Cosine similarity | Fraction within abs 1e-5 |
|---|---:|---:|---:|---:|---:|
| `jemison_a -> williams_target` | 1.210e-5 | 3.897e-7 | 1.071e-6 | 0.999999999999 | 0.999954 |
| `jemison_b -> williams_target` | 8.181e-6 | 3.513e-7 | 9.467e-7 | 1.000000000000 | 1.000000 |
| `jemison_a -> glenn_target` | 3.338e-6 | 3.698e-7 | 1.436e-6 | 0.999999999999 | 1.000000 |
| `jemison_b -> whitson_target` | 5.469e-6 | 3.269e-7 | 8.574e-7 | 1.000000000000 | 1.000000 |
| `aldrin_a -> williams_target` | 1.702e-5 | 4.904e-7 | 1.653e-6 | 0.999999999999 | 0.999527 |
| `aldrin_a -> glenn_target` | 3.703e-6 | 3.624e-7 | 1.404e-6 | 0.999999999999 | 1.000000 |
| `hadfield_a -> williams_target` | 1.797e-5 | 4.510e-7 | 1.483e-6 | 0.999999999999 | 0.999512 |
| `hadfield_a -> whitson_target` | 6.646e-6 | 3.678e-7 | 9.914e-7 | 1.000000000000 | 1.000000 |
| `jemison_a -> jemison_b` | 6.095e-6 | 3.409e-7 | 1.068e-6 | 0.999999999999 | 1.000000 |

All-output comparison on `jemison_a -> williams_target` (same inputs):
- Output 0 (`Y`): max abs 5.484e-6, MAE 3.023e-7, rel L2 7.343e-7, cosine 0.9999999999997.
- Output 1 (`attr[0]`): max abs 1.132e-6, MAE 8.60e-9, rel 6.839e-7, cosine ~1.
- Output 2 (`attr[1]`): max abs 3.815e-6, MAE 1.80e-8, rel 1.022e-6, cosine ~1.
- Output 3 (`attr[2]`): max abs 1.264e-5, MAE 8.98e-8, rel 1.393e-6, cosine ~1.
- Output 4 (`attr[3]`): max abs 1.168e-5, MAE 9.65e-8, rel 1.202e-6, cosine ~1.
- Output 5 (`attr[4]`): max abs 4.649e-6, MAE 7.63e-8, rel 9.597e-7, cosine ~1.
- Output 6 (`attr[5]`): max abs 2.801e-6, MAE 6.71e-8, rel 8.661e-7, cosine ~1.
- Output 7 (`attr[6]`): max abs 1.788e-6, MAE 1.78e-8, rel 6.350e-7, cosine ~1.
- Output 8 (`attr[7]`): max abs 1.371e-6, MAE 1.37e-8, rel 4.958e-7, cosine ~1.

**Tolerance justification:** PyTorch and ONNX Runtime are separate float32 implementations with different kernel/operation accumulation order; with identical strict-loaded weights and identical float32 input tensors, max output difference ≤1.8e-5 on a [-1,1] output scale and relative L2 ~1e-6 are consistent with normal fp32 backend/rounding differences, not architecture/weight mismatch. No universal tolerance is asserted; original GPU path uses fp16 (`G.half()`), so exact fp16 parity was not tested on this GPU-less host. Encoder embedding recomputation in the PyTorch reference script matched the earlier saved `.f32` embeddings with max absolute difference 0.0.

---

## M. Visual results

Private inspection artifacts (not committed): `outputs/contact_sheet_onnx.png` (all 9 `source | target | ONNX output` rows) and per-pair montages/PNGs, plus `outputs/montage_torch_vs_onnx_*` and `outputs/montage_facefusion_*`. Inspection was performed by opening the private image files; it is a subjective single-observer check, not a formal user study.

Observed on the 9 GHOST outputs:
- **Recognizable face:** all 9 raw 256×256 outputs are coherent, centered faces with normal facial layout, eyes/nose/mouth, no blank/collapsed/noise output.
- **Source identity preserved:** strongly recognizable source identities across all tests: Mae Jemison on Williams/Glenn/Whitson targets; Buzz Aldrin on Williams/Glenn; Chris Hadfield (including mustache/facial structure) on Williams/Whitson; same-identity Jemison control looks natural.
- **Target expression/orientation preserved:** target smile/head pose/orientation broadly retained (e.g., Sunita Williams' smile and head tilt carry into Jemison/Aldrin/Hadfield outputs; John Glenn's smile/pose into Jemison/Aldrin outputs; Peggy Whitson's smile/short hairstyle into Jemison/Hadfield outputs).
- **Color/artifacts:** no global RGB/BGR channel anomaly (samples are natural-toned; skin/lighting follows target/source blend under generator behavior); some smoothing/uncanny texture, hair/edge/ear/background fill artifacts from raw face crop; hair/clothing/background are partly target-derived and raw crop edges are not masked/feathered. No gross geometric deformation or NaN-style artifacts observed.
- **Usefulness:** outputs are recognizable useful face-swap crops for the compatibility gate, not merely numerically valid tensors. **Not evaluated:** mask/blending/paste-back into full photo, full-image composition, occlusion/hair/ear behavior, multi-face, 13 effects, mobile pipeline. Therefore visual proof demonstrates encoder→GHOST compatibility, not the complete production effect.

---

## N. PyTorch / ONNX comparison

- **Original encoder implementation:** `iresnet100` from official GHOST release `iresnet.py` + strict-loaded `backbone.pth` reproduced original `inference.py`/`core.py` preprocessing exactly (CPU adaptation only). Experimental embedding vs original-code-style recomputation max abs diff **0.0**; same-identity/different-identity cosine separation behaves as expected; no approximate ArcFace was used.
- **Original generator implementation:** official GHOST `AEI_Net('unet', num_blocks=1, c_id=512)` + official `G_unet_1block.pth` (strict 223 keys) produces `Y` and 8 `attr` tensors; ONNX `ghost_1_256.onnx` outputs 0..8 match `Y` and `attr[0..7]` shapes exactly and values to max abs error ~1.4e-6..1.3e-5 across all outputs; primary output 0 max abs error 3.3e-6..1.8e-5, MAE ~3.3e-7..4.9e-7, relative L2 ~8.6e-7..1.65e-6, cosine ~1.0. This is strong evidence that the acquired FaceFusion ONNX is an export of the original GHOST 1-block PyTorch model and that original ArcFace embeddings are compatible with it.
- **Caveats:** CPU float32 reference vs original GPU fp16 path; modern PyTorch/ORT/OpenCV/skimage versions vs 2021 requirements; original `G_unet_1block.pth` and `ghost_1_256.onnx` not byte-compared directly (graph/output equivalence demonstrated); only public-domain frontal portraits tested; no side-profile pose template path exercised.

---

## O. FaceFusion comparison (optional isolated experiment, performed)

**Provenance/licence gate:** only official FaceFusion asset releases were used; downloaded hashes verified against published `.hash` (CRC32): `arcface_w600k_r50.onnx` **174,388,474 B**, CRC32 `1f5fefb8` = hash, SHA-256 `f1f79dc3…70d1`; `crossface_ghost.onnx` **22,083,800 B**, CRC32 `6cabb296` = hash, SHA-256 `9ec5862d…4957`. Licences: FaceFusion metadata lists ArcFace w600k as InsightFace **Non-Commercial**; CrossFace as FaceFusion **OpenRAIL-M**; FaceFusion docs list GHOST converter `netrunner.exe` etc. Private experiment only; not shipped; original encoder remains primary. **[V metadata]/[DT]**

**Controlled implementation:** used the same SCRFD 5-point landmarks from the public-domain test images (to isolate encoder/alignment/preprocessor differences), but reproduced FaceFusion's exact `face_helper.py`/`face_recognizer.py`/`face_swapper/core.py` formulas:
- FaceFusion ArcFace template `arcface_112_v2` scaled to 112, `cv2.estimateAffinePartial2D(..., method=RANSAC, ransacReprojThreshold=100)`, `cv2.warpAffine(..., borderMode=BORDER_REPLICATE, flags=INTER_AREA)`, crop `/127.5 - 1`, BGR→RGB, NCHW float32; `arcface_w600k_r50.onnx` input `'input' [None,3,112,112]` → output `[1,512]`.
- Raw embedding passed (or) through `crossface_ghost.onnx` input `'input' [1,512]` → output `[1,512]`; no normalization applied for ghost path (`convert_source_embedding` returns raw converted; default `face_swapper_weight=0.5` interpolation yields 0, so no target mixing).
- FaceFusion GHOST target crop: `arcface_112_v1 * 256`, same `estimateAffinePartial2D`/`warpAffine` border replicate INTER_AREA, `/255`, mean/std 0.5, BGR→RGB NCHW; output normalized `*0.5+0.5` clip *255 RGB→BGR. Original GHOST frontal template `src3` matches `arcface_112_v1` normalized geometry; differences are 224→256 two-step vs direct 256 and border/interpolation; all selected faces were frontal pose 2, so side pose templates not tested.
- This is a controlled comparison, not a full FaceFusion app install; no FaceFusion detector/landmarker/mask stack was installed.

**Results:**

| Metric | Original GHOST ArcFace | FaceFusion raw w600k | FaceFusion CrossFace-converted |
|---|---|---|---|
| Embedding norm (8 images) | 19.308–21.866 | 19.523–21.986 | 17.025–19.862 |
| Cosine vs original GHOST embedding (8 images) | 1.0 | **-0.0276..0.0701** (near orthogonal/different space) | **0.8662–0.9467** (close to original space) |
| Same-identity `jemison_a`/`jemison_b` cosine | 0.8012 | 0.7853 | 0.8202 |
| Output–original-source cosine (GHOST ONNX, 3 tests) | 0.8998–0.9257 | **-0.0868..0.0835** (semantic failure) | 0.8155–0.9057 (compatible/useful) |
| Output–original-target cosine | 0.0399–0.1669 | -0.0989..0.1264 | -0.0011..0.1083 |

Visual check of `outputs/montage_facefusion_*`: original GHOST ArcFace and FaceFusion CrossFace-converted outputs both clearly preserve source identity (Mae Jemison/Aldrin/Hadfield) on target faces; **raw w600k embedding fed directly to GHOST ONNX yields finite but wrong/non-identifiable source output** (looks like target/unrelated face, no source identity). Therefore raw FaceFusion ArcFace embedding is **not** interchangeable with the original GHOST embedding; CrossFace conversion successfully maps into a near-original GHOST space and works with this ONNX, but adds two extra private models with non-commercial/OpenRAIL-M licences. **Original GHOST ArcFace remains the recommended primary encoder** for this project: it matches original code/encoder space, is already validated, and needs no CrossFace converter.

---

## P. Risks / limitations

1. **No NVIDIA GPU / CUDA:** RTX 4060 Ti 8 GB tower was not available; experiment ran CPU float32 on Ryzen 5 / 30 GiB RAM. Original GHOST inference used CUDA fp16 (`G.half()`); exact fp16 vs fp32/fp16 parity not measured. ONNX Android 1.28.0 remains untested with real embeddings/visual output (only host ORT 1.32.0 was used).
2. **Modern dependency versions:** Python 3.12 / PyTorch 2.15 / OpenCV 5.1 / skimage 0.26 vs original 2021 requirements; original InsightFace 0.2.1 `face_align.py`/`scrfd.py` were used directly from official tarball, but OpenCV resize/warp/estimateAffinePartial2D implementations may differ slightly from 2021 versions. Seeds/determinism/tests documented; no approximate encoder substituted.
3. **Limited authorized image set:** only 3 source identities / 3 target identities (all frontal NASA public-domain portraits), 9 combinations; no side-profile/rotation/occlusion/lighting extremes/skin-tone diversity/quality benchmark; pose templates 0/1/3/4 not exercised; `aldrin_b` had no detected face and was skipped. No 27 effect portraits used; no final embeddings generated.
4. **Raw generator crop only:** no original 106-point mask, blending, paste-back, color correction, full-image output, multi-face, 13 effects, or Android pipeline implemented in this phase. Visual check covers raw 256×256 generator output; edge/hair artifacts visible; final composite quality remains Phase 5.2.2B/other phase work.
5. **Subjective visual inspection:** single AI-agent visual check on private contact sheets; not a formal human perceptual study; some outputs show smoothing/uncanny style expected from GHOST.
6. **FaceFusion comparison controlled:** used original SCRFD landmarks and exact FaceFusion templates/preprocessing rather than full FaceFusion application detector stack; sufficient to test embedding space/normalization compatibility, not a full FaceFusion quality benchmark. FaceFusion assets have restrictive licences and are private-only.
7. **Legal/licence uncertainty:** ArcFace weight licence/dataset unresolved; GHOST generator inherited dataset/NVIDIA caveats; ImageFusion/CrossFace terms restrictive; no rightsholder contact; private personal experiment only, no redistribution/public release permission.
8. **Model provenance caveat:** ONNX vs original `G_unet_1block.pth` numerically/structurally matched in outputs (~1e-5) but not byte-compared; FaceFusion conversion `netrunner.exe` opaque.
9. **Original alignment correction:** Phase 5.2.1 design doc must be treated as superseded on the 224 template point: use exact insightface 0.2.1 `estimate_norm(mode='None')` 5-pose templates, not current-master `arcface_dst*2`; add profile-image validation before production.
10. **No uploads:** all weights/images/embeddings/scripts remain private outside repo; no model/embedding/photo in Git/CI; no Android code/deps/APK changes.

---

## Q. Compatibility decision

**PASS for the Phase 5.2.2A compatibility gate (original GHOST ArcFace encoder → `ghost_1_256.onnx`).**

Why PASS criteria are met:
- Original encoder obtained from official GHOST release, hash/size recorded, stored privately; strict-loaded into official `iresnet100` with 925/925 keys; weights valid. **[V]**
- Original preprocessing reproduced from official GHOST/InsightFace 0.2.1 code: 224 SCRFD + 5-pose `estimate_norm(mode='None')` + warp border 0; source RGB normalization, bilinear 112 interpolation, raw 512-d no L2; target BGR→RGB 256 normalization. **[V]**
- Real embeddings from real public-domain facial images generated (512 float32, finite, stable, expected identity separation). **[V]**
- Real GHOST ONNX inference run with real original embeddings across 9 varied combinations; all outputs finite/valid dimensions; output identity strongly preserves source. **[V]**
- Visual inspection confirms recognizable useful output faces with source identity and target expression/orientation preserved on raw crops. **[V] visual**
- PyTorch original reference matches ONNX outputs to ~1e-5; FaceFusion comparison clarifies CrossFace vs raw w600k embedding compatibility; original route reasonably reproduces expected original GHOST behavior. **[V]**

**Not claimed:** full visual face-swap effect quality in final photo, blending/paste-back, multi-face, 13 effects, Android performance/memory, side-profile pose robustness, target occlusion/hair behavior, public/commercial licensing clearance, or Phase 5.2.2B implementation. Those remain pending and require explicit authorization.

---

## R. Next steps

1. **Stop** after reporting this gate; do not start Android pipeline, YuNet/MediaPipe, blending, multi-face, 13-effect integration, APK/ORT changes, HTTP removal or Phase 5.2.2B without explicit owner authorization.
2. Record/accept private-use licence conditions for `arcface/backbone.pth` and images/weights; never commit weights/images/embeddings; keep `~/models/kirkify/` private mode 600/700. Do not generate final 27 effect embeddings yet.
3. If authorized for Phase 5.2.2B:
   - Correct the Phase 5.2.1 design alignment section to exact original GHOST insightface 0.2.1 five-template `estimate_norm(mode='None')` alignment (front `src3` = FaceFusion `arcface_112_v1` normalized); add side-profile authorized test images to exercise pose indices other than 2.
   - Use original GHOST ArcFace offline precompute for effect embeddings (raw 512-d float32, no L2) with private manifest; pack 27×512×4 = **55,296 bytes** plus version/manifest/hash; no source images/personal data in GitHub. Format proposal: versioned binary header + per-effect count + raw little-endian float32 vectors (or per-effect files) + JSON manifest with effect IDs, counts matching original 3/3/1/3/5/3/1/3/1/1/1/1/1, SHA-256 integrity; verify privately.
   - Implement pure Kotlin alignment/blend/YuNet/GHOST integration only after separate authorization; verify side-profile templates, blending/paste-back visual quality, Android ORT 1.28 with real embeddings, memory/latency on emulator and physical ARM64 separately; keep original web untouched.
4. Update docs/README at this phase only with compatibility report + correction note (no production code/deps/APK/weights). Commit safe docs only; push; verify CI; close.

---

## Reproducibility commands / evidence summary (private paths generic)

```bash
# Initial state
cd ~/proyectos/kirkify-android  # actual repo path; generic report notation
git status --short && git rev-parse HEAD
cd ~/proyectos/kirkify.me-main && git status --short && git rev-parse HEAD

# Official source snapshot / hashes (private experiment dir)
EXP=~/models/kirkify/experiments/phase5.2.2a
git ls-remote https://github.com/ai-forever/ghost.git refs/heads/main
# fetched source files from raw.githubusercontent.com/ai-forever/ghost/<commit>/...
curl -fsSL https://github.com/ai-forever/ghost/releases/download/arcface/backbone.pth \
  -o ~/models/kirkify/arcface/backbone.pth.part
mv ~/models/kirkify/arcface/backbone.pth.part ~/models/kirkify/arcface/backbone.pth
chmod 600 ~/models/kirkify/arcface/backbone.pth
sha256sum ~/models/kirkify/arcface/backbone.pth
# a566a62357f0c55b679d9ff2f022a294486568be0c00665d39029d0e46a8109b

# Isolated environment
python3 -m venv "$EXP/venv"
"$EXP/venv/bin/python" -m pip install --index-url https://download.pytorch.org/whl/cpu torch
"$EXP/venv/bin/python" -m pip install numpy opencv-python-headless scikit-image scipy pillow onnxruntime insightface onnx
# Versions: Python 3.12.3, torch 2.15.0+cpu (CUDA False), ORT 1.32.0, cv2 5.1.0,
# numpy 2.5.5, scipy 1.18.1, skimage 0.26.0, insightface 2.2, onnx 1.23.2; no NVIDIA GPU.

# Private experimental runs (scripts live only in private $EXP/scripts)
"$EXP/venv/bin/python" "$EXP/scripts/compute_embeddings.py"
"$EXP/venv/bin/python" "$EXP/scripts/run_ghost_tests.py"
"$EXP/venv/bin/python" "$EXP/scripts/run_pytorch_reference.py"
"$EXP/venv/bin/python" "$EXP/scripts/compare_all_outputs.py"
"$EXP/venv/bin/python" "$EXP/scripts/run_facefusion_comparison.py"

# Safety checks after experiment
find ~/proyectos/kirkify-android -path '*/.git' -prune -o -type f \
  \( -iname '*.onnx' -o -iname '*.pth' -o -iname '*.f32' -o -iname '*.npy' \) -print
git -C ~/proyectos/kirkify-android status --short
git -C ~/proyectos/kirkify.me-main status --short
```
