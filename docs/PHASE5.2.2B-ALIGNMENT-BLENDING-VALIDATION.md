# Phase 5.2.2B — Experimental Face Alignment, Orientation, Inverse Transform, Blending and Visual Quality Validation

**Date:** 2026-12-15
**Phase:** 5.2.2B — isolated experiments only.
**Scope:** reproduce and validate the five original InsightFace 0.2.1 alignment templates, template selection across orientations, detector/landmark compatibility, GHOST inference/quality across orientations, inverse transform, blending/color-correction comparison, difficult cases, multi-face composition, 27-portrait rights audit, and concrete future Android architecture/performance analysis.

**Explicitly not done:** no Android production pipeline; no Android dependency/manifest/Gradle/APK/production code change; no HTTP removal; no ONNX Runtime Android change; no original web repository change; no model/embedding/photo in Git; **no final 27 effect embeddings generated**; no model packaging; no 13-effect implementation; no Phase 5.2.2C/next phase.

**Repository state at start:** Android `~/proyectos/kirkify-android` at `fa0504a463b5e87a13573861cf957ce95856d432` (`Validate original GHOST ArcFace encoder compatibility`), clean before this phase's docs. Original web `~/proyectos/kirkify.me-main` at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`, read-only and untouched.

**Private assets (outside Git, unchanged):** `~/models/kirkify/ghost/ghost_1_256.onnx` (514,902,950 B, SHA-256 `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`); `~/models/kirkify/arcface/backbone.pth` (261,223,796 B, SHA-256 `a566a62357f0c55b679d9ff2f022a294486568be0c00665d39029d0e46a8109b`); Phase 5.2.2A reference assets under `~/models/kirkify/experiments/phase5.2.2a/`. All experimental scripts/results/images/derived outputs live privately under `~/models/kirkify/experiments/phase5.2.2a/` and `~/models/kirkify/experiments/phase5.2.2b/`.

**Environment (verified, CPU fallback):** no NVIDIA GPU (`nvidia-smi` absent; `lspci` no NVIDIA device; `torch.cuda.is_available()==False`); Linux Mint 22.3 (kernel 6.8.0-155-generic x86_64); CPU AMD Ryzen 5 PRO 5675U, 12 threads; 30 GiB RAM; Python 3.12.3; PyTorch 2.15.0+cpu; ONNX Runtime 1.32.0 CPU host; OpenCV 5.1.0; NumPy 2.5.5; SciPy 1.18.1; scikit-image 0.26.0; Pillow 13.0.0; insightface package 2.2 (original 0.2.1 `face_align.py`/`scrfd.py` executed directly from official PyPI source). No Android experimental dependency added. **[V]**

**Evidence labels:** **[V] Verified**, **[DT] Third-party documented**, **[E] Estimate/inference**, **[P] Pending**. External sources checked 2026-12-15.

---

## A. Executive summary

**Overall result: PASS for the specified Phase 5.2.2B experimental validation scope, with explicit limitations and reject/degraded classes.** This is not production/Android readiness; strong profiles and occlusions are not claimed as supported and are classified degraded/reject. No Android pipeline was implemented.

Key results:

1. **All five original InsightFace 0.2.1 templates reproduced and exercised.** Exact source order: pose 0 = strong image-left/profile (`src1`), pose 1 = moderate image-left (`src2`), pose 2 = frontal (`src3`, matches FaceFusion `arcface_112_v1` geometry), pose 3 = moderate image-right (`src4`), pose 4 = strong image-right/profile (`src5`). Original similarity-transform selection (`estimate_norm(mode='None')`, lowest sum of Euclidean landmark distances across five `src_map[224]` templates) was used. Across 46 authorized/derived images (45 with detected faces, 62 faces), pose counts were pose0=2, pose1=3, pose2=54, pose3=2, pose4=1. Pose0 was exercised using a horizontally mirrored authorized profile photograph (`bigfoot_mirrored`, derived) and a public-domain historical print (`dutilh_left_profile`); poses 1–4 were exercised on natural historical/NASA photographs. No natural unmirrored left-profile photograph selecting pose0 was available; documented limitation. **[V]**
2. **Detector comparison:** original GHOST SCRFD 10G bnkps (16,923,827 B, official release) detected all 45 face-containing images (62 faces); YuNet 2023mar candidate (official OpenCV Zoo MIT model dir, 232,589 B, SHA-256 `8f2383e4…`, host ORT only, no Android/model approval) detected 43/45 (61 faces): missed both real profile images (`bigfoot_profile`, `bigfoot_mirrored`), mis-selected pose1 instead of pose2 on one derived hand-occlusion image, and found an extra sixth face in `sts80_breakfast` vs SCRFD's 5. Landmark **order** compatibility with every template was verified: on matched faces first-face pose agreed 42/43, and all five template indices (0–4) were selected with YuNet on some faces using direct index-for-index 5-point order. No MediaPipe/second runtime added (not justified). SCRFD remains the experiment detector; production detector choice remains pending due profile/occlusion behavior and InsightFace licensing. **[V]**
3. **Alignment across orientation:** exact original 224×224 warp (`cv2.warpAffine`, bilinear, borderValue 0) aligned frontal images, derived in-plane rotations ±15°/±30°/±45° (pose2 chosen each time, crops/normalized faces upright), moderate left/right turns (pose1/3), and profiles; no alignment failures after detection; `aldrin_b` failed detection in both detectors (no face). Border-cropped face (`jemison_border_left`) produced only 0.61 of crop mapped inside image with 0.386 black crop border; low-res/small faces had eye distances 9.4–19.0 px. **[V]**
4. **GHOST/full pipeline:** 31 target/source battery cases ran with real original embeddings and real GHOST ONNX; all 9 outputs finite in every case, output0 `[1,3,256,256]` range -1.0..0.9986, host CPU GHOST latency mean 261.9 ms (range 251.9–303.8 ms; host only, not phone). Clean frontal/rotated/historical cases preserve source identity and target expression/orientation on full-image composites; moderate yaw degraded; strong profile targets produced poor/ghostly outputs (reject/degraded); glasses/beard/occlusion/small/low-res cases classified below. **[V]**
5. **Inverse transform and non-face preservation:** forward `M224` (source→224), inverse `invertAffineTransform(M224)` (224→source), 256→224 bilinear resize, face warp `BORDER_REPLICATE`, mask warp constant-0, alpha composite. For all 31 cases and all alpha-mask techniques (A landmark, B ellipse, D soft rect, E luminance/mean-std), **outside-mask changed pixels = 0**; changed pixels were confined to the face mask; non-face image was preserved exactly. Rotated and border cases verified no shift/deformation outside face; resolution inside face is generator-limited (256 crop). **[V]**
6. **Blending comparison across 31 varied cases:** A landmark mask (mean identity cosine to source 0.808, range 0.681–0.915; outside-mask changed 0), B ellipse (0.812, 0.666–0.914; outside 0), C `seamlessClone` (0.689, 0.197–0.896; **changed pixels outside mask 135–239,303 in all 31 cases**), D soft-rectangle alpha (0.850, 0.723–0.919; changed fraction larger, outside mask 0), E luminance LAB correction (0.810, 0.672–0.917; mean |ΔL| 4.11→1.03; outside 0), E mean/std LAB (0.809; chroma altered more; outside 0). `no_blend` hard crop paste showed visible rectangular seams/halos (changed fraction up to 0.323). **Chosen primary: A landmark-mask + feathered alpha blend, with optional/recommended luminance-only LAB correction (E_lum); B ellipse is a near-equivalent simpler fallback; C seamlessClone rejected for this app due non-face pixel leakage, identity drop and heavy OpenCV dependency; D/no_blend/E_meanstd not chosen.** **[V]**
7. **Difficult cases classified:** supported: clean frontal, in-plane rotation/roll ±15–45°, well-lit normal faces, space-suit/older/historical clean portraits; degraded: moderate yaw, glasses, beard/facial hair, fringe/hairline, uneven/backlit lighting (E_lum helps), small faces/group faces, border-cropped face; reject/avoid: strong profile (pose0/4), mask/hand occlusion, tiny/low-res faces (<~15 px eye distance), no-face/degenerate alignment, severe border crop (<~0.75 crop inside). No automatic occlusion/glasses/beard detector is proposed without new model justification; policies/thresholds pending owner decision. **[V]/[P]**
8. **Multi-face:** 2-face derived two-person image, 7-face `sts47_crew`, 7-face `iss072_crew`, 5-face `sts80_breakfast`: deterministic score-desc/y/x order repeat-equivalence true; pairwise mask overlap fraction 0.0; changed pixels outside union of masks = 0; all faces processed in one session sequentially; simulated face1 alignment skip continued remaining faces; per-face cosine ranges 0.823–0.945; visual two-face good, small group faces degraded but structurally viable. One GHOST session reused; no multiple model copies. **[V]**
9. **27-portrait audit:** all 27 source JPEGs (`kirk` 3, `beast` 3, `tamames` 1, `speed` 3, `willyrex` 5, `netanyahu` 3, `vegeta777` 1, `vinicius` 3, `yamal` 1, `rosalia` 1, `elonmusk` 1, `rubius` 1, `listo` 1; total 8,877,294 B) inspected read-only; all remain **NO VERIFICADO** for private-use permission/licence; only metadata hints (`kirk_0` EXIF Gage Skidmore; `willyrex_1` Picasa; `beasts` README Wikimedia CC BY-SA claim with no file pages). No portraits copied; **no final 27 embeddings generated**. **[V]/[DT]/[P]**
10. **Architecture/performance:** concrete Android component/data contracts, errors, cancellation, progress, release/sequential strategy defined; ArcFace not in APK (offline precompute), single GHOST session, selective output0, ROI-based blending (avoid full-size float buffers used in host prototype), bitmap/release rules, host CPU timings recorded. No Android/phone benchmarks, no final min device requirements. **[V]/[E]/[P]**

**Stop after this report; no Android implementation/final 27 embeddings/next phase without explicit owner authorization.**

---

## B. Initial state

| Item | Verified state |
|---|---|
| Android repo | `~/proyectos/kirkify-android`, branch `main`, HEAD `fa0504a463b5e87a13573861cf957ce95856d432`; clean before Phase 5.2.2B docs. **[V]** |
| Original web repo | `~/proyectos/kirkify.me-main`, HEAD `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`, clean and read-only. **[V]** |
| Prior reports | `docs/PHASE5.2.1-FACE-PIPELINE-DESIGN.md` (design, PARTIAL with correction note), `docs/PHASE5.2.2A-ARCface-COMPATIBILITY.md` (encoder compatibility PASS), `docs/PHASE5.1.1-GHOST-MODEL-ACQUISITION.md`. **[V]** |
| Existing experimental code | `~/models/kirkify/experiments/phase5.2.2a/` with `venv/`, `scripts/common.py`, original GHOST/InsightFace 0.2.1/iresnet source snapshots, original detector/encoder/generator assets, 9 authorized NASA images, private outputs/logs. Reused, not duplicated needlessly. **[V]** |
| New experiment workspace | `~/models/kirkify/experiments/phase5.2.2b/` with new scripts/logs/images/outputs/derived cases and private host-only YuNet model for candidate testing; outside Android repo. **[V]** |
| Android restrictions | No Android files/dependencies/APK/manifest/ORT/HTTP/app tests changed. **[V]** |

---

## C. Original code studied and experimental setup

### C.1 Original code studied

- **InsightFace 0.2.1 `face_align.py`** (official PyPI source, SHA-256 `53c3b3c5…`; exact original GHOST pin `insightface==0.2.1`):
  - five templates `src1..src5` and `src_map={112: src, 224: src*2}`;
  - `estimate_norm(lmk, image_size, mode='None')`: for each template `i`, `skimage.transform.SimilarityTransform().estimate(lmk, src[i])`, apply matrix to landmarks, compute sum of per-point Euclidean errors, choose minimum error; returns `(2×3 M, min_index)`.
  - `warpAffine(img, M, (224,224), borderValue=0.0)` in GHOST `image_processing.py`/`video_processing.py` (default OpenCV linear interpolation).
- **Original GHOST preprocessing/encoder/generator:** as validated in Phase 5.2.2A: SCRFD 10G bnkps (threshold 0.6, 640×640), source crop 224→RGB→[-1,1]→bilinear 112 (`align_corners=True`)→`iresnet100` raw 512-d no-L2; target crop BGR→resize 256 bilinear→RGB [-1,1] NCHW→`ghost_1_256.onnx`; all nine outputs finite; PyTorch `G_unet_1block.pth` matches ONNX ~1e-5. **[V]**
- **Original GHOST mask/reconstruction (`utils/inference/masks.py`, `image_processing.py`, `coordinate_reg/image_infer.py`):** original uses a separate MXNet 2d106det 106-landmark model, convex hull with eyebrow expansion, adaptive erode/dilate + anisotropic Gaussian blur, border fade `2*sigmaY`, inverse affine warp `BORDER_REPLICATE` face / constant 0 mask, alpha blend, no color correction. This phase does **not** add/run MXNet/2d106det; classical landmark/ellipse masks are evaluated instead and explicitly distinguished from the original 106-point mask. **[V]/[P]**
- **Original web pipeline (`kirkifier.py`, read-only):** 13 effects, random one source face per request, all detected target faces up to 10 get same source face, sequential swaps; used by inswapper_128/buffalo_l (not GHOST). Used only as product behavior reference. **[V]**

### C.2 Experimental setup / reproducibility (private, outside repo)

Private scripts under `~/models/kirkify/experiments/phase5.2.2b/scripts/` reuse `phase5.2.2a/scripts/common.py` and the existing venv:
`common_b.py`, `yunet_test.py`, `make_derived_images.py`, `run_alignment_diagnostics.py`, `pipeline.py`, `run_pipeline_battery.py`, `run_multiface.py`, `inspect_web_portraits.py`.

New private asset: YuNet test candidate `~/models/kirkify/experiments/phase5.2.2b/models/yunet/face_detection_yunet_2023mar.onnx`, official OpenCV Zoo via `https://media.githubusercontent.com/media/opencv/opencv_zoo/main/models/face_detection_yunet/face_detection_yunet_2023mar.onnx`, 232,589 B, SHA-256 `8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4` (matches Phase 4.1 verification); mode 600, private, host experiment only; no Android dependency. **[V]**

Commands (generic private paths):

```bash
EXP_A=~/models/kirkify/experiments/phase5.2.2a
EXP_B=~/models/kirkify/experiments/phase5.2.2b
$EXP_A/venv/bin/python $EXP_B/scripts/yunet_test.py
$EXP_A/venv/bin/python $EXP_B/scripts/make_derived_images.py
$EXP_A/venv/bin/python $EXP_B/scripts/run_alignment_diagnostics.py
$EXP_A/venv/bin/python $EXP_B/scripts/run_pipeline_battery.py
$EXP_A/venv/bin/python $EXP_B/scripts/run_multiface.py
$EXP_A/venv/bin/python $EXP_B/scripts/inspect_web_portraits.py
```

All results/logs saved privately (`logs/alignment_results.json`, `logs/pipeline_battery_results.json`, `logs/multiface_results.json`, `logs/summary_methods.json`, `logs/host_timing.txt`, `logs/web_portraits_audit.json`, etc.); no images/weights/embeddings committed. **[V]**

### C.3 Authorized test image battery (provenance; no images included)

Phase 5.2.2A NASA public-domain portraits reused from Wikimedia Commons: `jemison_a` (`File:Mae Jemison.jpg`), `jemison_b` (`File:Mae Jemison - Official portrait of 1987 astronaut candidate.jpg`), `jemison_c` duplicate, `aldrin_a` (`File:Buzz Aldrin.jpg`), `aldrin_b` (`File:Aldrin Gemini XII 3.jpg`, no detected face), `hadfield_a` (`File:Chris Hadfield.jpg`), `williams_target` (`File:Sunita Williams.jpg`), `glenn_target` (`File:John Glenn.jpg`), `whitson_target` (`File:Peggy Whitson.jpg`). All metadata verified Public domain / NASA. **[V]**

Additional real images downloaded privately from Wikimedia Commons on 2026-12-15 with API-verified `LicenseShortName`/`UsageTerms` Public domain or CC0; metadata stored privately `phase5.2.2b/logs/image_provenance.json`:

| Local private name | Wikimedia title | Author / credit | License |
|---|---|---|---|
| `lincoln_a.jpg` | `File:Abraham Lincoln November 1863.jpg` | Alexander Gardner | Public domain |
| `lincoln_b.jpg` | `File:Abraham Lincoln O-77 matte collodion print.jpg` | Alexander Gardner | Public domain |
| `lincoln_c.png` | `File:Abraham Lincoln O-116 by Gardner, 1865.png` | Alexander Gardner | Public domain |
| `lincoln_d.jpg` | `File:Abraham Lincoln O-121 by Gardner, 1863.jpg` | Alexander Gardner | Public domain |
| `roosevelt_glasses.jpg` | `File:Theodore Roosevelt by the Pach Bros.jpg` | Pach Bros / upload attribution | Public domain |
| `truman_glasses.jpg` | `File:Harry S. Truman.jpg` | Frank Gatteri, US Army Signal Corps | Public domain |
| `gandhi_glasses.jpg` | `File:Gandhi smiling 1942.jpg` | Kanu Gandhi | Public domain |
| `musgrave.jpg` | `File:Story Musgrave.jpg` | NASA | Public domain |
| `williams_2018.jpg` | `File:Sunita Williams in 2018.jpg` | NASA/Wikimedia credit | Public domain |
| `armstrong_pose.jpg` | `File:Neil Armstrong pose.jpg` | NASA (unknown author) | Public domain |
| `bearded_man_cc0.jpg` | `File:-Bearded Man in Tweed Jacket- MET DP248324.jpg` | Alexander Gardner / MET | CC0 |
| `bigfoot_profile.jpg` | `File:Big Foot (Oglala) Profile, Alexander Gardner 1872.jpg` | Alexander Gardner | Public domain |
| `sts47_crew.jpg` | `File:STS-47 crew.jpg` | NASA/JSC | Public domain |
| `iss072_crew.jpg` | `File:Iss072-s-002.jpg` | Bill Stafford / NASA JSC | Public domain |
| `sts80_breakfast.jpg` | `File:STS-80 preflight breakfast.jpg` | NASA | Public domain |
| `myer_facing_left.jpg` | `File:Albert James Myer, bust portrait, facing left LCCN2005677222.jpg` | Alexander Gardner / LOC | Public domain |
| `powell_profile.jpg` | `File:Lewis T Powell - profile - LOC.jpg` | Alexander Gardner / LOC | Public domain |
| `waud_facing_left.jpg` | `File:Alfred Waud, full-length portrait, seated, holding a pencil and pad, facing left (cropped).jpg` | Alexander Gardner / LOC | Public domain |
| `shelley_facing_right.jpg` | `File:C.M. Shelley, head-and-shoulders portrait, facing right LCCN97503091.jpg` | Mathew Brady / LOC | Public domain |
| `jack_london_left_profile.jpg` | `File:Jack London, left profile portrait LCCN2016649420.jpg` | Library of Congress | Public domain |
| `dutilh_left_profile.jpg` | `File:Edward Dutilh, head-and-shoulders portrait, left profile LCCN2007676824.jpg` | Saint-Mémin / LOC (historical print, not photo) | Public domain |

**Derived diagnostic cases (authorized photos transformed deterministically; not AI-generated):** `bigfoot_mirrored` (horizontal flip of authorized public-domain profile), `williams_rot_m45/m30/m15/p15/p30/p45` (in-plane rotations expanded canvas constant border), `jemison_small`/`jemison_tiny` (authorized portrait downscaled 0.25/0.125 on 960×1200 neutral canvas), `williams_lowres` (160×200 downscale), `jemison_border_left` (crop cutting face at left border), `williams_backlight` (radial darkening face/brightening background), `williams_uneven_light` (left-to-right illumination gradient/tint), `williams_mask_occlusion` (surgical-mask-like overlay), `williams_hand_occlusion` (skin-colored hand-like ellipse overlay), `two_faces_authorized` (Jemison + Hadfield side-by-side on neutral canvas). All derived provenance/parameters recorded in private `logs/image_provenance.json`; no 27 effect portraits, no `Downloads` images, no unknown-rights images used. **[V]**

---

## D. Five InsightFace templates (exact source, order verified)

Exact original `src_map[112]` from `insightface==0.2.1` `face_align.py` (hash `53c3b3c5…`); `src_map[224] = src * 2`:

| Pose index | Direction inferred & verified | 112 template coordinates (x,y) per point [eye/eye/nose/mouth/mouth] | Nose x offset from eye midpoint (112 px) |
|---:|---|---|---:|
| 0 (`src1`) | Strong image-left / profile | `[51.642,50.115] [57.617,49.990] [35.740,69.007] [51.157,89.050] [57.025,89.702]` | -18.89 |
| 1 (`src2`) | Moderate image-left | `[45.031,50.118] [65.568,50.872] [39.677,68.111] [45.177,86.190] [64.246,86.758]` | -15.62 |
| 2 (`src3`) | Frontal | `[39.730,51.138] [72.270,51.138] [56.000,68.493] [42.463,87.010] [69.537,87.010]` | 0.00 |
| 3 (`src4`) | Moderate image-right | `[46.845,50.872] [67.382,50.118] [72.737,68.111] [48.167,86.758] [67.236,86.190]` | +15.63 |
| 4 (`src5`) | Strong image-right / profile | `[54.796,49.990] [60.771,50.115] [76.673,69.007] [55.388,89.702] [61.257,89.050]` | +18.89 |

- Official source comments in `face_align.py` (`#<--left`, `#---frontal`, `#-->right`, `#-->right profile`) and template geometry agree with our observed image-coordinate directions; order is **not** assumed blindly: pose0 (left/strong) and pose4 (right/strong) have opposite nose displacement; pose1/3 moderate; pose2 symmetrical/frontal. `src3 * 112/112` normalized equals FaceFusion `arcface_112_v1`; note labels refer to image/viewer direction in this report, not subject anatomy. Native coordinate system: landmarks `(x,y)` in source image pixels with origin top-left, x right, y down; transformed `M` maps source→224 crop with continuous coordinates. **[V]**
- Similarity transform is uniform scale + rotation + translation (no shear/perspective); `skimage.transform.SimilarityTransform.estimate` least squares; residual error is sum of Euclidean distances to all five chosen-template points. **[V]**

---

## E. Template selection validation

`estimate_norm(kps, 224, mode='None')` selected across our battery (45 face-containing images, 62 faces; `aldrin_b` no face):

| Pose | Observed images (SCRFD) | Count/notes |
|---:|---|---|
| 0 | `bigfoot_mirrored` (derived mirror of authorized profile photo), `dutilh_left_profile` (public-domain historical print) | 2 faces; real photo branch exercised via mirrored derived image; unmirrored natural pose0 photo missing — limitation |
| 1 | `jack_london_left_profile`, `myer_facing_left`, `powell_profile` | 3 faces; natural left-facing historical photographs |
| 2 | 36 images incl. all NASA portraits, rotations ±15/30/45, small/border/lighting panels, group crew photos | 54 faces; frontal/roll cases |
| 3 | `bearded_man_cc0`, `shelley_facing_right` | 2 faces; natural moderate right |
| 4 | `bigfoot_profile` | 1 face; natural right profile |

- Alignment error sums ranged 7.4–52.9 px across all faces (unnormalized total distance to template; high values on expressive/low-res/edge cases like Whitson 52.9 and some crew faces 40–44); no alignment crash/failure after detection; all aligned crops saved privately (`aligned_<name>__f<idx>.png`) and annotated diagnostics (`diagnostic_<name>.jpg`). **[V]**
- **Angle categories are approximate, not ground truth:** natural images have no measured yaw ground truth; we label them by chosen template and yaw proxy (nose x offset / eye distance): pose1 examples -0.49..-1.14, pose3 0.43..0.67, pose4 1.52, derive rotations have exact in-plane roll ±15°/±30°/±45° but are roll, not yaw. No claim of exact 15°/30°/45° yaw accuracy. **[V]/[P]**
- Validation caveat: template branch 0 is only exercised on mirrored real photo and historical print; branch 4 only on a small profile face (`bigfoot_profile`); future Android device tests need unmirrored left profile and larger right/left profile photos. **[P]**

---

## F. Detector comparison and landmark compatibility

Host-only test: original GHOST **SCRFD 10G bnkps** (`scrfd_10g_bnkps.onnx` official release, 16,923,827 B, SHA-256 `5838f7fe…`, SCRFD 0.2.1 source, threshold 0.6, input 640, CPU ORT) vs **YuNet 2023mar** candidate (`face_detection_yunet_2023mar.onnx` official OpenCV Zoo, 232,589 B, SHA-256 `8f2383e4…`, OpenCV Zoo model directory MIT; exact OpenCV decode formulas with BGR 0..255 fixed 640×640 aspect-fit top-left pad, score threshold 0.6, NMS IoU 0.3, topK 5000, host ORT Python 1.32.0; no Android dependency/model packaging/approval). **[V]/[DT]**

| Metric (46 images) | SCRFD 10G (original) | YuNet 2023mar candidate |
|---|---|---|
| Images with any face | 45 (only `aldrin_b` none) | 43 (`aldrin_b`, `bigfoot_mirrored`, `bigfoot_profile` none) |
| Total faces detected | 62 | 61 |
| Both detectors non-empty | — | 43 images; first-face pose index agreed on **42/43** (disagreed only `williams_hand_occlusion`: SCRFD pose2, YuNet pose1) |
| Profile misses | none among authorized profiles | missed both real profile photos (`bigfoot_profile`, derived mirror) |
| Count differences | — | `sts80_breakfast`: SCRFD 5 vs YuNet 6 (extra side face); crew 7/7 and 7/7 matched |
| Template indices observed | 0:2, 1:3, 2:54, 3:2, 4:1 | 0:1, 1:4, 2:53, 3:2, 4:1 |
| 5-point order compatibility with all 5 templates | verified direct mapping | verified on all detected faces; direct index-for-index order works with every template; no mirror/reorder needed |

- **Detector decision for experiments:** use original SCRFD 10G (exact original GHOST alignment/reference, detects profiles and derived border/occlusion cases); no MediaPipe/second runtime added because YuNet/SCRFD testing does not justify the heavier runtime/telemetry/minSdk work at this stage. YuNet is **not approved** for production: profile misses, extra group detection, pose disagreement under occlusion, and WIDER CC BY-NC-ND provenance need resolution; SCRFD itself has InsightFace non-commercial licence/size caveats. Detector choice for Android remains a pending decision. **[V]/[P]**
- YuNet landmark order on detected faces matches ArcFace/template order; all five template branches were selected by YuNet on at least one face, confirming 5-point index compatibility when detected. **[V]**

---

## G. Alignment results

- 46 images analyzed, 45 with faces, 62 faces; `aldrin_b` no face (both detectors). Crop coverage (`inside_image_fraction`) computed from mapped 224 crop pixel centers; black border fraction from zero-valued crop pixels; eye distance in source pixels.
- Representative diagnostics:

| Image | Pose | Inside crop fraction | Black border fraction | Eye distance px | Yaw proxy | Notes |
|---|---:|---:|---:|---:|---:|---|
| `williams_target` | 2 | 1.00 | 0.00 | 64.9 | -0.07 | baseline frontal |
| `williams_rot_p45` | 2 | 1.00 | 0.00 | 72.3 | 0.23 | aligned upright in crop |
| `williams_rot_m45` | 2 | 1.00 | 0.00 | 76.0 | -0.33 | aligned upright |
| `williams_rot_p15/p30/m15/m30` | 2 | 1.00 | 0.00 | 66.7–70.3 | -0.33..0.11 | all detected/aligned |
| `myer_facing_left` | 1 | 1.00 | 0.00 | 42.6 | -0.49 | historical left turn |
| `powell_profile` | 1 | 1.00 | 0.00 | 37.8 | -0.78 | historical left profile-like |
| `jack_london_left_profile` | 1 | 1.00 | 0.00 | 71.8 | -1.14 | larger left profile/turn |
| `bearded_man_cc0` | 3 | 1.00 | 0.00 | 111.8 | 0.43 | historical right moderate |
| `shelley_facing_right` | 3 | 1.00 | 0.00 | 82.0 | 0.67 | right turn |
| `bigfoot_profile` | 4 | 1.00 | 0.00 | 14.0 | 1.52 | small face + profile |
| `bigfoot_mirrored` | 0 | 1.00 | 0.00 | 12.5 | -1.91 | derived mirror; small profile |
| `jemison_border_left` | 2 | **0.61** | **0.386** | 78.0 | 0.05 | face cut by border; black padding in crop |
| `jemison_small` | 2 | 1.00 | 0.00 | 19.0 | 0.06 | derived small face |
| `jemison_tiny` | 2 | 1.00 | 0.00 | 9.4 | 0.03 | derived tiny face |
| `williams_lowres` | 2 | 1.00 | 0.00 | 11.5 | -0.06 | 160×200 derived low-res |
| `truman_glasses` | 2 | 1.00 | 0.00 | 65.8 | -0.07 | low-res source 350×447 |

- Alignment crops for frontal/rotated images are upright and normalized; profile crops preserve profile geometry messy at hair/edge; border case has 38.6% black border; all five templates produce usable 224 aligned crops; no catastrophic transform failures; diagnostics stored privately (`outputs/aligned_*`, `outputs/diagnostic_*`, `outputs/contact_sheet_aligned_crops.png`). **[V]**
- Note: `powell_profile` in original is a full-body historical photograph with small face; `bigfoot_profile` is small; both contribute low-res/profile degradation independent of template math. **[V]**

---

## H. GHOST results by orientation

All 31 target/source full-pipeline battery cases used exact original source embeddings (raw no-L2) and exact target preprocessing; all 9 GHOST outputs were finite; output0 shape `[1,3,256,256]`, range -1.0000..0.9986; host CPU GHOST latency mean 261.9 ms (range 251.9–303.8 ms). Identity metric below is cosine between original ArcFace embedding of the final aligned output face and source embedding (A_landmark blend; note blending with target pixels lowers slightly vs raw crop; visual inspection used as primary quality check). **[V]**

| Orientation / case | Target pose | A_landmark output↔source cosine | Visual quality / classification |
|---|---:|---:|---|
| `frontal_jemison_williams` | 2 | 0.874 | Recognizable source identity on target body/smile; supported |
| `frontal_hadfield_williams` | 2 | 0.812 | Source mustache/facial structure on target; supported/degraded |
| `frontal_aldrin_glenn` | 2 | 0.844 | Source identity + target smile; supported |
| `frontal_jemison_whitson` | 2 | 0.880 | Natural composite; supported |
| `rotated_p45` | 2 | 0.913 | Full rotated image preserved, face orientation correct; supported |
| `rotated_m45` | 2 | 0.915 | Same; supported |
| `space_suit_armstrong` | 2 | 0.898 | Clean composite in space suit/historical lighting; supported |
| `musgrave` | 2 | 0.877 | Clean older/receding-hair case; supported |
| `profile_powell` | 1 | 0.713 | Profile/historical small face; degraded, recognizable partial |
| `profile_myer` | 1 | 0.786 | Historical turn, small face; degraded/usable |
| `profile_jack_london` | 1 | 0.699 | Larger left turn; output face visibly profile-like/ghosted; degraded |
| `pose3_shelley` | 3 | 0.758 | Right turn; degraded but recognizable |
| `pose3_bearded_target` | 3 | 0.812 | Beard/right turn; uncanny beard/hair merge; degraded |
| `source_profile_powell_to_williams` | target 2 | 0.822 | Profile source embedding on frontal target works moderately |
| `source_jack_to_williams` | target 2 | 0.718 | Profile source embedding degraded on frontal target |
| `source_bearded_to_williams` | target 2 | 0.682 | Bearded/pose3 source embedding weak identity retention |
| `profile_bigfoot` | 4 | 0.803 | Target profile/small face output ghostly/warped; **reject/degraded** despite cosine |
| `pose0_bigfoot_mirrored` | 0 | 0.698 | Strong profile target output poor; **reject/degraded** |
| `source_profile_bigfoot_to_williams` | target 2 | 0.757 | Profile source embedding degraded but frontal composite usable |

- **Finding:** on clean frontal images, source identity and target expression/orientation are preserved with natural-looking composites; in-plane rotation/roll is handled correctly; moderate yaw (pose1/3) is degraded and strong profile targets (pose0/4) should be rejected/avoided. Profile faces work better as source embeddings into frontal targets than as target faces for GHOST. Strong profile cosine alone is misleading; visual check mandated rejection. **[V]**
- Full visual results (original/source/aligned/GHOST/no-blend/A/B/C/D/E montages and closeups) stored privately under `phase5.2.2b/outputs/battery/`; inspected interactively. **[V]**

---

## I. Inverse transform and reconstruction

Exact reconstruction path evaluated:

1. Forward alignment matrix `M` maps source full-image pixels → 224×224 aligned crop (`cv2.warpAffine`, bilinear, border 0); `M` is 2×3 similarity.
2. GHOST output0 `[1,3,256,256]` RGB [-1,1] → clamp/denormalize `(y*0.5+0.5)*255` → BGR uint8 256×256 → `cv2.resize(..., (224,224), INTER_LINEAR)` matching original GHOST `get_final_image`.
3. `invM = cv2.invertAffineTransform(M)` maps 224 crop → original full-image coordinates.
4. Face warp: `cv2.warpAffine(swapped224_bgr, invM, (W,H), flags=INTER_LINEAR, borderMode=BORDER_REPLICATE)`.
5. Mask warp: `cv2.warpAffine(mask224_float, invM, (W,H), flags=INTER_LINEAR, borderMode=BORDER_CONSTANT, borderValue=0)`.
6. Composite only where mask alpha >0: `out = round(target*(1-a) + warped_face*a)`; clip 0..255; original non-face pixels untouched.

Verified:
- For all 31 battery cases and A/B/D/E alpha methods, pixels changed outside warped mask = **0** (exact); changed bounding boxes correspond only to mounted face region; non-face background/body/clothes pixels remained bit-identical to target. **[V]**
- Rotated ±15/30/45 targets: output full image preserved rotated canvas; swapped face stayed correctly rotated/aligned with target body; no shift or deformation outside face; aligned crops upright. **[V]**
- Border-cropped target (`jemison_border_left`, crop inside fraction 0.61, black border 0.386): no crash/out-of-bounds; face at image edge partially swapped; altered fraction 0.091 vs 0.024 frontal; visually degraded border artifacts. **[V]**
- Resolution: face region output is limited by GHOST 256×256 crop resized to 224 and inverse-warped; source full-image resolution preserved outside face; no upscaling beyond target coordinates. **[V]**
- No shift/deformation observed on diagnostic original/aligned/GHOST/inverse/final panels; original full-image alignment transform unaffected. **[V]**

---

## J. Blending / composition comparison

All methods used the same target, source embedding, aligned target crop, GHOST output0 and inverse matrix per case across 31 cases. Implementations in private `scripts/pipeline.py`; evaluation categories: full images stored privately, contact sheets/closeups visually inspected.

Methods:
- **`no_blend`**: direct hard paste inside inverse-warped 224 crop rectangle (no face mask/feather).
- **A `A_landmark`**: classical landmark/face-region mask in aligned 224 space: convex hull of mapped face bbox contour points + 5 mapped landmarks; erode 5 px; border fade `2*sigma=10` px; Gaussian blur sigma 5; inverse-warp; alpha blend. Approximate to original GHOST landmark mask; not original 106-point mask.
- **B `B_ellipse`**: ellipse in aligned 224 space fitted to mapped face bbox (axes 0.46×w, 0.50×h); erode 5 px; same border fade/sigma; alpha blend.
- **C `C_seamless`**: OpenCV `seamlessClone` (`NORMAL_CLONE`) on ROI around eroded binary ellipse mask, source = inverse-warped face; paste ROI back.
- **D `D_alpha_rect`**: soft rectangular mask fitted to mapped bbox, sigma 12, no erode/border fade, alpha blend.
- **E `E_color_lum` / `E_color_meanstd`**: color correction in aligned crop on masked region before A-mask alpha blend: LAB L-channel only mean/std match (`lum`) vs all LAB channels mean/std match (`meanstd`).

Quantitative summary across 31 cases (`cos_src` = output-embedding cosine to source; changed fraction of full image; outside-mask changed):

| Method | cos_src min / mean / max | Changed fraction mean (range) | Outside-mask changed | Color ΔE mean (A/B/C/D/E) |
|---|---|---|---|---|
| `no_blend` | 0.769 / 0.875 / 0.925 | 0.0839 (0.0009–0.3229) | n/a (rectangle) | — |
| `A_landmark` | 0.681 / 0.808 / 0.915 | 0.0450 (0.0004–0.1867) | **0 all cases** | 21.24 |
| `B_ellipse` | 0.666 / 0.812 / 0.914 | 0.0451 (0.0004–0.1871) | **0 all cases** | 21.63 |
| `C_seamless` | 0.197 / 0.689 / 0.896 | 0.0368 (0.0003–0.1508) | **135–239,303 pixels nonzero in all 31 cases** | 15.33 |
| `D_alpha_rect` | 0.723 / 0.850 / 0.919 | 0.0634 (0.0006–0.2512) | 0 all cases (mask larger) | 21.37 |
| `E_color_lum` | 0.672 / 0.810 / 0.917 | 0.0455 (0.0004–0.1867) | 0 all cases | 20.84; mean |ΔL| 1.03 vs A 4.11 |
| `E_color_meanstd` | 0.674 / 0.809 / 0.916 | 0.0452 (0.0004–0.1826) | 0 all cases | 20.74; mean |ΔL| 1.04 |

Visual inspection across frontal, glasses, beard, profile, rotation, backlight, uneven light, occlusion, small/low-res, border, historical and space-suit cases:
- `no_blend` shows visible rectangular edge/halo around face (especially Lincoln, Roosevelt, high-contrast backgrounds); rejected.
- A landmark and B ellipse masks both remove hard seams; visually very close across battery; A slightly better worst-case on profile/tiny (min cos 0.681 vs B 0.666), B slightly higher mean; both preserve non-face exactly; A chosen because it follows landmark/face-region shape and aligns with original GHOST landmark-mask concept; B retained as simpler fallback (ellipse fill + blur).
- C `seamlessClone` produces smooth color/edge blending on clean frontal/historical cases and lowest mean color ΔE, but **modifies pixels outside face mask in every case** (ROI Poisson influence; up to 239k px), lowers identity cosine mean to 0.689/min 0.197, can wash/shift facial color/details, requires OpenCV photo module; not chosen for strict non-face preservation/Kotlin-first architecture.
- D alpha rectangle changes 0.0634 mean fraction (larger area including background within rectangle), can still show softened halo; not chosen.
- E_lum improves luminance consistency (mean |ΔL| 4.11→1.03) and slightly raises identity mean vs A (0.810 vs 0.808), preserves non-face exactly, visually subtle/beneficial, no gross artifacts; recommended as optional/default luminance correction. E_meanstd reduces color ΔE slightly more but alters chroma more; not chosen.
- **Chosen technique:** **landmark mask + Gaussian feather alpha blend (A), with luminance-only LAB mean/std correction on the masked face (E_lum) recommended by default for lighting mismatch; optional toggle / A-without-correction fallback.** Parameters: erode 5 px at 224, sigma 5, border fade 10 px (validated experimentally; not universal constants). **[V]**

---

## K. Color correction

- Implemented only on aligned masked face region (224 crop) before inverse warp:
  - **Luminance-only (`E_lum`):** convert swapped and target aligned crops to CIE LAB; compute L mean/std over mask >0.5; `L' = (L - mean_s) * (std_t/std_s) + mean_t`; keep a/b chroma; clip 0..255; convert back BGR.
  - **Mean/std (`E_color_meanstd`):** same for L,a,b.
- Quantitative results across 31 cases: target-match mean colors ΔE reduced from A 21.24 to E_lum 20.84 / E_ms 20.74; mean |ΔL| reduced from A 4.11 / B 4.30 to **~1.03** for both E variants; output-source identity cosine mean A 0.808 / E_lum 0.810 / E_ms 0.809 (min A 0.681 / E_lum 0.672 / E_ms 0.674) — no systematic identity destruction. Visual closeups show subtle brightness/tone matching, no new gross artifacts; E_ms chroma shifts slightly more. Non-face pixels remain exact 0 changes because correction is inside face mask.
- Recommendation: default **luminance-only** correction with fallback A-no-correction; do not use aggressive/chroma-wide transfer; implementable in Kotlin (LAB/simple luminance transform) or OpenCV Android if later approved. No universal threshold/perfect color model claimed. **[V]/[E]**

---

## L. Difficult cases and supported/degraded/reject policy

| Case | Authorized example | Observed result | Classification / policy |
|---|---|---|---|
| Clean frontal | `williams_target`, `glenn_target`, `armstrong_pose`, `musgrave` | Identity/expression/orientation preserved; clean blend; supported | **Supported** |
| In-plane rotation / vertical tilt ±15–45° | derived `williams_rot_*` | Detected pose2; aligned upright; full rotated image preserved; supported | **Supported** (in-plane roll up to ±45 tested; >45 untested) |
| Moderate yaw (pose1/3) | `myer`, `powell`, `jack_london`, `shelley`, `bearded_man_cc0` | Detected/aligned; identity partially retained; profile-like/ghosty output; degraded | **Degraded** (owner review; strong yaw unsupported) |
| Strong profile (pose0/4) | `bigfoot_profile`, `bigfoot_mirrored` | Output face ghosted/warped; poor geometry; reject/degraded | **Reject / avoid** (do not claim support) |
| Glasses | `roosevelt_glasses`, `gandhi_glasses`, `truman_glasses` | Detection/alignment okay; GHOST removes/ghosts frames/eyes/mouth; unnatural eyes/mouth | **Degraded** (manual review; no automatic glasses detector) |
| Beard / facial hair | `lincoln_*`, `bearded_man_cc0`, `hadfield_a` source | Beard/hair merges/uncanny texture; source identity still partially readable | **Degraded** |
| Fringe/hair/receding hair | `musgrave`, historical portraits | Hairline/edge artifacts; general composite usable | **Degraded / supported with artifacts** |
| Mask occlusion | derived `williams_mask_occlusion` | GHOST synthesizes over mask; mask remnants/smudged lower face; absurd result | **Reject / avoid** (no segmentation model available; owner review/policy) |
| Hand occlusion | derived `williams_hand_occlusion` | Hand overlay smeared/merged; weird cheek/chin | **Reject / avoid** |
| Partial/border-cropped | derived `jemison_border_left` (inside 0.61, black 0.386) | Face cut at edge, partial swapped, border artifacts; no crash | **Degraded / reject if crop coverage too low** (propose coverage guard ~<0.75 configurable, validate) |
| Small face | derived `jemison_small` eye 19 px; crew faces 28–39 px | Small blurry faces; group outputs ghostly but processed; degraded | **Degraded** (propose min eye-distance guard ~16–20 px configurable; validate on device) |
| Tiny / very low res | `jemison_tiny` eye 9.4 px; `williams_lowres` eye 11.5 px | Blurry/ghostly faces; output absurd if used in UI | **Reject** below configurable min (empirically ~15 px eye distance) |
| Low-res historical source | `truman_glasses` 350×447 | Glasses/low-res; blur; degraded | **Degraded** |
| Uneven light / backlight | derived `williams_uneven_light`, `williams_backlight` | Full pipeline finite; output matches dark/uneven lighting; E_lum helps luminance; no crash | **Supported/degraded** with color correction |
| No face | `aldrin_b` | Both detectors find none | **Reject** (`NoFacesDetected`) |
| Degenerate alignment / failure | simulated per-face failure / non-finite guard | Skip individual face; continue others; all fail → error | **Reject individual face** |

- **No automatic glasses/beard/mask/hand/quality detector is added** (no new model justified); policy must be conservative and user/owner-visible, with automatic guards for no face, degenerate transform, very small/cropped faces (configurable thresholds), and explicit degraded/reject warnings otherwise. Avoid replacing faces when alignment/occlusion checks fail rather than showing absurd results. **[V]/[P]**

---

## M. Multi-face

Private tests (`run_multiface.py`):

| Image | Faces detected/processed | Deterministic order repeat | Pairwise mask overlap fraction | Changed outside union mask | Per-face output↔source cosine | Simulated skip face1 |
|---|---:|---|---:|---:|---:|---|
| `two_faces_authorized` (derived Jemison+Hadfield) | 2/2 | true | 0.0 | 0 | 0.886–0.945 | processed [0] only; face1 untouched |
| `sts47_crew` | 7/7 | true | 0.0 all pairs | 0 | 0.838–0.927 | processed [0,2,3,4,5,6] |
| `iss072_crew` | 7/7 | true | 0.0 all pairs | 0 | 0.823–0.899 | processed [0,2,3,4,5,6] |
| `sts80_breakfast` | 5/5 | true | 0.0 all pairs | 0 | 0.844–0.890 | processed [0,2,3,4] |

- Deterministic order: score descending, then bbox top y, then left x; repeat runs produced bit-identical outputs in all four cases. Each face used its own `M`, inverse transform, mask and cascade composition into same output image; masks were pairwise disjoint (overlap 0.0); pixels outside union masks unchanged (0). Sequential processing reused one GHOST session (no multiple model copies); total host CPU time 1.0 s (2 faces), 3.19–3.22 s (7 faces), 2.31 s (5 faces) including detection/embedding/blending/I/O on host; not phone benchmark. **[V]**
- Visual: `two_faces_authorized` results visually good (both faces swapped to same source identity; skip test leaves second face unchanged); crew photos have small faces (~28–39 px eye distance) → degraded/ghostly quality but structurally valid; masks isolated; group outputs inspected privately. **[V]**
- Proposed 1–10 faces strategy: detect all faces (single detector pass), sort deterministic, cap at 10 (original web MAX_FACES=10), select one source embedding uniformly once per job, reuse same single GHOST session, iterate sequentially: align → validate/degenerate guard → GHOST → blend into current mutable output at ROI; release per-face buffers; on per-face failure log/skip and continue; if no faces or all failed return typed error; never duplicate session/model; progress per face `i/n`; accumulated composition ensures later faces only affect own mask; no parallel faces (memory/thermal). **[E]**

---

## N. 27 portraits / 13 effects investigation (original web repo read-only)

Read-only inspection of `~/proyectos/kirkify.me-main` at `b0eba76…`: all 27 JPEGs, total 8,877,294 B; no files copied; **no embeddings generated**. `beasts` README claim: “images are from Wikimedia Commons (CC BY-SA)” but no file page/author/version/attribution record; other dirs have no licences/source URLs. **[V]/[DT]**

| Effect | File | Dimensions | Bytes | Metadata / provenance hints | Rights / private-use status |
|---|---|---:|---:|---|---|
| kirk | `kirks/kirk_0.jpg` | 2454×3274 | 3,951,927 | EXIF Artist/Copyright `Gage Skidmore`, Canon EOS 5D IV, Photoshop 7, 2024; GPSInfo | **NO VERIFICADO**; photographer metadata only, no licence/release |
| kirk | `kirks/kirk_1.jpg` | 474×355 | 15,709 | no metadata | **NO VERIFICADO** |
| kirk | `kirks/kirk_2.jpg` | 474×553 | 33,741 | no metadata | **NO VERIFICADO** |
| beast | `beasts/beast_0.jpg` | 2136×2847 | 651,498 | no metadata; README Wikimedia CC BY-SA claim only | **NO VERIFICADO** (no file page/author/version) |
| beast | `beasts/beast_1.jpg` | 838×1017 | 122,287 | no metadata | **NO VERIFICADO** |
| beast | `beasts/beast_2.jpg` | 534×712 | 55,347 | no metadata | **NO VERIFICADO** |
| tamames | `tamames/tamames_0.jpg` | 700×875 | 71,291 | no metadata | **NO VERIFICADO** |
| speed | `speed/speed_0.jpg` | 800×1200 | 217,783 | no metadata | **NO VERIFICADO** |
| speed | `speed/speed_1.jpg` | 800×1200 | 213,601 | no metadata | **NO VERIFICADO** |
| speed | `speed/speed_2.jpg` | 800×1200 | 192,271 | no metadata | **NO VERIFICADO** |
| willyrex | `willyrex/willyrex_0.jpg` | 1080×1350 | 507,523 | no metadata; commit b0eba76 | **NO VERIFICADO** |
| willyrex | `willyrex/willyrex_1.jpg` | 990×557 | 211,865 | EXIF Artist `Picasa`, Photoshop CC 2017 2019 | **NO VERIFICADO** |
| willyrex | `willyrex/willyrex_2.jpg` | 640×640 | 123,619 | EXIF Software `Google` | **NO VERIFICADO** |
| willyrex | `willyrex/willyrex_3.jpg` | 1200×675 | 66,379 | no metadata | **NO VERIFICADO** |
| willyrex | `willyrex/willyrex_4.jpg` | 1920×1080 | 232,401 | no metadata | **NO VERIFICADO** |
| netanyahu | `netanyahu/netanyahu_0.jpg` | 883×1200 | 187,043 | no metadata | **NO VERIFICADO** |
| netanyahu | `netanyahu/netanyahu_1.jpg` | 900×1200 | 179,114 | no metadata | **NO VERIFICADO** |
| netanyahu | `netanyahu/netanyahu_2.jpg` | 824×1200 | 175,335 | no metadata | **NO VERIFICADO** |
| vegeta777 | `vegeta777/vegeta777_0.jpg` | 960×1200 | 166,023 | no metadata | **NO VERIFICADO** |
| vinicius | `vinicius/vinicius_0.jpg` | 800×1200 | 170,195 | no metadata | **NO VERIFICADO** |
| vinicius | `vinicius/vinicius_1.jpg` | 835×1200 | 184,432 | no metadata | **NO VERIFICADO** |
| vinicius | `vinicius/vinicius_2.jpg` | 800×1200 | 265,058 | no metadata | **NO VERIFICADO** |
| yamal | `yamal/yamal_0.jpg` | 558×783 | 128,600 | EXIF Canon EOS R6m2, 2025; blank Artist/Copyright, GPSInfo | **NO VERIFICADO** |
| rosalia | `rosalia/rosalia_0.jpg` | 1280×2117 | 575,558 | no metadata | **NO VERIFICADO** |
| elonmusk | `elonmusk/elonmusk_0.jpg` | 377×503 | 123,139 | EXIF Canon EOS 5D III, Photoshop 2018, GPSInfo | **NO VERIFICADO** |
| rubius | `rubius/rubius_0.jpg` | 380×507 | 17,617 | no metadata | **NO VERIFICADO** |
| listo | `listo/listo_0.jpg` | 540×360 | 37,938 | commit message “provided listo.png”; no source/licence | **NO VERIFICADO** |

- Public GitHub visibility is not a licence grant; all 27 remain rights-unverified/pending. Keep them outside public Android repo/public APK/CI and do not generate final embeddings until owner accepts risk or clears/replaces assets. Architecture allows owned/authorized replacements through the same `EffectSpec` ID/count/embedding dataset without pipeline changes; replacement changes named identity and requires manifest regeneration. **[V]/[DT]/[P]**

---

## O. Proposed Android architecture (concrete contracts; not implemented)

Keep single module/manual DI; no production code this phase. Logical components (reuse existing Phase 5.1 model store/hash/OR2 1.28 CPU; **no ArcFace in APK**):

| Component | Responsibility / contract | Inputs → outputs | Errors / lifecycle / release |
|---|---|---|---|
| **FaceDetectionEngine** | Single detector session (later approved detector; experiment used original SCRFD; YuNet not approved). Preprocess/resize, detect, sort deterministic score desc/y/x, cap 10. | `ImagePixels(width,height,ARGB/RGB)` → `DetectionResult(List<DetectedFace(order, box, score, landmarks5)>)` | `DetectorFailed`, `OutOfMemory`; lazily loaded off main; close result/tensors in `finally`; no per-face session copies. |
| **FaceAlignmentEngine** | Pure Kotlin geometry: exact InsightFace 0.2.1 five-template selection (`estimate_norm(mode='None')`), similarity solve, 224×224 bilinear border-0 warp, 256 resize, inverse matrix, mapped landmarks/bbox, coverage/eye-distance/degenerate checks. | `ImagePixels + DetectedFace` → `AlignedFace(crop224Rgb, target256Rgb/RGBbytes, M224, invM224, templateIndex, alignedLandmarks, cropCoverage, eyeDistancePx, alignmentError)` | `AlignmentFailed`, `OutOfMemory`; per-face buffer owned by processor; released after blend; no QR/OpenCV requirement if pure Kotlin; benchmark before commit. |
| **FaceSwapEngine** | Wraps single ORT 1.28 CPU GHOST session: validate input shapes/finite; convert RGB `(c/255-0.5)/0.5` NCHW; `session.run(inputs, setOf("0"))`; denormalize `(y*0.5+0.5)*255` RGB→`GeneratedFace256`; release inputs/result in `finally`. | `AlignedFace.target256 + SourceEmbedding(512 float32 raw)` → `GeneratedFace256(RGB256)` | `InvalidInput`, `InferenceFailed`, `OutOfMemory`, `SessionClosed`; blocking run not interruptible; cancellation checked between faces/stages; never copies outputs1–8. |
| **FaceBlendEngine** | Pure Kotlin/OpenCV ops: build landmark mask in 224 (hull/bbox+5 landmarks), erode/feather/border fade; optional luminance-only LAB correction on masked crop; resize 256→224; inverse warp ROI (`BORDER_REPLICATE` face, const-0 mask); alpha blend into mutable output only inside mask; verify unchanged outside mask. | `MutableOutputPixels + GeneratedFace256 + AlignedFace + BlendConfig(maskMode, sigma, erode, colorMode)` → `CompositeResult(maskFull?, changedBounds)` | `BlendFailed`, `InvalidDimensions`; no extra segmentation model; ROI operations avoid full-size float buffers; mask/buffers released after face; no color correction outside mask. |
| **ModelRepository** | Verify/install private files (GHOST size/SHA-256; detector if selected; private effect embeddings manifest) using existing `GhostModelStore`/`Sha256`; no network. | private assets → `VerifiedAsset(file,size,sha)` | `ModelNotConfigured`, `ModelMissing`, `ModelIntegrityMismatch`, `InsufficientStorage`, `OutOfMemory`; streaming hash; temp cleanup `finally`; weight-free CI/default fails closed. |
| **EffectRepository** | Load validated private `EffectSpec` embedding dataset (13 effect IDs; source embeddings 512 little-endian float32 raw; counts mapping 3/3/1/3/5/3/1/3/1/1/1/1/1 = 27; 55,296 B raw vectors + versioned manifest/SHA-256); no portrait images required; replacements/authorized assets update manifest without pipeline changes. | manifest file → `EffectEmbeddingSet(effectId, List<FloatArray(512)>)` | `EffectUnavailable`, `InvalidManifest`, `OutOfMemory`; uniform random source selection once per job using injectable RNG; same source all faces; no fallback effect; **not generated in this phase**. |
| **LocalInferenceRuntime** | Owns `OrtEnvironment` singleton + lazy single GHOST session (and detector session later); serializes `run` with Mutex; config threads/arena as Phase 5.1; cancel does not close session; explicit close on shutdown. | runtime config + verified files → sessions | `RuntimeInitFailed`, `ModelLoadFailed`, `SessionClosed`, `OutOfMemory`; lazy off-main; one GHOST copy; no ArcFace loaded simultaneously. |
| **LocalPhotoProcessor** | Orchestrator behind domain interface; load effect/random embedding; detect; per-face sequential align→swap→blend; while output bitmap; write JPEG temp→atomic rename; cleanup `finally`; real stage progress/cancellation; max 10 faces; skip per-face failures; return counts. | `PreparedPhoto(path,width,height) + effectId` → `ProcessedPhoto(outputPath,width,height,effectId,facesDetected,facesSwapped,facesSkipped)` | Typed `LocalProcessingError` (`ModelNotConfigured`, `ModelIntegrity`, `EffectUnavailable`, `NoFacesDetected`, `NoUsableFace`, `DetectorFailed`, `AlignmentFailed`, `InferenceFailed`, `OutOfMemory`, `StorageFailure`, `InvalidInput`); cancellation rethrows/deletes temp; no fake result/progress. |

- **Data contracts owned/released:** `ImagePixels` (ARGB_8888 bitmap or int/byte buffer bounded ≤2560 px by existing PhotoPreparer), `Landmarks5`, `Affine2x3`, `AlignedFace`, `GeneratedFace256`, `FaceMask` (224 float/byte), `CompositeResult`, `EffectSpec`/`SourceEmbedding`, `ProcessedPhoto`, `PipelineStage` (`LoadingAssets`, `Detecting`, `SwappingFace(i,n)`, `BlendingFace(i,n)`, `Saving`). Bitmaps/intermediates released in `finally`; mutable output bitmap single copy; input prepared JPEG untouched.
- **Cancellation/progress:** check `ensureActive()` before model load, detection, each face/stage, before save; ORT native run non-interruptible; real stage events only; no fake percentage. **Temp files:** only output `.tmp` in app-private cache with atomic rename; delete on error/cancel; existing PhotoPreparer cleanup retained.
- **No new network/HTTP removal/Android dependencies** in this phase; future UI wiring/HTTP removal deferred.

---

## P. Performance / memory analysis

**Host CPU measurements (not phone/emulator evidence; AMD Ryzen 5 PRO 5675U 12 threads, no CUDA, ORT 1.32 CPU 4 threads, ArcFace PyTorch CPU):**

| Stage (host, median unless noted) | Time |
|---|---:|
| SCRFD detection (target / source) | ~122 ms / ~155 ms (source outlier 455 ms) |
| Original ArcFace source embedding (host PyTorch CPU; **not in final APK if precomputed**) | ~184 ms (range 117–203 ms) |
| Target alignment + 256 resize/preprocess | ~33 ms |
| GHOST ONNX inference (battery mean/min/max) | 261.9 ms (251.9–303.8 ms) |
| Landmark mask build + feather | ~1.2 ms |
| Inverse warp + alpha blend (A, full-size prototype) | ~26.9 ms |
| No-blend hard paste | ~9.6 ms |
| `seamlessClone` ROI | ~12.0 ms |
| Luminance color correction + warp + blend | ~26.0 ms |
| Full battery case including I/O/save (host) | mean 2.12 s (1.6–2.74 s) |

- Model/asset sizes: GHOST 514,902,950 B (~491 MiB); ArcFace 261,223,796 B (~249 MiB) **not in final APK if offline precomputed**; SCRFD detector experiment 16,923,827 B; YuNet candidate 232,589 B (not approved); 27 embeddings target format 55,296 B + manifest. Android storage estimate with private APK unchanged from Phase 5.2.1: ~0.91 GB persistent + ~515 MB extraction free space; no final packaging this phase. **[V]**
- Android memory considerations: existing emulator PSS ~948–973 MB after synthetic GHOST inference (Phase 5.1.1; not phone); real pipeline additional full-image bitmaps/output: prepared target ≤2560 px ARGB_8888 = 25 MiB; output copy 25 MiB; prototype full-size float warped face/mask would cost tens–hundreds MiB on large images — **Android implementation must warp/blend ROI-only in-place, not allocate full-size float arrays**; per-face aligned 224/256/mask/tensor buffers <~2 MiB; avoid holding multiple full-size copies; recycle intermediates; sequential faces; single GHOST session; selective output0 0.75 MiB; no ArcFace model on device; low-RAM strategy: lazy load once, ROI blend, sequential with per-face release, OOM mapping, storage preflight, no parallel faces; no quantization/FP16/NNAPI claims.
- Do not set final Android minimum requirements until physical ARM64 device benchmarks (cold/warm load, PSS/RSS, per-face latency, 10-face thermal/battery/storage); emulator results are not phone evidence and GPU/CUDA absent here. **[V]/[P]**

---

## Q. Limitations

1. **No CUDA/RTX GPU:** CPU-only host; original GHOST GPU fp16 path not measured; host timings are not Android/phone timings.
2. **Authorized image set limited:** NASA + historical LOC/Gardner/Brady/MET public-domain/CC0 portraits, mostly Western historical/astronaut subjects; no owner-provided images; no natural authorized photos for face mask, hand occlusion, true backlight/uneven lighting, or exact 15°/30°/45° yaw categories; these difficult cases are derived transformations, documented; no AI-generated portrait replacements.
3. **Pose0 natural photo absent:** only derived mirrored profile and historical print selected pose0; pose4 example is small profile face; unmirrored left/right profile validation with larger authorized photos remains future.
4. **Original 106-point mask not reproduced:** MXNet 2d106det not installed; classical landmark/ellipse masks are approximations, not original GHOST mask; original adaptive eyebrow/erode logic not reproduced.
5. **No automatic difficult-case detection:** glasses/beard/mask/hand/occlusion/quality classification is manual/observed; no segmentation/occlusion model added; production needs policy/manual review/thresholds owner approval.
6. **Visual validation subjective:** single AI-agent visual inspection of private montages/closeups; no human MOS/perceptual study; metrics identity cosine & color ΔE are supporting only.
7. **Multi-face max tested 7 faces:** 1–10 strategy proposed; 8–10 face performance/memory untested; group small-face quality degraded.
8. **No Android/emulator/phone runtime test:** no Android pipeline/APK/ORT Android change; no Android memory/latency/thermal measurements; Android implementation must avoid full-size float prototype buffers.
9. **27 portraits/rights unresolved:** all NO VERIFICADO; no embeddings generated; cannot publish/copy; owner must clear/replace/accept private risk.
10. **Legal/licence caveats remain:** GHOST generator/ArcFace/detector/portrait uncertainties from Phase 4.1/4.2/5.2.2A; private personal experiment only; no public/commercial permission; no rightsholder contact.
11. **Derived-model/transform caveats:** Pose template/angle labels approximate, not ground truth; original GHOST mask/color behavior not fully reproduced; seamlessClone comparison is host OpenCV 5.1 NORMAL_CLONE only.

---

## R. Pending decisions

| ID | Decision needed | Recommendation/status |
|---|---|---|
| R1 | Production detector choice: original SCRFD (profile good, InsightFace non-commercial/16.9 MB) vs YuNet (MIT file/232 KB but profile misses/occlusion/extra face) vs other | Keep SCRFD for experiments; before Android choose after licence/performance/testing; if YuNet, require fixes/validation for profiles/occlusion/group count; no MediaPipe without strong justification. |
| R2 | Primary blend/color config | Recommend A landmark mask + luminance-only LAB correction (E_lum) default with toggle; B ellipse fallback; no seamlessClone/D/no_blend. Owner approval needed for color-correction default. |
| R3 | Difficult-case rejection policy/thresholds | Propose reject no-face/degenerate/strong profile(0/4)/mask/hand/tiny(<~15px eye dist)/severe border crop(<~0.75 coverage); degraded warnings for moderate yaw, glasses, beard, small/group faces, low-res; thresholds configurable/pending validation; accept manual review vs auto-reject. |
| R4 | 27 portraits rights/replacements | All NO VERIFICADO; owner accepts private risk or replaces with owned/consented/licensed portraits; architecture supports replacement via `EffectSpec` without pipeline changes; no final embeddings until approved. |
| R5 | Kotlin vs OpenCV Android implementation | Recommend pure Kotlin geometry/mask/blur/alpha/LAB-luminance (no new native dependency); benchmark on Android; add OpenCV only if needed for performance/quality. |
| R6 | Detector/encoder/portrait private packaging & embedding manifest version | Private Gradle/private assets only; no public weights/portraits; versioned manifest with SHA-256/counts; no final 27 embeddings yet. |
| R7 | Device floor/memory/latency/thermal targets | Defer until physical ARM64 benchmarks; no minimum requirements from host/emulator data; plan 8 GB/6 GB/≤4 GB classes from Phase 5.2.1 remain tentative. |
| R8 | UI integration / HTTP removal / 13-effect pipeline phase | Separate later authorization; not in Phase 5.2.2B; current Android remains untouched. |

---

## S. Acceptance criteria

**Phase 5.2.2B achieved (experimental validation scope):**

- [x] Original 0.2.1 five templates reproduced from exact source; order/direction verified geometrically and with images; all five template branches selected/validated (pose0 via derived mirror + print caveat documented).
- [x] Detector comparison/landmark compatibility: SCRFD vs YuNet; 5-point order compatible with every template; YuNet profile/occultation issues documented; no MediaPipe/second runtime added.
- [x] Alignment validated across frontal, rotated/vertical tilt ±15/30/45°, moderate yaw, profile (degraded/reject), border/small/low-res/derived difficult cases; diagnostics private.
- [x] GHOST run with real original ArcFace embeddings across 31 full-pipeline cases; all outputs finite; identity/quality per orientation recorded; visual inspection done on full images; not just crops.
- [x] Inverse transform math/implementation validated; non-face pixels exact unchanged for alpha methods (outside-mask changed 0 all cases); border/rotation handled; no shift/deformation outside face.
- [x] A/B/C/D/E blending comparison across 31 varied cases with visual inspection + metrics; chosen technique justified; non-face preservation and identity tradeoffs documented.
- [x] Color correction luminance/mean-std evaluated; chosen luminance-only; no aggressive identity destruction.
- [x] Difficult cases classified supported/degraded/reject; multi-face tested deterministic/isolated/cumulative/skip; 1–10 strategy proposed; no multiple GHOST copies.
- [x] 27 original web portraits audited read-only; all NO VERIFICADO; no files copied, no final embeddings generated.
- [x] Concrete Android component/data contracts, errors/cancellation/progress/resource release/memory/host timing documented; no Android code/deps/APK/HTTP/ORT/web changes.
- [x] Report/README docs only; no weights/images/embeddings in repo/CI; scripts/private data outside Git.

**Not claimed / future Android acceptance still required:** automatic occlusion/quality detection, strong-profile support, production visual PASS on owner photos, Android native/emulator performance/memory/thermal, final 27 embeddings/private manifest, UI/HTTP removal, legal clearance. **Overall status: PASS for Phase 5.2.2B experimental validation with documented degraded/reject limitations.**

---

## T. Later implementation plan (not started; requires explicit authorization)

1. **Stop here; owner review/approval** of R1–R8, especially detector licence choice, blend/color default, reject/degrade policy/thresholds, and 27-portrait rights/replacements. No final 27 embeddings/models packaged yet.
2. **Only after explicit authorization for a later implementation phase:**
   - Freeze alignment math from exact 0.2.1 five templates + similarity solver; implement `FaceAlignmentEngine` with pure Kotlin tests for all five pose templates, roll ±45°, degenerate/border/low-res guards, exact matrices/crop/inverse.
   - Implement chosen `FaceBlendEngine` (landmark mask, erode 5/sigma 5/border fade 10 configurable, ROI-only inverse warp/alpha, luminance-only LAB correction optional/default) and golden tests: non-face pixels unchanged, rotated/border cases, color correction no-op outside mask; avoid full-size float arrays.
   - Implement `FaceDetectionEngine` after detector approval (SCRFD or YuNet with profile/occlusion remediation; no new runtime without approval); validate 5-point order/pose selection against all five templates.
   - Implement `FaceSwapEngine`/`LocalInferenceRuntime` with existing ORT Android 1.28 CPU, single session, selective output `"0"`, cleanup/release, OOM handling; implement `ModelRepository`/`EffectRepository` private verified assets + manifest format (do not generate final 27 embeddings until owner approves portraits/rights); `EffectSpec` allows authorized replacement assets without pipeline changes.
   - Implement `LocalPhotoProcessor` orchestrator: deterministic order/max 10 faces/sequential same source/random once, per-face failure skip/reject policy, real progress, cancellation, atomic temp output/cleanup; behind domain interface; UI wiring/HTTP removal only in a later separately authorized phase.
   - Tests: JVM geometry/blend/orchestrator/mock fakes; emulator connected tests with private assets/authorized images (model-dependent skipped in default/CI); visual review on owner/authorized diverse images including unmirrored profiles, glasses/beard/occlusion/border/low-res; record emulator-only measurements.
   - Physical ARM64 benchmarks: cold/warm load, 1/5/10-face latency p50/p90, PSS/RSS, thermal/battery, storage; do not claim phone performance before this; update docs/ADRs/licence notices; keep weights/portraits/embeddings private outside Git; CI weight-free; stop before next phase.

---

## Evidence / command summary

```text
Android repo initial: ~/proyectos/kirkify-android @ fa0504a463b5e87a13573861cf957ce95856d432, clean
Web repo initial/unchanged: ~/proyectos/kirkify.me-main @ b0eba76df9042b8adf60354ac1fd3e9a444d7ac6, clean
Private GHOST: ~/models/kirkify/ghost/ghost_1_256.onnx @ sha256 4eac2802...b3e924, 514,902,950 B
Private ArcFace: ~/models/kirkify/arcface/backbone.pth @ sha256 a566a623...8109b, 261,223,796 B

Host: Linux Mint 22.3 / Ryzen 5 PRO 5675U 12 threads / 30 GiB / no NVIDIA GPU, torch 2.15.0+cpu CUDA False
Python 3.12.3, ORT 1.32.0 CPU, OpenCV 5.1.0, NumPy 2.5.5, SciPy 1.18.1, scikit-image 0.26.0, Pillow 13.0.0

Private experiment scripts (not in repo):
~/models/kirkify/experiments/phase5.2.2b/scripts/{common_b,yunet_test,make_derived_images,run_alignment_diagnostics,pipeline,run_pipeline_battery,run_multiface,inspect_web_portraits}.py
Private logs/results: ~/models/kirkify/experiments/phase5.2.2b/logs/
Private images/outputs/derived: ~/models/kirkify/experiments/phase5.2.2b/{images,outputs,derived}/
Private YuNet candidate: ~/models/kirkify/experiments/phase5.2.2b/models/yunet/face_detection_yunet_2023mar.onnx (232,589 B, sha 8f2383e4...)

Evidence files:
alignment: logs/alignment_results.json, logs/alignment_diagnostics_run.txt, outputs/aligned_*, outputs/diagnostic_*
detector: logs/yunet_vs_scrfd.json, logs/yunet_test_run.txt
battery: logs/pipeline_battery_results.json, logs/summary_methods.txt, logs/summary_methods.json, outputs/battery/*__montage.jpg/*__closeup_methods.jpg
multiface: logs/multiface_results.json, logs/multiface_run.txt, outputs/multiface/*
timing: logs/host_timing.txt
portraits: logs/web_portraits_audit.json, logs/web_portraits_audit_run.txt

Safety checks (final):
git -C ~/proyectos/kirkify-android status --short
git -C ~/proyectos/kirkify-android diff --check
find ~/proyectos/kirkify-android -path '*/.git' -prune -o -type f \( -iname '*.onnx' -o -iname '*.pth' -o -iname '*.f32' -o -iname '*.npy' -o -iname '*.jpg' -o -iname '*.png' \) -print
git -C ~/proyectos/kirkify.me-main status --short
sha256sum ~/models/kirkify/ghost/ghost_1_256.onnx ~/models/kirkify/arcface/backbone.pth
```
