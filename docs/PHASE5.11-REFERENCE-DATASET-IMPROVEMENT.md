# Phase 5.11 — Reference Dataset Acquisition & Identity Improvement (Research)

**Date:** 2026-12-17  
**Branch:** `phase5.11-reference-dataset` (created from `phase5.10-identity-improvement` at `f93313e`; base main untouched at `17c0826`)  
**Repository:** `kirkify-android` (only this report is committed; no private photos, embeddings, manifests, models, APKs or logs are committed)  
**Private workspace:** `~/models/kirkify/experiments/phase5.11/`  
**Read-only web repo:** `/home/vaca/proyectos/kirkify.me-main` at `b0eba76` (untouched)

## Executive summary and decision

- **Phase 5.11 research PASS with explicit data gaps** (not a production/dataset promotion): all 13 characters were audited from the original 27 photos; public acquisition/evaluation/provenance ran; 127 new public candidates were evaluated; a private improved dataset of **38 selected references** (29 new public + 9 preserved baseline) was assembled; deterministic individual raw ArcFace embeddings and `mean_raw` were rebuilt; A/B/C ran on identical held-out targets; visual sheets were generated/reviewed for all 13 characters; originals and previous Phase 5.10/5.9 artifacts were preserved.
- **Dataset quality improved substantially but is still far below the 8–15-good-photos target for 12/13 characters.** Only **netanyahu has 7 selected good photos**; every other character has 1–5. Total selected classes: **18 RECOMMENDED, 19 ACCEPTABLE, 1 LOW_QUALITY (listo placeholder)**. Current audit had **2 RECOMMENDED, 13 ACCEPTABLE, 11 LOW_QUALITY, 1 REJECTED**. Mean eye distance improved for every character with replacements; several old photos turned out to be low-res duplicates of high-res public photos and were replaced.
- **Automatic A/B improves for every changed character under the improved reference centroid**: aggregate C (improved + `mean_raw`) vs A (current + `mean_raw`): centroid cosine **0.7214 → 0.8976** (+0.176), identity margin **0.5857 → 0.7707** (+0.185); B (improved dataset, best single) is **0.8265 / 0.7010**. **However, this is not sufficient evidence of human recognizability.** Single-reviewer visual inspection shows only modest/character-dependent gains; GHOST-1 256 px blending remains the dominant bottleneck. Some of the largest automatic deltas (tamames, rubius, yamal) reflect a reference-cluster shift (old low-res/outlier sources vs a new consistent public cluster), not proof that every human reviewer will recognize the output more strongly.
- **Still unresolved/urgent:** **listo** (no legitimate public identity/source found; only the old 540×360 placeholder), **willyrex** (3 good but only one new official avatar; news images had group/roll/cast/blur), **vegeta777** (one ACCEPTABLE multi-face news image replacing the old LOW; no sufficient clean single-subject refs), **yamal** (3 excellent new high-res photos, but all 2026 match/team contexts), **rubius** (1 strong new high-res public event photo, still single-source), plus **tamames/rosalía/elonmusk/vinicius/kirk/beast/speed** needing additional high-res diverse poses. Exact user photo requests are in §4.
- **No production APK, no merge to main, no stable bundle/embedding overwrite, no Phase 5.12 work.** `/home/vaca/proyectos/kirkify-me-main` and stable Phase 5.5 assets are untouched.

---

## 1. Current-dataset audit (all 27 original photos)

### 1.1 Pipeline and calibration

- **Detection/alignment/embedding:** validated original SCRFD 10G (`scrfd_10g_bnkps.onnx`, `det_thresh=0.6`, `det_size=640`) → insightface **0.2.1** five-point alignment 224×224 → original **ArcFace iResNet100** raw 512-d float32, **no individual L2 normalization**. Embeddings are saved as `.npy` and `<f4` `.f32`; cosine normalizes only at comparison time.
- **Extended metrics per photo:** original resolution/bytes/SHA-256; detected face box and face pixel size; face area fraction and detected-face count; SCRFD confidence; 5 landmarks and image-border margin; eye-distance px; yaw/roll/pitch proxies; aligned-crop Laplacian sharpness (plus eye/mouth/nose region sharpness); brightness/contrast/dynamic range/black and overexposed fractions/color-cast ratio/saturation; left-right and top-bottom lighting ratios; noise sigma; JPEG quality estimate/blockiness; possible-occlusion flags; embedding norm/hash; same-character pairwise cosine; duplicate/near-duplicate flags (ArcFace cosine ≥0.93 or 64-bit dHash Hamming ≤5).
- **Impostor calibration:** across the 13 current `mean_raw` centroids, 78 cross-character pairs gave cosine **mean 0.0229, std 0.0708, p95 0.1505, max 0.1626**. The severe identity-mismatch screen is `<0.10`; the recommended screening threshold is **0.30** (above impostor max by ~0.14). Within-character outlier detection uses pool consistency (max cosine to peers `<0.25` when ≥3 peers) and near-duplicate detection; these are screening thresholds, not universal uncalibrated cosine claims.
- **Classification rules used:** `REJECTED` if unreadable/0 faces, eye<28 px, sharpness<55, black/occluded crop>0.25, or severe identity screen <0.10. `LOW_QUALITY` if eye<60 px, min side<600 px, sharpness<100, |roll|>15°, |yaw|>0.32, brightness outside 50–210, contrast<25, cast>0.60, noise>9, JPEG quality estimate<35, blockiness>1.60, face touches border, possible occlusion, landmark outside image, or identity outlier. `RECOMMENDED` additionally requires min side≥1000 px, eye≥100 px, face width≥180 px, sharpness≥250, eye-region sharpness≥80, mouth-region sharpness≥40, |roll|<12°, |yaw|<0.24, brightness 55–200, contrast≥40, cast≤0.45, noise≤6, JPEG quality estimate≥50, blockiness≤1.45, exactly 1 detected face, no border/occlusion/identity-outlier flag, and screening cosine to current/expected character reference ≥0.30. `ACCEPTABLE` = not rejected/low and not all recommended criteria. Exact rules are in every private `evaluation.json`; reasons below are copied from the evaluator. **Automatic labels are screening aids; human review is still required.**
- **Comparison to Phase 5.9/5.10:** the current audit uses stricter/extended gates (quality estimate, blockiness, contrast, noise, occlusion, face size, identity outlier), so current labels are not identical to Phase 5.9's 11 RECOMMENDED; the original Phase 5.9 inventory was not overwritten. All 27 original files were readable; 26 had a detectable face (`vinicius_0` 0 faces → REJECTED).

### 1.2 Current classification summary

| Class | Count |
|---|---:|
| RECOMMENDED | 2 (`beast_0`, `rosalia_0`) |
| ACCEPTABLE | 13 |
| LOW_QUALITY | 11 |
| REJECTED | 1 (`vinicius_0`, 0 faces) |
| **Total** | **27** |

Single-source characters in baseline: `tamames, vegeta777, yamal, rosalia, elonmusk, rubius, listo` (7/13). Characters with ≥3 original files: kirk, beast, speed, willyrex, netanyahu, vinicius. Full per-photo audit table (27 rows; all current original files, untouched at `b0eba76`):

| Character | File | Original resolution | Bytes | Detected face box / face px | Eye px | Sharp (Lap) | Brightness/contrast cast | Yaw/Roll/Pitch | SCRFD score | Face % / faces | Embed norm | Cos to mean_raw | Classification | Reasons / notes |
|---|---|---:|---:|---|---:|---:|---|---|---:|---|---:|---:|---|---|
| kirk | kirk_0.jpg | 2454×3274 | 3,951,927 | [639,447,1716,1825] / 1077×1378 | 431.7 | 580.9 | 81/64 cast 0.55 | -0.24/-8.4/+0.40 | 0.913 | 18.5% / 1 | 20.59 | 0.9333 | ACCEPTABLE | yaw proxy -0.24 >= 0.24; color cast 0.55 > 0.45 |
| kirk | kirk_1.jpg | 474×355 | 15,709 | [164,62,275,201] / 111×139 | 47.3 | 67.0 | 111/56 cast 0.47 | +0.11/-8.2/+0.39 | 0.811 | 9.2% / 1 | 21.25 | 0.9403 | LOW_QUALITY | small face eye distance 47px < 60px; low original resolution min side 355px < 600px; soft/blur sharpness 67 < 100 |
| kirk | kirk_2.jpg | 474×553 | 33,741 | [149,91,374,391] / 225×300 | 91.4 | 469.9 | 147/58 cast 0.33 | +0.22/+7.6/+0.47 | 0.833 | 25.7% / 1 | 18.23 | 0.9438 | LOW_QUALITY | low original resolution min side 474px < 600px |
| beast | beast_0.jpg | 2136×2847 | 651,498 | [619,385,1420,1473] / 801×1088 | 361.4 | 2180.9 | 125/58 cast 0.06 | -0.16/-4.9/+0.44 | 0.861 | 14.3% / 1 | 22.09 | 0.8893 | RECOMMENDED | meets extended criteria |
| beast | beast_1.jpg | 838×1017 | 122,287 | [261,161,517,517] / 256×357 | 109.3 | 202.2 | 142/61 cast 0.20 | -0.30/-11.4/+0.39 | 0.829 | 10.7% / 1 | 24.39 | 0.912 | ACCEPTABLE | original min side 838px < 1000px; sharpness 202 < 250; yaw proxy -0.30 >= 0.24 |
| beast | beast_2.jpg | 534×712 | 55,347 | [140,134,369,454] / 229×320 | 110.8 | 150.1 | 125/65 cast 0.34 | +0.04/-3.4/+0.53 | 0.889 | 19.3% / 1 | 22.43 | 0.8986 | LOW_QUALITY | low original resolution min side 534px < 600px |
| tamames | tamames_0.jpg | 700×875 | 71,291 | [317,126,493,362] / 176×236 | 82.8 | 1590.7 | 158/47 cast 0.16 | -0.13/+3.2/+0.66 | 0.835 | 6.8% / 1 | 16.98 | 1.0 | ACCEPTABLE | original min side 700px < 1000px; face eye distance 83px < 100px; face width 176px < 180px; JPEG quality estimate 49 < 50 |
| speed | speed_0.jpg | 800×1200 | 217,783 | [247,241,567,679] / 320×437 | 148.0 | 1049.1 | 89/71 cast 0.40 | -0.06/+1.0/+0.38 | 0.869 | 14.6% / 3 | 19.23 | 0.8965 | ACCEPTABLE | original min side 800px < 1000px; multiple faces detected (3) |
| speed | speed_1.jpg | 800×1200 | 213,601 | [283,163,584,559] / 301×395 | 138.5 | 1038.3 | 77/73 cast 0.26 | +0.20/+0.5/+0.21 | 0.794 | 12.4% / 2 | 23.06 | 0.965 | ACCEPTABLE | original min side 800px < 1000px; multiple faces detected (2) |
| speed | speed_2.jpg | 800×1200 | 192,271 | [278,187,597,612] / 319×425 | 146.9 | 667.7 | 68/68 cast 0.29 | +0.22/+4.2/+0.23 | 0.838 | 14.1% / 1 | 22.83 | 0.963 | ACCEPTABLE | original min side 800px < 1000px |
| willyrex | willyrex_0.jpg | 1080×1350 | 507,523 | [471,152,640,389] / 168×237 | 77.0 | 289.9 | 118/55 cast 0.11 | +0.02/+1.0/+0.47 | 0.844 | 2.7% / 1 | 22.36 | 0.9091 | ACCEPTABLE | face eye distance 77px < 100px; face width 168px < 180px |
| willyrex | willyrex_1.jpg | 990×557 | 211,865 | [364,74,585,368] / 221×294 | 99.5 | 1099.5 | 111/76 cast 0.26 | +0.14/-15.9/+0.64 | 0.832 | 11.8% / 1 | 22.48 | 0.9006 | LOW_QUALITY | low original resolution min side 557px < 600px; head roll -15.9deg > 15deg |
| willyrex | willyrex_2.jpg | 640×640 | 123,619 | [209,181,470,549] / 261×368 | 122.7 | 1591.0 | 92/58 cast 0.56 | -0.01/-2.4/+0.47 | 0.821 | 23.4% / 1 | 22.10 | 0.8444 | ACCEPTABLE | original min side 640px < 1000px; color cast 0.56 > 0.45 |
| willyrex | willyrex_3.jpg | 1200×675 | 66,379 | [426,119,719,517] / 293×398 | 126.3 | 281.3 | 109/76 cast 0.19 | +0.11/-16.0/+0.65 | 0.796 | 14.4% / 1 | 23.40 | 0.8902 | LOW_QUALITY | head roll -16.0deg > 15deg; JPEG blockiness 1.62 > 1.60 |
| willyrex | willyrex_4.jpg | 1920×1080 | 232,401 | [747,178,1063,645] / 317×468 | 142.8 | 83.5 | 93/51 cast 0.28 | -0.03/+3.1/+0.49 | 0.839 | 7.1% / 1 | 22.74 | 0.8777 | LOW_QUALITY | soft/blur sharpness 84 < 100 |
| netanyahu | netanyahu_0.jpg | 883×1200 | 187,043 | [245,107,624,699] / 379×592 | 178.0 | 328.0 | 135/42 cast 0.21 | +0.00/-2.2/+0.70 | 0.891 | 21.2% / 1 | 17.46 | 0.9201 | ACCEPTABLE | original min side 883px < 1000px |
| netanyahu | netanyahu_1.jpg | 900×1200 | 179,114 | [252,146,626,737] / 374×591 | 177.0 | 643.3 | 145/50 cast 0.22 | -0.00/-1.3/+0.69 | 0.866 | 20.5% / 1 | 17.75 | 0.9459 | ACCEPTABLE | original min side 900px < 1000px |
| netanyahu | netanyahu_2.jpg | 824×1200 | 175,335 | [287,118,518,489] / 231×371 | 104.1 | 389.9 | 172/58 cast 0.27 | +0.01/-0.4/+0.63 | 0.832 | 8.7% / 1 | 20.04 | 0.9181 | ACCEPTABLE | original min side 824px < 1000px |
| vegeta777 | vegeta777_0.jpg | 960×1200 | 166,023 | [455,75,655,295] / 201×219 | 84.6 | 148.2 | 106/76 cast 0.36 | +0.23/-17.9/+0.36 | 0.829 | 3.8% / 1 | 19.52 | 1.0 | LOW_QUALITY | head roll -17.9deg > 15deg; possible occlusion: low eye-region detail (30); low mouth-region detail (18) |
| vinicius | vinicius_0.jpg | 800×1200 | 170,195 | none | – | – | – | – | – | 0 faces | – | – | REJECTED | unreadable or 0 faces detected by SCRFD |
| vinicius | vinicius_1.jpg | 835×1200 | 184,432 | [257,232,513,616] / 256×384 | 120.6 | 273.1 | 103/70 cast 0.32 | -0.03/+0.8/+0.53 | 0.822 | 9.8% / 1 | 21.05 | 0.963 | ACCEPTABLE | original min side 835px < 1000px |
| vinicius | vinicius_2.jpg | 800×1200 | 265,058 | [252,162,500,521] / 248×359 | 111.9 | 1051.1 | 107/45 cast 0.20 | -0.19/-1.4/+0.37 | 0.799 | 9.3% / 1 | 20.63 | 0.9614 | ACCEPTABLE | original min side 800px < 1000px |
| yamal | yamal_0.jpg | 558×783 | 128,600 | [150,181,360,464] / 210×283 | 87.3 | 331.4 | 89/48 cast 0.69 | -0.35/+6.6/+0.60 | 0.793 | 13.6% / 1 | 24.03 | 1.0 | LOW_QUALITY | low original resolution min side 558px < 600px; strong yaw/pose proxy -0.35 > 0.32; strong color cast 0.69 > 0.60 |
| rosalia | rosalia_0.jpg | 1280×2117 | 575,558 | [432,227,771,694] / 339×467 | 157.9 | 874.0 | 120/68 cast 0.43 | +0.14/-2.1/+0.66 | 0.882 | 5.8% / 1 | 18.38 | 1.0 | RECOMMENDED | meets extended criteria |
| elonmusk | elonmusk_0.jpg | 377×503 | 123,139 | [103,90,255,311] / 152×221 | 66.3 | 319.4 | 165/67 cast 0.19 | -0.05/-3.0/+0.57 | 0.920 | 17.7% / 1 | 14.62 | 1.0 | LOW_QUALITY | low original resolution min side 377px < 600px |
| rubius | rubius_0.jpg | 380×507 | 17,617 | [236,62,342,200] / 106×137 | 49.3 | 83.3 | 69/55 cast 0.49 | -0.18/+20.7/+0.51 | 0.717 | 7.6% / 1 | 21.14 | 1.0 | LOW_QUALITY | small face eye distance 49px < 60px; low original resolution min side 380px < 600px; soft/blur sharpness 83 < 100; head roll 20.7deg > 15deg |
| listo | listo_0.jpg | 540×360 | 37,938 | [261,44,340,152] / 79×108 | 34.0 | 87.8 | 154/60 cast 0.58 | -0.04/+6.8/+0.60 | 0.866 | 4.4% / 1 | 23.85 | 1.0 | LOW_QUALITY | small face eye distance 34px < 60px; low original resolution min side 360px < 600px; soft/blur sharpness 88 < 100 |

**Key baseline diagnosis:** only `beast_0` and `rosalia_0` pass all extended recommended gates. 10/27 are LOW_QUALITY, including 4 of 7 single-photo characters (`vegeta777, yamal, rubius, listo`). `willyrex` has only 2 acceptable of 5; `vinicius` one rejected plus 2 acceptable; `netanyahu` has 3 acceptable but all <1000 min side / modest sharpness. This supports the Phase 5.10 P0/P1 priorities.

---

## 2. Public reference acquisition, provenance and blockers

### 2.1 Sources and method

- **Wikimedia Commons** categories/year categories via MediaWiki API + direct HTML fallback were used for Charlie Kirk, MrBeast, Elon Musk, Benjamin Netanyahu, Rosalía, El Rubius, IShowSpeed, Vinícius Júnior and Lamine Yamal. Candidate titles were selected by identity/name, crop/portrait relevance, dimensions and exclusion of logos/maps/groups/duplicates; **127 public candidates** total were evaluated (not indiscriminate bulk downloading).
- **Tamames official website (`tamames.com`)** public CDN images were inspected; mostly logos/other people/optimized ≤500 px WEBP hero images; only one good 1800×1350 photo (`d596719c…`) plus 4 accessible public press images.
- **Official YouTube channel avatars** for `@Willyrex`, `@TheWillyrex`, and `VEGETTA777` public page metadata were evaluated (900×900). One Willyrex avatar was usable; the other was a logo/no face, and the Vegetta avatar produced no SCRFD face.
- **Public news pages via Bing News RSS** were used for Tamames, Willyrex and Vegeta777 (public page HTML/og:image only; no paywalls/logins). No authentication, paywall or technical restriction was bypassed. Images with overlay/watermark endpoints, default Twitter assets, or blocked/inaccessible pages were skipped.
- **No AI-generated references** were used.

### 2.2 Wikimedia rate-limit/blocker and derivative disclosure (important)

- Wikimedia API intermittently returned `cirrussearch-too-busy-error` and HTTP 429 "making too many requests"; **`upload.wikimedia.org` original-file downloads returned HTTP 429** from this network. The API was retried with delays/backoff and cached; no restriction was bypassed.
- New Wikimedia photos were therefore downloaded through the **official Wikimedia thumbnail service** (`thumb.wikimedia.org`, 1920 px long-side request) and stored privately as the accessed derivative files. Each provenance entry records `originalUrl`, original `width`/`height` from Commons metadata, `downloadUrl`, `downloadKind`, downloaded file dimensions/SHA-256, Commons page and license/author/date fields. **Full original bytes for new Commons photos were not obtained** (documented limitation); text/pixel comparisons and licenses should be re-verified against Commons before any reuse. Current 27 original files and all previous Phase 5.9/5.10 artifacts remain untouched.
- The private full candidate/provenance data are under `~/models/kirkify/experiments/phase5.11/research/`:
  - `commons_files_by_effect.json`, `candidate_pool_manifest.json` (all 127 candidates), `provenance_*_commons.json`, `provenance_tamames_official.json`, `provenance_*_news.json`, `provenance_*_official.json`.
  - `improved_dataset_manifest.json` (selected 38 with source/selected path/SHA-256/provenance), `improved_selected_manifest_for_eval.json`, `improved_embedding_manifest.json`.

### 2.3 Rights uncertainty

- Wikimedia licenses recorded in metadata are predominantly **CC BY 2.0/3.0/4.0, CC BY-SA 2.0/3.0/4.0, CC0 or Public domain**; attribution/share-alike obligations apply if reused. Author/date/license fields are copied from Commons retrieval metadata; some author/date fields are "not stated" or not uniform in format.
- Official Tamames website photos and YouTube avatars are **all rights reserved / usage terms not explicitly granted**; press/news images are all rights reserved by publishers/photographers unless stated. **All such files are private research only, not redistributed or committed; rights clearance is required before production/publication.** Exact per-file uncertainty is stored in provenance JSON.

### 2.4 Selected new public photos (29; full provenance in manifest)

| Character | Selected new key | Source / author / license | Source page | Downloaded × original | Eye px / sharpness / cos to current mean | Role |
|---|---|---|---|---|---|---|
| kirk | `kirk_commons_56cff79e_Charlie_Kirk_June_2024_jpg` | Gage Skidmore from Surprise, AZ, United States of America — CC BY-SA 2.0 | https://commons.wikimedia.org/wiki/File:Charlie_Kirk_June_2024.jpg | 1920×2662 (orig 2294×3180) | 445.0 / 2859 / 0.9107 | RECOMMENDED |
| kirk | `kirk_commons_6ba45193_Charlie_Kirk_54670479928_cropped_jpg` | Gage Skidmore — CC BY-SA 4.0 | https://commons.wikimedia.org/wiki/File:Charlie_Kirk_-_54670479928_(cropped).jpg | 1920×2484 (orig 3072×3974) | 394.2 / 1149 / 0.8425 | RECOMMENDED |
| kirk | `kirk_commons_af5376b3_Charlie_Kirk_2023_by_Gage_Skidmore_jpg` | Gage Skidmore — CC BY-SA 2.0 | https://commons.wikimedia.org/wiki/File:Charlie_Kirk_2023_by_Gage_Skidmore.jpg | 1920×2739 (orig 2512×3584) | 408.8 / 1323 / 0.8628 | RECOMMENDED |
| kirk | `kirk_commons_a52f69cb_Charlie_Kirk_48514428392_cropped_jpg` | Gage Skidmore from Peoria, AZ, United States of America — CC BY-SA 2.0 | https://commons.wikimedia.org/wiki/File:Charlie_Kirk_(48514428392)_(cropped).jpg | 1920×2562 (orig 2948×3933) | 309.0 / 670 / 0.8344 | ACCEPTABLE |
| beast | `beast_commons_27f1449d_MrBeast_in_2026_cropped_2_png` | Tyren Redd — CC BY-SA 4.0 | https://commons.wikimedia.org/wiki/File:MrBeast_in_2026_(cropped_2).png | 1920×2560 (orig 1925×2567) | 388.7 / 1936 / 0.6253 | RECOMMENDED |
| beast | `beast_commons_6e8bd732_CrunchLabs_MrBeast_Opened_the_WRONG_BOX_M` | CrunchLabs — CC BY 3.0 | https://commons.wikimedia.org/wiki/File:CrunchLabs_-_MrBeast_Opened_the_WRONG_BOX!!!_(MRus4BCPRyY_-_0m28s).jpg | 1920×3413 (orig 2160×3840) | 198.8 / 344 / 0.7863 | RECOMMENDED |
| tamames | `tamames_d596719c_decrypt_later_rafa_tamames_foto_webp` | Rafael Tamames official website (tamames.com) — author not individually credited — Official website image; all rights reserved / usage terms not stated | https://tamames.com/casos-de-exito/ | 1800×1350 (orig not stated) | 146.1 / 1831 / 0.1952 | ACCEPTABLE |
| tamames | `tamames_news_20minutos_es_4` | Samuel Portillo — Public news web page image; all rights reserved by publisher/a… | https://www.20minutos.es/lainformacion/empresas/inteligencia-artificial-es-todo-es-bueno-5640595/ | 1920×1080 (orig not stated) | 145.8 / 692 / 0.1805 | ACCEPTABLE |
| tamames | `tamames_news_lavanguardia_com_3` | not stated in public page metadata — Public news web page image; all rights reserved by publisher/a… | https://www.lavanguardia.com/neo/ia/20250604/10743607/rafael-tamames-tecnologo-emprendedor-prohibir-coches-haya-accidentes-ia-pasa-creo-bondad-personas-capacidad-razonar-eticamente.html | 1200×675 (orig not stated) | 108.5 / 625 / 0.2095 | ACCEPTABLE |
| tamames | `tamames_news_elespanol_com_1` | not stated in public page metadata — Public news web page image; all rights reserved by publisher/a… | https://www.elespanol.com/invertia/mis-finanzas/fondos-de-inversion/20250710/rafael-tamames-findasense-pone-marcha-venture-studio-vivid-vision/1003743841196_0.html | 1074×604 (orig not stated) | 90.3 / 1714 / 0.2126 | ACCEPTABLE |
| speed | `speed_commons_be30e52a_IShowSpeed_at_Chinatown_Portrait_03_jpg` | Chin Yu Chu — CC BY-SA 2.0 | https://commons.wikimedia.org/wiki/File:IShowSpeed_at_Chinatown_(Portrait)_03.jpg | 1920×2880 (orig 2937×4406) | 354.1 / 1427 / 0.9575 | RECOMMENDED |
| speed | `speed_commons_47d39bd3_IShowSpeed_at_Chinatown_Portrait_02_jpg` | Chin Yu Chu — CC BY-SA 2.0 | https://commons.wikimedia.org/wiki/File:IShowSpeed_at_Chinatown_(Portrait)_02.jpg | 1920×2879 (orig 3094×4640) | 331.3 / 3038 / 0.9367 | ACCEPTABLE |
| speed | `speed_commons_5194252d_IShowSpeed_at_Chinatown_Portrait_04_jpg` | Chin Yu Chu — CC BY-SA 2.0 | https://commons.wikimedia.org/wiki/File:IShowSpeed_at_Chinatown_(Portrait)_04.jpg | 1880×2820 (orig 1880×2820) | 385.4 / 1641 / 0.871 | ACCEPTABLE |
| willyrex | `willyrex_official_youtube_avatar_the` | YouTube public channel page metadata — not stated; official channel avatar; all rights reserved by ch… | https://www.youtube.com/@TheWillyrex | 900×900 (orig not stated) | 150.1 / 1035 / 0.8403 | ACCEPTABLE |
| netanyahu | `netanyahu_commons_18a151f7_Benjamin_Netanyahu_51111961984_cropped_jp` | U.S. Air Force Staff Sgt. Jack Sanders / U.S. Secretary of Defense — CC BY 2.0 | https://commons.wikimedia.org/wiki/File:Benjamin_Netanyahu_(51111961984)_(cropped).jpg | 1920×2787 (orig 2259×3279) | 502.5 / 1919 / 0.7539 | RECOMMENDED |
| netanyahu | `netanyahu_commons_a147a769_Benjamin_Netanyahu_February_2023_cropped_` | Avi Ohayon — CC BY-SA 3.0 | https://commons.wikimedia.org/wiki/File:Benjamin_Netanyahu,_February_2023_(cropped)(b).jpg | 1920×2628 (orig 2018×2762) | 249.8 / 775 / 0.9032 | RECOMMENDED |
| netanyahu | `netanyahu_commons_76d03182_Benjamin_Netanyahu_October_22_2024_3x4_cr` | U.S. Embassy Jerusalem — CC BY 2.0 | https://commons.wikimedia.org/wiki/File:Benjamin_Netanyahu_October_22,_2024_(3x4_cropped).jpg | 1920×2558 (orig 2392×3187) | 374.5 / 958 / 0.8907 | RECOMMENDED |
| netanyahu | `netanyahu_commons_dd22f964_Israeli_Prime_Minister_Netanyahu_47437135` | U.S. Department of State from United States — Public domain | https://commons.wikimedia.org/wiki/File:Israeli_Prime_Minister_Netanyahu_(47437135011)_(cropped).jpg | 1920×2027 (orig 3911×4128) | 399.5 / 862 / 0.8247 | RECOMMENDED |
| netanyahu | `netanyahu_commons_1a193c87_Benyamin_Netanyahu_Aug_2019_48598784726_c` | Matty STERN / U.S. Embassy Jerusalem — CC BY 2.0 | https://commons.wikimedia.org/wiki/File:Benyamin_Netanyahu,_Aug._2019_(48598784726)_(cropped).jpg | 1920×2089 (orig 2080×2263) | 171.4 / 527 / 0.9401 | ACCEPTABLE |
| netanyahu | `netanyahu_commons_2449cc84_Benjamin_Netanyahu_MK_November_2022_3x4_c` | Kobi Gideon — CC BY-SA 3.0 | https://commons.wikimedia.org/wiki/File:Benjamin_Netanyahu_MK,_November_2022_(3x4_cropped).jpg | 740×989 (orig 740×989) | 134.4 / 408 / 0.838 | ACCEPTABLE |
| vegeta777 | `vegetta777_news_libertaddigital_com_5` | Libre Mercado — Public news web page image; all rights reserved by publisher/a… | https://www.libertaddigital.com/libremercado/2025-12-09/los-youtubers-willyrex-y-vegetta777-declaran-la-guerra-a-hacienda-en-la-audiencia-nacional-7331104/ | 1200×675 (orig not stated) | 86.6 / 472 / 0.6897 | ACCEPTABLE |
| vinicius | `vinicius_commons_a3e10d64_Vin_cius_J_nior_Brazil_V_Morocco_13_June_` | Bryan Berlin — CC BY-SA 4.0 | https://commons.wikimedia.org/wiki/File:Vin%C3%ADcius_J%C3%BAnior_Brazil_V_Morocco_13_June_2026-207_(cropped).jpg | 1920×2879 (orig 2053×3078) | 268.1 / 2328 / 0.9487 | RECOMMENDED |
| yamal | `yamal_commons_29e51c76_Lamine_Yamal_Argentina_v_Spain_19_July_20` | Bryan Berlin — CC BY-SA 4.0 | https://commons.wikimedia.org/wiki/File:Lamine_Yamal_Argentina_v_Spain_19_July_2026-214_(cropped_2).jpg | 1920×2790 (orig 2240×3255) | 200.8 / 4456 / 0.5737 | RECOMMENDED |
| yamal | `yamal_commons_df4b936f_Lamine_Yamal_France_v_Spain_7_24_26_144_j` | Bryan Berlin — CC BY-SA 4.0 | https://commons.wikimedia.org/wiki/File:Lamine_Yamal_France_v_Spain_7.24.26-144.jpg | 1920×2880 (orig 3333×5000) | 189.8 / 6551 / 0.5839 | RECOMMENDED |
| yamal | `yamal_commons_649950d5_Lamine_Yamal_France_v_Spain_7_24_26_142_c` | Bryan Berlin — CC BY-SA 4.0 | https://commons.wikimedia.org/wiki/File:Lamine_Yamal_France_v_Spain_7.24.26-142_(cropped).jpg | 1920×2881 (orig 2666×4000) | 324.3 / 7272 / 0.5408 | ACCEPTABLE |
| rosalia | `rosalia_commons_83cffb9d_Rosalia_2019_portrait_jpg` | Pedro J Pacheco — CC BY-SA 4.0 | https://commons.wikimedia.org/wiki/File:Rosalia_2019-portrait.jpg | 1228×1535 (orig 1228×1535) | 194.4 / 125 / 0.6263 | ACCEPTABLE |
| elonmusk | `elonmusk_commons_4d66b235_Elon_Musk_in_2023_cropped_jpg` | UK Government — CC BY 2.0 | https://commons.wikimedia.org/wiki/File:Elon_Musk_in_2023_(cropped).jpg | 1920×2559 (orig 2126×2834) | 387.8 / 2064 / 0.7443 | RECOMMENDED |
| elonmusk | `elonmusk_commons_7957b38a_Elon_Musk_54820081119_cropped_2_jpg` | Gage Skidmore — CC BY-SA 4.0 | https://commons.wikimedia.org/wiki/File:Elon_Musk_-_54820081119_(cropped_2).jpg | 1920×2562 (orig 2376×3170) | 443.8 / 1730 / 0.7496 | RECOMMENDED |
| rubius | `rubius_commons_b042cbf6_El_Rubius_en_el_Festival_de_cinema_de_Sit` | Moritz Barcelona from Barcelona, Catalunya — CC BY 2.0 | https://commons.wikimedia.org/wiki/File:El_Rubius_en_el_Festival_de_cinema_de_Sitges_2018_(recorte).jpg | 1705×2273 (orig 1705×2273) | 313.7 / 1711 / 0.3691 | RECOMMENDED |

**Note:** `cadenaser` and other Tamames press copies were duplicates; `elespanol` was selected over `cadenaser` because it has a sharper/larger face (cosine 0.9836 duplicate pair). For non-Commons rows, "orig ?×?" means the web page did not state original dimensions; downloaded pixel dimensions/hash are recorded. Bibliographic/date/author fields for news rows are in the manifest; some pages expose no author/date.

### 2.5 Inaccessible or insufficient sources (recorded, not fabricated)

- **Listo:** `Category:Listo` on Commons contains only place/other files; web/search/news searches for "Listo streamer" or the portrait features returned only dictionary/unrelated pages; no legitimate public identity or official source was found. The portrait supplied to the repo is likely private/personal or too ambiguous to identify publicly. No photos were fabricated or mislabeled.
- **Vegetta777:** Commons `Category:Vegetta777` has no usable files; search returned 0. YouTube official avatar had 0 detectable faces. News images yielded only one ACCEPTABLE multi-person image (`libertaddigital_com_5` has 2 detected faces; chosen face dominant 0.568; cosine 0.6897 to Vegetta baseline) plus low/rejected group/cast/roll/crop results.
- **Willyrex:** Commons category has only `Fun and Serious 2019.jpg` (stage wide, chosen eye 27 px, sharpness 27 → rejected); `willyrex.com` has no usable photo assets; YouTube official avatar one usable, one logo. Press/news images were group, profile/strong yaw, low-res, watermarked or cast (`okdiario`, `20minutos`, `flooxernow`, `lavanguardia` etc. discarded).
- **Tamames:** official site CDN hero images are mostly optimized ≤500 px (eye 28–44 px → LOW); many site images are other people/logos. Four press photos + one official blog photo are usable ACCEPTABLE but none pass all RECOMMENDED gates (eye 90–146 px, some min side 604–1080; cosine to old reference 0.18–0.21).
- **Other characters:** Wikimedia originals 429 and category/source scarcity limited distinct high-res non-duplicate poses; e.g., Rubius public photos are mostly the same Sitges 2018 portrait/event series (three variants duplicate; one selected), Yamal high-res photos are mostly same 2026 match contexts/white-red kits and action/back shots, some fail yaw/eye/roll/cast; Kirk 2024 college-event frames are soft video/screen frames with foreground people; Netanyahu has more public photos but several old/new pairs are duplicates.

---

## 3. Candidate evaluation, classifications, selected/discarded results

### 3.1 Candidate pool and improved dataset counts

**127 public candidates evaluated** (from all sources): **23 RECOMMENDED, 25 ACCEPTABLE, 38 LOW_QUALITY, 41 REJECTED**. Per-character:

| Character | Public candidates evaluated | REC | ACC | LOW | REJ | Selected new | Discarded new | Existing kept | Total improved selected |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| kirk | 14 | 3 | 6 | 4 | 1 | 4 | 10 | 1 | 5 |
| beast | 5 | 5 | 0 | 0 | 0 | 2 | 3 | 2 | 4 |
| tamames | 29 | 0 | 5 | 9 | 15 | 4 | 25 | 0 | 4 |
| speed | 10 | 1 | 4 | 3 | 2 | 3 | 7 | 0 | 3 |
| willyrex | 8 | 0 | 1 | 3 | 4 | 1 | 7 | 2 | 3 |
| netanyahu | 14 | 5 | 2 | 2 | 5 | 6 | 8 | 1 | 7 |
| vegeta777 | 6 | 0 | 1 | 2 | 3 | 1 | 5 | 0 | 1 |
| vinicius | 6 | 1 | 0 | 2 | 3 | 1 | 5 | 1 | 2 |
| yamal | 14 | 2 | 1 | 9 | 2 | 3 | 11 | 0 | 3 |
| rosalia | 4 | 0 | 2 | 1 | 1 | 1 | 3 | 1 | 2 |
| elonmusk | 14 | 3 | 3 | 3 | 5 | 2 | 12 | 0 | 2 |
| rubius | 3 | 3 | 0 | 0 | 0 | 1 | 2 | 0 | 1 |
| listo | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 | 1 |

**Improved selected dataset (private):** 38 selected = 29 new public + 9 preserved current; 18 RECOMMENDED + 19 ACCEPTABLE + 1 LOW_QUALITY (`listo` placeholder). Exact selected lists and per-file provenance are in `research/improved_dataset_manifest.json`; copies are in `datasets/improved_selected/<character>/` (original current files remain at `~/models/kirkify/experiments/phase5.11/datasets/raw/` and the read-only web repo). Per-character selected quality:

| Character | Selected total | REC | ACC | LOW | Kept old | New | Mean eye px | Mean sharpness | Mean face width px | Old usable→ improved |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| kirk | 5 | 3 | 2 | 0 | 1 | 4 | 397.7 | 1316.2 | 946.9 | 3 → 5 (eye 190.1→397.7) |
| beast | 4 | 3 | 1 | 0 | 2 | 2 | 264.5 | 1165.7 | 582.7 | 3 → 4 (eye 193.8→264.5) |
| tamames | 4 | 0 | 4 | 0 | 0 | 4 | 122.7 | 1215.6 | 266.6 | 1 → 4 (eye 82.8→122.7) |
| speed | 3 | 1 | 2 | 0 | 0 | 3 | 356.9 | 2035.4 | 772.9 | 3 → 3 (eye 144.5→356.9) |
| willyrex | 3 | 0 | 3 | 0 | 2 | 1 | 116.6 | 972.1 | 255.0 | 5 → 3 (eye 113.7→116.6) |
| netanyahu | 7 | 4 | 3 | 0 | 1 | 6 | 287.2 | 825.4 | 639.7 | 3 → 7 (eye 153.0→287.2) |
| vegeta777 | 1 | 0 | 1 | 0 | 0 | 1 | 86.6 | 471.6 | 201.2 | 1 → 1 (eye 84.6→86.6) |
| vinicius | 2 | 1 | 1 | 0 | 1 | 1 | 194.4 | 1300.5 | 423.7 | 2 → 2 (eye 116.2→194.4) |
| yamal | 3 | 2 | 1 | 0 | 0 | 3 | 238.3 | 6093.2 | 514.9 | 1 → 3 (eye 87.3→238.3) |
| rosalia | 2 | 1 | 1 | 0 | 1 | 1 | 176.1 | 499.3 | 362.4 | 1 → 2 (eye 157.9→176.1) |
| elonmusk | 2 | 2 | 0 | 0 | 0 | 2 | 415.8 | 1896.7 | 944.2 | 1 → 2 (eye 66.3→415.8) |
| rubius | 1 | 1 | 0 | 0 | 0 | 1 | 313.7 | 1710.9 | 684.3 | 1 → 1 (eye 49.3→313.7) |
| listo | 1 | 0 | 0 | 1 | 1 | 0 | 34.0 | 87.8 | 79.0 | 1 → 1 (eye 34.0→34.0) |

### 3.2 Selected old vs dropped old photos

- **Kept old (9):** `kirk_0`, `beast_0`, `beast_1`, `willyrex_0`, `willyrex_2`, `netanyahu_0`, `vinicius_1`, `rosalia_0`, `listo_0` (listo placeholder only; no replacement).
- **Dropped old (18):** `kirk_1`, `kirk_2` (LOW); `beast_2` (LOW); `willyrex_1`, `willyrex_3`, `willyrex_4` (LOW: roll/softness/cast); `netanyahu_1`, `netanyahu_2` (superseded by higher-res near-duplicate public photos); `vegeta777_0` (LOW; replaced by acceptable single multi-face public image); `vinicius_0` (REJECTED 0 faces), `vinicius_2` (superseded by high-res duplicate `a3e10d64`); `yamal_0` (LOW yaw/cast/low-res); `elonmusk_0` (LOW low-res); `rubius_0` (LOW); `tamames_0` (old 700×875 source is an outlier vs the new consistent Rafael Tamames public cluster: max same-character cosine 0.213 < 0.25; visually appears same older grey-bearded appearance but should be confirmed by owner); `speed_0/1/2` (superseded by high-res versions of the same/near-same Chinatown images; see duplicates). All 18 originals are preserved untouched and excluded from the improved selection only.
- **Duplicate/near-duplicate controls discovered:** `beast_0` vs `beast_commons_8fcaf7b6` dHash Hamming 0, cosine 0.9959 (kept higher-res old `beast_0`; new duplicate discarded); `speed_1` vs `speed_commons_47d39bd3` dHash 0/cos 0.9614 and `speed_2` vs `speed_commons_be30e52a` dHash 0/cos 0.9819, `speed_0` vs `speed_commons_5194252d` near-dup cos 0.9471 (selected high-res new versions, dropped old duplicates); `netanyahu_1` vs `1a193c87` cos 0.9825/dHash19 and `netanyahu_2` vs `a147a769` cos 0.9791/dHash5 (dropped old duplicates); `vinicius_2` vs `a3e10d64` dHash 0/cos 0.9878 (selected high-res new); `rubius` three Sitges variants dHash 11–36/cos 0.967–0.981 (selected tight portrait `b042cbf6`); `rosalia` two Goya/portrait variants cos 0.9903 (selected tighter portrait `83cffb9d`); `elonmusk` family of event portraits cos 0.93–0.98 (selected 2 distinct recommended; duplicates discarded); Beast 2026 pair cos 0.9792 (selected cropped2, dropped half-length); Tamames `cadenaser`/`elespanol` cos 0.9836 (selected elespanol); Warren/other duplicate filters recorded per row.

### 3.3 Selected new references: why each was chosen

- **kirk (4 new + 1 kept = 5):** 3 RECOMMENDED high-res single-face portraits (June 2024, 54670479928 cropped, 2023 Gage Skidmore) + 1 acceptable cropped portrait; all high-res eye 309–445/sharp 670–2859; replaces two low-res/soft/cast originals.
- **beast (2 new + 2 kept = 4):** 1 recommended 2026 studio portrait (eye 389, sharp 1936) + 1 recommended CrunchLabs 1920×3413 clean video still (eye 199, sharp 344); kept `beast_0` (recommended, original higher-res version of duplicate 2023 public photo) and `beast_1` acceptable smile/hoodie; 3 duplicate/redundant new discarded.
- **tamames (4 new, 0 kept = 4):** official-site 1800×1350 `d596719c` (eye 146, sharp 1831) + press portraits `20minutos` (eye 146, sharp 692), `lavanguardia` (eye 108, sharp 625), `elespanol` (eye 90, sharp 1714); all visually Rafael Tamames with yellow glasses/beard; all ACCEPTABLE because eye<100/min-side<1000 or color cast/screening; old `tamames_0` retired as outlier.
- **speed (3 new, 0 kept = 3):** best three distinct Chinatown 2024 high-res portraits (`03` recommended eye 354/sharp 1427; `02` eye 331/sharp 3038 acceptable multi-face background; `04` eye 385/sharp 1641 acceptable cast/multi-face background); replaces three lower-res old images of same/near-same event. All 3 still same event/session → need new events/poses.
- **willyrex (1 new + 2 kept = 3):** official YouTube avatar `@TheWillyrex` 900×900 (eye 150, sharp 1035, cast 0.07, acceptable) + kept `_0` and `_2` acceptable; news images all low/rejected or group/cast; no more public single-subject high-res refs found.
- **netanyahu (6 new + 1 kept = 7):** 4 recommended high-res portraits (`18a151f7` eye 502/sharp 1919; `a147a769`; `76d03182`; `dd22f964`) + 2 acceptable (`1a193c87`, `2449cc84`); kept `_0` acceptable; dropped duplicate old `_1/_2`. Largest number of quality public sources; 7 good (still 1 short of 8).
- **vegeta777 (1 new, 0 kept = 1):** `libertaddigital_com_5` acceptable (eye 87, sharp 472, front, cosine 0.6897), but **2 detected faces** and only 1200×675; replaces old low roll/soft photo; still deficient and needs clean single-subject photos.
- **vinicius (1 new + 1 kept = 2):** `a3e10d64` recommended Brazil–Morocco 2026 1920×2879 close portrait (eye 268/sharp 2328); kept `_1` acceptable; dropped rejected `_0` and duplicate `_2`.
- **yamal (3 new, 0 kept = 3):** 2 recommended close portraits (`29e51c76`, `df4b936f`; eye 190–201, sharp 4456–6551) + 1 acceptable (`649950d5`, eye 324, sharp 7272; cast 0.58/noise 8.9). Replaces low `yamal_0`; 3 high-res but same 2026 match context.
- **rosalia (1 new + 1 kept = 2):** kept recommended `_0`; new 2019 Goya portrait `83cffb9d` acceptable (eye 194, high-res 1228×1535 but sharpness 125 softness; tighter duplicate chosen over full-body Goya, cos 0.9903). Other public candidates were stage/no face or strong yaw profile.
- **elonmusk (2 new, 0 kept = 2):** two distinct recommended high-res portraits (`4d66b235` 2023 cropped eye 388/sharp 2064; `7957b38a` eye 444/sharp 1730); other same-event variants near-duplicates; low-res old dropped.
- **rubius (1 new, 0 kept = 1):** selected `b042cbf6` Sitges 2018 tight portrait (1705×2273, eye 314, sharp 1711, recommended); one excellent replacement of 380×507 low-res baseline; still single source.
- **listo (0 new, 1 kept = 1):** old 540×360 `_0` preserved as placeholder only; **no source/identity found**; LOW_QUALITY.

### 3.4 Discarded new public candidates (all 98 with evaluator reason/summary)

**kirk — discarded 10**
- `kirk_commons_fe186849_Charlie_Kirk_at_college_event_April_2024_` — **REJECTED** — sharpness 38 < 55
- `kirk_commons_00be49a0_Charlie_Kirk_54670582500_cropped_jpg` — **LOW_QUALITY** — strong yaw/pose proxy -0.52 > 0.32; possible occlusion: dark pixels in crop 0.15
- `kirk_commons_b918af21_Donald_Trump_Charlie_Kirk_54235308296_cro` — **LOW_QUALITY** — strong yaw/pose proxy -0.38 > 0.32
- `kirk_commons_3e02a084_Charlie_Kirk_53808722026_jpg` — **LOW_QUALITY** — head roll 22.9deg > 15deg; strong yaw/pose proxy 0.55 > 0.32
- `kirk_commons_d45ca44a_Charlie_Kirk_54507220258_jpg` — **LOW_QUALITY** — small face eye distance 50px < 60px; strong yaw/pose proxy 0.65 > 0.32
- `kirk_commons_e06ed30e_Charlie_Kirk_at_college_event_April_2024_` — **ACCEPTABLE** — sharpness 133 < 250
- `kirk_commons_73ec48c2_Charlie_Kirk_at_college_event_April_2024_` — **ACCEPTABLE** — sharpness 137 < 250; multiple faces detected (2)
- `kirk_commons_8912a39b_Charlie_Kirk_at_college_event_April_2024_` — **ACCEPTABLE** — sharpness 181 < 250; contrast 38 < 40
- `kirk_commons_21bf7686_Charlie_Kirk_at_college_event_April_2024_` — **ACCEPTABLE** — sharpness 195 < 250
- `kirk_commons_494149d8_Charlie_Kirk_at_college_event_April_2024_` — **ACCEPTABLE** — sharpness 197 < 250; contrast 37 < 40

**beast — discarded 3**
- `beast_commons_8fcaf7b6_MrBeast_2023_cropped_jpg` — **RECOMMENDED** — not selected: duplicate/superseded/less diverse (see nearDuplicates)
- `beast_commons_cec8cf6a_MrBeast_2023_jpg` — **RECOMMENDED** — not selected: duplicate/superseded/less diverse (see nearDuplicates)
- `beast_commons_ef1f482a_MrBeast_in_2026_half_length_cropped_png` — **RECOMMENDED** — not selected: duplicate/superseded/less diverse (see nearDuplicates)

**tamames — discarded 25**
- `tamames_news_cadenaser_com_0` — **ACCEPTABLE** — original min side 675px < 1000px; face eye distance 70px < 100px; face width 154px < 180px; identity screening cosine to current mean_raw 0.198 < 0.30
- `tamames_0e8ea5e9_slurp_rafael_tamames_2_webp` — **LOW_QUALITY** — small face eye distance 43px < 60px; low original resolution min side 500px < 600px; strong yaw/pose proxy -0.40 > 0.32; JPEG blockiness 2.14 > 1.60; possible occlusion: overexposed pixel…
- `tamames_108f2fd3_rafael_tamames_definition_hero_mobile_webp` — **LOW_QUALITY** — small face eye distance 33px < 60px; low original resolution min side 375px < 600px; strong yaw/pose proxy -0.38 > 0.32; JPEG blockiness 1.86 > 1.60; possible occlusion: overexposed pixel…
- `tamames_18e45507_slurp_beatriz_osuna_coca_cola_webp` — **REJECTED** — identity outlier: cosine to current mean_raw 0.049 < 0.10
- `tamames_225e718b_slurp_fondo2_webp` — **REJECTED** — unreadable or 0 faces detected by SCRFD
- `tamames_234de4da_eureciclo_iese_wegrow_hero_webp` — **REJECTED** — eye distance 23px < 28px; sharpness 13 < 55; identity outlier: cosine to current mean_raw -0.037 < 0.10
- `tamames_2d932fa6_slurp_fondo_rafa_1_webp` — **REJECTED** — eye distance 16px < 28px; sharpness 1 < 55; identity outlier: cosine to current mean_raw 0.012 < 0.10
- `tamames_36490e2d_rafael_tamames_speaker_hero_webp` — **LOW_QUALITY** — small face eye distance 44px < 60px; low original resolution min side 500px < 600px; strong yaw/pose proxy -0.40 > 0.32; JPEG blockiness 2.01 > 1.60; possible occlusion: overexposed pixel…
- `tamames_378f5778_slurp_katzi_olivella_coca_cola_webp` — **REJECTED** — identity outlier: cosine to current mean_raw -0.049 < 0.10
- `tamames_3e81805a_rafael_tamames_hero_optimized_webp` — **LOW_QUALITY** — small face eye distance 44px < 60px; low original resolution min side 500px < 600px; strong yaw/pose proxy -0.40 > 0.32; JPEG blockiness 1.96 > 1.60; possible occlusion: overexposed pixel…
- `tamames_40ce6708_rafael_commercial_hero_320_webp` — **LOW_QUALITY** — small face eye distance 28px < 60px; low original resolution min side 320px < 600px; strong yaw/pose proxy -0.37 > 0.32; JPEG blockiness 1.69 > 1.60; possible occlusion: dark pixels in cr…
- `tamames_41d15123_south_summit_2018_rafael_tamames_webp` — **REJECTED** — eye distance 12px < 28px; sharpness 17 < 55
- `tamames_4e5db73d_rafael_commercial_hero_220_webp` — **REJECTED** — eye distance 19px < 28px
- `tamames_668080db_slurp_carlos_oliveira_evo_banco_webp` — **REJECTED** — identity outlier: cosine to current mean_raw 0.014 < 0.10
- `tamames_6bfcfe62_ca4319ac_rafael_tamames_mara_peterssen_la_aventura_` — **LOW_QUALITY** — small face eye distance 39px < 60px; low original resolution min side 506px < 600px; soft/blur sharpness 82 < 100; strong color cast 0.76 > 0.60
- `tamames_6e5c8ffe_rafaeltamames_dsc03745_1_webp` — **LOW_QUALITY** — small face eye distance 53px < 60px; strong yaw/pose proxy 1.43 > 0.32
- `tamames_71e23d60_wayra_hero_rafael_telefonica_v2_webp` — **REJECTED** — sharpness 17 < 55
- `tamames_725616c4_ufm_rafael_tamames_ia_libertad_2026_webp` — **REJECTED** — eye distance 25px < 28px; sharpness 38 < 55; black/occluded crop 0.29 > 0.25; identity outlier: cosine to current mean_raw 0.025 < 0.10
- `tamames_7ceceaf6_conferenciante_escenario_hero_480_webp` — **REJECTED** — eye distance 12px < 28px; sharpness 14 < 55
- `tamames_824c9b24_tetra_pak_rafa_escenario_2_webp` — **REJECTED** — sharpness 44 < 55
- `tamames_8f1e2f02_slurp_libro1_webp` — **REJECTED** — unreadable or 0 faces detected by SCRFD
- `tamames_e2312e85_40ff2ae4_rafaeltamames_dsc03741_1_webp` — **LOW_QUALITY** — small face eye distance 34px < 60px; low original resolution min side 506px < 600px
- `tamames_ebb386ec_conferenciante_escenario_hero_900_webp` — **REJECTED** — eye distance 22px < 28px; sharpness 45 < 55
- `tamames_f62f6018_slurp_imagen1_1_webp` — **LOW_QUALITY** — small face eye distance 39px < 60px; low original resolution min side 500px < 600px; soft/blur sharpness 87 < 100
- `tamames_f85ad8a0_top_startups_2026_rafael_tamames_2026_10_14_webp` — **REJECTED** — unreadable or 0 faces detected by SCRFD

**speed — discarded 7**
- `speed_commons_8f89934a_IShowSpeed_at_Chinatown_Portrait_03_cropp` — **ACCEPTABLE** — multiple faces detected (2)
- `speed_commons_f7de5e81_IShowSpeed_at_Chinatown_Portrait_01_jpg` — **ACCEPTABLE** — multiple faces detected (3)
- `speed_commons_45c4fe7f_IShowSpeed_November_2021_52502829419_jpg` — **LOW_QUALITY** — soft/blur sharpness 63 < 100
- `speed_commons_3f5d0cc8_IShowSpeed_at_Pahang_Street_Singapore_202` — **REJECTED** — eye distance 8px < 28px; identity outlier: cosine to current mean_raw -0.057 < 0.10
- `speed_commons_1cc45b4f_IShowSpeed_at_Pahang_Street_Singapore_202` — **LOW_QUALITY** — small face eye distance 58px < 60px
- `speed_commons_01b63508_IShowSpeed_at_Trifecta_Somerset_Singapore` — **REJECTED** — sharpness 49 < 55
- `speed_commons_fce64e64_IShowSpeed_RR25_jpg` — **LOW_QUALITY** — strong color cast 1.09 > 0.60

**willyrex — discarded 7**
- `willyrex_commons_14458b5e_Fun_and_Serious_2019_jpg` — **REJECTED** — eye distance 27px < 28px; sharpness 27 < 55
- `willyrex_news_okdiario_com_1` — **LOW_QUALITY** — JPEG blockiness 1.62 > 1.60; face touches image border; possible occlusion: dark pixels in crop 0.16
- `willyrex_news_flooxernow_com_3` — **LOW_QUALITY** — soft/blur sharpness 84 < 100; strong yaw/pose proxy 0.53 > 0.32
- `willyrex_news_actualapp_com_4` — **REJECTED** — identity outlier: cosine to current mean_raw 0.058 < 0.10
- `willyrex_news_20minutos_es_5` — **LOW_QUALITY** — strong yaw/pose proxy 0.38 > 0.32
- `willyrex_news_lavanguardia_com_6` — **REJECTED** — identity outlier: cosine to current mean_raw -0.059 < 0.10
- `willyrex_official_youtube_avatar` — **REJECTED** — unreadable or 0 faces detected by SCRFD

**netanyahu — discarded 8**
- `netanyahu_commons_6bc42f4c_Benjamin_Netanyahu_February_2023_cropped_` — **RECOMMENDED** — not selected: duplicate/superseded/less diverse (see nearDuplicates)
- `netanyahu_commons_59844224_Blackstar_Netanyahu_portrait_1_2_jpg` — **LOW_QUALITY** — possible occlusion: dark pixels in crop 0.23
- `netanyahu_commons_938fe759_U_S_Secretary_of_Defense_Pete_Hegseth_hos` — **REJECTED** — eye distance 16px < 28px; identity outlier: cosine to current mean_raw -0.001 < 0.10
- `netanyahu_commons_d2db007f_U_S_Secretary_of_Defense_Pete_Hegseth_hos` — **REJECTED** — identity outlier: cosine to current mean_raw -0.102 < 0.10
- `netanyahu_commons_5fd3e1c2_U_S_Secretary_of_Defense_Pete_Hegseth_hos` — **REJECTED** — eye distance 1px < 28px
- `netanyahu_commons_dbeace5f_U_S_Secretary_of_Defense_Pete_Hegseth_hos` — **LOW_QUALITY** — small face eye distance 44px < 60px; soft/blur sharpness 82 < 100
- `netanyahu_commons_65cb55f7_U_S_Secretary_of_Defense_Pete_Hegseth_hos` — **REJECTED** — eye distance 14px < 28px; identity outlier: cosine to current mean_raw -0.054 < 0.10
- `netanyahu_commons_298b5af4_U_S_Secretary_of_Defense_Pete_Hegseth_hos` — **REJECTED** — eye distance 11px < 28px; identity outlier: cosine to current mean_raw 0.033 < 0.10

**vegeta777 — discarded 5**
- `vegetta777_news_elconfidencialdigital_co_0` — **LOW_QUALITY** — strong color cast 0.70 > 0.60
- `vegetta777_news_lateja_cr_2` — **REJECTED** — identity outlier: cosine to current mean_raw -0.130 < 0.10
- `vegetta777_news_nacion_com_4` — **REJECTED** — identity outlier: cosine to current mean_raw -0.067 < 0.10
- `vegetta777_news_infobae_com_7` — **LOW_QUALITY** — identity outlier: max cosine to any same-character candidate 0.189 < 0.25
- `vegeta777_official_youtube_avatar` — **REJECTED** — unreadable or 0 faces detected by SCRFD

**vinicius — discarded 5**
- `vinicius_commons_c7423671_Vin_cius_J_nior_Real_Madrid_CF_2024_25_jp` — **REJECTED** — eye distance 26px < 28px
- `vinicius_commons_7c45cf1f_Brahim_Diaz_Vinicius_Junior_Brazil_V_Moro` — **LOW_QUALITY** — small face eye distance 42px < 60px
- `vinicius_commons_5dce3a44_Vinicius_Junior_Achraf_Hakimi_Brazil_V_Mo` — **LOW_QUALITY** — small face eye distance 33px < 60px; head roll 29.2deg > 15deg; strong yaw/pose proxy -0.35 > 0.32
- `vinicius_commons_76c7aba1_Vinicius_Junior_Brazil_V_Morocco_13_June_` — **REJECTED** — unreadable or 0 faces detected by SCRFD
- `vinicius_commons_4990e304_VINICIUS_JUNIOR_Ismael_SAIBARI_Issa_Diopa` — **REJECTED** — eye distance 14px < 28px; sharpness 9 < 55

**yamal — discarded 11**
- `yamal_commons_4bb4ada1_Lamine_Yamal_Argentina_v_Spain_19_July_20` — **LOW_QUALITY** — strong yaw/pose proxy -0.32 > 0.32; strong color cast 0.61 > 0.60
- `yamal_commons_ce5437b9_Lamine_Yamal_Alexis_Mac_Allister_Argentin` — **REJECTED** — identity outlier: cosine to current mean_raw -0.026 < 0.10
- `yamal_commons_c39aaf06_Lamine_Yamal_Argentina_v_Spain_19_July_20` — **REJECTED** — unreadable or 0 faces detected by SCRFD
- `yamal_commons_ae135131_Lamine_Yamal_Argentina_v_Spain_19_July_20` — **LOW_QUALITY** — small face eye distance 56px < 60px; head roll 20.9deg > 15deg
- `yamal_commons_532fe8b6_Lamine_Yamal_Argentina_v_Spain_19_July_20` — **LOW_QUALITY** — small face eye distance 30px < 60px; strong yaw/pose proxy 1.98 > 0.32
- `yamal_commons_bdd8618b_Lamine_Yamal_Cristian_Romero_Argentina_v_` — **LOW_QUALITY** — small face eye distance 29px < 60px; strong yaw/pose proxy -0.60 > 0.32; identity outlier: max cosine to any same-character candidate 0.179 < 0.25
- `yamal_commons_4e7b60d3_Lamine_Yamal_France_v_Spain_7_24_26_057_j` — **LOW_QUALITY** — small face eye distance 36px < 60px; strong yaw/pose proxy 0.94 > 0.32
- `yamal_commons_f7ece109_Lamine_Yamal_France_v_Spain_7_24_26_058_j` — **LOW_QUALITY** — strong yaw/pose proxy -0.63 > 0.32
- `yamal_commons_18bb4a3c_Lamine_Yamal_France_v_Spain_7_24_26_059_j` — **LOW_QUALITY** — small face eye distance 51px < 60px; strong yaw/pose proxy -0.56 > 0.32
- `yamal_commons_614abc55_Lamine_Yamal_France_v_Spain_7_24_26_092_j` — **LOW_QUALITY** — strong yaw/pose proxy -0.46 > 0.32
- `yamal_commons_639613aa_Lamine_Yamal_France_v_Spain_7_24_26_143_j` — **LOW_QUALITY** — small face eye distance 33px < 60px; strong yaw/pose proxy 0.90 > 0.32

**rosalia — discarded 3**
- `rosalia_commons_75f3bcf6_Premios_Goya_2019_Rosal_a_jpg` — **ACCEPTABLE** — face eye distance 97px < 100px; sharpness 171 < 250
- `rosalia_commons_c7862df8_Rosal_a_entrevista_2025_01_png` — **LOW_QUALITY** — strong yaw/pose proxy -0.49 > 0.32
- `rosalia_commons_bb2502e4_Promocional_del_disco_Motomami_en_la_Ciud` — **REJECTED** — unreadable or 0 faces detected by SCRFD

**elonmusk — discarded 12**
- `elonmusk_commons_af82beac_Elon_Musk_2025_cropped_jpg` — **REJECTED** — eye distance 13px < 28px
- `elonmusk_commons_acf4dd0f_Elon_Musk_54816836217_cropped_2_b_jpg` — **ACCEPTABLE** — color cast 0.46 > 0.45
- `elonmusk_commons_d989481e_Elon_Musk_54816836217_cropped_wide_jpg` — **ACCEPTABLE** — color cast 0.46 > 0.45
- `elonmusk_commons_c20fc68e_Elon_Musk_54820076864_cropped_jpg` — **RECOMMENDED** — not selected: duplicate/superseded/less diverse (see nearDuplicates)
- `elonmusk_commons_7cfbe3f9_Elon_Musk_presenting_the_Neuralink_master` — **LOW_QUALITY** — small face eye distance 38px < 60px; soft/blur sharpness 89 < 100
- `elonmusk_commons_e3f6df38_Elon_Musk_safety_in_2023_from_United_King` — **REJECTED** — unreadable or 0 faces detected by SCRFD
- `elonmusk_commons_89087070_Elon_Musk_March_28_2024_2_jpg` — **REJECTED** — eye distance 21px < 28px; black/occluded crop 0.28 > 0.25
- `elonmusk_commons_55b01490_Elon_Musk_April_2022_jpg` — **LOW_QUALITY** — strong yaw/pose proxy 0.41 > 0.32
- `elonmusk_commons_b1886639_15_11_2021_Reuni_o_com_Elon_Musk_CEO_da_S` — **ACCEPTABLE** — face eye distance 75px < 100px; face width 173px < 180px; multiple faces detected (2)
- `elonmusk_commons_68abf850_15_11_2021_Reuni_o_com_Elon_Musk_CEO_da_S` — **LOW_QUALITY** — possible occlusion: overexposed pixels in crop 0.23
- `elonmusk_commons_07299d88_15_11_2021_Reuni_o_com_Elon_Musk_CEO_da_S` — **REJECTED** — identity outlier: cosine to current mean_raw -0.094 < 0.10
- `elonmusk_commons_cf8d382f_15_11_2021_Reuni_o_com_Elon_Musk_CEO_da_S` — **REJECTED** — eye distance 22px < 28px

**rubius — discarded 2**
- `rubius_commons_3d8740ba_El_Rubius_en_el_Festival_de_cinema_de_Sit` — **RECOMMENDED** — not selected: duplicate/superseded/less diverse (see nearDuplicates)
- `rubius_commons_dfa6ce06_Festival_de_cinema_de_Sitges_2018_4426803` — **RECOMMENDED** — not selected: duplicate/superseded/less diverse (see nearDuplicates)

---

## 4. Missing photos and exact manual request list

**Target:** 8–15 good photos/character where enough good public sources exist. Current good count (RECOMMENDED+ACCEPTABLE; listo placeholder not counted as good) vs target and exact user action:

| Character | Selected good (REC+ACC) | Current total in improved set | Needed to reach 8 | Exact photos user must supply / blocker |
|---|---:|---:|---:|---|
| **rubius** | 1 | 1 | **7** (at least 5 urgent; 1 excellent Sitges 2018 exists; previous plan asked 5) | **P0:** 2 front neutral/slight smile, 2 three-quarter ±30°, 1 profile/smile; ≥1200×1200, eye≥120, sharp/even light, no cast/occlusion; current public sources are mostly one Sitges series; confirm canonical look/hair/beard before use. |
| **listo** | 0 | 1 (LOW placeholder) | **8** (minimum 5 urgent to replace placeholder) | **P0 blocked:** identity/public source unknown; supply 2 front neutral, 2 three-quarter ±30°, 1 slight smile (≥1200×1200, eye≥120, sharp, no cast); current 540×360 eye 34 px cannot represent geometry. Any identity clarification helps. |
| **yamal** | 3 | 3 | **5** | **P0:** 2 front neutral, 2 three-quarter ±30° (both sides), 1 slight smile; high-res eye≥120; prefer varied events/kits/lighting; current 3 are 2026 match white/red kits and only 3 distinct; avoid action/back/side shots. |
| **vegeta777** | 1 | 1 | **7** (at least 5 urgent) | **P0:** 2 front neutral, 2 three-quarter ±30°, 1 smile; single subject (no other foreground face); high-res eye≥120, even light; current sole acceptable has 2 faces and 1200×675; public category has no usable images. |
| **willyrex** | 3 | 3 | **5** | **P0:** 2 front neutral/smile, 2 three-quarter ±30°, 1 slight head-turn/smile; single subject; ≥1200×1200 eye≥120, sharp/even light; current good = 2 old ACCEPTABLE (eye 77/123) + one 900×900 official avatar; existing public/news photos are group/profile/cast/low-res. |
| **tamames** | 4 | 4 | **4** | **P1:** 1–2 front neutral, 1–2 three-quarter ±30°, high-res eye≥150, natural light; selected 4 public photos all ACCEPTABLE (eye 90–146; some min side 604–1080); provide higher-res/less cast canonical appearance and confirm whether old grey-bearded `tamames_0` is Rafael. |
| **rosalia** | 2 | 2 | **6** (at least 4 additional) | **P1:** 1 front neutral, 2 three-quarter ±30°, 1 slight smile, optional profile; ≥1200–1600 px, eye≥120, sharp/even light; avoid repeating 2019 Goya portrait; current new Goya portrait is soft (sharpness 125). |
| **elonmusk** | 2 | 2 | **6** (at least 4 additional) | **P1:** 2 front neutral, 2 three-quarter ±30°, 1 smile, optional profile; high-res eye≥120, natural brightness; current 2 recommended are same-era event portraits; many public candidates are near-duplicates. |
| **vinicius** | 2 | 2 | **6** (at least 4 additional) | **P1:** 2 front neutral/smile, 2 three-quarter ±30°, 1 slight profile; high-res sharp even light; current good = 2 (one new recommended + one acceptable 800×1200); many Brazil match photos are action/back/group shots. |
| **kirk** | 5 | 5 | **3** | **P1:** 1–2 front neutral/slight smile, 1–2 three-quarter ±30°; natural neutral light, no strong cast/foreground people, eye≥120, high-res; current new 4 are high-res single portraits but 1 acceptable has cast 0.51; original `kirk_0` acceptable cast 0.55. |
| **beast** | 4 | 4 | **4** | **P1:** 2 front neutral/smile, 2 three-quarter ±25–30°; clean portrait/event originals, eye≥120, sharp, no video screenshot/duplicate; current 2 new work but one is a CrunchLabs video still and two old are baseline. |
| **speed** | 3 | 3 | **5** | **P1:** 3–5 distinct single-subject photos from different events: 2 front neutral/smile, 2 three-quarter ±30°, no group/background foreground faces; eye≥120; current 3 are all 2024 Chinatown event (one original recommended + 2 acceptable multi-face background). |
| **netanyahu** | 7 | 7 | **1** (optional 1–2) | **P2 optional:** 1 three-quarter ±30° or slight smile high-res neutral light; current 4 recommended + 3 acceptable across formal portraits; best coverage; still 1 short of 8-target. |

**Minimal user action to improve P0/P1:** supply all items in the table (or prioritize rubius 5, listo 5, yamal 5, vegeta777 5, willyrex 5 = 25 urgent photos; plus Tamames 4, Rosalía 4, Elon 4, Vinicius 4 = 16; plus Kirk 3, Beast 4, Speed 3, Netanyahu 0–2 ≈ 51–53 photos total for target coverage). Each needs source/author/date/rights confirmation and high-res original file; no AI-generated or social-media repost crops. Keep private; do not commit.

---

## 5. Private experimental embeddings

- **Validated unchanged pipeline:** SCRFD 10G → InsightFace **0.2.1** five-pose alignment to 224 → original ArcFace iResNet100 raw 512-d float32. **No individual L2 normalization.** Deterministic `mean_raw` = elementwise arithmetic mean of raw source vectors (float32; no renorm), matching Phase 5.10 runtime semantics and legacy multi-vector compatibility.
- **Improved embeddings:** 38 individual selected embeddings saved under `~/models/kirkify/experiments/phase5.11/embeddings/improved_selected/<effect>__<key>.npy` and `.f32`; per-photo norms/hashes in `research/improved_embedding_manifest.json`. **Improved `mean_raw` matrix:** `embeddings/improved_mean_raw_13x512.f32`, 26,624 bytes, 13×512 float32 LE, order `[kirk, beast, tamames, speed, willyrex, netanyahu, vegeta777, vinicius, yamal, rosalia, elonmusk, rubius, listo]`, **SHA-256 `ddb5c4f0c7d32270e0c9f5e33a80220b6652e406d3a2cf401ef16a5edd897d34`**. All finite; norms 16.52–20.37 except listo 23.85 (within Phase 5.10 raw-norm range 14.62–24.03).
- **Current baseline reproduction:** recomputed current `mean_raw` from current audit embeddings → `embeddings/current_mean_raw_recomputed_13x512.f32`, SHA-256 **`d9b096c83a2d967912bf598e7fe9bc6f2d88cf0e88d148b034148e2c41cbc051`**, **byte-identical to preserved Phase 5.9/5.10 candidate mean_raw** (`matchesPhase5_9CandidateMeanRawExactly=true`). No production/stable embeddings overwritten.
- **Embedding comparison table:**

| Character | Current mean_raw norm | Improved mean_raw norm | Cosine current vs improved mean_raw | Improved selected pairwise cosine (median / min / max) | Improved mean_raw SHA-256 (first 16) |
|---|---:|---:|---:|---|---|
| kirk | 18.80 | 17.40 | 0.9545 | 0.799 / 0.741 / 0.891 | 692bcb1a5b73142d |
| beast | 20.68 | 18.58 | 0.9570 | 0.611 / 0.535 / 0.714 | acdba7711d416d4b |
| tamames | 16.98 | 17.68 | 0.2294 | 0.674 / 0.553 / 0.774 | c32e590663b47f61 |
| speed | 20.49 | 20.37 | 0.9839 | 0.797 / 0.742 / 0.915 | 944087018d32defb |
| willyrex | 20.01 | 19.66 | 0.9578 | 0.701 / 0.665 / 0.806 | 2ba85f2c99f5afaa |
| netanyahu | 17.09 | 16.52 | 0.9694 | 0.776 / 0.668 / 0.855 | b1659cffac6fc507 |
| vegeta777 | 19.52 | 20.30 | 0.6897 | single source | 77ec59116d770239 |
| vinicius | 20.06 | 20.09 | 0.9967 | 0.839 / 0.839 / 0.839 | 3a3518e3468d6186 |
| yamal | 24.03 | 19.07 | 0.6224 | 0.740 / 0.689 / 0.799 | e82e6988c2b1642f |
| rosalia | 18.38 | 17.03 | 0.8961 | 0.626 / 0.626 / 0.626 | 9446f870f4f5b1f2 |
| elonmusk | 14.62 | 18.52 | 0.8006 | 0.737 / 0.737 / 0.737 | 1a09798429574ee5 |
| rubius | 21.14 | 19.60 | 0.3691 | single source | e7c8afaa78359c76 |
| listo | 23.85 | 23.85 | 1.0000 | single source | ceb4256c993dbbb0 |

- **Observations:** cosine current vs improved `mean_raw` is high for characters with small clean replacements (0.90–1.00: kirk, beast, speed, willyrex, netanyahu, vinicius, rosalía que 0.896) and lower where the old source was a low-res/outlier/strongly different photo (tamames 0.229, rubius 0.369, yamal 0.622, vegeta777 0.690, elonmusk 0.801). Tamames/Rubius/Yamal shifts reflect replacing poor/outlier old embeddings with a new consistent public cluster; **they are not automatically proof of better human recognizability** and should be reviewed by the owner before any production replacement. All selected same-character pairwise cosines are ≥0.535 (lowest beast min 0.535); tamames 0.553–0.774; no obvious mixed-identity pair was found; single-source characters have no within-set pairwise value (rubius, listo, vegeta777).
- **No threshold/normalization change:** `mean_raw` vectors are raw (not L2-renormalized); cosine normalizes only for comparison/evaluation. Other strategies (best single) are used only as experimental baselines in A/B, not promoted.

---

## 6. A/B/C comparison on identical held-out targets

### 6.1 Definitions and conditions

- **Targets:** the same 9 valid held-out Phase 5.10 target crops (Aldrin target skipped by SCRFD 0 faces): `williams_smile`, `hadfield`, `jemison_a`, `jemison_b`, `glenn`, `whitson`, `williams_rot_p30`, `williams_rot_m30`, `williams_uneven`; original files/hashes in `benchmarks/ab_phase511.json`; 13 characters × 9 targets = 117 outputs per strategy, 13 × 9 × 4 strategies = **468 GHOST-1 runs** (A best-single reference, A current mean_raw, B improved best-single, C improved mean_raw). Identical GHOST-1 256 model (`~/models/kirkify/ghost/ghost_1_256.onnx`), same preprocessing/targets/PC CPU, no production APK.
- **A (current baseline):** current reference dataset with deterministic `mean_raw` (current runtime semantics). `A_current_best_single` is a supplementary deterministic control using the highest quality-proxy current source.
- **B (improved dataset without mean averaging):** improved selected dataset with highest quality-proxy single source embedding (no `mean_raw`).
- **C (improved + `mean_raw`):** improved selected dataset, deterministic raw mean of all selected source embeddings (no individual L2; no renorm). For unchanged `listo`, A=B=C by definition; for single-source characters B/C equal that source.
- **Metrics:** output ArcFace raw embedding (aligned 224, no L2) compared via cosine to: improved reference centroid/sources and **also** current reference centroid/sources (continuity control); identity margin = cosine to intended character centroid minus maximum cosine to any other character's centroid; `targetIdentityRetentionCos` = output vs target crop ArcFace (not a direct expression metric; retained mostly for continuity); output sharpness = Laplacian variance of 224 output crop. **Automatic metrics are screening evidence only.**

### 6.2 Aggregate results (all 117 char-target pairs; mean)

| Strategy | Improved-ref centroid cos | Improved-ref margin | Improved-ref source mean cos | Current-ref centroid cos | Current-ref margin | Target identity retention cos | Output sharpness |
|---|---:|---:|---:|---:|---:|---:|---:|
| A current best single | 0.6967 | 0.5729 | 0.6471 | 0.8628 | 0.7247 | 0.0207 | 147.5 |
| **A current mean_raw** | 0.7214 | 0.5857 | 0.6687 | **0.8913** | **0.7432** | 0.0190 | 147.3 |
| B improved best single | 0.8265 | 0.7010 | 0.7691 | 0.6740 | 0.5413 | 0.0258 | 146.7 |
| **C improved mean_raw** | **0.8976** | **0.7707** | **0.8329** | 0.7269 | 0.5913 | 0.0253 | 146.4 |

- **A→C under improved canonical reference:** centroid +0.1762, margin +0.1850; every character is equal or higher in C (all changed characters higher; unchanged listo equal); C > B for all changed characters except Beast (B 0.689 < A/C; current best single old `beast_0` vs new set; C 0.912) and B=C for single-source characters (rubius, vegeta777, listo).
- **Continuity caveat:** under the **current** reference centroid, A scores 0.8913 and C 0.7269 because C's identity representation moved toward the new public cluster; this is expected when the old reference is an outlier/low-res/old appearance (especially Tamames, Rubius, Yamal). It means improved canonical fidelity is not interchangeable with matching the legacy single/old photos. Human review and owner confirmation are required before any production swap.
- **Latency/sharpness:** CPU GHOST-1 outputs ~147 px Laplacian sharpness all strategies (no quality regression in sharpness); source embedding averaging adds negligible runtime vs GHOST inference. Exact per-run timings are in `ab_phase511.json` (recorded; hardware CPU, not POCO device benchmark).

### 6.3 Per-character A/B/C (9 targets mean; improved-ref centroid / margin; current-ref controls in JSON)

| Character | A current best single (imp-cent / margin) | A current mean_raw (imp-cent / margin) | B improved best single (imp-cent / margin) | C improved mean_raw (imp-cent / margin) | A→C improved-cent delta | A→C improved-margin delta | A mean_raw cos to current centroid | C mean_raw cos to current centroid |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| kirk | 0.808 / 0.663 | 0.877 / 0.726 | 0.883 / 0.720 | 0.923 / 0.759 | +0.046 | +0.033 | 0.925 | 0.891 |
| beast | 0.791 / 0.657 | 0.869 / 0.695 | 0.689 / 0.563 | 0.912 / 0.741 | +0.042 | +0.046 | 0.919 | 0.880 |
| tamames | 0.228 / 0.152 | 0.228 / 0.152 | 0.711 / 0.615 | 0.896 / 0.811 | +0.668 | +0.659 | 0.895 | 0.224 |
| speed | 0.766 / 0.641 | 0.831 / 0.632 | 0.837 / 0.645 | 0.864 / 0.688 | +0.033 | +0.057 | 0.850 | 0.856 |
| willyrex | 0.857 / 0.731 | 0.880 / 0.738 | 0.825 / 0.700 | 0.917 / 0.777 | +0.037 | +0.039 | 0.917 | 0.881 |
| netanyahu | 0.815 / 0.764 | 0.870 / 0.808 | 0.839 / 0.802 | 0.898 / 0.837 | +0.028 | +0.029 | 0.894 | 0.869 |
| vegeta777 | 0.648 / 0.500 | 0.648 / 0.500 | 0.898 / 0.743 | 0.898 / 0.743 | +0.250 | +0.243 | 0.893 | 0.664 |
| vinicius | 0.854 / 0.772 | 0.884 / 0.796 | 0.848 / 0.782 | 0.886 / 0.807 | +0.001 | +0.012 | 0.888 | 0.884 |
| yamal | 0.570 / 0.388 | 0.570 / 0.388 | 0.782 / 0.612 | 0.886 / 0.744 | +0.316 | +0.356 | 0.873 | 0.565 |
| rosalia | 0.811 / 0.683 | 0.811 / 0.683 | 0.811 / 0.683 | 0.903 / 0.793 | +0.092 | +0.109 | 0.906 | 0.817 |
| elonmusk | 0.746 / 0.632 | 0.746 / 0.632 | 0.841 / 0.758 | 0.906 / 0.830 | +0.160 | +0.198 | 0.895 | 0.743 |
| rubius | 0.296 / 0.152 | 0.296 / 0.152 | 0.912 / 0.776 | 0.912 / 0.776 | +0.615 | +0.624 | 0.864 | 0.308 |
| listo | 0.868 / 0.715 | 0.868 / 0.715 | 0.868 / 0.715 | 0.868 / 0.715 | +0.000 | +0.000 | 0.868 | 0.868 |

### 6.4 Visual comparison and human-recognizability review (single reviewer, not blinded)

- **Contact sheets generated for all 13:** `outputs/ab/all13_ABC_williams_smile.jpg`, `all13_ABC_glenn.jpg`, `all13_ABC_hadfield.jpg` (rows = 13 characters; columns = target, A current mean_raw, B improved best_single, C improved mean_raw); plus per-character 3-target sheets `outputs/ab/char_<effect>_ABC.jpg` for all 13. Improved selected reference sheets: `outputs/improved_selected_sheets/sheet_all_effects.jpg` and per-character sheets. Current audit sheets: `outputs/current_audit_sheets/`.
- **Single-reviewer visual observations (honest):**
  - **Tamames:** A output appears generic/older-looking; B/C show a more coherent yellow-glasses/bearded public appearance? Target hair/smile blends heavily; recognizability as Rafael Tamames remains **weak-to-moderate**, not strong. B/C nearly identical; automatic huge delta partly reference-cluster shift (old source outlier).
  - **Rubius:** A (old low-res cap photo) blends pale/generic; B/C show more consistent curly-haired/younger facial shape and expression; visible but **modest** improvement; still weak recognizability and only one source.
  - **Yamal:** A output looks lighter/generic; B/C show stronger consistent skin tone/nose/mouth/face shape closer to Yamal's 2026 photos; **modest visible improvement**, still target hair/smile dominates; weak-to-moderate recognizability.
  - **Elon Musk:** A already somewhat reads as Musk-like; B/C slightly more consistent/defined (high-res refs); **modest** improvement; both recognizable only partially due GHOST-1.
  - **Kirk / Beast / Speed / Willyrex / Netanyahu / Vinícius / Rosalía / Vegeta777:** visual differences are **subtle**; A/B/C mostly look like similar target-blended faces. Netanyahu is the most recognizable across A/C (older male features/hairline), Kirk/Beast/Speed/Willyrex/Vinícius are weak/generic, Rosalía remains weakly recognizable, Vegeta777 B/C only slight; **no strategy solves the GHOST-1 ceiling**. **Listo A=B=C unchanged** and weak.
  - **Expression/integration/artifacts:** all outputs preserve target expression/smile broadly; no new major artifacts/blur introduced; improved references do **not** degrade sharpness or introduce inconsistent extra identity in these sheets; C generally slightly smoother/more consistent than A where multiple sources exist. Multi-face/mislabel risk: only Vegeta777 selected image had 2 faces (chosen dominant face cosine 0.6897); flagged for owner review.
- **Visual sheets are private only** (contain synthetic target faces) and are not committed. A second independent human reviewer is still required for any recognizability claim; single-reviewer (AI) observations are not a substitute for a human panel.

---

## 7. Final recommendation and criteria assessment

### 7.1 Decision

- **Research/deliverable result: PASS with documented data gaps** (all 13 audited, sources/evaluation/provenance run, duplicates/mixed identities screened, raw embeddings/mean_raw rebuilt reproducibly, A/B on identical targets run, visual sheets all 13 reviewed, originals preserved, report/branch/CI delivered). This is **not** a production/model promotion GO.
- **Production/dataset promotion: NO-GO** for replacing production dataset/embeddings/APK now. Only 29 new refs were acceptable/recommended enough to select; most characters still have <8 good photos; listo/willyrex/vegeta777 unresolved; human multi-rater validation absent; rights/licensing not cleared; new Commons originals are 1920px derivatives due 429; Tamames/Rubius/Yamal appearance shift needs owner confirmation. Keep private experimental bundle/report on branch; do not merge to main without explicit owner approval and do not build a production APK.
- **Next phase recommendation (do not start Phase 5.12 yet):** owner review of this report + private selected/reference sheets + contact sheets; collect the exact photos in §4 (P0 first); obtain original high-res files with rights/provenance; rerun Phase 5.11 audit/evaluation/embedding/A-B script on the cleaned dataset; add a blinded multi-rater human panel; only if human recognizability still insufficient consider separately approved GHOST-2/GPU research—**no model swap approved by this phase**.

### 7.2 Success-criteria checklist

| Criterion | Status | Evidence |
|---|---|---|
| All 13 characters audited | PASS | 27/27 current originals in `benchmarks/current_audit/evaluation.json`; table §1.2 |
| Provenance registered | PASS/partial | 127 candidates + selected 38 provenance fields in private manifests; full originals unavailable for Commons new downloads (HTTP 429, 1920 thumb disclosed) |
| New public sources evaluated | PASS | 127 candidates, 29 selected; provenance path list §2.2 |
| No mixed identities | PASS with caveat | ArcFace outlier/duplicate checks + visual; Vegeta multi-face flagged, Tamames old outlier excluded; owner double-check needed |
| Reproducible embeddings | PASS | exact validated pipeline; current hash matches Phase 5.9; improved hash documented; scripts/JSON saved |
| A/B actually performed | PASS | 468 GHOST-1 runs, 9 held-out targets × 13 characters, aggregate/per-char table §6 |
| Visual review all 13 | PASS (single reviewer) | 3 all-13 sheets + 13 per-char sheets in `outputs/ab/`; honest weak recognizability noted |
| Originals preserved | PASS (existing) / partial (new Commons) | Web repo/current originals/Phase5.9/5.10 untouched; new Commons derivatives only, disclosed |
| Honest insufficient-photo reporting | PASS | 12/13 characters <8 good; exact user list §4 |

---

## 8. Decisions, limitations and evidence/reproducibility

### 8.1 Limitations

1. **GHOST-1 256 ceiling remains**; automatic ArcFace gains do not prove human recognition. Visual review is single-reviewer/AI, non-blinded, 9 targets; no human panel.
2. **Dataset still thin:** 38 selected across 13 (avg 2.9), only Netanyahu 7; 12/13 under 8-target; 7 characters still single-source-ish/low-coverage; listo/no public identity, willyrex/vegeta777 public sources insufficient.
3. **Wikimedia original 429:** new Commons refs are official 1920px thumbnails; original full bytes not obtained; full license/author metadata should be rechecked on Commons. No paywall/auth bypass.
4. **Rights uncertain:** official site/YouTube/news images private research only; press photos all rights reserved; no legal clearance/consent; do not publish or redistribute.
5. **Reference-centroid shift:** automatic C scores relative to improved refs favor changed sets; current-ref continuity drops where old source was outlier; Tamames old/new visual identity should be confirmed by owner; no claim old source was wrong person proven biometrically.
6. **No physical POCO F7 Pro benchmark, no APK built, no code/runtime changes**; all A/B CPU research using existing GHOST-1; no model alternatives tested in this phase.
7. **No AI-generated references**; all selected new are real public photos/derivatives. Some crops/derivatives from Wikimedia may be cropped versions (e.g., `(cropped)` files) and are labeled as such.

### 8.2 Exact private scripts, data, commands, hashes

- Workspace `~/models/kirkify/experiments/phase5.11/`:
  - `scripts/evaluate_references.py` — evaluator (current + pool + improved); `scripts/download_commons_candidates.py`, `collect_commons_titles.py`, `download_extra_commons.py`, `build_pool_manifest.py`, `build_improved_dataset.py`, `build_improved_embeddings.py`, `run_ab_phase511.py`, `make_contact_sheet.py`.
  - `research/` — Commons title cache/files, candidate pool manifest/provenance, improved dataset manifest, improved embedding manifest.
  - `datasets/raw/<effect>/` — downloaded public source files; `datasets/improved_selected/<effect>/` — selected 38 exact copies; `datasets/current_crops/`, `datasets/improved_selected_crops/` aligned crops private.
  - `benchmarks/current_audit/evaluation.json`, `benchmarks/pool_eval/evaluation.json`, `benchmarks/improved_selected/evaluation.json`, `benchmarks/ab_phase511.json`.
  - `embeddings/current_audit/` (26 current individual), `embeddings/current_mean_raw_recomputed_13x512.f32` hash `d9b096c8…`, `embeddings/pool_candidates/`, `embeddings/improved_selected/` (38 individual + f32), `embeddings/improved_mean_raw_13x512.f32` hash `ddb5c4f0c7d32270e0c9f5e33a80220b6652e406d3a2cf401ef16a5edd897d34`.
  - `outputs/current_audit_sheets/`, `outputs/pool_eval_sheets/`, `outputs/improved_selected_sheets/`, `outputs/ab/`; `logs/`.
- **Reproduce commands (private env; Python 3.11 venv `~/models/kirkify/experiments/phase5.2.2a/venv/bin/python`):**
  - `python scripts/evaluate_references.py --mode current --out benchmarks/current_audit --embeddings-out embeddings/current_audit`
  - `python scripts/build_pool_manifest.py` then `python scripts/evaluate_references.py --mode pool --pool-manifest research/candidate_pool_manifest.json --out benchmarks/pool_eval --embeddings-out embeddings/pool_candidates`
  - `python scripts/build_improved_dataset.py` then evaluator `--mode pool --pool-manifest research/improved_selected_manifest_for_eval.json --out benchmarks/improved_selected --embeddings-out embeddings/improved_selected`
  - `python scripts/build_improved_embeddings.py`
  - `python scripts/run_ab_phase511.py --out benchmarks/ab_phase511.json`
  - `python scripts/make_contact_sheet.py --eval <evaluation.json> --out <dir>`
- **Preservation:** `/home/vaca/proyectos/kirkify.me-main` untouched at `b0eba76`; current original photos/hashes unchanged; Phase 5.9/5.10 private artifacts unchanged; stable Phase 5.5 bundle/APK hashes not modified; no production APK built; Android branch code unchanged (only this doc). Private resources not committed.

---

## 9. Answers to the 8 required final questions (short form)

1. **How many good photos per character now?** (RECOMMENDED+ACCEPTABLE; `listo` placeholder not good): kirk 5 (3R/2A, 4 new), beast 4 (3R/1A, 2 new), tamames 4 (0R/4A, all new), speed 3 (1R/2A, all new), willyrex 3 (0R/3A, 1 new), netanyahu 7 (4R/3A, 6 new), vegeta777 1 (0R/1A, new), vinicius 2 (1R/1A, 1 new), yamal 3 (2R/1A, all new), rosalia 2 (1R/1A, 1 new), elonmusk 2 (2R/0A, both new), rubius 1 (1R/0A, new), listo 0 good (1 LOW old). Total 38 selected: 18 REC, 19 ACC, 1 LOW; still <8 for 12/13 (netanyahu 7).
2. **Which were replaced?** Old dropped 18: kirk_1/2; beast_2; willyrex_1/3/4; netanyahu_1/2 (higher-res duplicate replacements); vegeta777_0; vinicius_0 (0 faces) and vinicius_2 (duplicate replaced by high-res a3e10d64); yamal_0; elonmusk_0; rubius_0; tamames_0 (outlier/retired); speed_0/1/2 (high-res new versions replace old duplicates). Kept 9: kirk_0, beast_0/1, willyrex_0/2, netanyahu_0, vinicius_1, rosalia_0, listo_0.
3. **Which remain deficient?** All except Netanyahu (still only 7, 1 short); worst: listo (no public identity/source; placeholder low-res), willyrex (3 good, no clean public single-subject extras), vegeta777 (1 acceptable multi-face), rubius (1 strong new single source), yamal (3 same-event high-res), tamames (4 acceptable, 0 recommended), elonmusk/vinicius/rosalia (2 each).
4. **How much did identity representation improve?** Source quality: 27→38 selected; 2→18 RECOMMENDED; 10→0 LOW except listo placeholder; mean eye 82.8→122.7 tamames, 49→314 rubius, 87→238 yamal, 66→416 elonmusk, 153→287 netanyahu, 190→398 kirk, 194→265 beast, 145→357 speed, 116→194 vinicius, 158→176 rosalia; all captured. Automatic A→C under improved ref centroid 0.721→0.898 (+0.176), margin 0.586→0.771 (+0.185); B 0.827/0.701. But visual human recognition improves modestly/weakly only; not a solved recognizability improvement. Continuity to old ref declines on changed chars as disclosed.
5. **Which characters are still not recognized?** Under GHOST-1 visual single-reviewer: all 13 remain weak/marginal; relative best Netanyahu (recognizable-ish), Yamal/Rubius/Tamames/Elon show modest visible gains; listo unchanged/none; Kirk/Beast/Speed/Willyrex/Vinicius/Rosalia/Vegeta777 remain generic/target-blended. No character is claimed strongly/fully recognized; human panel pending.
6. **Which A/B results show real improvement?** Robust automatic gains for all changed characters under improved canonical reference (and C≥A; B<A only Beast due best-single selection, C fixes it). Visually modest clear-ish gains: Yamal, Rubius, Elon, Tamames (but Tamames/Rubius/Yamal partly reference shift); Netanyahu/Kirk/others subtle. No regression in sharpness; no listo change. Real human-recognizability-level improvement is **not established** by metrics alone.
7. **What photos must the user supply?** See §4 exact table: P0 minimum 25 (rubius 5, listo 5 + identity, yamal 5, vegeta777 5, willyrex 5); plus P1 tamames 4, rosalia 4, elonmusk 4, vinicius 4, kirk 3, beast 4, speed 3; netanyahu 1–2 optional; total ~51–53 to reach 8–15 coverage, with high-res/eye≥120/150, 2 front + 2 three-quarter ±30° + smile/profile specifics and provenance/rights. All private, not committed.
8. **Next-phase recommendation?** Owner review of this report/private sheets; collect exact photos/source rights; rerun Phase 5.11 pipeline + blinded human panel; only after approval consider production bundle/APK; do not merge main/start Phase 5.12 now; GHOST-1 remains production, GHOST-2 only separately approved research due slight gain/licence/latency and no human-recognition proof.

---

## 10. Commit, push and CI record

- **Report commit:** `4a066c60e252cf942340ac1c20d71706fd29ddae` (`Document Phase 5.11 reference dataset improvement research`) on branch `phase5.11-reference-dataset` (base `f93313e`), pushed to `origin/phase5.11-reference-dataset`; only `docs/PHASE5.11-REFERENCE-DATASET-IMPROVEMENT.md` added (513 insertions); no merge to `main`, no PR; `main` and `origin/main` remain `17c0826`; read-only web repo remains `b0eba76` and clean.
- **CI:** GitHub Actions workflow `Android CI` dispatched on `phase5.11-reference-dataset` at report commit `4a066c6` because workflow filters cover `main`/PRs; run **`50043154383` SUCCESS** in 3m47s (Java 21, Gradle validation, unit tests, lint, assemble debug, assemble release unsigned, upload debug APK — all steps green). This record update changes only this docs section; follow-up branch CI is triggered on the docs-only record commit and verified green in the final handoff.
- **Worktree:** branch clean after push; private artifacts remain outside Git under `~/models/kirkify/experiments/phase5.11/`; current originals, Phase 5.9/5.10 artifacts, and stable Phase 5.5 bundle/APK have not been modified; no production APK built; no Phase 5.12 work started.
- **No private files in Git:** only this report is added; all photos/embeddings/manifests/APKs/logs remain under `~/models/kirkify/experiments/phase5.11/` (or prior private paths) and are uncommitted. Stable Phase 5.5 assets untouched.
