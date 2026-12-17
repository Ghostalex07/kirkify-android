# Phase 5.9 — Identity Quality Research (All 13 Characters)

**Date:** 2026-12-17  
**Phase:** 5.9 — research, audit and experimentation only.  
**Status:** Research report complete; **awaiting owner approval before any production change.**

## Scope and guardrails

- **No production change was made.** The production model (`ghost_1_256.onnx`), production embeddings, APK, Android inference code, manifest/bundle, and the stable Phase 5.8 APK are untouched.
- **No change to the original web repository.** It was used read-only at commit `b0eba76` and remains clean.
- **No model weights, private photos, or embeddings were committed to Git.** Only this report was added to the Android repository; all scripts, logs, downloaded models and comparison sheets live in the private experiments tree outside Git (`<private-models>/kirkify/experiments/phase5.9/`).
- **No Phase 5.10 implementation, no new APK, no redistribution, no deletion of old resources.**
- All claims below are backed by the experiments actually run in this phase (numeric logs and contact sheets listed in section 13). Where human visual inspection disagrees with an automatic metric, this report says so explicitly.

---

## Executive summary

1. **The main bottleneck is the generator, not only the embeddings.** The current pipeline uses 1-block GHOST at 256 px (`ghost_1_256`) with raw 512-d ArcFace embeddings and picks **one random source embedding per request**. On the 13-character cast the automatic identity proxy is high (mean output-to-cast centroid cosine ~0.89), yet **every character visually collapses toward the same target-woman face**; a human cannot reliably tell the 13 characters apart. Passing proxy thresholds is therefore not evidence of recognizability.
2. **L2-normalizing embeddings is destructive.** Feeding unit-norm embeddings (norm = 1) to GHOST destroys identity: output-to-centroid cosine drops from ~0.89 to ~0.09 and identity margin becomes negative (~−0.05). GHOST expects the original raw norm (~15–24, mean ~20). **Do not normalize embeddings to unit length.**
3. **Averaging raw embeddings is the best embedding strategy.** `mean_raw` beats single-photo selection (`best_single_quality`) on every multi-source character and target: all-target centroid 0.887 vs 0.859, margin 0.727 vs 0.710, and 0.894 vs 0.867 on the primary target (`williams_smile`). Re-normalizing the mean back to the original mean norm (`mean_l2_renorm_mean_norm`) is slightly higher still (0.897 all-target / 0.906 primary) and remains safe; unit-norm is not. Weighted/median/target-pose selection are worse than plain mean.
4. **Dataset is thin and uneven.** 27 files across 13 characters; 1 file has no detectable face, 10 files are LOW_QUALITY, 5 are ACCEPTABLE, 11 RECOMMENDED. **7 of 13 characters have a single source photo only** (tamames, vegeta777, yamal, rosalia, elonmusk, rubius, listo), and 4 of those 7 are LOW_QUALITY (vegeta777, yamal, rubius, listo). Replacing weak photos and collecting a small multi-pose set for the 7 singletons is the highest-value data action.
5. **Bigger GHOST blocks do not close the recognizability gap.** GHOST 2-block and 3-block are technically near-drop-ins (same inputs/outputs) but visually still produce the same generic target-like faces; identity metrics barely move (ghost_2: +0.002 centroid / +0.006 margin, slightly sharper but +43% model size and ~1.6× CPU latency; ghost_3: worse metrics, +66% size, ~2.2× latency). **Not recommended as the solution.**
6. **InsWapper-128 is not acceptable.** In this integration it transfers *less* source identity (output-to-centroid cosine 0.529 vs 0.894 for GHOST, visually closer to the target woman), is ~5× slower, has a larger model with extra embedding-mapping/alignment dependencies, and is **Non-Commercial**. **Rejected.**
7. **Best path:** (a) immediate, low-risk embedding fix — replace random selection with one deterministic `mean_raw` embedding per character, no unit-normalization; (b) replace the weak/single-source photos using the brief in section 4; (c) only then, with owner approval, run a controlled candidate comparison against a stronger, license-compatible face-swap generator (or a licensed commercial model). No model change is justified on the current evidence.

---

## 1. Pipeline audit (current production state)

### 1.1 Runtime path

| Stage | Current implementation | Finding |
|---|---|---|
| Input photo | App photo preview/preparer, app-private working copy, offline | OK; no network/backend |
| Face detection | SCRFD 10G (`scrfd_10g_bnkps.onnx`) via ONNX Runtime Android | OK; used for all experiments as reference detector |
| Face alignment | 5-landmark alignment to 224 px (original 0.2.1 five-pose logic), crop resized to 256×256 for GHOST | Matches original GHOST pipeline used for embeddings |
| Source embedding | Precomputed raw 512-d ArcFace iResNet100 (`backbone.pth`, original InsightFace pipeline), `effect_embeddings.bin` (float32 LE, 26 vectors) | Correct dtype/layout; **raw vectors, norm 14.6–24.0**; preprocessing consistent with original GHOST (no L2) |
| Embedding selection | `DefaultLocalPhotoProcessor` selects `embeddingSet.embeddings[random.nextInt(embeddingSet.embeddings.size)]` **per request** | **Defect for identity consistency**: multi-source characters make output non-deterministic and usually pick one noisy photo; 7 characters have only 1 vector so random is a no-op for them |
| Generator | `ghost_1_256.onnx` (1-block GHOST, 256, target `[1,3,256,256]` ±1 RGB NCHW, source `[1,512]` raw float, outputs 0..8; output `y*0.5+0.5`) | Main quality bottleneck; 1-block is the smallest GHOST variant |
| Packaging | Model copied from private bundle asset, verified by size/SHA-256, extracted to app storage; ORT Android 1.28.0 | Asset swap for another GHOST checkpoint is low-code-change but adds significant APK/install size |
| Manifest | `phase5.5-all-effects-1`, 13 effects, 26 vectors (3+3+1+3+5+3+1+2+1+1+1+1+1), `available_private`, provenance warnings | Manifest accurately flags private/unverified provenance; dataset quality is not represented |
| Tests | Prior phases validated contracts, errors, all 13 effects and visual smoke, not recognizability | Existing automated metrics can pass while faces look alike; add perceptual/distinctiveness checks only as screening, never as sole acceptance |

### 1.2 Code-level observations

- The random selection in `DefaultLocalPhotoProcessor.kt` is the only runtime defect found: a deterministic mean vector per effect would make output reproducible and reduce variance.
- Existing embeddings were generated with the validated original GHOST preprocessing (SCRFD 0.2.1 + InsightFace 0.2.1 five-pose 224 alignment + raw 512-d ArcFace without L2). Experiments confirmed this exact pipeline; no preprocessing mismatch was found for GHOST.
- No memory, threading, caching, file-deletion, or offline guarantee defect was observed in this audit.
- The reference photos in the web repository are uneven and, for several characters, visibly low-resolution or badly posed; this limits any embedding strategy regardless of generator.

---

## 2. 13-profile quality inventory

Objective measurements on the chosen face per source photo: eye distance in original pixels, Laplacian variance of the 224 aligned crop (sharpness), landmark-based yaw/roll proxies, exposure, color-cast ratio, border contact, and cosine to other photos of the same character. Classification rules (also stored in the inventory log):

- **REJECTED:** unreadable, 0 faces, eye < 28 px, sharpness < 55, >25% black crop, or identity outlier mean cos < 0.25.
- **RECOMMENDED:** not rejected, eye ≥ 80 px, sharpness ≥ 250, |roll| < 12°, |yaw| < 0.22, brightness 55–200, color cast ≤ 0.45, no border, and cluster mean cos ≥ 0.45 when >1 source.
- **ACCEPTABLE:** usable, not recommended, no low-quality trigger.
- **LOW_QUALITY:** not rejected but any of: eye < 40, sharpness < 85, |roll| > 15°, |yaw| > 0.30, exposure outside 55–200, color cast > 0.45, border contact, cluster mean cos < 0.45 (or weak peer cos).

### 2.1 Per-character summary

| Character | Files | Usable / vectors | Best classification | Weaknesses / notes |
|---|---|---|---|---|
| kirk | 3 | 3 / 3 | `kirk_2` RECOMMENDED (eye 91, sharp 470, yaw 0.22) | `kirk_0` color cast 0.55; `kirk_1` blur (eye 47, sharp 67, cast 0.47); all three cluster cos 0.80–0.84 (consistent identity) |
| beast | 3 | 3 / 3 | `beast_0` RECOMMENDED (eye 361, sharp 2181) | `beast_1` yaw −0.30, sharp 202; `beast_2` sharp 150; cluster cos 0.70–0.73 (moderate consistency) |
| tamames | 1 | 1 / 1 | `tamames_0` RECOMMENDED (eye 83, sharp 1591, front) | **single source**; lower eye size only |
| speed | 3 | 3 / 3 | `speed_0` / `speed_1` RECOMMENDED | `speed_2` ACCEPTABLE (eye 147, sharp 668, dark 68); detections contain 2–3 faces in some images (chosen face used); cluster cos 0.78–0.93 |
| willyrex | 5 | 5 / 5 | `willyrex_0` ACCEPTABLE (eye 77, sharp 290) | `willyrex_1` and `_3` roll −16°; `_2` color cast 0.56; `_4` blur sharp 84; only 1 acceptable photo out of 5 |
| netanyahu | 3 | 3 / 3 | `netanyahu_0/1/2` all RECOMMENDED | Best-covered profile: eye 104–178, sharp 328–643, cluster cos 0.77–0.82; `_2` brighter 172 |
| vegeta777 | 1 | 1 / 1 | `vegeta777_0` LOW_QUALITY (eye 85, sharp 148, roll −18°) | **single source**, rolled and soft |
| vinicius | 3 | 2 / 2 | `vinicius_1/2` RECOMMENDED (cos 0.85) | `vinicius_0` **REJECTED** (0 faces); 2 good remaining |
| yamal | 1 | 1 / 1 | `yamal_0` LOW_QUALITY (eye 87, sharp 331, yaw −0.35, cast 0.69) | **single source**, strong yaw and color cast |
| rosalia | 1 | 1 / 1 | `rosalia_0` RECOMMENDED (eye 158, sharp 874) | **single source**, otherwise strong |
| elonmusk | 1 | 1 / 1 | `elonmusk_0` ACCEPTABLE (eye 66, sharp 319, bright 165) | **single source**, small eye distance / bright |
| rubius | 1 | 1 / 1 | `rubius_0` LOW_QUALITY (eye 49, sharp 83, roll 21°, cast 0.49) | **single source**, blur+roll+cast; worst multi-defect photo |
| listo | 1 | 1 / 1 | `listo_0` LOW_QUALITY (eye 34, sharp 88, cast 0.58) | **single source**, very low resolution (eye 34 px) and color cast |

**Totals:** 27 files → 26 usable embeddings; 11 RECOMMENDED, 5 ACCEPTABLE, 10 LOW_QUALITY, 1 REJECTED (`vinicius_0`). Characters with only one usable source: **tamames, vegeta777, yamal, rosalia, elonmusk, rubius, listo (7)**. Of these, 4 are LOW_QUALITY, 1 ACCEPTABLE, 2 RECOMMENDED.

### 2.2 Full file-level measurements

Values are from the inventory log; `cos` is mean cosine to the other usable photos of the same character (blank when single).

| Character | File | Class | Eye px | Sharpness | Yaw | Roll° | Brightness | Cast | Cos | Main reasons |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---|
| kirk | kirk_0.jpg | LOW | 432 | 581 | −0.24 | −8 | 81 | 0.55 | 0.81 | color cast |
| kirk | kirk_1.jpg | LOW | 47 | 67 | 0.11 | −8 | 111 | 0.47 | 0.82 | blur, color cast |
| kirk | kirk_2.jpg | REC | 91 | 470 | 0.22 | 8 | 147 | 0.33 | 0.84 | — |
| beast | beast_0.jpg | REC | 361 | 2181 | −0.16 | −5 | 125 | 0.06 | 0.71 | — |
| beast | beast_1.jpg | ACC | 109 | 202 | −0.30 | −11 | 142 | 0.20 | 0.72 | borderline yaw/sharpness |
| beast | beast_2.jpg | ACC | 111 | 150 | 0.04 | −3 | 125 | 0.34 | 0.72 | soft |
| tamames | tamames_0.jpg | REC | 83 | 1591 | −0.13 | 3 | 158 | 0.16 | — | single source |
| speed | speed_0.jpg | REC | 148 | 1049 | −0.06 | 1 | 89 | 0.40 | 0.78 | — |
| speed | speed_1.jpg | REC | 138 | 1038 | 0.20 | 1 | 77 | 0.26 | 0.86 | — |
| speed | speed_2.jpg | ACC | 147 | 668 | 0.22 | 4 | 68 | 0.29 | 0.85 | dark |
| willyrex | willyrex_0.jpg | ACC | 77 | 290 | 0.02 | 1 | 118 | 0.11 | 0.76 | small eye |
| willyrex | willyrex_1.jpg | LOW | 100 | 1099 | 0.14 | −16 | 111 | 0.26 | 0.75 | roll |
| willyrex | willyrex_2.jpg | LOW | 123 | 1591 | −0.01 | −2 | 92 | 0.56 | 0.69 | color cast |
| willyrex | willyrex_3.jpg | LOW | 126 | 281 | 0.11 | −16 | 109 | 0.19 | 0.73 | roll |
| willyrex | willyrex_4.jpg | LOW | 143 | 84 | −0.03 | 3 | 93 | 0.28 | 0.72 | blur |
| netanyahu | netanyahu_0.jpg | REC | 178 | 328 | 0.00 | −2 | 135 | 0.21 | 0.79 | — |
| netanyahu | netanyahu_1.jpg | REC | 177 | 643 | −0.00 | −1 | 145 | 0.22 | 0.82 | — |
| netanyahu | netanyahu_2.jpg | REC | 104 | 390 | 0.01 | −0 | 172 | 0.27 | 0.77 | — |
| vegeta777 | vegeta777_0.jpg | LOW | 85 | 148 | 0.23 | −18 | 106 | 0.36 | — | single, roll, soft |
| vinicius | vinicius_0.jpg | REJ | — | — | — | — | — | — | — | 0 faces detected |
| vinicius | vinicius_1.jpg | REC | 121 | 273 | −0.03 | 1 | 103 | 0.32 | 0.85 | — |
| vinicius | vinicius_2.jpg | REC | 112 | 1051 | −0.19 | −1 | 107 | 0.20 | 0.85 | — |
| yamal | yamal_0.jpg | LOW | 87 | 331 | −0.35 | 7 | 89 | 0.69 | — | single, strong yaw, cast |
| rosalia | rosalia_0.jpg | REC | 158 | 874 | 0.14 | −2 | 120 | 0.43 | — | single |
| elonmusk | elonmusk_0.jpg | ACC | 66 | 319 | −0.05 | −3 | 165 | 0.19 | — | single, small eye, bright |
| rubius | rubius_0.jpg | LOW | 49 | 83 | −0.18 | 21 | 69 | 0.49 | — | single, blur, roll, cast |
| listo | listo_0.jpg | LOW | 34 | 88 | −0.04 | 7 | 154 | 0.58 | — | single, very low res, cast |

---

## 3. Photos to replace

Priority is driven by usability for embedding generation and by visual inspection of the source crops.

**Must replace / discard**

| Character | Photo | Action | Why |
|---|---|---|---|
| vinicius | `vinicius_0.jpg` | **Remove/replace** | 0 faces detected (unusable) |
| rubius | `rubius_0.jpg` | **Replace** | Only photo; eye 49 px, blur 83, roll 21°, color cast 0.49 |
| listo | `listo_0.jpg` | **Replace** | Only photo; eye 34 px, color cast 0.58 (low-res crop drives away detail) |
| yamal | `yamal_0.jpg` | **Replace** | Only photo; strong yaw −0.35, color cast 0.69 |
| vegeta777 | `vegeta777_0.jpg` | **Replace** | Only photo; roll −18°, soft sharpness 148 |
| willyrex | `willyrex_1`, `_2`, `_3`, `_4` | **Replace/drop** (keep at most `_0`; still only ACCEPTABLE) | 4/5 have roll, color cast or blur; even `_0` has eye 77 px |

**Should replace / upgrade (weak or inconsistent)**

| Character | Photo | Action | Why |
|---|---|---|---|
| kirk | `kirk_0.jpg`, `kirk_1.jpg` | Replace with cleaner neutral-light front/3-4 portraits | color cast 0.55; `kirk_1` blur 67 / eye 47; only `kirk_2` is recommended |
| beast | `beast_1.jpg`, `beast_2.jpg` | Replace or supplement with sharper neutral-pose photos | borderline yaw −0.30 on `_1`; soft 150–202; only `_0` strong |
| tamames | `tamames_0.jpg` | Keep as baseline; add 2–3 better-lit neutral portraits | single source, yaw −0.13 acceptable but thin coverage |
| rosalia | `rosalia_0.jpg` | Keep; add 2–3 diverse neutral poses with cleaner neutral color | single source, cast borderline 0.43 |
| elonmusk | `elonmusk_0.jpg` | Replace or supplement | single source, eye only 66 px, bright 165 |
| speed | `speed_2.jpg` | Optional replace | dark 68 / ACCEPTABLE; `_0` and `_1` are good |

**Keep as-is baseline**

- `netanyahu_0/1/2` (all RECOMMENDED, consistent, well covered)
- `speed_0`, `speed_1` (RECOMMENDED)
- `vinicius_1`, `vinicius_2` (RECOMMENDED, consistent; delete `vinicius_0` only)
- `beast_0` (RECOMMENDED, highest resolution)
- `kirk_2`, `tamames_0`, `rosalia_0` (best available for their characters)

---

## 4. Proposed missing photos per character

### 4.1 Shared capture/curation brief (apply to all 13, especially the 7 single-source characters)

- **Count:** 5–8 accepted photos for characters currently single-source; at least 4 for everyone. At least 1 front/neutral, 2 at ±15–25° three-quarter angle, 1 mild profile only if clearly the same person, 1 natural smile and 1 neutral closed-mouth expression.
- **Framing:** head-and-shoulders, face fully inside frame, no crop through hairline/chin; eyes at least **120 px apart** in the delivered file (~150+ px preferred), sharp focus on eyes, no motion blur, no heavy beauty filter, no sunglasses/hat/mask, eyes open, no hand on face.
- **Pose:** yaw within ±0.20, roll within ±10°, similar pitch to camera; avoid extreme high/low angles.
- **Lighting/color:** even soft front/daylight, neutral exposure (mean 90–170), no strong colored gels/casts, no harsh side shadow, no overexposure. Avoid `kirk_0`-style cast and `speed_2`/`yamal_0` darkness.
- **Identity consistency:** all photos must clearly be the character; avoid caricature, heavy editorial retouching, face paint/makeup that changes skin tone, or images from different life stages. Check pairwise ArcFace cosine ≥ 0.45 (ideally ≥ 0.70) against the current good references before admitting a new photo.
- **Rights/provenance:** record source URL, author, license and date, and confirm permission for private use; do not add unverified or copyrighted material to production bundles or Git.
- **Workflow:** keep originals outside Git; run inventory; reject faces <28 px/0 faces/outlier; prefer RECOMMENDED photos; generate candidate embeddings with both frontend/backend to compare embeddings and images; only replace after A/B review.

### 4.2 Per-character request list

| Character | Current usable | Requested new photos | Specific needs |
|---|---:|---:|---|
| kirk | 3 (1 REC) | 3–4 | Neutral lighting (fix cast), sharper than `kirk_1`; add 2 three-quarter and 1 neutral expression; keep consistency with `kirk_2` |
| beast | 3 (1 REC) | 2–3 | Sharp neutral yaw, especially replace `beast_1` yaw −0.30 and soft `_2`; avoid beard/hair occlusion |
| tamames | 1 | 3–4 | Add three-quarter and mild profile, neutral expression; already sharp front baseline |
| speed | 3 (2 REC) | 2 | Replace dark `_2`; add one clean smile and one three-quarter with even light |
| willyrex | 5 (0 REC, 1 ACC) | 4–5 | Highest immediate priority: clean front, two three-quarter, neutral roll, neutral color cast; discard rolled/cast/blur files |
| netanyahu | 3 (3 REC) | 1–2 optional | Already good; add one neutral closed-mouth or mild three-quarter for coverage |
| vegeta777 | 1 (LOW) | 4–5 | Replace rolled/soft single photo; front + three-quarter neutral, sharp eyes ≥120 px |
| vinicius | 2 (2 REC) | 2–3 | Drop 0-face file; add one smile and one three-quarter for more coverage |
| yamal | 1 (LOW) | 4–5 | Replace strong yaw + color cast; front-neutral, two three-quarter, mild profile, even light |
| rosalia | 1 (REC) | 2–3 | Add three-quarter and smile; keep neutral color/exposure |
| elonmusk | 1 (ACC) | 3–4 | Larger face in frame (eye ≥120 px), lower exposure than 165; add smile/three-quarter |
| rubius | 1 (LOW) | 4–5 | Replace blurry rolled cast photo; sharp front, three-quarter, neutral expression, even light |
| listo | 1 (LOW) | 4–5 | Replace 34 px-crop photo; high-resolution front + three-quarter + smile; neutral color |

---

## 5. Embedding-strategy comparison (GHOST 1-block, 5 targets)

### 5.1 Method

For each of the 13 characters, source embeddings were recomputed with the exact original GHOST pipeline (SCRFD 0.2.1 + five-pose 224 alignment + raw 512-d ArcFace iResNet100, no L2). Five targets were used: `williams_smile` (primary), `hadfield`, `jemison`, `williams_rot_p30` (rotated/posed), `williams_uneven` (uneven light). Outputs (256) were evaluated with the original ArcFace encoder (224 resize): cosine to each source and to the cast centroid, best competing-character cosine, identity margin (centroid − best other), target cosine, sharpness.

**Caveat:** ArcFace cosine measures embedding-space identity agreement, not human recognizability. Visual review shows all GHOST-1 outputs are still visually similar generic target-like faces despite high scores; treat these metrics as necessary-but-not-sufficient screening.

### 5.2 Aggregate strategies (65 character×target rows where applicable; multi-source strategies n=30)

| Strategy | Rows | Sources avg | Output centroid cos | Identity margin | Target cos | Sharpness |
|---|---:|---:|---:|---:|---:|---:|
| `best_single_quality` | 65 | 2.0 | 0.859 | 0.710 | 0.004 | 108.8 |
| **`mean_raw`** | **65** | **2.0** | **0.887** | **0.727** | **0.003** | **108.8** |
| `mean_l2_renorm_mean_norm` | 30 | 3.17 | 0.897 | 0.738 | −0.006 | 110.0 |
| `mean_l2_unit_norm` | 65 | 2.0 | **0.095** | **−0.051** | 0.074 | 104.1 |
| `weighted_raw` | 30 | 3.17 | 0.883 | 0.733 | −0.003 | 109.6 |
| `weighted_l2_renorm_mean_norm` | 30 | 3.17 | 0.885 | 0.738 | −0.005 | 109.9 |
| `median_raw` | 30 | 3.17 | 0.888 | 0.727 | −0.003 | 109.4 |
| `mean_raw_l2dir_matchednorm` | 30 | 3.17 | 0.896 | 0.736 | −0.005 | 110.1 |
| `highest_res_single` | 30 | 3.17 | 0.831 | 0.683 | 0.000 | 110.3 |
| `target_pose_selected` | 30 | 3.17 | 0.822 | 0.657 | −0.017 | 109.9 |

### 5.3 Per-target centroid cosine (all 13 characters)

| Target | best_single | mean_raw | mean_l2_renorm | weighted_raw | median_raw | target_pose_selected | mean_l2_unit_norm |
|---|---:|---:|---:|---:|---:|---:|---:|
| williams_smile | 0.867 | **0.894** | 0.906 | 0.893 | 0.897 | 0.824 | 0.094 |
| hadfield | 0.871 | **0.898** | 0.903 | 0.890 | 0.893 | 0.825 | 0.112 |
| jemison | 0.830 | **0.857** | 0.863 | 0.849 | 0.855 | 0.802 | 0.077 |
| williams_rot_p30 | 0.867 | **0.896** | 0.909 | 0.892 | 0.900 | 0.837 | 0.090 |
| williams_uneven | 0.862 | **0.890** | 0.903 | 0.890 | 0.895 | 0.820 | 0.102 |

### 5.4 Per-character on primary target (`williams_smile`)

| Character | nSources | best_single centroid / margin | mean_raw centroid / margin | mean_raw source-mean cos | mean_raw norm |
|---|---:|---:|---:|---:|---:|
| kirk | 3 | 0.887 / 0.738 | **0.933 / 0.773** | 0.876 | 18.8 |
| beast | 3 | 0.849 / 0.715 | **0.929 / 0.743** | 0.835 | 20.7 |
| tamames | 1 | 0.897 / 0.765 | 0.897 / 0.765 | 0.897 | 17.0 |
| speed | 3 | 0.788 / 0.666 | **0.849 / 0.660** | 0.799 | 20.5 |
| willyrex | 5 | 0.841 / 0.667 | **0.924 / 0.733** | 0.817 | 20.0 |
| netanyahu | 3 | 0.832 / 0.739 | **0.892 / 0.799** | 0.828 | 17.1 |
| vegeta777 | 1 | 0.889 / 0.669 | 0.889 / 0.669 | 0.889 | 19.5 |
| vinicius | 2 | 0.873 / 0.768 | **0.895 / 0.777** | 0.861 | 20.1 |
| yamal | 1 | 0.875 / 0.688 | 0.875 / 0.688 | 0.875 | 24.0 |
| rosalia | 1 | 0.906 / 0.764 | 0.906 / 0.764 | 0.906 | 18.4 |
| elonmusk | 1 | 0.894 / 0.729 | 0.894 / 0.729 | 0.894 | 14.6 |
| rubius | 1 | 0.863 / 0.732 | 0.863 / 0.732 | 0.863 | 21.1 |
| listo | 1 | 0.874 / 0.716 | 0.874 / 0.716 | 0.874 | 23.8 |

### 5.5 Conclusions on embedding strategy

- **Mean of raw embeddings wins** over single/random/weighted/median/target-pose selection. Re-normalizing the mean to the original mean norm is marginally higher still and preserves expected signal scale; it is optional versus plain `mean_raw`.
- **Never use unit-length embeddings** with GHOST: identity collapses (centroid cos ≈ 0.09, margin negative). The model's source input was trained on raw ArcFace-scale vectors (norm ~15–24).
- Adding more *bad* source embeddings can hurt mean quality; cleaning the dataset (sections 3–4) is more important than adding photos blindly.
- The strategy change improves embedding fidelity but **does not by itself make characters visually recognizable**, because the 1-block generator remains the ceiling.

---

## 6. GHOST technical research

### 6.1 What GHOST does (from the validated original pipeline and model inspection)

- GHOST is a latent-code face-swap model: target face is aligned/cropped to 256×256, normalized RGB `(x/255 − 0.5)/0.5`; source is a single raw 512-d ArcFace embedding passed directly as `[1,512]` (no mapping matrix, no L2 normalization in the original code).
- Output is 9 tensors (outputs 0..8); the validated implementation uses output 0 (`y*0.5+0.5` → 256×256 RGB), then composites back. This matches prior Phase 5.2.2A/5.5 behavior and all Phase 5.9 experiments.
- Model variants (FaceFusion assets `models-3.0.0`):
  - `ghost_1_256.onnx` — 492 MB, SHA-256 `4eac2802…` (current production, 1 block).
  - `ghost_2_256.onnx` — 705 MB (738,727,769 B), SHA-256 `27ae9d0b…` (2 blocks).
  - `ghost_3_256.onnx` — 816 MB (855,514,631 B), SHA-256 `308d87f5…` (3 blocks).
  - All three share the same I/O contract: `target [1,3,256,256]`, `source [1,512]`, 9 outputs. All FaceFusion metadata lists GHOST as **Apache-2.0**.
- `ghost_2`/`ghost_3` checksums verified against FaceFusion `.hash` CRC32 values (`72136a0e`, `0c7d0b39`); models were downloaded privately only.

### 6.2 Why current identity is poor

1. **1-block generator capacity/quality ceiling.** Visually, GHOST-1 replaces facial detail heavily with target-like average structure; all 13 characters look like variations of the same smiling target woman. Going to 2/3 blocks changed pixel-level detail slightly (sharper skin/eyes) but did not produce recognizable character-specific features in the contact sheet.
2. **Embedding aggregation helps consistency, not generator expressiveness.** Mean raw embeddings increased ArcFace alignment to sources and reduced variance, but visual distinctiveness remained low. `mean_l2_unit_norm` shows the source vector's scale is part of the conditioning signal (norm collapse destroys identity).
3. **Averaging can wash out distinctive features if sources are noisy.** For willyrex (5 photos, only 1 acceptable) and kirk (2 low-quality), the mean is dominated by soft/cast photos. Cleaning the source set should improve both mean and per-photo quality.
4. **Proxy metrics are permissive.** Output-to-cast cosine ~0.89–0.93 and margins ~0.66–0.80 look strong even when the human eye sees near-identical outputs; high ArcFace similarity to references can coexist with low recognizability. We therefore do not recommend optimizing these numbers alone.
5. **Resolution and capture.** Current 224 aligned / 256 output is modest; source photos often only 34–100 px inter-eye distance. On-device face registration and output size also limit fine identity cues.

---

## 7. Alternative models comparison

Models evaluated or researched (private download only; license information from FaceFusion `face_swapper/core.py` and model sets):

| Model | Size | Resolution | License | Integration needs | Evaluated? | Outcome |
|---|---:|---:|---|---|---|---|
| `ghost_1_256` (current) | 492 MB | 256 | Apache-2.0 | Existing raw 512-d ArcFace embeddings | Yes | Baseline; centroid 0.894 (williams mean_raw), margin 0.73; visual faces too generic |
| `ghost_2_256` | 705 MB | 256 | Apache-2.0 | **Same I/O**, drop-in asset swap; same embeddings | Yes | Centroid 0.894, margin 0.744, sharper (138 vs 109), but +43% size, ~1.6× CPU latency; visual still generic; not a step change |
| `ghost_3_256` | 816 MB | 256 | Apache-2.0 | Same I/O, drop-in | Yes | Centroid 0.873, margin 0.713 (worse), ~2.2× latency; larger; not recommended |
| `inswapper_128` | 530 MB | 128 | **Non-Commercial** | Extra alignment template (`arcface_128`), 512×512 embedding map (`emap`) from model initializer, w600k ArcFace source encoder; different preprocessing | Yes | Centroid **0.529**, margin 0.416; visually closer to target woman (weaker swap); ~5× CPU latency; license blocks product use; **rejected** |
| `simswap_256` | ~? | 256 | Non-Commercial | Different embedding/alignment | No | License blocks; not tested |
| `blendswap_256` | ~? | 256 | Non-Commercial | Different pipeline | No | License blocks; not tested |
| `hyperswap_*` | — | — | ResearchRAIL | Additional integration/training requirements | No | Research-only license; not suitable for production without licensing |
| `uniface_256` / `hififace_*` | — | — | Unknown | Unknown | No | License unknown; cannot ship without clearance |

### 7.1 Measured model comparison (same 13 characters × 5 targets, private host CPU, 4 threads)

`mean_raw` rows: ghost models n=65, inswapper n=30 multi-source (single-source uses the single w600k embedding).

| Model | Mean output-to-centroid cos | Mean margin | Mean output sharpness | Mean CPU latency | Size / license |
|---|---:|---:|---:|---:|---|
| `ghost_1_256` | 0.887 | 0.727 | 109 | 284 ms | 492 MB / Apache-2.0 |
| `ghost_2_256` | **0.889** | **0.733** | **138** | 440 ms | 705 MB / Apache-2.0 |
| `ghost_3_256` | 0.874 | 0.710 | 115 | 614 ms | 816 MB / Apache-2.0 |
| `inswapper_128` | 0.651 | 0.527 | 104 | 1463 ms | 530 MB / **Non-Commercial** |

On the primary `williams_smile` target with all 13 characters (clean `eval_final` run, `mean_raw`):

| Model | Source-mean cos | Centroid cos | Identity margin | Mean pairwise output cos (distinctiveness; lower is better) | Max pairwise output cos |
|---|---:|---:|---:|---:|---:|
| `ghost_1_256` | 0.863 | 0.894 | 0.735 | 0.033 | 0.262 |
| `ghost_2_256` | 0.863 | 0.894 | 0.744 | 0.044 | 0.221 |
| `ghost_3_256` | 0.842 | 0.873 | 0.713 | 0.058 | 0.282 |
| `inswapper_128` | 0.507 | 0.529 | 0.416 | 0.155 | 0.442 |

**Caveats:** host CPU latencies are not device timings; the inswapper integration was reconstructed from FaceFusion/InsightFace inputs (emap transform, `arcface_128` target crop, channel order) and matches the known official pathway, but alternative preprocessing might change its numbers; even so, its Non-Commercial license and weaker visual swap are disqualifying for production. The test covers 5 synthetic/target images, not a large benchmark.

---

## 8. Real experimental results

All experiments were executed locally in the existing Python environment (numpy/onnxruntime/opencv/insightface) on 2026-12-17. No Android build or device inference was run in this phase.

1. **Dataset inventory** on the 27 web-repo files: 26 usable embeddings extracted with original ArcFace iResNet100; 13 profile cluster consistency tables; classifications above; embeddings saved as per-source `.npy` (private, outside Git).
2. **Embedding strategy experiment:** 10 strategies × 13 characters × 5 targets = 405 GHOST-1 generations; metrics logged per result; contact sheets for 6 representative characters × 2 targets plus an all-13 best-vs-mean sheet. Results: mean/l2-renorm strategies top; unit-norm collapses identity; single/highest-res/target-pose worse.
3. **Model experiment:** ghost_1 vs ghost_2 vs ghost_3 vs inswapper on the same cast/targets (65/30 rows per model/strategy) with latency and identity metrics; contact sheets for model comparison.
4. **Clean all-13 visual sheet** using `mean_raw` embeddings for all models, with source crop thumbnails and the aligned target column; plus final distinctiveness/identity JSON (`eval_final.json`).
5. **Experimental candidate embedding file** (private only): `candidate_mean_raw_13x512.f32` — 13 rows in manifest order, raw float32 LE, no L2 normalization (norms 14.6–24.0; SHA-256 `d9b096c83a2d967912bf598e7fe9bc6f2d88cf0e88d148b034148e2c41cbc051`). This is a **candidate for approval, not installed** in any production bundle.

### 8.1 Honest interpretation

- Numeric evidence shows `mean_raw` is the best safe embedding aggregation and that GHOST-2 has a tiny objective edge, but **human visual review shows the core problem persists across all tested models**: outputs remain dominated by the target's face and the 13 characters are not reliably recognizable as themselves.
- Inswapper-128 visually keeps more of the target face (less convincing swap) and scores lower on source identity in this setup; combined with non-commercial licensing it is not a viable path.
- **Conclusion:** embedding aggregation fixes inconsistency and some identity strength, but recognizability requires better source captures and a stronger generator; we should not claim the issue is solved by model swap 1→2/3 or by embeddings alone.

---

## 9. Visual comparison (private artifacts, outside Git)

All sheets are under the private experiments root (`<private-models>/kirkify/experiments/phase5.9/outputs/`):

| Sheet | What it shows |
|---|---|
| `all13_models_clean_williams.jpg` | Best overview: one row per character (13 rows), columns = aligned target, `ghost_1_256`, `ghost_2_256`, `ghost_3_256`, `inswapper_128`, with a source crop thumbnail and labels. Shows near-identical target-like outputs across Ghost 1/2/3 and a visibly weaker/more target-like result for inswapper. |
| `all13_best_vs_mean_williams.jpg` | Baseline best-single vs mean_raw embedding across all 13; mean is slightly stronger/consistent but characters still visually collapse toward the target. |
| `strategies_<char>_<target>.jpg` (kirk, beast, speed, willyrex, netanyahu, vinicius × williams_smile/hadfield) | Strategy side-by-side (best single, mean raw, weighted, median, unit-norm, target-pose, etc.). Unit-norm column visibly reverts to the target woman; mean columns retain more source structure than single noisy picks. |
| `ins_identity_check_fixed.jpg`, `ins_correct_kirk.jpg`, `ins4_*.jpg`, `ins_debug_*.jpg` | Inswapper integration debugging/verification (channel order, alignment templates, emap variants). Final verified output matches the expected FaceFusion/InsightFace pathway; lowest identity-transfer results are genuine for this model/setup. |

**Visual verdict (audited by human inspection of the contact sheets):** current GHOST-1, GHOST-2, GHOST-3 and inswapper all fail the “can a human identify the intended character across the 13” bar on these target images. GHOST-2/3 add detail/sharpness, not recognizable likeness. This is the central finding of Phase 5.9.

---

## 10. Android feasibility

| Candidate | Feasibility | Effort | Risks / blockers |
|---|---|---|---|
| Embedding strategy `mean_raw` | **High**; data + code change only | Small: regenerate `effect_embeddings.bin` (one vector per character), update manifest/provenance/hashes, remove random selection or make it deterministic, update tests/docs | Low risk; no new model; keeps current APK size and offline guarantees; needs owner approval to replace production embeddings |
| `ghost_2_256` | **Technical drop-in** (same inputs/outputs, Apache-2.0) | Small code/config change; private bundle verification + asset checksum updates; on-device timing/QA | **+213 MB model** (+~52% asset size / APK growth), ~1.6× CPU latency, potential memory/install/storage impact; measured identity/visual gain does not justify it alone |
| `ghost_3_256` | Technical drop-in | Small | +324 MB, ~2.2× latency, worse identity metrics; not recommended |
| `inswapper_128` | Structurally possible but **blocked** | Medium/high: add w600k ArcFace ONNX source encoder, emap 512×512 extraction, different target alignment/crop, different output normalization, new manifest/bundle type | **Non-Commercial license**; additional model asset (~500 MB? w600k ~166 MB) and preprocessing; 128 px output; ~5× CPU latency; weaker swap; no production path |
| Other models (simswap, blendswap, hyperswap, uniface, hififace) | Not evaluated in this phase | Medium if ever pursued | Non-commercial/research/unknown licenses block shipping; each needs its own alignment/embedding pipeline; must not be integrated without licensing and owner approval |

On-device testing was **not** performed in Phase 5.9 (research-only). Any next-phase candidate must be validated on the real POCO device for latency, memory, thermal behavior, APK size and visual output before approval. APK build/CI for this report only runs the normal unit/lint/build checks; it does not produce a new production model or approved APK.

---

## 11. Best-path recommendation

**Recommendation: do not change the production model in this phase; fix embeddings and data first, then gate any model change on a new approved comparison.**

Priority order:

1. **P0 — Deterministic raw mean embeddings (safe, evidence-backed).** Regenerate one embedding per character as the raw mean of accepted source photos (no unit normalization; optionally rescale the mean to the original mean norm, which scored marginally higher and stays in the ~15–24 norm range). Remove random per-request selection so results are reproducible. This alone improves consistency and ArcFace source alignment (all-target centroid 0.859→0.887; primary 0.867→0.894) but will not fully solve recognizability.
2. **P0 — Dataset replacement/capture.** Replace/remove the 1 rejected + 5 worst photos, fix willyrex's 4 bad photos, and collect 4–5 new photos for the 7 single-source characters using section 4's brief. Regenerate embeddings from the cleaned set and re-run the inventory/visual check. Do not admit photos with cast, roll, blur, low resolution, or inconsistent identity.
3. **P1 — Re-assess recognizability with cleaned data + mean embeddings.** Run human visual review on all 13 × representative targets; treat ArcFace similarity only as a screening gate. If human recognizability is still insufficient (expected with 1-block GHOST), proceed to a gated model evaluation.
4. **P1 — Gated model evaluation (requires explicit owner approval before any production change).** Test `ghost_2_256` as the least-risk candidate (Apache-2.0, drop-in) on device only if the owner accepts +213 MB/slower inference; expect a small sharpness/identity gain, not a transformation. In parallel, explore a genuinely stronger generator with a license compatible with the product; reject all Non-Commercial/Research/Unknown models for shipping. Do not ship `ghost_3` or `inswapper` based on these results.
5. **P2 — If stronger models are considered:** require a written license review, model provenance, on-device benchmark, APK size budget, and an owner-approved implementation phase. No silent/automatic integration.

**Recommendation classification:** No production change without owner approval; Phase 5.9 stops here. If owner approves only one change now, approve P0 (deterministic raw mean embeddings from cleaned data) — not a model swap.

---

## 12. Detailed implementation plan (proposed, not executed)

### Phase 5.10A — Embedding strategy + data cleanup (proposed, requires approval)

1. **Curate sources (private):**
   - Remove/replace `vinicius_0.jpg` (0 faces).
   - Replace `rubius_0`, `listo_0`, `yamal_0`, `vegeta777_0`, `willyrex_1..4`; upgrade `kirk_0/1`, `beast_1/2`, `elonmusk_0`; keep the rest.
   - Collect new photos per section 4 with provenance/rights documented; run inventory script; accept only RECOMMENDED candidates (or explicit owner exception), with cluster cos check.
2. **Regenerate embeddings:**
   - Run the validated original pipeline (SCRFD 0.2.1 + five-pose 224 alignment + raw 512-d ArcFace iResNet100, no L2) on final accepted sources.
   - Compute one embedding per character: plain `mean_raw` (recommended); optional variant `mean_l2_renorm_mean_norm` only if it beats plain mean on the new set in a side-by-side test. **Never unit-normalize.**
   - Validate norms in ~15–25 range, finite values, no NaN/Inf; save candidate `effect_embeddings.bin` + manifest in private bundle.
3. **Android code change (small):**
   - Replace random selection in `DefaultLocalPhotoProcessor` with deterministic selection of the single per-effect embedding (or deterministic mean if legacy bundles still contain multiple vectors, preserving compatibility).
   - Keep response contract, offline/error behavior, temp-file cleanup unchanged.
   - No model/asset swap, no new dependencies.
4. **Manifest/provenance/tests:**
   - Update manifest `embeddingCount` (13), start indices/pairs, provenance text, bundle hashes and constants/tests expecting 26 vectors.
   - Add unit tests for deterministic embedding use, vector count/layout validation, and regression tests for single-source/multi-source compatibility where applicable.
   - Update docs (this report supersedes/links Phase 5.5 counts) and keep all private artifacts outside Git.
5. **Validation gates before promotion:**
   - JVM/unit tests, lint, debug/release weight-free builds; CI green.
   - Private validation bundle build + emulator/device visual review on all 13; human recognizability checklist; latency/memory unchanged vs baseline (only embedding change).
   - Rollback: keep Phase 5.5 bundle/APK untouched; restoring old bundle/manifest is sufficient.

### Phase 5.10B — Optional model A/B (only with explicit owner approval)

1. Build private validation bundle with `ghost_2_256` (and optionally re-test ghost_1 as control) using the cleaned mean embeddings.
2. Measure on POCO: APK size/install, cold start/model extraction, per-image latency, memory, thermal, failure/cancellation behavior, and human visual distinctiveness across all 13 × multiple targets.
3. Gate: only adopt if human recognizability improves materially AND size/latency are acceptable AND license review is signed off. Ghost_3/inswapper rejected absent new evidence; no other model without license review.

### Phase 5.10C — Stronger-generator exploration (research, if 5.10A/B insufficient)

1. Shortlist only permissively licensed or licensable models; verify model card/license terms in writing.
2. Recreate evaluation harness with fixed 13×target matrix + human panel; require both automatic screening and human recognition.
3. No integration/production change until a separate owner-approved phase; no models/private assets in Git.

### Acceptance criteria for any future promotion

- All 13 characters are visually distinguishable as the intended person to a human reviewer on test targets (not merely passing cosine thresholds).
- Deterministic, reproducible outputs; no random embedding selection.
- All 13 effects remain offline-only; no network/backend.
- Unit/lint/build/CI green; device validation results recorded; no private data in Git; prior APK/bundles preserved.

---

## 13. Evidence and reproducibility (private, outside Git)

Base path: `<private-models>/kirkify/experiments/phase5.9/`

| Path | Contents |
|---|---|
| `scripts/inventory.py` | Dataset audit, classification, per-source embeddings (`.npy`) |
| `scripts/exp_embeddings.py` | 10-strategy × 13-character × 5-target GHOST-1 experiment + strategy sheets |
| `scripts/exp_models.py` | GHOST-1/2/3 vs inswapper model experiment + metrics |
| `scripts/eval_final.py` | Clean all-13 model sheet, distinctiveness metrics, candidate mean-raw embeddings |
| `logs/dataset_inventory.json` | Hashes, metrics, classifications, pairwise cosines, rules |
| `logs/embedding_experiments.json`, `logs/exp_embeddings_run.txt` | Full 405-row strategy metrics and run output |
| `logs/model_experiments.json`, `logs/exp_models_run.txt` | Full model comparison metrics, latencies, model hashes |
| `logs/eval_final.json`, `logs/eval_final_run.txt` | Clean all-13 identity/distinctiveness summary |
| `logs/candidate_mean_raw.json`, `embeddings/candidate_mean_raw_13x512.f32` | Experimental candidate embedding (not installed) |
| `models/` | Privately downloaded `ghost_2_256.onnx`, `ghost_3_256.onnx`, `inswapper_128.onnx` (not in Git) |
| `outputs/` | Contact sheets listed in section 9 |

Web repo source baseline: `kirkify.me-main` at `b0eba76` (read-only, unchanged). Original validated pipeline and model metadata references: FaceFusion `models-3.0.0` assets (accessed 2026-12-17; model metadata lists GHOST Apache-2.0, arcface_w600k and inswapper Non-Commercial, others Non-Commercial/ResearchRAIL/Unknown), FaceFusion `face_swapper`/`face_helper`/`face_recognizer`/`vision` sources (accessed 2026-12-17), InsightFace `inswapper.py` (accessed 2026-12-17), prior repo doc `docs/PHASE5.2.2A-ARCface-COMPATIBILITY.md`. All citations were consulted during this research on 2026-12-17.

## 14. Blockers, limitations and open questions

- **Human recognizability remains the unsolved problem.** No tested model/embedding alone produced strong recognizable likeness on current photos; a stronger generator/licensed model and improved photo capture are likely both required.
- **Proxy-metric risk:** ArcFace similarity can be high while faces look alike; do not use it as the sole acceptance metric.
- **Dataset limitations:** 7 single-source characters, 8 low-quality photos, only 27 source files; no new photos captured in this research-only phase.
- **Evaluation scope:** 5 target images, host CPU only, one reconstructed inswapper pathway; not a full device benchmark or exhaustive model survey.
- **Licensing:** inswapper/simswap/blendswap Non-Commercial, hyperswap ResearchRAIL, uniface/hififace Unknown — production use blocked without separate legal clearance. GHOST 1/2/3 are Apache-2.0 per FaceFusion metadata (still verify separately before distribution).
- **Approval required:** embedding replacement, manifest/bundle changes, any generator swap, and any new APK all await owner approval and a separate implementation phase.

---

## 15. Commit and CI record

- **Research report commit:** `c5dc456` (`Document Phase 5.9 identity quality research`) pushed to `origin/main`; GitHub Actions Android CI run **`50011970290` SUCCESS** (unit tests, lint, debug, release unsigned, debug APK artifact upload; no production model/embedding/APK code changed).
- **Follow-up record commit:** updates this section only with the record-commit CI result; it changes no code, model, embeddings, or bundle.
- **Worktrees at completion:** Android repo clean on `main`; original web repo clean/untouched at `b0eba76`.
