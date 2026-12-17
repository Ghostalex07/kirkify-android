# Phase 5.10 — Identity Improvement (Deterministic `mean_raw` + Advanced Model Research)

**Date:** 2026-12-17  
**Branch:** `phase5.10-identity-improvement` (base `17c0826`, not merged)  
**Status:** Experimental implementation and research complete on the dedicated branch; **awaiting owner approval before any merge or promotion to main**.  
**Decision:** **CONDITIONAL GO** for deterministic `mean_raw` and the private experimental APK, conditional on owner visual review and photo replacement; **NO-GO** for integrating any currently tested alternative generator model or for production fine-tuning at this stage.

---

## 0. Scope, guardrails and what was actually done

- Work was done only on branch `phase5.10-identity-improvement` in `kirkify-android`; `main` was not modified, merged or force-pushed.
- PHP/Node web repository `kirkify.me-main` was read-only reference only (`b0eba76`); no web repo changes.
- All private photos, reconstructed embeddings, downloaded models, experiment scripts/logs/contact sheets, bundles and APKs remain **outside Git** under `~/models/kirkify/experiments/phase5.10/` (and the private phase 5.10 bundle directories). Only source code, tests and this report are in Git.
- Original production bundle `~/models/kirkify/phase5.5-all-effects-beta-bundle/` and stable Phase 5.5 APK were **not modified** (hashes in section 2.4).
- No new photos were invented, substituted or downloaded. Photos not present in the existing web source set remain an explicit user-supplied requirement (section 9).
- No production-generated/CC-licensed photos were fetched at scale; no paywall/licence restrictions were bypassed.
- No alternative generative model was integrated, trained or fine-tuned in the app. The only runtime production-path change on this branch is deterministic raw-mean source embedding selection.
- All numeric results below were measured in this phase; paths to private logs/evidence are listed in section 12. Where visual/human inspection disagrees with automatic metrics, it is stated explicitly.

---

## 1. Executive summary and decision

1. **Why the 13 characters are still not sufficiently recognizable:** the dominant ceiling is the 1-block GHOST-1 generator at 256 px, not just the embedding. Even with the best embedding strategy, GHOST-1 visually tends to converge toward a generic target-like face; ArcFace cosine is high (~0.89) while human recognition of the intended person remains weak. Source-photo quality is the second bottleneck: 7/13 characters have only one photo and 10/27 source files are LOW_QUALITY (including 4 of the 7 single-photo characters).
2. **Effect of `mean_raw`:** deterministic raw mean (no L2 normalization) is the best embedding strategy tested. Across 13 characters × 9 held-out targets (117 rows/strategy), `mean_raw` raises output-to-cast centroid cosine from **0.863 → 0.891** and identity margin from **0.715 → 0.731** versus the best single photo (`best_single_quality`), and improves every multi-source character. Visual contact sheets show more stable, less noisy outputs than single-photo picks, but the improvement is **moderate, not a transformation**: it does not make single-photo/weak characters recognizable by humans and does not remove the GHOST-1 ceiling. Re-normalizing the mean to a matched raw norm was marginally higher automatically (0.892/0.733) but not visually different enough to justify extra divergence from plain deterministic mean; unit L2 normalization remains destructive (Phase 5.9).
3. **Most urgent photo needs:** `rubius`, `listo`, `yamal`, `vegeta777` (single LOW_QUALITY source each, replacing existing photos) and `willyrex` (only 1 ACCEPTABLE of 5; 4 LOW_QUALITY). `tamames`, `rosalia`, `elonmusk` need additional photos despite usable single sources; `vinicius` only has 2 usable photos (`_0` rejected, 0 faces); `kirk`, `beast`, `speed` need cleaner replacements/supplements. `netanyahu` is the best-covered character and can stay as is. Exact request list is in section 9.
4. **Alternative models beyond GHOST-1:** 5 alternative ONNX generators (AlphaFace, HyperSwap 1a, UniFace, HifiFace-unofficial, SimSwap-unofficial-512) were downloaded privately, I/O-verified and benchmarked under canonical FaceFusion preprocessing on the same 13 characters × 5 held-out targets (65 rows/model) against GHOST-1/2/3. **None surpasses GHOST-1**: every alternative collapsed identity (centroid 0.349–0.640 vs GHOST-1 0.891) and visually looked generic/target-like, often more feminine/generic than GHOST-1 despite being sharper (SimSwap-512 sharpness 337 vs 116). GHOST-2/3 are drop-in but give only marginal automatic movement and no human-recognizability solution; GHOST-3 is worse. Alternative licences also block production (Non-Commercial, ResearchRAIL, Unknown/None).
5. **Model with most potential to surpass GHOST-1:** among models actually tested, **GHOST-2** is the only near-drop-in with a small metric/sharpness gain (centroid 0.896, margin 0.739, sharpness 144, Apache-2.0, +213 MB model, ~1.6× CPU latency), but it is **not** a recognizability solution and is not recommended for integration now. Among broader research-only candidates, **DreamID-V** (ByteDance, Apache-2.0 repo/weights tag, diffusion transformer 1.3B/14B Wan-based, 480P/720P, 20-step GPU) is the most promising direction to research next, but it is far outside current native Android offline/CPU feasibility; **VFace/REFace** and **LivingSwap** are GPU-heavy and/or non-commercial. No untested model is claimed to beat GHOST-1.
6. **Training/fine-tuning viability:** not viable/recommended now. The dataset has 13 identities with 1–5 photos each (27 files total, 26 usable embeddings), no consent/rights clearance for redistribution/training, and no GPU training environment evaluated. Fine-tuning GHOST or a diffusion model on this data would overfit, risk licence/source-rights issues, and is not justified before photo capture and licensing. A future fine-tune would need ≥100–300 high-resolution, consented, identity-diverse images per character, GPU compute, held-out human evaluation and explicit rights review.
7. **Android feasibility/cost:** the chosen `mean_raw` change adds zero model/dependency cost; private experimental APK is 409,859,631 B (13 single vectors, 26,624 B embeddings vs 53,248 B before), fully offline, ARM64+x86_64 native libs unchanged. All 13 effects completed on API 36 x86_64 emulator in airplane mode (1.2–3.45 s each on emulator; PSS ~1.01 GB, unchanged from baseline). Alternatives are worse on size/latency/licence; 512 pixel-boost raises desktop CPU median latency ~4× (987 ms vs 249 ms) for **no identity gain** (centroid 0.8951 vs 0.8964, margin 0.7355 vs 0.7350) and is not integrated.
8. **Experimental APK changes:** deterministic elementwise raw mean in `DefaultLocalPhotoProcessor` (deterministic, preserves raw norm), separate private bundle with 13 precomputed mean vectors and provenance updated, instrumented tests compatible with both the new single-vector bundle and legacy multi-vector bundles. APK stays private outside Git; stable Phase 5.5 APK untouched.
9. **Next step:** owner visual review of the private experimental APK and contact sheets, **then photo replacement/capture using section 9**, then regenerate embeddings and re-evaluate; do not merge or start Phase 5.11 without explicit approval. Keep model swap as a separate gated decision with licensing and on-device POCO validation.

---

## 2. Experimental implementation and changes in the APK

### 2.1 Code changes (committed on `phase5.10-identity-improvement`)

- `app/src/main/java/com/ghostalex07/kirkify/core/processing/DefaultLocalPhotoProcessor.kt`
  - Removed `Random` source-embedding selection.
  - Added internal deterministic helper `averageRawEmbedding(embeddings)`:
    - requires non-empty list and equal 512-d vector dimensions;
    - computes elementwise arithmetic mean in `Float`;
    - **does not L2-normalize and does not renormalize**; preserves GHOST's expected raw ArcFace scale (norms 14.6–24.0).
  - For a single-vector effect the mean is exactly the stored vector; for legacy multi-vector bundles it deterministically averages all stored vectors (backward compatible; no bundle format break).
- `app/src/test/java/.../DefaultLocalPhotoProcessorTest.kt`
  - Added deterministic elementwise mean test and single-embedding pass-through test; updated multi-face assertions for averaged embedding.
- `app/src/androidTest/java/.../Phase55AllEffectsInstrumentedTest.kt`
  - Recognises the experimental all-single-vector bundle, validates `mean_raw` provenance and accepts either 1 (mean_raw) or legacy per-effect counts; still enforces 13 available effects, separate embeddings and no test fixture.
- `app/src/androidTest/java/.../CharlieKirkBetaInstrumentedTest.kt`
  - Accepts expected count 1 for the experimental mean_raw bundle or legacy count 3 for old bundles; preserves provenance assertions.

No app UI, camera, share, manifest permissions, model loader, ONNX runtime or network/offline behavior changed.

### 2.2 Reconstructed embedding bundle (private, outside Git)

- Source embeddings: existing approved original ArcFace iResNet100 raw 512-d vectors from the phase 5.9 candidate, computed from the **26 usable source photos** (all original photos except `vinicius_0.jpg`, which has 0 detected faces). No new photo was fabricated.
- Deterministic `mean_raw` per character in fixed catalog order:

| Order | Effect | Sources | Raw norm |
|---:|---|---:|---:|
| 0 | kirk | 3 | 18.80 |
| 1 | beast | 3 | 20.68 |
| 2 | tamames | 1 | 16.98 |
| 3 | speed | 3 | 20.49 |
| 4 | willyrex | 5 | 20.01 |
| 5 | netanyahu | 3 | 17.09 |
| 6 | vegeta777 | 1 | 19.52 |
| 7 | vinicius | 2 | 20.06 |
| 8 | yamal | 1 | 24.03 |
| 9 | rosalia | 1 | 18.38 |
| 10 | elonmusk | 1 | 14.62 |
| 11 | rubius | 1 | 21.14 |
| 12 | listo | 1 | 23.85 |

- File: `phase5.10-identity-improvement-bundle/effects/effect_embeddings.bin`, 13 × 512 float32 LE = **26,624 B**, SHA-256 `d9b096c83a2d967912bf598e7fe9bc6f2d88cf0e88d148b034148e2c41cbc051`.
- Manifest: `effect-manifest.json` version `phase5.10-mean-raw-1`, each effect `embeddingCount=1`, sequential `embeddingStartIndex`, provenance explicitly records deterministic `mean_raw` and the source-vector SHA-256. Manifest SHA-256 `2795df529f1b4896127429fe9ebe87497b77063c8aa47fce9a6682332e8ba10c`.
- Validation bundle additionally contains the prior 12 private test images; the beta/experimental app bundle contains only model/detector/manifest/embeddings.
- Legacy compatibility preserved: original Phase 5.5 bundle still loads and legacy unit tests pass; original bundle files were not overwritten.

### 2.3 Experimental APK artifacts (private, not committed)

| Artifact | Path | Size | SHA-256 |
|---|---|---:|---|
| Experimental app APK (13 effects, no test images) | `~/models/kirkify/experiments/phase5.10/apk/kirkify-phase5.10-mean-raw-experimental-debug.apk` | 409,859,631 B | `c8810cc9d2fda41ee10692c72787af7c9716ac4c2a72bbab2c4b9081e43f200c` |
| App APK used with validation test assets | `.../apk/kirkify-phase5.10-mean-raw-validation-app-debug.apk` | 412,569,660 B | `9fa0d124e07769f7b64877fee1996228050c84816e1e31bf36aab5fe26da5c7b` |
| AndroidTest validation APK | `.../apk/phase5.10-validation-androidTest.apk` | 1,297,950 B | `09bb901bd207d9b42e2f0806ecd40827e5d06e41a53cff58223e58e3568f3912` |

The embedded `assets/private-bundle/effects/effect_embeddings.bin` and `effect-manifest.json` inside the experimental APK match the private beta bundle hashes (`d9b096c8…`, `2795df52…`); `bundle-manifest.json` in the APK is `27e798194814a21f3dbce77a793313068155eaa7aa383e709deed8402b65c5d1`. The APK remains debug-signed for private testing only (not a release/signed production artifact).

### 2.4 Original stable artifacts preserved (no overwrite)

- `~/models/kirkify/experiments/phase5.5/apk/kirkify-all-effects-beta-phase5.5-debug.apk`: 409,663,341 B, SHA-256 `724fe626a6d9b798dd092ca021dad905ca83d6c09c98751cf31618d16f4613e7` (unchanged).
- `~/models/kirkify/phase5.5-all-effects-beta-bundle/`:
  - `bundle-manifest.json` `823ebe9cee2adc0b7baa429dc839054f95cc5a722c18049f10cc40052a7a6848`
  - `effect-manifest.json` `73afa0684ca25d469f16516c241e9f93d0d78710a5671897995a1a156418f42f`
  - `effect_embeddings.bin` `557b1c1523d89dae4605a9f810c801a954122c1cb6a7e41e235f407e464f24e9` (26 vectors, 53,248 B).

---

## 3. Updated 13-character reference dataset inventory

Method unchanged from Phase 5.9: SCRFD 10G face detection, 224 px aligned crop, eye distance in original pixels, Laplacian sharpness, yaw/roll proxies, brightness, color cast and intra-character cosine. Source web repo baseline: `b0eba76`, 27 files, 26 usable faces/embeddings, **1 REJECTED, 10 LOW_QUALITY, 5 ACCEPTABLE, 11 RECOMMENDED**.

| Character | Files | Usable | Best / classification | Key weaknesses and notes |
|---|---:|---:|---|---|
| kirk | 3 | 3 | `kirk_2` RECOMMENDED (eye 91 px, sharp 470) | `kirk_0` cast 0.55, roll −8.4°, yaw −0.24; `kirk_1` eye 47 px, sharp 67, cast 0.47; identity cluster consistent |
| beast | 3 | 3 | `beast_0` RECOMMENDED (eye 361 px, sharp 2181) | `beast_1` yaw −0.30, roll −11.4°, sharp 202; `beast_2` sharp 150, cast 0.34 |
| tamames | 1 | 1 | `tamames_0` RECOMMENDED (eye 83 px, sharp 1591) | **single source**; otherwise clean front portrait |
| speed | 3 | 3 | `speed_0`/`speed_1` RECOMMENDED | `_0` has 3 detected faces, `_1` 2 faces; `_2` ACCEPTABLE dark (brightness 68); some cast/darkness |
| willyrex | 5 | 5 | `willyrex_0` ACCEPTABLE (eye 77 px, sharp 290) | 4/5 LOW_QUALITY: `_1/_3` roll −16°, `_2` cast 0.56, `_4` blur sharp 84; only 1 acceptable photo |
| netanyahu | 3 | 3 | all 3 RECOMMENDED (eye 104–178 px, sharp 328–643) | Best-covered; cluster consistent; optional ±30° addition only |
| vegeta777 | 1 | 1 | `vegeta777_0` LOW_QUALITY (eye 85 px, sharp 148) | **single source**, roll −17.9°, soft |
| vinicius | 3 | 2 | `vinicius_1/2` RECOMMENDED | `vinicius_0` REJECTED (0 faces); only 2 photos remain |
| yamal | 1 | 1 | `yamal_0` LOW_QUALITY (eye 87 px, yaw −0.35, cast 0.69) | **single source**; strong yaw, color cast, only 558×783 |
| rosalia | 1 | 1 | `rosalia_0` RECOMMENDED (eye 158 px, sharp 874) | **single source**; cast 0.43, otherwise strong |
| elonmusk | 1 | 1 | `elonmusk_0` ACCEPTABLE (eye 66 px, sharp 319) | **single source**; low resolution 377×503, small eyes, bright |
| rubius | 1 | 1 | `rubius_0` LOW_QUALITY (eye 49 px, sharp 83) | **single source**; roll 20.7°, cast 0.49, blur; worst multi-defect photo |
| listo | 1 | 1 | `listo_0` LOW_QUALITY (eye 34 px, sharp 88, cast 0.58) | **single source**; 540×360, tiny face, soft |

**Dataset diagnosis:** single-source characters are `tamames, vegeta777, yamal, rosalia, elonmusk, rubius, listo` (7); 4 of those (vegeta777, yamal, rubius, listo) are LOW_QUALITY. `vinicius` effectively has only 2 usable photos. `willyrex` has 5 files but only 1 usable without a major defect. `netanyahu`, `beast`, `kirk`, `tamames`, `rosalia` have the best source quality. This explains why `mean_raw` helps multi-source characters most and cannot fix the worst singles.

---

## 4. Embedding strategy comparison (experimental)

### 4.1 Method

- 13 characters, 9 held-out target photos across different identities/poses/lighting: `williams_smile`, `hadfield`, `jemison_a`, `jemison_b`, `glenn`, `whitson`, `williams_rot_p30`, `williams_rot_m30`, `williams_uneven` (117 character×target rows per strategy).
- Original validated GHOST preprocessing (SCRFD 10b + 224 five-pose alignment + ArcFace iResNet100) and `ghost_1_256.onnx`; raw embeddings passed without unit L2.
- Metrics per output face crop:
  - **Centroid cosine (`cent`)**: cosine of generated output embedding to the character's source-embedding centroid (higher is closer to the intended character).
  - **Identity margin (`margin`)**: centroid cosine minus best cosine to any *other* of the 12 characters (higher is more distinctive).
  - Also measured source-mean cosine, output sharpness and latency; saved in JSON.
- Strategies tested (12): `mean_raw`, `best_single_quality`, `weighted_raw_quality`, `median_raw`, `softmax_quality_mean`, `mean_renorm_matched_norm` (renormalize raw mean to original mean norm, not unit norm), `frontal_mean_raw`, `three_quarter_mean_raw`, `pose_closest_single`, `pose_adaptive_weighted`, `reject_low_quality_mean`, `reject_inconsistent_greedy`.
- All automatic metrics are a screening proxy, **not** proof of human recognizability; see visual findings in section 5.

### 4.2 Aggregate results (117 rows, 13 characters × 9 targets)

| Strategy | Centroid cosine | Identity margin | Notes |
|---|---:|---:|---|
| `mean_raw` (chosen) | **0.8913** | **0.7314** | Deterministic raw mean, no L2 |
| `mean_renorm_matched_norm` | 0.8925 | 0.7329 | +0.001/+0.002 vs mean_raw; extra complexity, not visually justified |
| `softmax_quality_mean` | 0.8881 | 0.7332 | Similar, quality weighting complexity |
| `weighted_raw_quality` | 0.8858 | 0.7318 | Slightly below plain mean on centroid |
| `median_raw` | 0.8881 | 0.7283 | Slightly below mean |
| `frontal_mean_raw` | 0.8710 | 0.7125 | Loses yaw diversity (hurts beast/willyrex) |
| `three_quarter_mean_raw` | 0.8736 | 0.7196 | Worse than all-pose mean |
| `pose_adaptive_weighted` | 0.8828 | 0.7292 | Target-pose weighting adds complexity without gain |
| `reject_low_quality_mean` | 0.8815 | 0.7241 | Drops acceptable photos (hurts kirk/willyrex) |
| `best_single_quality` | 0.8628 | 0.7146 | Previous-style single-photo selection baseline |
| `pose_closest_single` | 0.8621 | 0.7071 | Worse |
| `reject_inconsistent_greedy` | 0.8623 | 0.6975 | Worst identity margin |

**`mean_raw` vs `best_single_quality`:** +0.0285 centroid cosine and +0.0168 identity margin across held-out targets, with positive gains for every multi-source character.

### 4.3 Per-character `mean_raw` versus baseline (13 chars × 9 targets)

| Character | `mean_raw` cent/margin | `best_single` cent/margin | `weighted_raw` | `reject_low_quality` | `pose_adaptive` |
|---|---:|---:|---:|---:|---:|
| kirk | **0.925 / 0.771** | 0.871 / 0.721 | 0.916/0.761 | 0.871/0.721 | 0.909/0.753 |
| beast | **0.919 / 0.732** | 0.832 / 0.706 | 0.871/0.744 | 0.919/0.732 | 0.877/0.740 |
| tamames | 0.895 / 0.769 | 0.895 / 0.769 | 0.895/0.769 | 0.895/0.769 | 0.895/0.769 |
| speed | **0.850 / 0.646** | 0.784 / 0.626 | 0.851/0.656 | 0.850/0.646 | 0.828/0.650 |
| willyrex | **0.917 / 0.721** | 0.844 / 0.676 | 0.915/0.719 | 0.844/0.676 | 0.900/0.708 |
| netanyahu | **0.894 / 0.783** | 0.836 / 0.728 | 0.883/0.778 | 0.894/0.783 | 0.883/0.778 |
| vegeta777 | 0.893 / 0.673 | 0.893 / 0.673 | 0.893/0.673 | 0.893/0.673 | 0.893/0.673 |
| vinicius | **0.888 / 0.768** | 0.856 / 0.745 | 0.886/0.769 | 0.888/0.768 | 0.886/0.765 |
| yamal | 0.873 / 0.685 | 0.873 / 0.685 | 0.873/0.685 | 0.873/0.685 | 0.873/0.685 |
| rosalia | 0.906 / 0.776 | 0.906 / 0.776 | 0.906/0.776 | 0.906/0.776 | 0.906/0.776 |
| elonmusk | 0.895 / 0.738 | 0.895 / 0.738 | 0.895/0.738 | 0.895/0.738 | 0.895/0.738 |
| rubius | 0.864 / 0.727 | 0.864 / 0.727 | 0.864/0.727 | 0.864/0.727 | 0.864/0.727 |
| listo | 0.868 / 0.718 | 0.868 / 0.718 | 0.868/0.718 | 0.868/0.718 | 0.868/0.718 |

Single-source characters are unchanged by definition; their only path to improvement is better/more photos. Multi-source gains are largest for kirk (+0.054 cent/+0.050 margin), beast (+0.087/+0.026), willyrex (+0.073/+0.045), netanyahu (+0.058/+0.055), speed (+0.066/+0.020), vinicius (+0.032/+0.023).

### 4.4 Extra-photo add/hurt tests (subset results, averaged over 9 targets where available)

- **Willyrex** (5 sources): cumulative top-N centroid/margin `top1 0.842/0.672 → top2 0.889/0.695 → top3 0.914/0.707 → all 0.920/0.716`; leave-one-out stays 0.911–0.916 (removing any one photo only slightly hurts). Adding the weaker willyrex photos clearly helps the mean; no single harmful outlier.
- **Kirk** (3): `top1 0.868/0.712 → top2 0.913/0.758 → all 0.924/0.773`; leave-one-out 0.901–0.915. Adding both lower-quality photos improves the mean.
- **Beast** (3): `top1 0.838/0.725 → top2 0.896/0.727 → all 0.923/0.730`; leave-one-out 0.892–0.899. Adding photos helps.
- **Netanyahu** (3): `0.841 → 0.874 → 0.900`; leave-one-out 0.874–0.894.
- **Vinicius** (2): `0.859 → 0.888`; adding second usable photo helps.
- **Speed** (3): `top1 0.782 → top2 0.844 → top3 0.848`; third source gives only +0.004 (and slight margin drop 0.635→0.630), leave-one-out removing `speed_0` drops to 0.820. So for speed, replacing the weak/multi-face/dark photos is more valuable than simply accumulating more of the same.
- **Hurt test conclusion:** no grossly harmful photo was found among multi-source characters; adding diverse usable photos generally helps `mean_raw`, but low-resolution/multi-face/occluded sources should still be replaced because they cap quality.

---

## 5. Visual, human and A/B findings (separate from automatic metrics)

- Contact sheets created and visually reviewed (private paths):
  - `outputs/all13_strategies_williams_smile.jpg`
  - `outputs/all13_strategies_glenn.jpg`
  - `outputs/willyrex_subsets_williams.jpg`
  - `outputs/models_compare_williams_smile.jpg`
  - `outputs/models_compare_hadfield.jpg`
  - `outputs/models_compare_williams_rot_p30.jpg`
  - `outputs/pixelboost_williams.jpg`
- **Visual recognizability:** across the contact sheets, the 13 characters produced by GHOST-1 remain difficult to tell apart as the intended real people; faces look generic/target-like. This confirms the Phase 5.9 central finding: passing ArcFace cosine thresholds is not equivalent to human recognizability. No blinded multi-rater human study was possible in this environment; human recognizability rating is a single-reviewer qualitative inspection, recorded as a limitation and blocker before shipping.
- **`mean_raw` visual A/B:** multi-source outputs with `mean_raw` are more stable and less noisy than single-photo picks, with fewer photo-specific artifacts; expression/target pose geometry is preserved by the target alignment/composite pipeline. However, differences are subtle at normal viewing size and do not fix weak singles. The marginal automatic gain of `mean_renorm_matched_norm` over `mean_raw` was not visually distinguishable, so plain deterministic `mean_raw` is preferred for simplicity and reproducibility.
- **Identity fidelity vs expression/pose:** all GHOST models preserve target expression and pose (including rotated/uneven-light targets) because the target crop and blend are unchanged; the deficit is identity content inside the swapped face. Alternative models also preserved target pose, but identity collapsed toward a generic face and several outputs shifted gender/face shape more than GHOST-1.
- **Facial quality/integration/artifacts:** alternatives including SimSwap-512 and AlphaFace are sharper (sharpness 207–337 vs GHOST-1 116) but often show harsher/less integrated faces; GHOST-1/2 outputs were the most plausible composites visually, with GHOST-2 slightly sharper. 512 pixel-boost sharpened edges (sharpness 233 vs 181) without improving identity, and can amplify harsh seams.
- **Original/new A/B:** the original stable Phase 5.5 bundle/APK remain untouched as control; new experimental artifacts use separate paths and can be A/B'd by swapping private bundles. No original production artifact was overwritten.

---

## 6. Alternative model research beyond GHOST-1

### 6.1 Candidates inspected and I/O/weights/licence verification

All downloaded model files were private, hash-checked and inspected with `onnx`/ONNX Runtime; experiments used canonical FaceFusion preprocessing (`arcface_128`, `ffhq_512`, `mtcnn_512`, `arcface_112_v1`) and default `face_swapper_weight=0.5` (no target-embedding blend). Alternative models that require ArcFace embeddings used the FaceFusion w600k ArcFace encoder; GHOST models used the original raw ArcFace pipeline. Metrics were computed with the original ArcFace reference for consistency.

| Model (private file) | Size / SHA-256 prefix | Inputs / outputs verified | Architecture / weights / requirements | Licence status (code/weights/deps) | PoC result |
|---|---|---|---|---|---|
| **GHOST-1** `ghost_1_256.onnx` | 514,902,950 B (`4eac2802…`) | target `[1,3,256,256]` RGB ±1; source `[1,512]` raw ArcFace; 9 outputs (use output 0) | 1-block GHOST GAN, ONNX, CPU ONNX Runtime; InsightFace/ArcFace raw embedding; model baked into app | GHOST code Apache-2.0 (ai-forever/ghost verified); FaceFusion metadata Apache-2.0; ArcFace/SCRFD dependencies carry their own non-commercial/research terms | **Best overall identity/visual**; centroid 0.891/margin 0.731; 245 ms desktop median; 492 MiB |
| **GHOST-2** `ghost_2_256.onnx` | 738,727,769 B (`27ae9d0b…`) | Same I/O as GHOST-1 | 2-block GHOST GAN; same pipeline, same runtime | Same as GHOST-1 (Apache-2.0 metadata) | Slight automatic gain (0.896/0.739, sharpness 144), no human recognizability gain; +213 MiB, ~1.6× latency; not recommended now |
| **GHOST-3** `ghost_3_256.onnx` | 855,514,631 B (`308d87f5…`) | Same I/O | 3-block GHOST GAN | Same | Worse metrics (0.878/0.716), +324 MiB, ~2.2× latency; rejected |
| **AlphaFace** `alphaface_256.onnx` | 555,624,110 B (`efcca3ff…`) | target `[1,3,256,256]`; source `[1,512]` raw ArcFace; image output | Vendor ONNX face-swap GAN; CPU ORT; requires raw ArcFace source | Vendor `andrewyu90` **Non-Commercial 2026**; weights non-commercial; dependencies FaceFusion/ArcFace | Centroid 0.598/margin 0.464; very slow 5.69 s desktop median; generic/less recognizable; production blocked by licence |
| **HyperSwap 1a** `hyperswap_1a_256.onnx` | 402,742,682 B (`c0e98a8a…`) | source `[1,512]` normalized; target `[1,3,256,256]`; output + mask | Research GAN ONNX; CPU ORT; normalized source embedding | **ResearchRAIL 2025** (research-only); dependencies FaceFusion/ONNX | Centroid 0.394/margin 0.276; generic outputs; licence blocks shipping |
| **UniFace** `uniface_256.onnx` | 406,964,143 B (`eb5ce2af…`) | target `[1,3,256,256]`; source frame image `[1,3,256,256]` (no multi-ref embedding); output | One-shot ONNX face-swap; source is best single aligned frame, cannot consume multi-vector embedding | Licence **None** stated; weights/deps unclear | Centroid 0.349/margin 0.200; slow 3.49 s desktop; poor identity; unusable |
| **HifiFace (unofficial)** `hififace_unofficial_256.onnx` + `crossface_hififace.onnx` | 203,784,742 B (`9de97516…`) + 22,083,800 B (`dfb75f96…`) | target + converted ArcFace emb via CrossFace converter; output + mask | HifiFace-style 256 ONNX; requires CrossFace w600k converter model | Original HifiFace research; unofficial ONNX **Unknown** licence; CrossFace OpenRAIL-M; FaceFusion dependency | Centroid 0.577/margin 0.427; 528 ms; smooth but generic; licence unknown blocks |
| **SimSwap (unofficial) 512** `simswap_unofficial_512.onnx` + `crossface_simswap.onnx` | 239,249,034 B (`fe805d1c…`) + 22,083,800 B (`6452a261…`) | target `[1,3,512,512]` + converted ArcFace emb via CrossFace; 512 output | SimSwap-style 512 ONNX; CPU ORT; 512 target increases compute/memory | SimSwap original/deps **Non-Commercial** (FaceFusion metadata); unofficial ONNX + converter unclear | Centroid 0.640/margin 0.500; sharpest (337) but generic/non-recognizable; 1.15 s desktop; 512 pipeline memory; production blocked |

Licence separation (verified from FaceFusion model docs/repos on 2026-12-17 unless noted): **code** licences (GHOST Apache-2.0; CrossFace OpenRAIL-M; FaceFusion OpenRAIL-AS; many research repos MIT/Apache) differ from **weights** licences (AlphaFace/HyperSwap/SimSwap/INSwapper/BlendSwap Non-Commercial or research; HifiFace/UniFace unknown/missing; GHOST weights listed Apache-2.0 by FaceFusion but should be independently reviewed before redistribution) and from **dataset/pretrained/dependency** terms (ArcFace/SCRFD/InsightFace research/non-commercial, VGGFace/FFHQ/celeb datasets have their own research-only terms; do not assume code licence covers weights, data or dependencies). None of the alternatives is cleared for production redistribution.

### 6.2 Controlled same-target/same-character comparison (65 rows/model)

Targets: `williams_smile`, `hadfield`, `jemison_a`, `williams_rot_p30`, `williams_uneven`; all 13 characters; same metrics as section 4. All models produced 13 valid outputs per target. Private logs: `logs/model_experiments_510.json`, `logs/exp_models_510_run.txt`.

| Model | Centroid cosine | Identity margin | Sharpness | CPU median ms | Visual/human finding |
|---|---:|---:|---:|---:|---|
| GHOST-1 (control) | **0.8913** | **0.7307** | 116.1 | **245.3** | Most plausible identity retention, still weak human recognizability |
| GHOST-2 | **0.8956** | **0.7385** | 144.3 | 404.1 | Slightly sharper/steady; no human recognizability leap; bigger/slower |
| GHOST-3 | 0.8784 | 0.7163 | 121.7 | 565.3 | Worse, larger, slower |
| AlphaFace | 0.5977 | 0.4637 | 207.4 | 5688.4 | Generic faces; very slow; Non-Commercial |
| HyperSwap 1a | 0.3936 | 0.2757 | 202.4 | 430.2 | Generic/target-like; ResearchRAIL |
| UniFace | 0.3493 | 0.2002 | 301.1 | 3487.5 | Poor identity; single-frame input; slow |
| HifiFace (unofficial) | 0.5769 | 0.4274 | 211.5 | 528.3 | Smooth but generic; unknown licence |
| SimSwap-512 (unofficial) | 0.6396 | 0.4995 | 336.8 | 1153.2 | Sharp but generic/wrong identity; Non-Commercial |

Per-target centroid cosine confirms no alternative wins on any target: e.g. `williams_smile` GHOST-1 0.894 vs best alternative SimSwap 0.651; `hadfield` 0.898 vs AlphaFace 0.700; `jemison_a` 0.879 vs AlphaFace 0.655; `williams_rot_p30` 0.896 vs SimSwap 0.665; `williams_uneven` 0.890 vs SimSwap 0.641. Visually, all alternatives looked largely generic/female/target-like and failed recognizability; none justifies integration.

### 6.3 Broader research (not downloaded/run; blockers documented)

Research was also reviewed for modern alternatives beyond the tested ONNX models:

| Direction / project | Status and reason not run |
|---|---|
| **GHOST-2/3** (ai-forever/ghost-2.0, Apache-2.0) | Same ONNX pipeline, tested directly (above). Larger/slower; no human recognizability breakthrough. Most viable short-term research control. |
| **DreamID-V** (ByteDance, 2026; repo Apache-2.0, HF weights tag Apache-2.0; diffusion transformer 1.3B/14B Wan-based, 480P/720P, 20 steps) | Most promising for identity quality, but GPU-heavy (CUDA-class GPU, large VRAM, seconds per frame), huge weights, not native Android CPU/offline feasible; licence/dependency/data review needed. Blocked for PoC here by no suitable GPU, model size and time. |
| **VFace / REFace** (WACV 2026, MIT repo, CC-BY-NC-4.0 HF weights) | Diffusion face swap; CUDA GPU-only in docs, non-commercial weight restrictions, large checkpoint; not Android-feasible offline. |
| **FaceDancer** (WACV 2023, TensorFlow research, CC BY-NC-SA 4.0) | Research/TensorFlow, non-commercial, not ONNX/Android; old and not outperforming. |
| **LivingSwap** (14B video diffusion) | Video-oriented 14B diffusion, GPU-only; offline Android infeasible and licence/weights review needed. |
| **MobileFaceSwap** (PaddlePaddle research, Apache-2.0 repo) | Lightweight mobile-oriented research code, not ONNX Android, no verified pre-trained production weights/licence; research-only until trained/verified. |
| **E4S / DiffSwap / InfoSwap / BlendFace / DeepFaceLive / Deep-Live-Cam / VisoMaster / ReActor** | Research/desktop/Windows-centric or model-restricted (many Non-Commercial/unknown); not native Android offline; not tested. |
| **InstantID / PuLID / IP-Adapter / Arc2Face** | Identity-preserving *generation* (huge Stable Diffusion/FLUX-class models, GPU), not face-swap; non-native-Android and heavy even on desktop; research only. |

**Research conclusion:** no available lightweight ONNX swap model found in this research surpasses GHOST-1 on recognizability; genuinely stronger models are diffusion/GPU-class and/or licence-blocked. Any serious attempt at a step change requires either (a) a licensable GPU inference endpoint (conflicts with fully offline app), or (b) a future mobile-optimized/distilled model that does not currently exist in a usable licensed form; do not adopt the tested alternatives.

---

## 7. Higher-resolution processing: 512 pixel-boost PoC

Canonical FaceFusion pixel-boost (`pixel_boost_512_2x2`): crop/align target to 512, pixel-unshuffle into four interleaved 256 sub-frames, run GHOST sequentially on each, pixel-shuffle back to 512 and composite. Tested on 13 characters × 2 targets (`williams_smile`, `hadfield`) = 26 runs per method, same `mean_raw` embeddings and GHOST-1.

| Method | Runs | Centroid cosine | Identity margin | Sharpness | Desktop CPU mean / median ms |
|---|---:|---:|---:|---:|---:|
| Baseline 256 tile | 26 | 0.8964 | 0.7350 | 181.0 | 255.1 / 248.5 |
| Pixel-boost 512 (2×2 ×256) | 26 | 0.8951 | 0.7355 | **232.7** | 989.3 / **986.8** |

- Sharpness improves (~28%), identity metrics are essentially flat/slightly lower (-0.0013 cent, +0.0005 margin), and inference is ~4× slower on desktop CPU; on Android this would mean four sequential ONNX swaps per face plus 512 crops/shuffle and higher peak memory, likely worse thermal/battery and more risk.
- Visual contact sheet `outputs/pixelboost_williams.jpg`: sharper edges but not more recognizable identity; seams can become more visible.
- An earlier naive quadrant-split experiment was invalid and is not cited; only the canonical interleaved pixel-unshuffle result above is valid.
- **Decision:** not integrated in Phase 5.10. Only worth revisiting if a future model genuinely resolves identity and the POCO latency budget/memory can be measured physically.

---

## 8. Android feasibility, performance, memory and storage

### 8.1 What was validated on Android

- **JVM/unit:** `:app:testDebugUnitTest` — **179 tests / 23 suites / 0 failures / 0 skipped** (includes deterministic mean_raw and legacy compatibility).
- **Lint:** `:app:lintDebug` — **0 errors / 8 warnings** (unchanged warning count from prior phase).
- **Builds:** `:app:assembleDebug` and unsigned `:app:assembleRelease` pass weight-free; private experimental debug APK built from the private phase 5.10 beta bundle. CI workflow unchanged.
- **Full emulator E2E (API 36 x86_64, KVM, airplane mode ON):**
  - `connectedDebugAndroidTest` with the private validation bundle: **33 tests, 0 failures, 4 skipped** (the 4 are `Assume`-gated optional fixture/model tests; the all-13, Charlie Kirk/Beta, Phase 56 extended QA, Phase 58 UI, photo preparer and Ghost runtime tests ran and passed). Logcat recorded all 13 distinct `PHASE55_EFFECT` outputs and Phase 56 cancellation/edge/no-face coverage.
  - Offline manual rerun in airplane mode after installing validation APKs: `Phase55AllEffectsInstrumentedTest` + `CharlieKirkBetaInstrumentedTest` — **11 tests OK**, all 13 effects produced distinct result files (SHA-256 unique per effect) and exported to `Pictures/Kirkify/`; per-effect `totalMs` 1.18–3.45 s on the x86_64 emulator (kirk 3.45 s on that run; others 1.18–1.55 s), PSS ~1.01 GB (before/after change ~1,014,000 KB range, no regression; emulator CPU not representative of POCO hardware acceleration).
  - Results: `~/models/kirkify/experiments/phase5.10/logs/connected_debug_android_test.log`, `offline_phase55_rerun.txt`, `logcat_phase510_offline.txt`, `logcat_phase510_e2e.txt`, unit/lint/build logs.
- **Physical POCO F7 Pro validation remains PENDING** (device not attached in this environment), including latency/thermal/battery/memory and final human visual review. This is a required gate before any production/merge decision.

### 8.2 Cost comparison

| Option | Model/APK storage | Runtime / memory cost | Offline ARM64 Android | Licence | Verdict |
|---|---|---|---|---|---|
| **Deterministic mean_raw (GHOST-1)** | 492 MiB model unchanged; embeddings 53,248→26,624 B; experimental APK 409.86 MB | Same inference (~245 ms desktop, ~1.2–3.4 s x86_64 emulator; PSS ~1.01 GB), deterministic single mean | **Yes, validated** | GHOST/weights Apache-2.0 metadata; ArcFace/SCRFD dependency terms need owner legal review | **Conditional GO** |
| GHOST-2 | +213 MiB model (APK/install ~+52%) | ~1.6× CPU latency (404 ms desktop median), more peak RAM | Yes technically (same I/O, CPU ORT) | Apache-2.0 metadata | No recognizability justification; research control only |
| GHOST-3 | +324 MiB | ~2.2× latency (565 ms) | Yes technically | Apache-2.0 metadata | NO-GO |
| AlphaFace | 556 MB model alone | 5.7 s desktop; slow on POCO likely unusable | Technically ONNX CPU but slow | Non-Commercial | NO-GO |
| HyperSwap 1a | 403 MB | 430 ms desktop | Technically ONNX CPU | ResearchRAIL | NO-GO |
| UniFace | 407 MB | 3.5 s desktop | Single-frame source (loses multi-ref) | None/unknown | NO-GO |
| HifiFace unofficial | 204 MB + 22 MB converter | 528 ms desktop | Yes ONNX CPU but converter dependency | Unknown | NO-GO |
| SimSwap-512 unofficial | 239 MB + 22 MB converter | 1.15 s desktop; 512 memory higher | Heavy for mobile, still possible CPU | Non-Commercial | NO-GO |
| Pixel-boost 512 GHOST-1 | Model unchanged, extra buffers | ~4× CPU latency, 4 sequential runs/face, higher peak memory | Requires pipeline/template reimplementation; not validated on device | Same | Not integrated |
| DreamID-V / diffusion class | Multi-GB weights, GPU/custom runtime | Data-center/desktop GPU class, not offline native Android | **No** for current app | Apache-2.0 repo/weights tag (review needed) | Research only; cannot ship now |

---

## 9. Training / fine-tuning analysis

- **Verdict:** **not viable / not recommended at this stage; no training or fine-tuning was performed.**
- **Why not:**
  1. **Data:** only 27 source photos, 26 usable embeddings across 13 identities; 7 identities have 1 photo; 4 of those are LOW_QUALITY. This is far below what is needed to fine-tune an identity-preserving generator without overfitting or memorising specific photos.
  2. **Rights/consent:** private research on the existing repo images is one thing; training/fine-tuning and redistributing weights requires documented rights/consent for every identity/photo and a licence compatible with the product. Not established.
  3. **Compute:** no GPU training environment was evaluated here; CPU-only environment cannot practically train GHOST/diffusion. Even inference of the most promising diffusion models is beyond current offline Android.
  4. **Evaluation:** automatic ArcFace alone is not acceptance; a proper human panel and held-out multi-pose/multi-identity benchmark are needed, and current results already show metric–human mismatch.
  5. **Risk:** fine-tuning to the current weak/mismatched photos could bake in artifacts and worsen generalisation; model redistribution/licence terms may not allow derivative weights.
- **If the owner later wants to pursue training/fine-tuning, minimum prerequisites:** explicit written rights/consent and licence review; ≥100–300 diverse, sharp, high-resolution, multi-angle/multi-expression images per character (or licensed video frames) with fixed train/val/held-out target splits; GPU workstation (24–48 GB VRAM class); identity-disjoint validation; human recognizability review; export/distillation path to ONNX INT8/FP16 and on-device POCO benchmark; separate owner-approved phase with no automatic production replacement.

---

## 10. Concrete per-character plan and exact photos the user must supply

### 10.1 Shared capture/curation brief (all requested photos)

- **Resolution/face size:** original photo ≥1200×1200 px (prefer ≥1600 px on short side); face occupies ~40–60% of frame; **eye distance ≥120 px** (prefer ≥150 px) in original pixels. No extreme downscaling/compression.
- **Pose set per character (4–5 photos):** 2 front/neutral (yaw ≈0, roll within ±5°), 1–2 three-quarter ±25–35°, optional 1 at ±45°. Eyes open, looking at camera for front shots. No extreme up/down tilt.
- **Quality:** sharp focus, no motion blur; neutral/even lighting; no strong color cast (avoid warm/cool cast >0.3); natural skin texture; no heavy beauty filters/smoothing, no watermark/text, no sunglasses, masks, hats or hair covering eyebrows/eyes/face contour; expression neutral or slight natural smile (include at least one neutral and one slight smile).
- **Single subject:** only the intended person in the training-candidate photo (or clearly cropped single subject); no composite/photoshop; no other foreground faces.
- **Delivery/metadata:** JPEG or PNG originals (no screenshots of screens/compressed chat thumbnails); filename convention `effect_front_01.jpg`, `effect_3q_left_01.jpg`, etc.; document source URL/photographer/licence or explicit owner rights for each photo; store privately under `~/models/kirkify/experiments/phase5.10/incoming_photos/` (never commit to Git). Keep originals outside Git; the app bundle only gets regenerated embeddings.
- **Admission gate:** run the inventory script on candidates; reject 0-face/<28 px eye/blur/roll>15°/cast>0.45; prefer RECOMMENDED; check cluster identity cosine; visually review contact sheet before replacing embeddings. Do not auto-replace production references.

### 10.2 Exact photo request list per character

| Character | Priority | Existing files to replace/drop | Existing to keep | Exact new photos requested | Why / features needed |
|---|---:|---|---|---|---|
| **rubius** | **P0 urgent** | Replace `rubius_0.jpg` | none (single) | **5 photos**: 2 front neutral/slight smile, 2 three-quarter ±30°, 1 slight profile/profile if possible; all high-res eye ≥120 px, even light, sharp | Only photo is LOW_QUALITY (eye 49 px, sharp 83, roll 21°, cast 0.49); face small/blurred/rotated; hard to recover likeness from it |
| **listo** | **P0 urgent** | Replace `listo_0.jpg` | none (single) | **5 photos**: same front/3q set; minimum 1200×1200, eye ≥100 px, sharp, no cast | Only photo is tiny 540×360 (eye 34 px), soft (sharp 88), cast 0.58; cannot represent facial geometry |
| **yamal** | **P0 urgent** | Replace `yamal_0.jpg` | none (single) | **5 photos**: 2 front neutral, 2 three-quarter ±25–30° (both sides to cover current yaw), 1 slight smile; eye ≥120 px, clean natural light | Only photo is LOW_QUALITY with strong yaw −0.35, cast 0.69, 558×783; currently biased/flat |
| **vegeta777** | **P0 urgent** | Replace `vegeta777_0.jpg` | none (single) | **5 photos**: 2 front neutral, 2 three-quarter ±30°, 1 slight smile; correct head roll (±5°), sharp, eye ≥120 px | Only photo is LOW_QUALITY: roll −18°, soft sharp 148, cast 0.36; tilted/soft source degrades alignment |
| **willyrex** | **P0 urgent** | Replace/drop `willyrex_1.jpg`, `_2.jpg`, `_3.jpg`, `_4.jpg`; optionally upgrade `_0` (eye 77 px) | `willyrex_0.jpg` temporarily | **4–5 new photos**: 2 front neutral/smile, 2 three-quarter ±30°, 1 slight head turn/smile with natural expression; sharp, even light, eye ≥120 px | 4/5 photos are LOW_QUALITY (roll ±16°, cast 0.56, blur 84, eye 77 on only acceptable); building better base cluster is highest multi-source gain |
| **tamames** | **P1** | Keep existing, no mandatory drop | `tamames_0.jpg` RECOMMENDED | **3–4 additional photos**: 1–2 front neutral, 1–2 three-quarter ±30°; high-res eye ≥150 px, natural light | Single source (eye 83 px); adding pose variety improves mean_raw coverage and identity margin |
| **rosalia** | **P1** | Keep existing | `rosalia_0.jpg` RECOMMENDED | **3–4 additional photos**: 1 front neutral, 2 three-quarter ±30°, optional slight smile; high-res, even light | Single source (good quality but only one pose/angle); multi-photo mean helps generalization |
| **elonmusk** | **P1** | Replace/upgrade `elonmusk_0.jpg` (only ACCEPTABLE 377×503) | none mandatory | **4–5 photos**: 2 front neutral, 2 three-quarter ±30°, 1 slight smile; high-res eye ≥120 px, normal brightness (not overexposed) | Single low-res source (eye 66 px, 377×503, brightness 165); need sharper modern reference |
| **vinicius** | **P1** | Drop `vinicius_0.jpg` (REJECTED 0 faces); keep `_1`, `_2` | `vinicius_1.jpg`, `vinicius_2.jpg` RECOMMENDED | **3–4 photos**: 2 front neutral/smile, 1–2 three-quarter ±30°; high-res, sharp, even light | Only 2 usable photos after rejection; need more angles and a clean neutral/smile reference |
| **kirk** | **P1** | Replace/drop `kirk_1.jpg` (eye 47 blur); replace or upgrade `kirk_0.jpg` (cast 0.55) | `kirk_2.jpg` RECOMMENDED | **3–4 photos**: 2 front neutral/slight smile, 2 three-quarter ±30°; natural neutral light, no color cast, eye ≥120 px | Current cluster consistent (mean_raw already strongest) but two of three photos are LOW_QUALITY with cast/blur; cleaner sources should sharpen identity |
| **beast** | **P1** | Replace/supplement `beast_1.jpg` (yaw −30°, soft) and `beast_2.jpg` (soft); keep `beast_0.jpg` | `beast_0.jpg` RECOMMENDED | **2–3 photos**: 2 front neutral/smile, 1 three-quarter ±25–30°; eye ≥120 px, sharp | Beast has one excellent photo and two borderline soft/yawed; replacement improves consistency |
| **speed** | **P1** | Replace/drop `speed_2.jpg` (dark); re-crop/replace `speed_0`/`_1` if possible (multi-face 3/2 faces) | `speed_0`, `speed_1` usable | **3–4 single-subject photos**: 2 front neutral/smile, 2 three-quarter ±30°; even light, eye ≥120 px, no group-photo confusion | Current images are group shots/dark with weak margins; third source added little (`top2→top3` +0.004). Better single-subject photos matter more than more group images |
| **netanyahu** | **P2 optional** | none; keep all 3 | `netanyahu_0/1/2.jpg` RECOMMENDED | **0 mandatory; optional 1–2 three-quarter ±30°** if available | Best-covered character (3 recommended, eye 104–178 px, sharp, consistent); no urgent change |

**Minimum urgent set:** 20 photos across 4 P0 single-source characters (rubius, listo, yamal, vegeta777: 5 each) **plus** 4–5 replacement photos for willyrex = **24–25 photos** to fix P0. Full requested set including P1 upgrades is **~45–55 photos** across 12 characters. Exact filenames/provenance must be kept private and logged; do not download unlicensed/unclear-rights images to fill these slots.

---

## 11. Decision, next plan and stop point

### 11.1 Decision classification

- **CONDITIONAL GO:** merge/experimental adoption of deterministic `mean_raw` runtime and private experimental APK **only after** owner review of this report/contact sheets and physical POCO validation; keep legacy bundle compatibility and preserve stable artifacts.
- **CONDITIONAL GO (data work):** user supplies the exact photos in section 10; regenerate embeddings and re-run inventory/human review before any production dataset swap.
- **NO-GO:** integrating AlphaFace, HyperSwap, UniFace, HifiFace-unofficial, SimSwap-512 or GHOST-3 into production; no evidence of recognizability improvement and/or licence/performance blockers. GHOST-2 is **not approved** now (small gain only; +213 MB, slower; requires separate owner decision after cleaned data).
- **NO-GO now:** model training/fine-tuning; GPU/diffusion integration (DreamID-V etc.) in current native offline Android app.
- **Not started:** Phase 5.11; no merge to `main` without explicit approval.

### 11.2 Concrete next plan

1. **Owner review (immediate):** inspect private experimental APK and contact sheets; install APK on physical POCO F7 Pro when device available; verify all 13 effects offline, latency, memory, thermal and visual recognizability vs stable Phase 5.5 artifact. Record results privately.
2. **Photo capture/replacement (P0 first):** collect exact P0 photos (rubius, listo, yamal, vegeta777, willyrex) with rights/source metadata; run inventory; reject failures; then P1 photos (tamames, rosalia, elonmusk, vinicius, kirk, beast, speed) and optional netanyahu angles.
3. **Regenerate embeddings:** using validated original ArcFace/GHOST preprocessing on cleaned set; compute deterministic `mean_raw`; validate raw norms ~15–24 and finite; build a new private candidate bundle only after owner approval; re-run 9-target hold-out experiment and visual A/B against current mean_raw; check that no character regresses (speed/watch willyrex/kirk).
4. **Re-evaluate human recognizability:** human visual review (prefer ≥2 independent reviewers) across all 13 × representative targets; use ArcFace metrics only as screening; if recognizability still insufficient, evaluate GHOST-2 only with explicit owner approval on device (size/latency/visual) and separately research a licensable, offline-capable stronger model or future mobile-distilled model; do not ship alternatives.
5. **Optional pixel-boost research:** only if owner prioritises sharpness and accepts ~4× latency/higher memory; needs Android implementation and POCO benchmark first; not a fix for identity.
6. **Promotion gate:** branch stays separate until owner approves merge; CI on branch must be green; stable bundle/APK untouched; no private data in Git.

---

## 12. Evidence, reproducibility, files changed and limitations

### 12.1 Private evidence paths (outside Git; base `~/models/kirkify/experiments/phase5.10/`)

| Path | Contents |
|---|---|
| `scripts/exp_embeddings_510.py` | 12-strategy × 13-character × 9-target GHOST-1 experiment + subset add/hurt tests + strategy contact sheets |
| `scripts/exp_models_510.py` | GHOST-1/2/3 vs 5 alternatives, canonical FaceFusion preprocessing, 65 rows/model, comparison sheets |
| `scripts/exp_pixelboost_510.py` | Valid canonical pixel-boost 512 2×2 vs 256, 26 runs/method, sheet |
| `logs/embedding_experiments_510.json`, `logs/exp_embeddings_510_run.txt` | Full strategy metrics (117 rows/strategy) and subset results |
| `logs/model_experiments_510.json`, `logs/exp_models_510_run.txt` | Full alternative comparison metrics, model hashes, latencies |
| `logs/pixelboost_510.json`, `logs/exp_pixelboost_510_run.txt` | Pixel-boost metrics |
| `outputs/all13_strategies_williams_smile.jpg`, `all13_strategies_glenn.jpg`, `willyrex_subsets_williams.jpg` | Visual strategy/subset contact sheets |
| `outputs/models_compare_williams_smile.jpg`, `models_compare_hadfield.jpg`, `models_compare_williams_rot_p30.jpg` | Visual model comparison sheets |
| `outputs/pixelboost_williams.jpg` | 256 vs 512 pixel-boost sheet |
| `logs/unit_lint_baseline.log`, `logs/final_jvm_lint_build.log`, `logs/build_experimental_apk_final.log`, `logs/build_experimental_beta_apk.log` | JVM/lint/build outputs (179 JVM tests, 0 failures; lint 8 warnings) |
| `logs/connected_debug_android_test.log`, `logs/logcat_phase510_e2e.txt` | Full connected emulator test run (33 tests, 0 failures, 4 skipped; 13 `PHASE55_EFFECT`) |
| `logs/offline_phase55_rerun.txt`, `logs/logcat_phase510_offline.txt` | Airplane-mode manual E2E rerun (11 tests OK; all 13 effects, per-effect output SHA-256 distinct) |
| `~/models/kirkify/phase5.10-identity-improvement-bundle/` | Private validation bundle (13 single-vector mean_raw, includes test images) |
| `~/models/kirkify/phase5.10-identity-improvement-beta-bundle/` | Private beta bundle without test images (used for experimental APK; manifest hashes in section 2) |
| `~/models/kirkify/experiments/phase5.10/models/` | Private downloaded alternatives + CrossFace converters |
| `~/models/kirkify/experiments/phase5.10/apk/` | Experimental APK, validation app APK, AndroidTest APK and hashes |

Prior baseline evidence remains at `~/models/kirkify/experiments/phase5.9/` and `~/models/kirkify/phase5.5-all-effects-beta-bundle/`.

### 12.2 Git files changed on this branch

- `app/src/main/java/com/ghostalex07/kirkify/core/processing/DefaultLocalPhotoProcessor.kt`
- `app/src/test/java/com/ghostalex07/kirkify/core/processing/DefaultLocalPhotoProcessorTest.kt`
- `app/src/androidTest/java/com/ghostalex07/kirkify/Phase55AllEffectsInstrumentedTest.kt`
- `app/src/androidTest/java/com/ghostalex07/kirkify/CharlieKirkBetaInstrumentedTest.kt`
- `docs/PHASE5.10-IDENTITY-IMPROVEMENT.md` (this report)

No private models/photos/embeddings/APKs/logs are in Git.

### 12.3 Limitations and blockers

- **Human recognizability is unresolved** and was assessed by single-reviewer visual inspection, not a blinded multi-rater study; a human panel is still needed before claiming recognition. Automatic cosine can look acceptable while faces are not recognizable.
- **Physical POCO F7 Pro validation pending** (no device attached): emulator x86_64 timings/PSS are not device-class benchmarks; ARM64 native build/native code not separately tested on hardware here.
- **No new photos captured:** dataset remediation requires the user-supplied photos in section 10; no substitutes were invented.
- **Licensing not cleared:** GHOST weights listed Apache-2.0 by FaceFusion metadata (ai-forever/ghost repo Apache-2.0), but ArcFace/SCRFD/InsightFace dependency terms and dataset/photo rights still require owner legal review before production/distribution; alternatives are Non-Commercial/ResearchRAIL/Unknown/None.
- **Alternative model research:** only 5 downloaded ONNX alternatives were run; diffusion/DreamID-V/VFace/REFace/LivingSwap/etc. were not run due GPU/large-model/offline-Android/licence blockers; conclusions about untested models are research assessment, not benchmarks. Uniface cannot consume multi-reference embeddings (best single frame only).
- **Fine-tuning not run**; estimates of needed data/compute are planning guidance, not experimental results.
- **Approval required:** merge to main, production bundle replacement, model swap, dataset replacement and any use of the experimental APK beyond private testing await owner approval; Phase 5.11 not started.

---

## 13. Answers to the 10 required questions

1. **Why are the 13 characters not sufficiently recognizable?** Primarily the 1-block GHOST-1 256 px generator ceiling: it blends toward a generic target-like face even when ArcFace cosine is ~0.89; visual human recognition remains weak. Second, source data is thin/poor: 7 single-photo characters, 10/27 LOW_QUALITY files, 1 rejected zero-face file, and no multi-angle coverage for singles. Embedding selection (random single photo) worsened consistency but was not the only cause; `mean_raw` improves it only moderately.
2. **How much does `mean_raw` improve actual results?** Automatic proxy: centroid 0.863→0.891 (+0.029), identity margin 0.715→0.731 (+0.017) vs best single photo over 13 chars × 9 held-out targets; multi-source chars gain most (kirk +0.054 cent, beast +0.087, willyrex +0.073). It also makes outputs deterministic. Visually outputs are more stable/less noisy but **not dramatically more recognizable**; singles are unchanged and the human-recognizability gap remains. Actual practical gain is consistency + moderate identity proxy, not a solution to recognizability.
3. **Which characters urgently need photos?** P0: **rubius, listo, yamal, vegeta777** (single LOW_QUALITY sources) and **willyrex** (4/5 LOW_QUALITY, only 1 acceptable). Then P1: **vinicius** (only 2 usable; one rejected), **elonmusk** (single low-res ACCEPTABLE), **tamames/rosalia** (single good but need pose coverage), **kirk/beast/speed** (cleaner replacements/supplements). Netanyahu is adequately covered.
4. **Exact photos (character/features/reason)?** See table in section 10.2: P0 minimum 20–25 photos (rubius 5, listo 5, yamal 5, vegeta777 5, willyrex 4–5 replacements); P1 total ~45–55 photos: tamames 3–4, rosalia 3–4, elonmusk 4–5, vinicius 3–4, kirk 3–4, beast 2–3, speed 3–4 single-subject; netanyahu optional 1–2. All need ≥1200×1200 (prefer 1600), eye ≥120 px (prefer 150), sharp/even light/no cast/no occlusions/filters, 2 front + 2 three-quarter ±25–35° (+ optional ±45°), neutral/slight smile, rights/provenance documented. Reasons per character are in section 10.2 (blur, tiny eye distance, roll, cast, yaw, low resolution, multi-face/dark, lack of pose coverage).
5. **Which model has the most potential to surpass GHOST-1?** Among models actually tested: **GHOST-2** is the only near-drop-in with slight automatic/sharpness gain (0.896/0.739, sharpness 144 vs 0.891/0.731/116) and Apache-2.0 metadata, but it does not solve recognizability and costs +213 MB/~1.6× latency; none of the 5 alternatives came close (centroid 0.349–0.640, generic visual, worse licences). Longer-term research: **DreamID-V** (Apache-2.0-tagged, 1.3B/14B diffusion transformer, GPU-only) is the most promising direction but infeasible for current native offline CPU Android; VFace/REFace/LivingSwap are GPU/non-commercial. No untested model is claimed better without evidence.
6. **Is training/fine-tuning viable?** Not now. 27 files/13 identities with 1–5 photos each, no rights/consent clearance and no GPU training setup make fine-tuning unjustified and likely to overfit. Future prerequisites: 100–300 consented high-res diverse images per character, GPU compute, human/held-out evaluation, export/distillation to ONNX and POCO benchmark, plus licence review; separate owner-approved phase.
7. **What are storage/memory/processing costs?** Current GHOST-1 unchanged: 492 MiB model baked in, experimental APK 409.86 MB, embeddings reduced 53,248→26,624 B, NO new runtime libs; emulator E2E 1.2–3.45 s/effect (x86_64), PSS ~1.01 GB, offline; physical POCO pending. Alternatives: AlphaFace 556 MB/5.7 s desktop/Non-Commercial; HyperSwap 403 MB/0.43 s/ResearchRAIL; UniFace 407 MB/3.5 s/no licence; HifiFace 204 MB+22 MB/0.53 s/Unknown; SimSwap 239 MB+22 MB/1.15 s/Non-Commercial; GHOST-2 739 MB/0.40 s; GHOST-3 856 MB/0.57 s; 512 pixel-boost ~4× latency (median 987 vs 249 ms desktop) and higher peak memory for flat identity; DreamID-V multi-GB GPU class not feasible offline Android.
8. **What to implement next and why?** Next: owner visual review/physical POCO validation of the private experimental mean_raw APK; collect exact P0/P1 photos (section 10); regenerate deterministic raw-mean embeddings from cleaned photos and re-run inventory/9-target experiment/human review. Keep merged branch as experimental until approved; only revisit GHOST-2 with explicit approval if cleaned data + human panel still fail, and research licensable stronger models separately. Do not integrate alternatives or train now because evidence shows no recognizability gain and licences/perf block them.
9. **What changed in the experimental APK?** Deterministic elementwise `mean_raw` embedding selection (no Random, no L2 normalization, equal-dimension validation; legacy multi-vector fallback), 13 precomputed single vectors (26,624 B) with updated manifest provenance/version `phase5.10-mean-raw-1`; tests updated for both new single-vector and legacy bundles; everything else (UI, camera, offline permissions, GHOST-1 model, ORT, 13 effects) unchanged; private debug APK with beta bundle hashes and stable Phase 5.5 APK/bundle untouched.
10. **What is pending?** Physical POCO F7 Pro validation (latency/memory/thermal/battery/visual), owner approval to merge/promote and replace production bundle, user-supplied photos with rights/provenance (exact list section 10), legal review of GHOST weights plus ArcFace/SCRFD/dataset photo terms, human multi-rater recognizability review, and a separate approval-gated model decision/Phase 5.11 if desired (not started). Also CI/commit record for this branch must be green and worktree clean before handoff (section 14).

---

## 14. Commit, push and CI record

- **Implementation commit:** `2ef8dc2` (`Implement deterministic mean_raw source embeddings`) on branch `phase5.10-identity-improvement` (base `17c0826`); changed 4 files, 63 insertions / 13 deletions; includes deterministic runtime mean and unit/instrumented test compatibility changes.
- **Report commit:** `c920b85` (`Document Phase 5.10 identity improvement research`) on branch `phase5.10-identity-improvement`; branch pushed to `origin/phase5.10-identity-improvement` (no merge to main, no PR opened).
- **CI:** GitHub Actions workflow `Android CI` (ID `454916449`) was dispatched on `phase5.10-identity-improvement` at commit `c920b85b6d6b3f17dcece80eed6d96541750833c` because the workflow's `push`/`pull_request` filters only cover `main`. Run **`50022840018` SUCCESS** (3m54s): Gradle validation, unit tests, lint, assemble debug, assemble release unsigned, upload debug APK artifact — all passed. The follow-up record commit changes only this section (no code/model/bundle change) and is pushed to the same branch; its final branch CI run is verified green via GitHub Actions, while `main` remains untouched at `17c0826`.
- **Tests summary:** JVM **179 tests / 23 suites / 0 failures / 0 skipped**; lint 0 errors / 8 warnings; emulator connected **33 tests / 0 failures / 4 skipped**; offline airplane-mode rerun **11 tests OK**, all 13 effects `PHASE55_EFFECT` with distinct output SHA-256; experimental APK 409,859,631 B SHA-256 `c8810cc9…`; stable Phase 5.5 APK/bundle hashes unchanged.
- **Worktrees at handoff:** Android branch clean after record commit; `main` untouched at `17c0826`; original web repo untouched at `b0eba76`; all private artifacts outside Git under `~/models/kirkify/`; Phase 5.11 not started.
