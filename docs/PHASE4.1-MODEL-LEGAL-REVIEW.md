# Phase 4.1 — Legal Validation and Definitive Model Selection

**Date:** 2026-12-15
**Phase:** 4.1 — research and documentation only. No Android app code, dependency, manifest, pipeline, model, weight, effect, HTTP layer change and no Phase 5 implementation. No large model weights were downloaded. Only this report was added in `/home/vaca/proyectos/kirkify-android`; the original web repository `/home/vaca/proyectos/kirkify.me-main` was read-only and remains clean.
**Android base before this report:** `b4f8a72` (`Research fully local Android face processing architecture`, Phase 4 report `docs/PHASE4-FEASIBILITY-REPORT.md`) on `main`, parent `05f951c` (Phase 3).
**Original web base:** `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6` (`Replace Willyrex photo and add four source images [skip ci]`).

**Evidence labels:**

| Label | Meaning |
|---|---|
| **[V] Verificado** | Directly verified in local repositories, local Docker image, downloaded small MIT model file, Maven artifact metadata/contents, or primary source fetched on 2026-12-15. |
| **[DT] Documentado por terceros** | Stated in an official repository, licence file, maintainer issue comment, model card, dataset terms, or vendor documentation fetched on 2026-12-15; not independently legally adjudicated. |
| **[I] Inferido** | Technical/legal-risk inference from the evidence; not a measurement and not legal advice. |
| **[PT] Pendiente de prueba** | Requires execution, legal review, or a measurement in a later phase. |
| **[NV] No verificable** | Permission or fact cannot be established from available evidence in this research. Absence of prohibition is not treated as permission. |

**Scope disclaimer:** This is an engineering/legal-evidence audit, not legal advice. Final distribution decisions require qualified counsel in every target jurisdiction. The only final artifact of this phase is this report.

---

## A. Executive summary

**Overall status: NO-GO for starting Phase 5 implementation under current evidence. The blocking issue is now legal/rights, not merely missing benchmarks.**

1. **[V] Phase 4 quantities re-verified:**
   - `inswapper_128.onnx` = 554,253,681 bytes, sha256 `e4a3f08c…` (local Docker image).
   - `buffalo_l` files actually used by the old worker (`det_10g.onnx` 16,923,827 + `w600k_r50.onnx` 174,383,860) = 191,307,687 bytes.
   - GHOST ONNX `ghost_1_256.onnx` = 514,902,950 bytes (FaceFusion release asset); original `G_unet_1block.pth` = 513,995,014 bytes (ai-forever release HEAD/release metadata). Neither weight was downloaded.
   - YuNet `face_detection_yunet_2023mar.onnx` = 232,589 bytes (sha256 `8f2383e4…`); dynamic `2026may` = 229,738 bytes (sha256 `ebafce4e…`); both downloaded as small MIT model files and inspected.
   - 27 effect portraits = 8,877,294 bytes across 13 directories.
2. **[DT] GHOST has a direct maintainer statement that the model licence is Apache-2.0 and commercial use is permitted.** In `ai-forever/ghost` issue #88 (2024-01-15), collaborator/author `AlexanderGroshev` replied: “The model license is Apache 2.0. Commercial use is permitted under the Apache 2.0 license.” The repo root is Apache-2.0. **[V via fetched issue page]**
3. **[DT] But GHOST is not clean enough to distribute without further legal resolution:**
   - The repository contains files explicitly headed **Copyright NVIDIA, CC BY-NC-SA 4.0** (`models/networks/__init__.py`, `base_network.py`, `generator.py`, etc.); a 2024-01-17 issue comment pointed out this conflict with the Apache-2.0 relicense and no maintainer answer was found. **[DT]/[PT]**
   - The authors' technical article (Habr, 2022-01-25) says training used **several datasets: VGGFace2 and CelebA-HQ** (plus code download of optional WFLW/AWL eye-loss detector and optional super-resolution). The official **CelebA** agreement says the dataset is **non-commercial research only** and users agree not to exploit “any portion of the images and **any portion of derived data**” commercially. Whether trained weights are “derived data” is a legal question; written clarification is missing. **[DT]/[PT]**
   - GHOST's identity encoder release is explicitly described as **“InsightFace arcface model”** (`arcface/backbone.pth` 261,223,796 bytes), and its detector release as **“detection insightface model”** (`antelope`). InsightFace's README says all models/training data are **non-commercial research only** and directs licensing to InsightFace. A 2026-10-24 issue comment asking specifically about the ArcFace weight received no maintainer reply in the fetched page. GHOST cannot be used with its original embedding/detector components without InsightFace permission; precomputing embeddings would not remove the training-dependency and third-party-rights uncertainty. **[DT]/[PT]**
   - **VGGFace2** archived official snapshots describe **commercial/research** use under CC BY-SA 4.0 (2020 page) while its archived `licence_vggface2.txt` says **CC BY 4.0**; the current 2026 page has removed download links and states no licence. Attribution/share-alike/copyright-remains-with-originals obligations need review. **[DT]/[PT]**
   - FaceFusion's `ghost_1_256.onnx` conversion is a third-party derivative of the GHOST checkpoint. FaceFusion metadata labels it Apache-2.0, but FaceFusion is not the rightsholder of GHOST or of any third-party components; its own repository is marked `OpenRAIL-AS`. A converted/quantised ONNX redistribution needs licence/provenance confirmation. **[DT]/[PT]**
4. **[V]/[DT] YuNet is the strongest licensed component but not risk-free:** OpenCV Zoo's `models/face_detection_yunet` directory states “All files in this directory are licensed under MIT License” (MIT file present); ONNX model files are explicitly MIT. The model source is `ShiqiYu/libfacedetection.train` (source commit `a61a428…` has MIT; current repo BSD-3-Clause). Training uses **WIDER FACE** (official page: “Creative Common License (cc by-nc-nd)”) and old README says the train set was relabelled using InsightFace RetinaFace. Whether model weights are constrained by dataset terms is unresolved; phase 5/legal review must record acceptance of OpenCV's MIT grant and dataset provenance risk. **[DT]/[PT]**
5. **[V] Major new privacy finding — current ONNX Runtime Android 1.29.0–1.32.0 ships telemetry by default.**
   - The `onnxruntime-android:1.32.0` AAR manifest declares **`android.permission.INTERNET`**, **`android.permission.ACCESS_NETWORK_STATE`**, and a non-exported **`ai.onnxruntime.TelemetryInitializer` ContentProvider** (`authority ${applicationId}.onnxruntime_telemetry_initializer`, `initOrder=100`). At app startup that provider loads `libonnxruntime`, creates an `HttpClient`, collects app/device/system data (including Android ID via `Settings.Secure.ANDROID_ID` when device-ID collection is enabled), registers network/battery callbacks and initializes native 1DS telemetry. **[V from downloaded AAR/manifest/JAR/source]**
   - The native library contains endpoint `https://mobile.events.data.microsoft.com/OneCollector/1.0`; ONNX Runtime C API header says “Telemetry events are on by default”; native `telemetry_1ds.cc` defaults `enabled_{true}` and `telemetry_disabled_{false}`. Session-creation telemetry includes model filename/name, model graph/weight hashes, metadata, EP IDs, hardware data, etc. **[DT source v1.32.0 + V local library strings]**
   - **Migrations in the same AAR:** 1.29.0 (2026-08-12) is the first checked release with telemetry provider/permissions; **1.28.0** (2026-07-27) has no telemetry classes, no extra permissions/provider, AAR 45,634,470 bytes, arm64 `libonnxruntime.so` 10,573,089 compressed / 28,637,280 uncompressed; `minSdkVersion=24`. 1.32.0 AAR is 59,335,382 bytes; arm64 lib 13,739,663 compressed / 36,307,784 uncompressed. **[V AAR inspection]**
   - Therefore a no-INTERNET/no-telemetry app must either pin a pre-telemetry release such as 1.28.0 (verify support/compatibility) or explicitly remove the merged provider and permissions and disable telemetry (`OrtEnvironment.setTelemetry(false)` / native opt-out) and verify no traffic in a Phase 5 test. Using 1.32.0 unmodified violates the project's no-telemetry/no-INTERNET requirement. **[V]/[PT]**
6. **[V] 27-portrait audit: all 27 are photographic portraits of real people** (visual inspection; identities not independently authenticated). **No image has a documented source URL, photographer licence grant, or model release in the repository.** Only `beasts/*.jpg` has a README statement that the images are from Wikimedia Commons (CC BY-SA, attribution required), but no file pages, authors, licence versions or attribution text are recorded; this is insufficient for distribution. `kirks/kirk_0.jpg` has EXIF Artist/Copyright `Gage Skidmore`; `willyrex_1.jpg` has XMP creator `Picasa`; `elonmusk_0.jpg`/`yamal_0.jpg` have Canon EXIF without copyright/author; the rest have no provenance metadata. All 13 effects' portrait assets are **NO VERIFICADO** for APK redistribution, and separate personality/publicity rights of the identifiable subjects remain a concern even where a photo copyright licence exists. **[V]/[DT]/[NV]**
7. **[DT] No compliant alternative model with cleaner terms was found.** SimSwap is CC BY-NC 4.0 / academic only; FaceDancer is CC BY-NC-SA 4.0 with gated terms forbidding commercial outputs; REFace is MIT code but explicitly non-commercial due CelebAMask-HQ and CreativeML OpenRAIL-M; AlphaFace code is MIT but weights are Google Drive-only with no licence file (FaceFusion labels `alphaface_256` Non-Commercial); MobileFSGAN is MIT but ships only a 4.9 MB MobileFaceNet identity helper, no face-swap generator weights; MobileFaceSwap/StyleSwap have no released code/weights; `uniface_256` and HiFiFace weights are unknown; HyperSwap is ResearchRAIL; third-party Hugging Face copies of `inswapper_128.onnx` labelled Apache-2.0 are reuploads of InsightFace's non-commercial model and do not grant rights; diffusion models (DreamID-V, REFace) are not mobile CPU-feasible. **[DT]/[V]/[I]**
8. **Decision:** The requirements cannot all be guaranteed now because legal redistribution of the swap weights, dependent embedder/training data, and all 13 portrait assets is **not demonstrated**. Phase 5 implementation must not start until written legal outcomes resolve the gates in §Q. A bounded technical Phase 5 plan is included in §N for use only after that gate.

---

## B. Real repository state and verification of Phase 4 figures

### B.1 Git state

- **Android repository** `/home/vaca/proyectos/kirkify-android`: prior HEAD `b4f8a72` on `main`; before this report working tree clean; no app code or Gradle changes in Phase 4/4.1. **[V]**
- **Original web repository** `/home/vaca/proyectos/kirkify.me-main`: HEAD `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`, clean working tree, read-only during Phase 4 and 4.1. **[V]**
- **Prior reports** `docs/PHASE0-REPORT.md`–`PHASE3-REPORT.md`, `docs/PHASE4-FEASIBILITY-REPORT.md`, ADRs 0001–0014 were not modified. New file only: this report. **[V]**
- **Android app baseline:** single module Kotlin/Compose, `applicationId com.ghostalex07.kirkify`, `minSdk 26`, `targetSdk 37`, AGP 9.5.3, Kotlin 2.5.0, JDK 21/JVM 17; release APK 1,548,154 bytes unsigned, debug 14,931,885 bytes; manifest currently has `INTERNET` only; 13 effect IDs in `EffectCatalog`; procedural face-mark artwork (no portraits/models bundled). **[V]**

### B.2 Phase 4 numerical facts re-verified

| Phase 4 figure | Re-verification result | Label |
|---|---|---|
| `inswapper_128.onnx` 554,253,681 bytes | Exact size and sha256 `e4a3f08c753cb72d04e10aa0f7dbe3deebbf39567d4ead6dce08e98aa49e16af` confirmed in local Docker image. | **[V]** |
| `buffalo_l` ~191 MB used | `det_10g.onnx` 16,923,827 + `w600k_r50.onnx` 174,383,860 = 191,307,687 bytes; full 5-file package 341,268,726 bytes. | **[V]** |
| GHOST ~514,902,950 bytes | FaceFusion release `ghost_1_256.onnx` HTTP HEAD/API: 514,902,950 bytes (hash file `53447f7f`); original `G_unet_1block.pth`: 513,995,014 bytes; `ghost_2_256` 738,727,769; `ghost_3_256` 855,514,631. Not downloaded. | **[DT]** |
| YuNet ~232 KB | Downloaded OpenCV Zoo LFS files: `face_detection_yunet_2023mar.onnx` 232,589 bytes sha256 `8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4`; `face_detection_yunet_2026may.onnx` 229,738 bytes sha256 `ebafce4e3c118d6554634be5c27ab333b4c047a9a8c3faf1d7cf93101c22f0f0`. FaceFusion variant `yunet_2023_mar.onnx` 232,475 bytes. | **[V]/[DT]** |
| 27 portraits ~9 MB | 27 JPEGs across 13 directories, total 8,877,294 bytes; plus 13 thumbnails 125,360 bytes. | **[V]** |
| ORT AAR ~59 MB | `onnxruntime-android:1.32.0` AAR = 59,335,382 bytes; 1.28.0 = 45,634,470 bytes; 1.20.0 = 27,867,924 bytes. | **[V]** |

### B.3 What Phase 4 did not test (unchanged limitations)

- No Android app built with ORT; no session loading/inference on Android; no Android RAM/latency/thermal measurements; no model weights downloaded for GHOST; no 13-portrait rights clearance; no legal opinion. **[V]/[PT]**

---

## C. GHOST legal review (`ai-forever/ghost`, formerly `sberbank-ai/sber-swap`)

### C.1 Source-code licence and repository notices

| Finding | Evidence | Certainty |
|---|---|---|
| Root `LICENSE` is Apache License 2.0 (11,357 bytes); GitHub API license `apache-2.0`. Both `ai-forever/ghost` and `sberbank-ai/sber-swap` resolve to the same repo/API record and identical LICENSE hash `c71d239d…`. | `https://github.com/ai-forever/ghost` → `LICENSE`; GitHub API fetched 2026-12-15. | **[DT]/[V]** |
| Several source files under `models/networks/` are headed “Copyright (C) 2019 NVIDIA Corporation… Licensed under the CC BY-NC-SA 4.0 license” (`__init__.py`, `base_network.py`, `generator.py` inspected). A GitHub issue comment (2024-01-17) raised this conflict with relabelling the repo/model Apache-2.0; no maintainer reply was found on the issue page. | Raw files at `ai-forever/ghost/main/models/networks/__init__.py`, `base_network.py`; issue #88 page. | **[DT]/[PT]** |
| `apex/` contains NVIDIA/Apex third-party code with its own licence file. `insightface_func/` copies InsightFace-style `Face_detect_crop` wrapper. | Repo tree/raw files. | **[DT]** |
| README contains an ethics/acceptable-use statement (“not for … without consent…”, zero-tolerance wording) but this is not the licence text; no separate model card or weights-specific `LICENSE` file exists in repo root (`LICENSE`, `NOTICE`, `LICENSE.md`/`.txt` probes: only `LICENSE` exists). | Repo tree/raw probes. | **[V]/[DT]** |

### C.2 Pretrained weights licence — direct maintainer statement

- **GHOST model/weights statement:** In issue **#88 “what is a model license?”** on `ai-forever/ghost`, a collaborator identified as **AlexanderGroshev** (GitHub `authorAssociation: COLLABORATOR`; also first author in README citation) replied on **2024-01-15** to the question “Can I use it for commercial purpose?”: **“The model license is Apache 2.0. Commercial use is permitted under the Apache 2.0 license.”** **[DT]** (direct maintainer/author public statement fetched 2026-12-15; not a signed licence instrument).
- **Scope of that statement:** The question was about the model; the reply did not separately enumerate release assets (`G_unet_1block.pth`, `G_unet_2blocks.pth`, `G_unet_3blocks.pth`, D models), nor address the NVIDIA CC BY-NC-SA source files, CelebA-HQ data terms, or third-party ArcFace/antelope releases. The same issue contains 2024-01-17, 2024-10-24 and 2026-10-24 questions about the CC BY-NC-SA code and the ArcFace `backbone.pth` commercial permission; **no maintainer answer was found** in the fetched page. **[DT]/[PT]**
- **Release asset facts:** `ai-forever/ghost/releases` (formerly `sberbank-ai/sber-swap`) publishes `sber-swap-v2.0`: `G_unet_1block.pth` 513,995,014; `G_unet_2blocks.pth` 737,523,486; `G_unet_3blocks.pth` 961,051,894; D models 133,868,073 each; plus `arcface` release (“InsightFace arcface model”): `backbone.pth` 261,223,796 and `iresnet.py`; `antelope` release (“detection insightface model”): `glintr100.onnx` 260,665,334 and `scrfd_10g_bnkps.onnx` 16,923,827; `WFLW_4HG.pth` 193,670,248; `10_net_G.pth` 289,322,632. `2d106det` files are committed in the repo tree under `coordinate_reg/model/`. **[DT]** (sizes from release API; WFLW/superres names).
- **Weights modification/conversion/quantisation:** Apache-2.0 permits preparing derivative works and redistribution in source/object form with notices/attribution and licence copy, if Apache-2.0 governs the weights; maintainer explicitly allowed commercial use but did not expressly discuss conversion/quantisation. The FaceFusion ONNX conversion is a third-party derivative; `ghost_1_256.onnx` has a different size (514,902,950 vs 513,995,014 `.pth`) and hash file `53447f7f`; FaceFusion's metadata claims Apache-2.0 but FaceFusion's own code licence is `OpenRAIL-AS` and it is not the GHOST rightsholder. A conversion/quantisation release requires review of FaceFusion's conversion terms/provenance and preserved notices. **[DT]/[PT]**

### C.3 GHOST dependencies and components

| Component downloaded/used by GHOST | Source / licence signal | Implication for Android APK |
|---|---|---|
| Generator `G_unet_1block.pth` / `ghost_1_256.onnx` | Apache-2.0 stated by repo + maintainer issue; NVIDIA-derived source files under CC BY-NC-SA 4.0 unresolved. | Candidate **only after legal clarification**; do not claim clean. |
| Identity encoder `arcface/backbone.pth` (`iresnet100`, 261 MB) | Release body: “InsightFace arcface model”. InsightFace README: models/training data non-commercial research only; contact licensing. | **Not redistributable** in APK; cannot assume maintenance of its licence. Precomputing source embeddings avoids shipping the model but still requires legal review of outputs/derivative use and a compatible embedder. |
| Detector `insightface_func/models/antelope/{glintr100,scrfd_10g_bnkps}.onnx` | Release body: “detection insightface model”; InsightFace model policy non-commercial. | Replace with YuNet for Android; do not ship antelope. |
| `coordinate_reg/model/2d106det` (committed model files under `coordinate_reg/model/`) | InsightFace landmark model family; licence not separately stated in repo. | Not needed for 5-kps swap; do not bundle without verification. |
| `WFLW_4HG.pth` (`AdaptiveWingLoss`) | Optional eye-detector loss (`train.py --eye_detector_loss` default false; `weight_eyes` default 0) and `download_models.sh` downloads it; WFLW dataset licence not verified here. | Not needed for inference Stage; exclude from APK; verify whether released checkpoints were trained with it (unknown). |
| `10_net_G.pth` super-resolution | Optional inference (`inference.py --use_sr`); training data/licence not documented in repo. | Exclude unless licence/data cleared; not required for basic swap. |
| Python deps: `insightface==0.2.1`, PyTorch 1.6, MXNet, OpenCV, kornia, wandb, onnxruntime, scikit-image | Code/weights have their own licences; InsightFace model policy applies to its models. | Not ported to Android; Python stack not part of APK. |

### C.4 GHOST legal conclusion

- **Generator model licence statement:** Apache-2.0 + commercial use permitted per maintainer issue #88 (2024-01-15). **[DT, medium-high documentary confidence for the statement itself; not legal clearance].**
- **Overall bundle:** **NO VERIFICADO** that a complete GHOST-derived Android APK can be lawfully redistributed because: (a) NVIDIA CC BY-NC-SA 4.0 code conflict unresolved; (b) CelebA-HQ non-commercial/“derived data” terms potentially affect weights; (c) VGGFace2 attribution/share-alike terms; (d) ArcFace identity encoder and antelope weights are InsightFace non-commercial; (e) FaceFusion ONNX conversion terms/provenance. Written legal counsel/rightsholder confirmations are required before bundling any GHOST weight/ONNX file in a distributed app. **[PT]/[NV]**

---

## D. Weight licences (code vs weights separated)

| Weight/artifact | Code licence | Weight/model licence evidence | Dataset dependency | APK redistribution / commercial | Modification / conversion / quantisation | Notices |
|---|---|---|---|---|---|---|
| `inswapper_128.onnx` (web repo) | InsightFace library code MIT; web repo code MIT | InsightFace README/models non-commercial research only; 2025-11-24 directs inswapper licensing contact; file hosted on third-party UFS with hash only. **[DT]/[V]** | InsightFace training data policy non-commercial; exact data not verified. **[DT]** | **NO — blocked** [NV] | Not licensed | None granted |
| `buffalo_l` (`det_10g`, `w600k_r50`, etc.) | InsightFace code MIT | InsightFace model zoo “ALL models non-commercial research only”; contact for licensing. **[DT]** | InsightFace training data non-commercial. **[DT]** | **NO — blocked** [NV] | Not licensed | None granted |
| GHOST `G_unet_*` / `ghost_*_256.onnx` | Root Apache-2.0; NVIDIA files in repo CC BY-NC-SA 4.0 unresolved; issue comment unanswered **[DT]/[PT]** | Maintainer issue #88 (2024-01-15): “model license is Apache 2.0. Commercial use permitted.” **[DT]** | VGGFace2 (archived CC BY / CC BY-SA) + CelebA-HQ (CelebA non-commercial/derived-data clause) + optional WFLW/eye detector; see §E. **[DT]/[PT]** | **Conditional/NO VERIFICADO** until dataset/code/third-party questions resolved; maintainer statement supports Apache-2.0 commercial use **[DT]** | Apache-2.0 generally permits derivative/quantised models if applicable; FaceFusion conversion is third-party; legal review **[PT]** | Apache-2.0 LICENSE/NOTICE, NVIDIA CC BY-NC-SA notice if applicable, dataset attributions |
| GHOST `arcface/backbone.pth` | `iresnet.py` likely InsightFace-style; release body “InsightFace arcface model” | InsightFace policy non-commercial research only; no permission found; issue question unanswered **[DT]/[NV]** | Not documented in GHOST release; likely InsightFace recognition data (non-commercial policy). **[DT]/[NV]** | **NO — blocked** [NV] | No permission demonstrated | — |
| GHOST `antelope/*.onnx` | InsightFace-style wrapper | InsightFace model policy non-commercial research only **[DT]** | InsightFace data policy non-commercial **[DT]** | **NO — blocked** [NV] | No permission demonstrated | — |
| `WFLW_4HG.pth` / `10_net_G.pth` | AdaptiveWingLoss code not audited | No clear weight licence in GHOST release; optional; not needed. **[NV]** | WFLW dataset terms not fetched; super-res data unknown. **[NV]** | Do not bundle | — | — |
| `face_detection_yunet_*.onnx` | OpenCV Zoo model dir MIT; source commit MIT, current train repo BSD-3-Clause **[DT]/[V]** | Model directory README/LICENSE: all files in directory MIT. **[V]/[DT]** | WIDER FACE official page says CC BY-NC-ND; source README says train set relabelled via InsightFace RetinaFace. **[DT]/[PT]** | Model file MIT permits redistribution/commercial; dataset-term derivative risk requires legal review **[DT]/[PT]** | MIT permits modification with notice; trained-model derivative nuance unresolved | MIT copyright notice (Shiqi Yu) |
| OpenCV Zoo SFace `face_recognition_sface_*.onnx` | SFace original source repo not verified; OpenCV Zoo dir Apache-2.0 **[DT]** | Directory LICENSE Apache-2.0, README says all files in directory Apache-2.0. **[DT]** | Training data not documented in directory README. **[PT]** | Model-file licence allows commercial/redistribution with notices; data provenance unverified. **[DT]/[PT]** | Apache-2.0 permits modifications with notices | Apache-2.0 NOTICE/LICENSE |
| ONNX Runtime Android 1.32.0 | MIT (GitHub/POM) **[V]/[DT]** | MIT POM; AAR contains `META-INF/LICENSE-1DS` Apache-2.0; Microsoft `ThirdPartyNotices.txt` 334,795 bytes **[V]** | N/A | Permitted with MIT + third-party notices **[DT]**; **telemetry/manifest privacy issue must be removed/disabled** (§K) **[V]** | MIT permits modification/repackage (custom build) | Include MIT and Microsoft ThirdPartyNotices/1DS notices; remove telemetry provider/modify manifest if used |
| ONNX Runtime Android 1.28.0 | MIT **[V]** | MIT POM; manifest minSdk 24, no permissions/provider; no telemetry classes/strings found. **[V]** | N/A | Pre-telemetry option pending API/compatibility validation **[V]/[PT]** | Same | Same notices |
| Effect portraits (27 JPEGs) | Repo code MIT does not cover photos | No licences/source links; `beasts` README assertions only; EXIF `Gage Skidmore` for `kirk_0`, `Picasa` for `willyrex_1` **[V]** | N/A | **NO — NO VERIFICADO** for all 27; must clear/replace **[NV]** | No | Attribution/publicity licences required once obtained |
| 13 effect thumbnails | Web repo code MIT does not cover photos | Derived/unsourced portraits **[V]** | N/A | **NO VERIFICADO** | No | Same |

**Rule applied:** A repository's code licence is not treated as a grant for third-party weights, training data, portraits, or reuploads. A maintainer statement is recorded as evidence but does not override third-party dataset/component rights.

---

## E. Dataset provenance and restrictions

### E.1 GHOST training data

Primary sources:
- GHOST README “Training” instructs downloading VGGFace2 (`https://www.robots.ox.ac.uk/~vgg/data/vgg_face/` link in README; code defaults `/VggFace2-crop/` and `VggFace2/VGG-Face2/data/preprocess_train`). **[DT]**
- GHOST technical article “Как работает FaceSwap. Часть 2. Разработка от Sber AI” (Habr, published 2022-01-25): “В качестве данных мы использовали несколько датасетов: VGG Face 2 … CelebA-HQ” (several datasets: VGGFace2 3.31M images/9131 identities; CelebA-HQ 30,000 high-quality face images, pre-filtered ≥250×250). **[DT]**
- Code references: `train.py` uses `FaceEmbedVGG2` and defaults `--dataset_path /VggFace2-crop/`, `--vgg True`; `preprocess_vgg.py` crops VGGFace2; no CelebA flag in code, so CelebA-HQ use is documented by authors' article rather than reproducible code default. **[V]/[DT]**
- Optional WFLW/`WFLW_4HG.pth` downloaded for eye detector loss by `download_models.sh`; `train.py` default `eye_detector_loss=False`, `weight_eyes=0`. Whether the published `G_unet_*` checkpoints used it is not documented. **[V]/[PT]**
- Optional `10_net_G.pth` super-res model; training dataset not documented in repo. **[NV]**
- Identity encoder `arcface/backbone.pth` release body “InsightFace arcface model”; no dataset stated; InsightFace policy non-commercial. **[DT]**

### E.2 VGGFace2 terms (archived official pages; current page has no licence statement)

- **Current official page (2026-12-15):** says dataset images downloaded from Google Image Search; “The download links for the VGGFace2 dataset are no longer available from this website.” No licence terms displayed on current page. **[DT]**
- **UK Web Archive / Wayback snapshot 2020 (2019/2020 page):** “The VGGFace2 dataset is available to download for commercial/research purposes under a Creative Commons Attribution-ShareAlike 4.0 International License. The copyright remains with the original owners of the image. A complete version of the license can be found [here].” **[DT]** (URL: `web.archive.org/web/2020…/https://www.robots.ox.ac.uk/~vgg/data/vgg_face2/`)
- **Archived `files/licence_vggface2.txt` (2019-10-17 snapshot):** instead says “The dataset is covered under a Creative Commons Attribution 4.0 International license” and “Downloading this dataset implies agreement to follow the same conditions for any modification and/or re-distribution of the dataset in any form.” It asks citation of Cao et al. 2018. **[DT]**
- **Finding:** Official dataset terms are inconsistent across snapshots (CC BY-SA 4.0 vs CC BY 4.0) and current page lacks terms. Either version permits commercial use with attribution (BY-SA adds share-alike). Whether model weights trained on it are adaptations requiring ShareAlike/attribution is legally unresolved; dataset images originate from third-party web sources with original copyright remaining. Counsel must review; record citations/attribution. **[DT]/[PT]**

### E.3 CelebA / CelebA-HQ terms

- Official CUHK CelebA page (`https://mmlab.ie.cuhk.edu.hk/projects/CelebA.html`, fetched 2026-12-15): “The CelebA dataset is available for **non-commercial research purposes only**. All images … obtained from the Internet which are not property of MMLAB … You agree not to reproduce, duplicate, copy, sell, trade, resell or exploit for any commercial purposes, any portion of the images and **any portion of derived data**. You agree not to further copy, publish or distribute any portion of the CelebA dataset.” **[DT]**
- CelebA-HQ is a high-quality derivative subset of CelebA (authors' Habr article says GHOST training used CelebA-HQ). Its use inherits CelebA's non-commercial restrictions unless a separate licence exists; no separate CelebA-HQ licence grant was found. **[DT]/[I]/[PT]**
- **Impact:** GHOST authors' statement that the model is Apache-2.0/commercial cannot by itself waive CelebA rightsholders' terms if model weights/derived outputs fall under “derived data”. This is a material unresolved legal risk for both commercial and app redistribution. Written clarification from GHOST authors/rights counsel is required. **[PT]/[NV]**

### E.4 WFLW and other components

- WFLW dataset licence and `WFLW_4HG.pth` terms were not verified in this session. Optional eye-loss detector and super-res weights should be omitted from any APK unless separately cleared. **[NV]/[PT]**
- Antelope/ArcFace weights: InsightFace README model policy non-commercial research only; no separate permission in GHOST repo. **[DT]**

### E.5 WIDER FACE / YuNet data provenance

- OpenCV Zoo YuNet README: model source is `ShiqiYu/libfacedetection.train` commit `a61a428929148171b488f024b5d6774f93cdbc13`; trained on WIDER FACE per repo README; source model card reports AP easy 0.8844 / medium 0.8656 / hard 0.7503 (2023mar) and variants `2026may` dynamic. **[DT]**
- Official WIDER FACE page (`http://shuoyang1213.me/WIDERFACE/`, fetched 2026-12-15): License “Creative Common License (cc by-nc-nd)” (non-commercial, no derivatives). **[DT]**
- Source training README at commit `a61a428…`: “NOTE: We relabled the WIDER Face train set using RetinaFace (deepinsight/insightface).” Current 2026 train repo (`BSD-3-Clause`, YuNet_n new training code) uses `labelv2` “annotations come from SCRFD” (also InsightFace). **[DT]**
- OpenCV Zoo model directory separately grants MIT for all files in that directory; the model is distributed by OpenCV under MIT. The relationship between dataset CC BY-NC-ND terms and trained model weights is not statutorily settled; obtain counsel acceptance or choose a detector trained on fully permissive data if required. **[DT]/[PT]**

---

## F. Model alternatives audit (explicit permissions only; no blind inclusion)

**Evidence labels:** all licence/dataset findings from fetched primary repository/model-card files on 2026-12-15. Sizes are documented release/LFS sizes unless stated; no large weights were downloaded. "Android demonstrated" means a public Android ONNX/TFLite app with verified measurements was found; none was benchmarked here.

| Candidate / org | Code licence | Weight licence evidence | Dataset provenance / restrictions | APK redistribution & commercial | Format / real size | Android compatibility | Quality / maintenance notes | Verdict |
|---|---|---|---|---|---|---|---|---|
| **GHOST / ai-forever** (`ghost_1_256.onnx` / `G_unet_1block.pth`) | Apache-2.0 root; NVIDIA CC BY-NC-SA 4.0 files unresolved **[DT]/[PT]** | Maintainer issue #88: model Apache-2.0, commercial permitted **[DT]** | VGGFace2 CC BY/BY-SA archived; CelebA-HQ non-commercial derived data; ArcFace/detector InsightFace non-commercial; optional WFLW **[DT]/[PT]** | Generator statement supports commercial Apache-2.0; **bundle still NO VERIFICADO** due datasets/third-party components **[NV/PT]** | PyTorch `.pth` 513,995,014 / FaceFusion ONNX 514,902,950; 256 crop + 512 embedding; FaceFusion runtime template arcface_112_v1, mean/std 0.5 | No Android benchmark found; ONNX ops not inspected (weight not downloaded); 515 MB fp32 heavy **[PT]** | High-fidelity one-shot IEEE Access 2022; repo last push 2025-02-25; no ongoing Android support | **Only technical candidate; gated legal** |
| **SimSwap / neuralchen** | CC BY-NC 4.0 (LICENSE file) **[DT]** | README: “academic and non-commercial use only”; Google Drive/release checkpoints not separately licensed **[DT]** | VGGFace2/VGGFace2-HQ “research purpose”; InsightFace/face-parsing dependencies **[DT]** | **Reject** — non-commercial only **[DT]** | PyTorch/ONNX 256 (FaceFusion `simswap_256.onnx` 220,368,724) / 512 beta; 256 crop + embedding | FaceFusion ONNX exists; conversion/Android not demonstrated; needs `crossface_simswap`/embedder | Older GAN, paper 2020; repo maintained but licence blocks app distribution | **Rejected (licence)** |
| **FaceDancer / felixrosberg** | CC BY-NC-SA 4.0 **[DT]** | HF card gated terms: no commercial use of weights or produced images; contact info/approval required **[DT]** | ArcFace HF model MIT; RetinaFace; no clear training-data statement | **Reject** — non-commercial + produced images restricted **[DT]** | TensorFlow `.h5` configs; needs separate ArcFace/RetinaFace | No ONNX official; TF→ONNX heavy; no Android evidence | WACV 2023; HF gated; last updates 2023 | **Rejected (licence)** |
| **E4S / e4s2022** | MIT root **[DT]** | Checkpoint Google Drive link, no explicit weight licence; dependencies GPEN/FaceVid2Vid/face-parser/RetinaFace/StyleGAN2 have separate/unclear terms **[DT]/[PT]** | FFHQ (likely non-commercial dataset) + others not fully documented **[PT]** | **No** until weights/dependencies cleared **[NV]** | PyTorch StyleGAN/RGI + parser/vid2vid/GPEN multi-stage; no ONNX; heavy | Not feasible on-device within scope **[I]** | CVPR 2023; complexity high | **Rejected (weight/dependency licence, size)** |
| **REFace / Sanoojan** | MIT root **[DT]** | README notes derivatives of Paint-By-Example under CreativeML OpenRAIL-M and model trained on CelebAMask-HQ; commercial use strictly prohibited **[DT]** | CelebAMask-HQ non-commercial; FFHQ/CelebA evaluation; stable diffusion v1-4 init with RAIL terms **[DT]** | **Reject** — explicit non-commercial **[DT]** | Diffusion/Stable Diffusion-based `.ckpt`; HF `last.ckpt`; not mobile ONNX | No Android/mobile evidence; diffusion multi-step far too heavy for phone CPU **[I]** | WACV 2025; diffusion quality but not mobile | **Rejected (licence + size)** |
| **AlphaFace / andrewyu90** | MIT root **[DT]** | Weights Google Drive link only; no licence file for checkpoints/ArcFace weights; FaceFusion metadata labels `alphaface_256` **Non-Commercial** **[DT]/[NV]** | Not documented (training data/ArcFace not audited) **[NV]** | **No** — weight permission not demonstrated; third-party labels non-commercial **[NV]** | PyTorch training code; demo weights external; FaceFusion ONNX 555,624,110 (3.9.0); real-time claim GPU | No Android demo/benchmark found; not converted by primary authors | 2026 arXiv paper; promising real-time claim but licensing/Android unverified | **Rejected (weight licence)** |
| **MobileFSGAN / HoiM** | MIT root **[DT]** | Only committed weight `params/RGB_model_mobilefacenet.pth` 4,936,677 bytes is “borrowed from InsightFace_PyTorch” identity helper; **no face-swap generator weights released** **[V via tree/readme]** | Dataset code is placeholder; training data user-provided; identity helper InsightFace-derived terms unclear | **No usable swap weights** | Generator architecture code only; paper claims 10.2+4.9 MB PyTorch/15 MB CoreML; no trained G | No Android APK/weights; no demonstrated inference | ICME 2022, last push 2022; incomplete repo | **Rejected (no weights)** |
| **MobileFaceSwap / Seanseattle** | Apache-2.0 repo metadata **[DT]** | README “Code will be released soon”; no code/weights found in tree/branches inspected **[V]** | N/A | No artifact | No released model | None | AAAI 2022; inactive/stub | **Rejected (no weights/code)** |
| **StyleSwap / Seanseattle** | Apache-2.0 metadata **[DT]** | README “Code will be released soon”; repo only skeleton files (23 entries) **[V]** | ECCV 2022 paper; no weights | No artifact | No released weights | None | No runnable release | **Rejected (no weights)** |
| **SimSwapPlus / neuralchen** | Apache-2.0 metadata **[DT]** | README says supplementary material, training/testing code will be released later; inspect tree 43 files no weights/code **[V]** | VGGFace2-HQ section research-oriented **[DT]** | No artifact | No weights | None | TPAMI extension; not usable | **Rejected (no weights)** |
| **FaceFusion model set** | `LICENSE.md` header “OpenRAIL-AS” (terms not fully fetched) **[DT]** | Per-model metadata: `inswapper_128`/`fp16` Non-Commercial; `simswap_*` Non-Commercial; `blendswap_256` Non-Commercial; `hififace_unofficial_256` Unknown; `hyperswap_*` ResearchRAIL; `uniface_256` Unknown; `alphaface_256` Non-Commercial; `ghost_1/2/3_256` Apache-2.0; detectors `retinaface`/`scrfd` Non-Commercial, `yoloface_8n` GPL-3.0, `yunet` MIT; landmarkers `2dfan4`/`hrffa` MIT, `peppa_wutz` Apache-2.0, `fan_68_5` OpenRAIL-M **[DT]** | Each model's own upstream dataset/terms; FaceFusion metadata is not a licence grant by upstream authors | Only `ghost_*_256` (with GHOST caveats above) and `yunet`/MIT landmarkers have useful permissive labels; `crossface_ghost.onnx` 22,083,800 is FaceFusion conversion component, terms/licence not explicit | ONNX assets; ghost 514.9 MB, simswap 220.4 MB, uniface 407 MB, inswapper 555 MB/fp16 277.7 MB, yunet 232 KB | ONNX runtime compatible in format; no Android benchmark from project | Repository current 2026 but third-party model labels must be verified | **Evidence source only; only GHOST/YuNet conditional** |
| **UniFace (`uniface_256`)** | N/A (upstream xc-csc101) **[DT]** | FaceFusion metadata licence **Unknown**; 406,964,143 bytes; takes source face image (no embedding network) **[DT]** | Unknown | **No** | ONNX 256; template ffhq_512 | Technically ONNX; licence unknown | No licence proof | **Rejected (unknown licence)** |
| **Hyperswap (`hyperswap_1a/b/c_256`)** | N/A | FaceFusion metadata **ResearchRAIL**; fp16 ONNX; template arcface_128 **[DT]** | Research restrictions | **Reject** | ONNX 256, fp16 | ONNX format | 2025 model; research licence | **Rejected (research licence)** |
| **HiFiFace / BlendSwap** | N/A | FaceFusion metadata **Unknown** / **Non-Commercial**; crossface converter files **[DT]** | Unknown/research | **Reject** | ONNX 256 | ONNX | — | **Rejected** |
| **InsightFace `inswapper_128` / `buffalo_l`** | MIT code only **[DT]** | Non-commercial research only; licensing contacts; no redistribution grant **[DT]** | Non-commercial policy; exact data not audited | **Blocked — NO** | 554,253,681 ONNX; 191 MB detector/recognizer used | Technical ONNX; no Android run; legal blocker | Original pipeline | **Rejected (licence)** |
| **Hugging Face reuploads of `inswapper_128`** (`Jonny001/Face-swapper-128`, `shizuka2000/faceswap`, `yusiff/FaceSwap_V1_Model`, `foduucom/Headshot_Generator-FaceSwap`, etc.) | Uploader repo tags claim `apache-2.0`/`mit` **[DT]** | Files include `inswapper_128.onnx` and/or `arcface_w600k_r50`, `retinaface_10g`, `hyperswap` etc.; uploader cannot relicense upstream weights; upstream InsightFace licence non-commercial **[V API file lists + DT InsightFace]** | Same upstream non-commercial restrictions | **Reject — invalid/reupload licence claims** | `inswapper_128.onnx` copies ~555 MB | Same as upstream | Reuploads are provenance red flags; never rely on their licence tag | **Rejected (unauthorised reupload)** |
| **ModernoTech/FaceSwap-Models (HF)** | Model card claims `apache-2.0` **[DT]** | `core/moderno-faceswap-core-v1.1-fp16.onnx` 277,680,638 bytes, inputs `[1,512],[1,3,128,128]`; recognizer/detector/landmarks/attributes sizes match InsightFace `buffalo_l`/w600k/retinaface/2d106/1k3d68/genderage; likely repackaged/renamed InsightFace models. Uploader licence tag conflicts with upstream non-commercial policy **[DT]/[I]** | Likely InsightFace models; no upstream permission shown **[PT]** | **Reject until provenance and upstream permission verified** | ~277.7 MB fp16 ONNX | ONNX; no Android evidence | Marketing claims not verified; no upstream licence proof | **Rejected/unverified** |
| **DeepFuze / SamKhoze** | Apache-2.0 repo **[DT]** | Models downloaded externally from Google Drive folder; per-model licences not listed; README says read applicable code/model licences **[DT]/[NV]** | Unknown; likely uses third-party models (RetinaFace etc.) | **No** — no demonstrated model licence | ComfyUI custom node, desktop Python, not mobile package | No Android/mobile support | Not a standalone model licence | **Rejected (no model licence/mobile)** |
| **DreamID-V / ByteDance** | Apache-2.0 repo metadata **[DT]** | HF `XuGuo699/DreamID-V` tags license apache-2.0 (model card); depends on Wan-AI Wan2.1-T2V-1.3B (own licence needed) + DWPose/YOLOX ONNX **[DT]** | Diffusion video model; dataset/IDBench unclear; base Wan model licence needs review **[PT]** | Not a lightweight Android model; model card/Licence apache-2.0 but huge dependencies | Diffusion transformer, Wan 1.3B + VAE/text encoder; GPU/multi-step, not ONNX mobile | **Not feasible on-device ARM64 CPU** (size/compute) **[I]** | ECCV 2026 oral video face swap; server/GPU | **Rejected for mobile scope** |
| **Traditional geometric face swaps** (`MarekKowalski/FaceSwap`, `hrastnik/FaceSwap`, dlib/OpenCV Android samples) | MIT/Apache code **[DT]** | Usually no neural pretrained swap weights; dlib landmark model (`shape_predictor_68_face_landmarks.dat`) licence/model provenance needs separate check; not equivalent identity swap **[I]/[PT]** | dlib iBUG/WFLW-type annotations may have non-commercial terms; must audit before use **[PT]** | Code permissive; model/dataset check needed | Small; OpenCV/dlib C++ | Demonstrable on Android in principle, but not neural deepfake quality | Does not preserve original inswapper effect fidelity; warping/occlusion poor | **Non-equivalent fallback only** |
| **SFace / OpenCV Zoo** | SFace repo/source not fully fetched; OpenCV dir Apache-2.0 **[DT]** | Model dir LICENSE Apache-2.0, README says all files directory Apache-2.0 **[DT]** | Training dataset not documented in README **[NV/PT]** | Permitted by model file licence with Apache notices; data provenance pending | `face_recognition_sface_2021dec.onnx` 38,696,353; int8bq 10,667,852; 112×112 face → 128-d embedding | ONNX; not benchmarked on Android; embedding space differs from GHOST/inswapper ArcFace 512-d | Useful only for new identity selection/verification, not drop-in GHOST embedder | **Permissive detector/embedder candidate; not swap model** |

**Conclusion F:** Only **GHOST 1-block** remains as a technically plausible neural swap model with a public Apache-2.0/commercial maintainer statement, but its bundle is not legally cleared due unresolved third-party/data/code issues. **No alternative with demonstrated clean model+weight+dataset redistribution for a mobile Android face-swap app was found.** Most popular models are non-commercial, unlicensed, weight-unreleased, or repackaged restricted weights.

---

## G. Technical/legal comparison and definitive candidate selection

Assessment is qualitative **[I]**; columns state explicit legal/technical criteria; no measured performance is claimed.

| Option | Legal redistribution today | Local/offline viability | Size | Mobile performance expectation | Complexity | Decision |
|---|---|---|---|---|---|---|
| Port current `inswapper_128` + `buffalo_l` | **Blocked** (InsightFace non-commercial/no grant) **[DT]** | Technically possible via ORT if permission | ~745 MB raw models + ORT/app | Unmeasured; 554 MB fp32 likely heavy | High | **NO-GO** |
| GHOST `ghost_1_256.onnx` + YuNet + precomputed embeddings + ORT | **Unverified** (generator maintainer Apache-2.0 statement; CelebA-HQ/NVIDIA/ArcFace/FaceFusion caveats) **[DT]/[PT]** | Yes, ONNX files local; no runtime download; must verify telemetry-free ORT, memory | ~515 MB model + ~29–36 MB ORT ARM64 raw + app | Unmeasured; 256×256 1-block model 515 MB; likely slower/heavier than inswapper 128; risk on 2–3 GB devices **[I]/[PT]** | High | **Only conditional technical candidate — but NO-GO until legal clearance** |
| SimSwap/FaceDancer/REFace etc. | **Restricted/non-commercial/unlicensed** **[DT]** | Varies; some non-ONNX/heavy | 220 MB+ / diffusion huge | Unverified/poor for diffusion | High | **Rejected** |
| MobileFSGAN/MobileFaceSwap/StyleSwap | **No usable weights** **[V]** | No artifact | N/A | N/A | — | **Rejected** |
| Traditional geometric swap | Code often MIT; model/dataset applicability unclear | Could run locally, lightweight | Small | Fast but not neural identity quality | Medium | **Not equivalent to 13 original effects; reject as primary** |
| HF reuploads/ModernoTech claiming Apache/MIT | **Invalid/unverified** (reuploaded InsightFace weights) **[DT]/[V]** | ONNX | ~278–555 MB | Unverified | Medium | **Rejected** |

**Definitive technical model selection (provisional, not approved for distribution):**
- **Detector/5-keypoints:** OpenCV Zoo **YuNet** (`face_detection_yunet_2023mar.onnx` 232,589 bytes or `2026may.onnx` 229,738 bytes), ONNX opset 11, 53,121 params, CPU-friendly; model file MIT; dataset provenance legal risk pending. **[V]/[DT]/[PT]**
- **Swap:** **GHOST `ghost_1_256.onnx`** (or converted from `G_unet_1block.pth`), Apache-2.0 maintainer statement, **only after written legal clearance of dataset/NVIDIA/ArcFace/FaceFusion dependencies**. No other model qualifies today.
- **Runtime:** prefer **ONNX Runtime Android 1.28.0** (last checked pre-telemetry release, 45,634,470-byte AAR, no extra permissions/provider/telemetry classes) if Phase 5 validates its API/operator behaviour; alternatively 1.32.0 only with manifest removal of provider/permissions + telemetry disable + network/no-permission verification. Both MIT/third-party notices. **[V]/[PT]**
- **13 effects:** no swap model can be finally approved while portraits are uncleared; see §I–J. All 13 IDs remain config, but original portraits cannot be bundled as-is.

---

## H. YuNet audit

| Audit item | Finding | Label |
|---|---|---|
| Model files / exact size | OpenCV Zoo `models/face_detection_yunet/` (`opencv_zoo` main, fetched 2026-12-15): LFS pointers resolve to `face_detection_yunet_2023mar.onnx` 232,589 bytes, sha256 `8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4`; `face_detection_yunet_2026may.onnx` 229,738 bytes, sha256 `ebafce4e3c118d6554634be5c27ab333b4c047a9a8c3faf1d7cf93101c22f0f0`; int8 block-quantised 122,489 bytes (LFS pointer). FaceFusion asset variant `yunet_2023_mar.onnx` 232,475 bytes (documented). | **[V]/[DT]** |
| ONNX graph inspected (small files downloaded to temp, not repo) | Both 2023mar and 2026may: IR 6, opset 11, producer `pytorch 1.7`, 106 nodes, 53,121 parameters. Operators: 53×Conv, 15×Relu, 4×MaxPool, 2×Resize, 2×Add, 12×Transpose, 12×Reshape, 6×Sigmoid. 2023mar input `input [1,3,640,640]`; 2026may input `input [1,3,'height','width']`. 12 outputs: `cls_8/16/32` `[1,anchors,1]`, `obj_*`, `bbox_*` `[...,4]`, `kps_*` `[...,10]` (5 keypoints × 2). | **[V]** |
| Code licence | `ShiqiYu/libfacedetection.train` source commit `a61a428…` LICENSE = MIT (Copyright 2017/2019/2020); current 2026 repo LICENSE = BSD-3-Clause; OpenCV Zoo model directory `LICENSE` = MIT, README “All files in this directory are licensed under MIT License.” | **[DT]/[V]** |
| Weight/model licence | OpenCV Zoo model directory explicitly grants MIT to all files in directory (including ONNX models). Upstream maintained under MIT/BSD code; no separate weights restriction found. | **[DT]** |
| Dataset provenance | WIDER FACE (`http://shuoyang1213.me/WIDERFACE/`) official page license: “Creative Common License (cc by-nc-nd)”; source training README: trained on WIDER FACE and train set relabelled using **InsightFace RetinaFace** (non-commercial model policy); newer 2026 labels via SCRFD (InsightFace). Dataset/model-derivative legality unresolved; legal review required. | **[DT]/[PT]** |
| APK redistribution / commercial | Model file MIT allows redistribution/commercial with copyright notice; dataset derivative conflict requires counsel sign-off. No human/likeness data in weights, but dataset images originate from third-party sources (WIDER FACE). | **[DT]/[PT]** |
| Format / size / quality | ~232 KB ONNX, fixed 640×640 or dynamic H/W; documented WIDER Face AP easy 0.8844 / medium 0.8656 / hard 0.7503 (2023mar table). Detects faces roughly 10×10–300×300 px per card; 5 landmarks output. Not verified on Android ORT yet. | **[DT]/[PT]** |
| Maintenance | `opencv/opencv_zoo` active (pushed 2026-10-20), model source repo active (pushed 2026-07-10), current training repo supports YuNet_n/YuNet_s variants and dynamic ONNX. Model source commit 2023mar must be pinned by SHA. | **[DT]/[V]** |
| Android compatibility | ONNX opset 11 standard ops (Conv/Relu/MaxPool/Resize/Add/Transpose/Reshape/Sigmoid) theoretically all CPU EP supported; ORT 1.32/1.28 minSdk24; no telemetry for model. Actual load/latency pending Phase 5. | **[DT]/[PT]** |
| YuNet conclusion | **Best-licensed operable component; conditional use subject to dataset-provenance legal acceptance and actual Android test.** | **[DT]/[PT]** |

---

## I. 27-portrait audit for the 13 effects

**Method:** all 27 JPEGs in the web repository inspected for dimensions, bytes, git add commit/date, JPEG EXIF/XMP metadata, embedded URL strings, and visible content as a contact sheet. **[V]**
**Visual finding:** all 27 images are photographs of real people (not illustrated characters); subject identities are only labelled by effect names/commit messages and were not independently authenticated. EXIF/XMP metadata remains embedded in some source files (camera, software, GPSInfo on some, artist/copyright on `kirk_0` only). No file has a source URL, photographer licence, model release, or attribution text recorded in the repository. **[V]**

### I.1 Per-image table (27 images / 13 effects)

| Effect / dir | File (bytes, W×H) | Added commit/date | EXIF / provenance evidence | Redistribution status |
|---|---|---|---|---|
| `kirk` / `kirks/` | `kirk_0.jpg` (3,951,927; 2454×3274) | `a27d475` 2026-10-26 | EXIF Artist/Copyright **Gage Skidmore**; Canon EOS 5D Mark IV; Photoshop; GPSInfo present; no source URL/licence in repo | **NO VERIFICADO** — attribution/photographer licence not recorded; needs exact source/CC terms + personality rights |
| | `kirk_1.jpg` (15,709; 474×355) | `a27d475` 2026-10-26 | Minimal EXIF offset only; no author/source | **NO VERIFICADO** |
| | `kirk_2.jpg` (33,741; 474×553) | `a27d475` 2026-10-26 | Minimal EXIF offset only; no author/source | **NO VERIFICADO** |
| `beast` / `beasts/` | `beast_0.jpg` (651,498; 2136×2847) | `ed8236c` 2026-10-27 | No EXIF; README only says `beasts/*.jpg` from Wikimedia Commons (CC BY-SA) require attribution; no file page/author/version | **NO VERIFICADO** (insufficient attribution/source record; verify each file) |
| | `beast_1.jpg` (122,287; 838×1017) | `ed8236c` 2026-10-27 | Same README assertion only | **NO VERIFICADO** |
| | `beast_2.jpg` (55,347; 534×712) | `ed8236c` 2026-10-27 | Same README assertion only | **NO VERIFICADO** |
| `tamames` / `tamames/` | `tamames_0.jpg` (71,291; 700×875) | `1f878b3` 2026-11-03 | No author/source/licence metadata | **NO VERIFICADO** |
| `speed` / `speed/` | `speed_0.jpg` (217,783; 800×1200) | `544a514` 2026-11-03 | No author/source metadata | **NO VERIFICADO** |
| | `speed_1.jpg` (213,601; 800×1200) | `544a514` 2026-11-03 | No metadata | **NO VERIFICADO** |
| | `speed_2.jpg` (192,271; 800×1200) | `544a514` 2026-11-03 | No metadata | **NO VERIFICADO** |
| `willyrex` / `willyrex/` | `willyrex_0.jpg` (507,523; 1080×1350) | `a3edcf7` 2026-11-05 | No metadata | **NO VERIFICADO** |
| | `willyrex_1.jpg` (211,865; 990×557) | `b0eba76` 2026-12-15 | XMP CreatorTool/creator `Picasa`, Photoshop 2017, dates 2019; no copyright/source URL | **NO VERIFICADO** |
| | `willyrex_2.jpg` (123,619; 640×640) | `b0eba76` 2026-12-15 | Software Google; minimal EXIF; no author/source | **NO VERIFICADO** |
| | `willyrex_3.jpg` (66,379; 1200×675) | `b0eba76` 2026-12-15 | No metadata | **NO VERIFICADO** |
| | `willyrex_4.jpg` (232,401; 1920×1080) | `b0eba76` 2026-12-15 | No metadata | **NO VERIFICADO** |
| `netanyahu` / `netanyahu/` | `netanyahu_0.jpg` (187,043; 883×1200) | `8ded412` 2026-11-05 | No metadata | **NO VERIFICADO** |
| | `netanyahu_1.jpg` (179,114; 900×1200) | `8ded412` 2026-11-05 | No metadata | **NO VERIFICADO** |
| | `netanyahu_2.jpg` (175,335; 824×1200) | `8ded412` 2026-11-05 | No metadata | **NO VERIFICADO** |
| `vegeta777` | `vegeta777_0.jpg` (166,023; 960×1200) | `cc5aad8` 2026-11-05 | No metadata | **NO VERIFICADO** |
| `vinicius` / `vinicius/` | `vinicius_0.jpg` (170,195; 800×1200) | `cc5aad8` 2026-11-05 | No metadata | **NO VERIFICADO** |
| | `vinicius_1.jpg` (184,432; 835×1200) | `cc5aad8` 2026-11-05 | No metadata | **NO VERIFICADO** |
| | `vinicius_2.jpg` (265,058; 800×1200) | `cc5aad8` 2026-11-05 | No metadata | **NO VERIFICADO** |
| `yamal` | `yamal_0.jpg` (128,600; 558×783) | `4958789` 2026-11-17 | Canon EOS R6m2, 2025 date, empty Copyright/Artist; XMP Rating only; no source URL | **NO VERIFICADO** |
| `rosalia` | `rosalia_0.jpg` (575,558; 1280×2117) | `4958789` 2026-11-17 | No metadata | **NO VERIFICADO** |
| `elonmusk` | `elonmusk_0.jpg` (123,139; 377×503) | `4958789` 2026-11-17 | Canon EOS 5D Mark III, Photoshop 2018, XMP lens/serial metadata, no author/copyright | **NO VERIFICADO** |
| `rubius` | `rubius_0.jpg` (17,617; 380×507) | `4958789` 2026-11-17 | No metadata | **NO VERIFICADO** |
| `listo` | `listo_0.jpg` (37,938; 540×360) | `d06d0cc` 2026-11-19 | Minimal EXIF; commit message “Use the provided listo.png portrait” — no source/licence | **NO VERIFICADO** |
| **Total** | **27 files; 8,877,294 bytes** | | No source/licence manifest anywhere in repo | **All NO VERIFICADO** |

### I.2 Thumbnails and commit history notes

- 13 `public/effects/*.jpg` (180×225, total 125,360 bytes) were added in `55d2277` (8 effects), `4958789` (4), `d06d0cc` (1), and `b0eba76` (replaced `willyrex.jpg`). They are portrait-derived images with no separate provenance/licence. Current Android app uses original procedural `FaceMark` artwork instead of these JPEGs, which reduces that particular asset risk but does not supply source portraits for the effects. **[V]**
- Only README note is: “The `beasts/*.jpg` images are from Wikimedia Commons (CC BY-SA) and require attribution if redistributed.” No Wikimedia file names/URLs/authors/licence versions are recorded; CC BY-SA does not grant personality/likeness rights, and source recipes vary (BY-SA 2.0/3.0/4.0 have different requirements). **[V]/[DT]**
- `kirks/kirk_0.jpg` EXIF matching a known Wikimedia photographer's name does not establish which image/page/licence; do not assume. **[I]/[NV]**

---

## J. Legal alternatives for the 13 effects (preserving effect identities without copying protected images)

The effects are **identity labels** (`kirk`, `beast`, …). A face swap needs a source face identity; the mechanical pipeline is identical for all 13. The 13 effects can be retained only if a lawful source face/embedding for each named person is obtained, or the named effects are changed/renamed (which would not preserve the original effects).

### J.1 Options applicable per effect

| Option | What it requires | Preserves 13 original effects? | Feasibility / notes |
|---|---|---|---|
| **1. Licence existing photos** | Written release from photographer/copyright owner **and** review/clearance of personality/publicity rights of the real person for distribution/use in a face-swap app; record source URL, author, licence, attribution text, pay any fee | Yes | Usually requires contacting photographers/agencies/publicists per person; CC BY/BY-SA photos require exact file page/author/version + attribution/share-alike compliance, but CC is copyright-only and does not grant likeness/publicity rights. Many public figures have commercial endorsement restrictions. |
| **2. Commission new source photos** | Hire photographer + written model release/consent from the public figure/likeness holder permitting commercial app distribution and face-swap use | Yes (technically same person) | Highest cost/lead time; public figures/representatives may refuse; still requires releases. Not appropriate to use lookalikes without clearly disclosing/reviewing publicity rights. |
| **3. Verify claimed Wikimedia Commons files** | Identify exact `beasts` files (and any future Wikimedia files) via reverse-search/original uploader, download source page metadata, confirm licence (commercial-compatible, e.g. CC BY/BY-SA, not NC/ND), record attribution and comply with ShareAlike for adaptations; separately clear personality rights | Possibly for `beast` only | Only a documented README claim exists today; **none of the 3 files are verified.** Replacing files with verified Commons images would be a new audit. |
| **4. Replace with synthetic/generated original faces** | Create or commission synthetic identities owned by project (no real person likeness); rename effects or provide new effect labels | **No** — names/identities change; not original effects | Only honest option if no rights for real figures; avoids portrait copyright/likeness risk; must not prompt image model to imitate the protected real person. |
| **5. User-supplied consenting source face / custom effect** | Let users select their own photo or a friend's photo with in-app consent affirmation, computing embeddings locally; keep fixed 13 effect slots only for cleared identities | **No** for uncleared original identities; preserves app mechanism | Good privacy-friendly fallback; user photos stay on-device; requires consent UX/privacy policy; does not meet "13 original effects retained" unless owner re-scopes. |
| **6. Drop uncleared effects** | Launch with only cleared effects (or synthetic placeholders) | **No** unless all 13 cleared | Only if owner prioritises legal release over retaining all 13 names. |

### J.2 Per-effect status and required action

| Effect | Existing asset status | Recommended legal path to retain this named effect | Interim status |
|---|---|---|---|
| `kirk` | 3 files; `kirk_0` EXIF Gage Skidmore; `kirk_1/2` unsourced | Verify exact source/licence of all three with photographer/Commons; obtain licence/attribution; clear subject likeness rights; else commission/remove | **Blocked** |
| `beast` | 3 files; README CC BY-SA claim only, no source pages/authors | Identify exact three Wikimedia files, verify reachable licence and attribution; review personality rights; obtain releases/press photos if needed | **Blocked/pending verification** |
| `tamames` | 1 file, no provenance | License/commission with releases; or replace (not same effect) | **Blocked** |
| `speed` | 3 files, no provenance | License/commission with releases | **Blocked** |
| `willyrex` | 5 files; one XMP Picasa, no licence | License/commission with releases; verify replaced photo provenance | **Blocked** |
| `netanyahu` | 3 files, no provenance | Official/public-domain government photo? Must verify specific source and personality/publicity rules + licence; otherwise license/remove | **Blocked** |
| `vegeta777` | 1 file, no provenance | License/commission with releases | **Blocked** |
| `vinicius` | 3 files, no provenance | License/commission with releases | **Blocked** |
| `yamal` | 1 file, Canon EXIF no author | License/commission with releases | **Blocked** |
| `rosalia` | 1 file, no metadata | License/commission with releases | **Blocked** |
| `elonmusk` | 1 file, Canon EXIF no author | License/commission with releases | **Blocked** |
| `rubius` | 1 file, no metadata | License/commission with releases | **Blocked** |
| `listo` | 1 file; commit says provided `listo.png`; no licence | Obtain written provenance/licence from provider/subject or remove | **Blocked** |

**Conclusion:** There are no legally cleared portraits today. Retaining all 13 original named effects requires an asset-by-asset rights clearance (option 1/2/3). If that cannot be done, the requirement “13 original effects retained” conflicts with legal distribution and must be re-scoped (options 4/5/6). **Do not bundle any of the 27 current JPEGs or 13 thumbnails in an APK on the basis of the web repo's MIT code licence.** **[V]/[DT]**

---

## K. ONNX Runtime Android compatibility (current status)

### K.1 Stable versions, artifacts and real ABI sizes (Maven Central, fetched 2026-12-15)

| Version | Release date (Maven listing) | AAR size | arm64-v8a `libonnxruntime.so` compressed / uncompressed | arm64 JNI `.so` compressed / uncompressed | AAR `minSdk` | AAR manifest permissions/provider | Telemetry classes/lib |
|---|---:|---:|---|---|---:|---|---|
| **1.32.0** (latest release) | 2026-11-13 | 59,335,382 bytes | 13,739,663 / 36,307,784 | 35,850 / 122,192 | 24 | `INTERNET`, `ACCESS_NETWORK_STATE`, `TelemetryInitializer` ContentProvider | **Yes** (1DS telemetry, default on; endpoint `mobile.events.data.microsoft.com/OneCollector/1.0`) |
| **1.31.1** | — | 55,138,794 | — | — | 24 | same permissions + provider | Yes |
| **1.30.0** | — | 53,040,218 | — | — | 24 | same | Yes |
| **1.29.0** | 2026-08-12 | 51,897,836 | 12,122,455 / 32,120,992 | — | 24 | same | Yes |
| **1.28.0** | 2026-07-27 | 45,634,470 | 10,573,089 / 28,637,280 | — | 24 | **none** (no permissions/provider) | **None found** (no telemetry classes; no 1DS/telemetry strings found in arm64 lib) |
| **1.27.0** | 2026-06-29 | 44,532,227 | — | — | 24 | none | None found in manifest/classes check |
| **1.20.0** | 2024-10-31 | 27,867,924 | 6,283,488 / 17,571,160 | — | 21 | none | None found |
| **1.18.0** | — | 24,415,212 | — | — | 21 | none | None found |

- **ABIs in 1.32.0 AAR:** `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`. 1.32 sizes for all: arm64 13,739,663/36,307,784 (+35,850/122,192 JNI); armeabi-v7a 12,461,538/25,791,836 (+32,013/89,588); x86 16,133,006/43,328,156 (+31,837/102,684); x86_64 16,496,788/44,970,184 (+33,628/109,432). **[V]**
- **API 26+ / ARM64:** `minSdk 24` ≤ app minSdk 26; ORT docs say tested Android API 28, may work API 21+; 1.32 and 1.28 both satisfy API 26 installability on paper. ARM64 release filter strongly recommended; 32-bit `armeabi-v7a` excluded due memory risk. **[V]/[DT]/[PT]**

### K.2 Telemetry finding (critical for project privacy requirements)

Verified from downloaded official AAR/JAR/sources/lib:
- AAR manifest (1.29.0–1.32.0) declares:
  ```xml
  <uses-sdk android:minSdkVersion="24" />
  <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
  <uses-permission android:name="android.permission.INTERNET" />
  <application>
    <provider android:name="ai.onnxruntime.TelemetryInitializer"
      android:authorities="${applicationId}.onnxruntime_telemetry_initializer"
      android:exported="false" android:initOrder="100" />
  </application>
  ```
  **[V]**
- `TelemetryInitializer.onCreate()` loads `onnxruntime` native library and constructs `HttpClient(applicationContext)`; `HttpClient` collects application id/version, language, timezone, OS, device class, manufacturer/model, ANDROID_ID (when enabled), registers network and battery receivers, and uses `HttpURLConnection`/native 1DS uploader. **[V from AAR classes/source jar]**
- Native `libonnxruntime.so` 1.32.0 contains `OneCollector/1.0` endpoint, `ORT_DISABLE_TELEMETRY`, `EnableTelemetryEvents`/`DisableTelemetryEvents`, `Java_ai_onnxruntime_telemetry_HttpClient_*`; 1.28.0 arm64 library strings show no telemetry symbols. **[V]**
- ONNX Runtime `v1.32.0` source: `enabled_{true}`, `telemetry_disabled_{false}`, initializes 1DS collector at `https://mobile.events.data.microsoft.com/OneCollector/1.0`; initialization checks `ORT_DISABLE_TELEMETRY` truthy env or CI/unit-test env, and on Android requires `HttpClient_Android::GetClientInstance()` (provided by the AAR provider). C API header comment: “Telemetry events are on by default since they are lightweight.” Session-creation event includes model file/name, graph/weight hashes, model metadata, EP IDs, hardware info, etc.; ProcessInfo includes OS/device info. **[DT source v1.32.0]**
- **Mitigations to test (not implemented now):**
  1. Use **ORT 1.28.0** (no telemetry/provider/permissions; verify all needed operators/API work; supply-chain preference/security update decision needed).
  2. Or use 1.32.0 with manifest merger removal of the provider and permissions (`tools:node="remove"`), call `OrtEnvironment.getEnvironment().setTelemetry(false)` before creating any session, ensure `ORT_DISABLE_TELEMETRY`/no Java client, verify no network calls/sockets/telemetry logs with instrumentation/no-INTERNET manifest test.
  3. Or build a custom ORT AAR with telemetry compiled out; requires build-tooling verification and maintenance cost. **[PT]**
- **Conclusion:** Current latest ORT 1.32.0 **cannot be used unmodified** for a no-INTERNET/no-telemetry app. Phase 5 must prioritize a privacy-clean runtime configuration and verify it; pre-1.29 version or documented manifest removal + telemetry disable is required. **[V]/[PT]**

### K.3 Java/Kotlin API and provider capabilities (official docs + AAR inspection)

- Package/API: `ai.onnxruntime.OrtEnvironment`, `OrtSession`, `OnnxTensor`, `Result`, `SessionOptions`; session creation overloads `String path`, `byte[]`, `ByteBuffer`; `OrtEnvironment.setTelemetry(boolean)` present in 1.32.0. **[V/Docs]**
- Options (AAR JAR signatures verified): `addCPU(boolean useArena)`, `addXnnpack(Map<String,String>)`, `addNnapi()`/`addNnapi(EnumSet<NNAPIFlags>)`, `addQnn(Map)`, `setIntraOpNumThreads`, `setInterOpNumThreads`, `setExecutionMode`, `setOptimizationLevel`, `setMemoryPatternOptimization`, `setCPUArenaAllocator`, `addConfigEntry`, `setSessionLogLevel/Verbosity`, `disablePerSessionThreads`, `registerCustomOpLibrary`, etc. **[V]**
- **CPU EP:** default and mandatory reference; supports standard ONNX opset 11 graphs in principle. `YuNet` verified operators: Conv, Relu, MaxPool, Resize, Add, Transpose, Reshape, Sigmoid (opset 11; CPU EP standard kernels expected; Android execution **[PT]**). `inswapper_128` verified opset 11 standard operators (Conv, reflect Pad, Resize linear `pytorch_half_pixel`, Gemm, ReduceMean, LeakyRelu, Relu, Sub/Mul/Add/Div/Sqrt, Slice, Unsqueeze, Tanh); host inspection only; not Android-tested. GHOST ONNX graph **not inspected** because weight not downloaded; must inspect opset/operators in Phase 5 after legal gate. **[V]/[DT]/[PT]**
- **XNNPACK:** supported op table: AvgPool/MaxPool 2D, Conv 2D, ConvTranspose 2D, Softmax, QLinearConv, Resize bilinear, Gemm 2D, MatMul 2D; recommended config disables ORT intra-op spinning and sets XNNPACK intra-op threads to physical cores with ORT intra=1. For YuNet/GHOST/inswapper, unsupported ops fall back to CPU; speed benefit device-dependent **[PT]**. **[DT]**
- **NNAPI:** requires Android 8.1+ (API 27), recommended API 28+; Java flags include `USE_FP16`, `USE_NCHW` API29+, `CPU_DISABLED` API29+, `CPU_ONLY` API29+; official Android docs state **NNAPI is deprecated** (Android 15/API 35) and recommend alternatives; ORT NNAPI supported-op table lists `Pad` only constant mode (inswapper has reflect Pad) so partitioning/fallback expected. **[DT]** Do not depend on NNAPI; CPU/XNNPACK is portable path.
- **Threads/memory:** ORT docs recommend configuring intra/inter-op threads, sequential mode default, XNNPACK thread pool separate; thread spinning consumes CPU/power; arenas/shared allocator affect memory. On Android, one active swap session, sequential processing, `setTelemetry(false)` (if 1.32), tune threads empirically, avoid duplicate model copies. **[DT]/[PT]**
- **FP16/quantisation:** ORT docs state float16 can halve size/improve GPU performance with possible accuracy loss, but CPU ORT does not support float16 ops; int8 quantisation needs calibration/accuracy checks. No verified Android FP16/int8 face-swap model exists in this project. A FaceFusion `inswapper_128_fp16.onnx` exists (277,680,829 bytes) but is non-commercial and untested; GHOST no official fp16/quantised asset found. **[DT]/[PT]**
- **Model loading / packaging:** Java API accepts path/bytes/ByteBuffer; assets inside APK are not normal file paths; large models should be extracted once to private storage and passed by path (path loading avoids huge Java heap copy); checksum/atomic extraction required. No runtime downloads. **[V API]/[PT]**
- **Licence/notices:** ORT MIT; AAR includes `META-INF/LICENSE-1DS` Apache-2.0; Microsoft `ThirdPartyNotices.txt` must be included/distributed. **[V]/[DT]**

---

## L. Estimated install size (measured facts vs estimates)

**Measured facts:**

| Item | Bytes | Label |
|---|---:|---|
| Current Android release APK (unsigned) | 1,548,154 | **[V]** |
| Current debug APK | 14,931,885 | **[V]** |
| 27 portrait source JPEGs | 8,877,294 | **[V]** |
| 13 effect thumbnail JPEGs | 125,360 | **[V]** |
| `ghost_1_256.onnx` (FaceFusion release) | 514,902,950 | **[DT]** |
| GHOST `G_unet_1block.pth` / 2block / 3block | 513,995,014 / 737,523,486 / 961,051,894 | **[DT]** |
| YuNet 2023mar / 2026may | 232,589 / 229,738 | **[V]** |
| SFace full / int8bq | 38,696,353 / 10,667,852 | **[DT LFS pointer]** |
| ONNX Runtime AAR 1.32.0 / 1.29.0 / 1.28.0 / 1.20.0 | 59,335,382 / 51,897,836 / 45,634,470 / 27,867,924 | **[V]** |
| ORT 1.32.0 ARM64 native libs uncompressed (lib + JNI) | 36,307,784 + 122,192 = 36,429,976 | **[V]** |
| ORT 1.28.0 ARM64 lib `.so` uncompressed / compressed | 28,637,280 / 10,573,089 | **[V]** |
| 27 × 512 float32 embeddings (if precomputed) | 55,296 (arithmetic) | **[I]** |
| Inswapper 554,253,681 raw / gzip -1 | 515,804,886 | **[V local]** |

**Estimates (no final APK has been built; no compression ratio invented for GHOST):**

| Scenario | Model/raw data | Estimated installed first-boot footprint | Notes |
|---|---:|---|---|
| Baseline app | 0 | ~1.5 MB release APK + Android libs **[V]** | No ML runtime/models |
| Current blocked port (inswapper fp32 + det_10g + w600k_r50) | 745,561,368 bytes (~711 MiB) models | >~0.75 GB raw models + ORT/app/APK copy; **not distributable legally** | Gzip -1 measured 692,675,954 for model files; do not plan |
| **GHOST candidate fp32 + YuNet + embeddings** | 514,902,950 + 232,589 + 55,296 = **515,190,835 bytes (~491 MiB)** models | **Estimate [I]:** ~0.55–0.65 GB persistent after install (models ~515 MB + ORT arm64 ~29–36 MB + app/ART/lib ~few–20 MB) plus the compressed APK copy itself; during first-run extraction/install plan for **>1 GB free** (APK + extracted model). Exact APK compression/first-run copy time **[PT]**. | Add ~8.9 MB if source portraits + ~0.13 MB thumbnails cleared. No official GHOST fp16/int8; theoretical ~258 MB fp16 / ~129 MB int8 **not produced/tested [PT]**. |
| GHOST hypothetical fp16 | ~258 MB + YuNet/embeddings (~258 MB) | ~0.30–0.35 GB persistent estimated **[I]** if CPU/operator/quality proven **[PT]** | No official GHOST fp16 file; CPU ORT FP16 support doubtful per docs; do not assume. |
| YuNet + ORT-only Phase 5 test | 232 KB + ORT 1.28 arm64 ~28.6 MB uncompressed | ~30–40 MB installed estimate | Small PoC possible without GHOST weights. |

**Distribution limits (official Play Console Help fetched 2026-12-15):** base module 500 MB compressed download; individual feature module 500 MB; individual asset pack 1.5 GB; cumulative modules + install-time asset packs 4 GB; cumulative on-demand/fast-follow asset packs 30 GB; total max compressed download 34 GB; legacy Play APK limit 100 MB; apps >200 MB show a non-blocking mobile-data install warning. GHOST fp32 ONNX at 514.9 MB raw is near or above the 500 MB compressed base limit depending on final compression (not measured); cannot assume it fits base module. AAB splits reduce runtime ABI payload (ship only `arm64-v8a`; debug x86_64 optional). Direct APK sideload has no Play 100 MB limit but is a ~0.5 GB download; user storage/free-space and data cost must be disclosed. **[DT]/[PT]**

---

## M. Offline packaging strategy (no downloads after install)

Project requirement: works offline including first launch; all models/resources included at install; no model downloads after install. **[Requirement]**

| Strategy | Fit | Assessment |
|---|---|---|
| **A. Direct APK assets** (models under `assets/`, loaded as byte[]/ByteBuffer or extracted) | Works offline | Large APK ~0.5 GB; compressed model in APK; loading from bytes duplicates memory; extraction duplicates disk. Direct sideload possible but poor install UX; Play base limit 500 MB compressed/legacy 100 MB. Not preferred alone. |
| **B. AAB/ABI splits + Play Asset Delivery** | Play only; install-time pack works offline after Play install | AAB base module can include small app + ORT arm64; models could be in install-time asset pack (up to 1.5 GB compressed, still part of install; no on-demand/fast-follow). Requires Google Play distribution and Play Asset Delivery library; not applicable to GitHub/direct APK; verify no extra app INTERNET permission needed for install-time pack and Play policy acceptance. No runtime download. |
| **C. Compressed archive in APK extracted to private storage on first run** | **Recommended for direct APK / offline** | Include model archive + SHA-256 manifest in assets/APK; on first launch check free space, copy/extract to `filesDir/models/<version>/` via temp dir + atomic rename, verify SHA-256, mark ready; delete stale versions after update; ORT loads path. Works airplane mode; APK compressed copy remains in `/data/app` plus extracted copy; need ~1 GB free during first boot for GHOST fp32 estimate **[PT]**. No network; supports versioning/checksums. |
| **D. Download on demand** | **Discard** | Violates first-launch offline/no external service requirement. |
| **Telemetry/provider removal** | Required for ORT 1.29+ | If 1.32.0 is used, remove merged `INTERNET`/`ACCESS_NETWORK_STATE` permissions and `ai.onnxruntime.TelemetryInitializer` provider via manifest merger (`tools:node="remove"`), call `setTelemetry(false)` before sessions, verify merged manifest and network silence; or use 1.28.0 (no telemetry/permissions). Write a CI test asserting no INTERNET permission/telemetry provider in release merged manifest. **[V]/[PT]** |
| **ABI splitting** | Release `arm64-v8a` only; `x86_64` debug optional | Avoid shipping ~90 MB of 32-bit/x86 ORT libs; product devices all ARM64; check `abiFilters`/bundle splits; measure per-ABI APK. **[V]/[PT]** |

**Recommended offline package design:** Direct **APK arm64-v8a** with **compressed model archive + manifest** extracted to app-private storage on first run (C), with available-space preflight, atomic install, SHA-256 verification, no on-demand download, and no INTERNET permission. If Google Play distribution is chosen, **AAB with arm64 ABI split + install-time Asset Delivery** for the model pack (B) is an alternative only after verifying Play constraints; fast-follow/on-demand modes are unacceptable if they require network after install. Models must be acquired only after legal clearance; do not add any model to the repo in Phase 5 unless policy explicitly allows test artifacts (prefer external local test fixtures with recorded SHA, never committed weights).

---

## N. Minimal Phase 5 PoC design (not implemented; only after legal gate)

**Preconditions/gates before Phase 5 execution:**
1. Written legal decision on GHOST generator weights/datasets/NVIDIA code/ArcFace embedding dependency/FaceFusion ONNX conversion; if not obtained, **do not** load GHOST weights in PoC.
2. Written legal acceptance for YuNet MIT model file + WIDER FACE CC BY-NC-ND provenance risk.
3. Decision on ORT version and telemetry-free configuration (1.28.0 or 1.32.0 with provider/permissions removed + telemetry disabled).
4. Authorized test images only: create/obtain written-release synthetic/consenting images; no 13 effect portraits and no third-party personal data. Do not bundle portraits.
5. No app feature work/UI pipeline changes beyond an isolated PoC test harness/benchmark; no dependency committed to `main` until approved; model weights kept outside repo (or ephemeral test artifact with SHA).

**Bounded PoC scope (minimal):**
- **Harness/Tests:** Android instrumentation/unit test or debug-only minimal Activity/benchmark module with `ORTConsumer` test; no release UI; manifest inspection test; no network calls.
- **1) Runtime/manifest/privacy test:** add ONNX Runtime candidate (1.28.0 and/or 1.32.0 mitigated) in a temporary PoC branch/module; verify merged release manifest has **no** `INTERNET`/`ACCESS_NETWORK_STATE` permissions and **no** telemetry provider if 1.32; verify `TelemetryInitializer` absent, `setTelemetry(false)` called if API available, airplane-mode run, no sockets/DNS/traffic observed; document ABI split sizes and install/first-run extraction/free-space behaviour.
- **2) YuNet CPU test:** load `face_detection_yunet_2023mar.onnx` (and optionally 2026may dynamic) from private storage with SHA-256 check; run CPU EP on authorized synthetic/test images; verify inputs/outputs/operators, boxes/5 keypoints, NMS; compare to reference implementation; measure cold session init/first run/warm latency and peak memory.
- **3) GHOST swap test only if legal Gate 1 signed:** load `ghost_1_256.onnx` (or approved conversion) from private storage with SHA-256 check; inspect ONNX opset/operators first; run CPU EP with synthetic/authorized test crop and a valid 512-d source embedding (generated from an authorized workflow; document provenance); verify output shape/range; measure session init, per-inference latency, peak memory, thermal over repeated runs. Do **not** ship weights in repo.
- **4) Failure/cancellation tests:** corrupt checksum → typed failure; missing model; OOM simulated; cancellation between stages/faces; storage full first-run; airplane mode; no INTERNET permission.
- **5) Deliverable:** Phase 5 PoC report with raw measurements, device/GPU/Android metadata, operator logs/EP provider assignment, legal gate citations, recommendation whether to proceed to Phase 6.

**PASS (bounded PoC, not production acceptance):**
- Legal gate documentation completed for any weights tested; no unapproved weights touched.
- ORT CPU session loads and runs YuNet (and GHOST if cleared) offline on emulator + at least one physical ARM64 device; no crash/OOM; output numerically sane against reference; actual operators/session logs captured.
- Merged app manifest/privacy check passes: no INTERNET/ACCESS_NETWORK_STATE, no telemetry provider/traffic, airplane-mode works.
- Real measurements recorded for init, inference, memory, storage, thermal; no claims of acceptable performance until owner thresholds set.
- Nothing added to production app/dependencies beyond isolated PoC; no portraits or restricted weights committed.

**Fail conditions:** legal clearance not achieved (stop before weight test); ORT cannot run operators or OOMs; no-network constraint unmet; Android app requires telemetry/network permission; disk/first-run unacceptable; measurements show non-viable performance (owner decides requirement change).

---

## O. Device matrix and benchmark plan (no invented numbers)

**Do not claim any performance before measurement.** No Android benchmark exists in Phases 0–4.1.

| Device class | Example target | Purpose / test focus |
|---|---|---|
| **Low-end 2–3 GB RAM** | Entry ARM64 Android 8–11 phone (API 26–30), 2–3 GB RAM | OOM/model load viability, first-run extraction/storage, peak PSS/native memory, thermal throttling, thermal/battery, latency; likely limiting class for GHOST 515 MB **[I]/[PT]** |
| **Mid-range** | 4–6 GB RAM ARM64 Android phone (various OEM, API 29–34) | CPU/XNNPACK performance, memory headroom, battery/thermal across 10–20 jobs, face counts 1/2/5/10 |
| **Modern / high-end** | 8 GB+ ARM64 Android 12–16, e.g. Pixel 7/A36 AVD | Reference latency/memory, provider comparison, UI responsiveness; not representative of low-end |
| **Emulator** | API 36 x86_64/arm64 image | Functional correctness, manifest/no-permission/no-network checks, instrumentation; not performance evidence |

**Benchmark protocol:**
- Variants: **ORT 1.28.0** vs **1.32.0 mitigated** (if both tested); CPU default, XNNPACK recommended config, optional NNAPI experiment only (not required; deprecated). Thread counts: default, 1, 2, physical cores; spinning on/off per docs. Document exact AAR hash/version/ABI.
- Workload: synthetic/authorized test images only; prepared target sizes deterministic (e.g. longest side 1280/1920/2560); faces 0, 1, 2, 5, 10; repeat 5 warmups + 20 measured runs; cold app/session runs separate; report median/p95/min/max, not just averages.
- Stages timed: model archive extraction/copy + SHA-256 first run; session init detector/swap; first inference; detection; alignment; embedding (if any); swap inference per face; blend; JPEG encode; total end-to-end; cancellation latency between faces/inference.
- Memory: PSS/RSS/native heap/peak via `dumpsys meminfo`, `/proc/<pid>/status`, Android Studio profiler; storage before/after/APK size/extracted model size/free space; OOM behavior.
- Thermal/battery: continuous 10–20-job loop, battery/SoC temperature, thermal status, throttling, battery delta; airplane mode; screen state/foreground.
- Correctness: ONNX input/output names/shapes/dtypes, opset/kernels, output parity against host reference; visual QA only with authorized images; no third-party personal data.
- Results stored as raw JSON/CSV in report; distinguish **measured** vs **estimated**; do not set acceptance thresholds until owner reviews baseline and device floor.

---

## P. Pending risks and decisions

| ID | Type | Risk / missing evidence | Concrete next step |
|---|---|---|---|
| **L1** | **Legal blocker** | GHOST generator weights: maintainer Apache-2.0 statement conflicts with NVIDIA CC BY-NC-SA 4.0 files and CelebA-HQ non-commercial “derived data” terms; ArcFace backbone/antelope are InsightFace non-commercial; FaceFusion ONNX conversion terms. | Written clarification/permission from ai-forever/GHOST authors and counsel review of dataset/code/third-party terms; if not obtained, stop GHOST path. |
| **L2** | **Legal blocker** | 27 portraits / 13 effects: no photographer licences or releases; only `beasts` README CC BY-SA note unverified; personality/publicity rights unresolved for all real people. | Asset-by-asset clearance (source URL/author/licence/release/attribution) or re-scope effects; do not bundle current JPEGs/thumbnails. |
| **L3** | **Legal risk** | YuNet model file MIT explicit, but training data WIDER FACE CC BY-NC-ND and RetinaFace/SCRFD-derived annotations; derivative-weight legality unclear. | Counsel acceptance of OpenCV MIT grant/model provenance, or replace detector with clean-dataset model; keep notice. |
| **L4** | **Privacy blocker** | ORT 1.32.0+ declares INTERNET/ACCESS_NETWORK_STATE and auto-inits telemetry provider; default telemetry enabled, sends model metadata/hashes/device info to Microsoft endpoint. | Use ORT 1.28.0 pre-telemetry or remove provider/permissions + setTelemetry(false); verify merged manifest/no traffic/airplane mode in Phase 5. |
| **T1** | Technical | GHOST ONNX operators/opset not inspected; no Android load/inference/memory/latency measurement; 515 MB fp32 likely OOM risk on 2–3 GB RAM; no fp16/int8 verified. | Phase 5 CPU PoC after legal gates; inspect graph; measure; device floor; consider custom/quantised model only after proof. |
| **T2** | Technical | ORT API 26–28 compatibility untested; x86/ARM64 ABI behaviour; XNNPACK/NNAPI partitioning; cancellation of blocking native `run`; blend memory. | Benchmark/profiling; single session; cooperative cancellation; ROI blend tests. |
| **P1** | Product | Model substitution changes visual output vs inswapper; all 13 named effects depend on unknown legal assets; "retain 13 original effects" may be impossible legally. | Owner decision: license/clear 13 portraits + accept GHOST output; or re-scope effects; or seek InsightFace commercial licence. |
| **P2** | Distribution | ~0.5 GB+ app; Play base 500 MB compressed; first-run extraction ~1 GB free; signing/Play policy/privacy for face-swap of real people; direct APK distribution vs Play. | Measure compressed APK; choose package C/B; disclosure/free-space UX; policy/legal review; owner decision. |
| **P3** | Legal/Privacy | User photos/biometric data, consent, deepfake disclosure, jurisdiction-specific privacy/publicity laws, app store manipulated-media policies; logs/temp cleanup. | Privacy policy/consent UX, local-only enforcement, manifest tests, no telemetry, no sensitive logs. |
| **D1** | Pending | Written legal sign-off for GHOST/YuNet and owner acceptance of model/output change. | Resolve before Phase 5. |
| **D2** | Pending | ORT version selection 1.28.0 vs 1.32.0 mitigated vs custom build; security support trade-off. | Phase 5 PoC comparison. |
| **D3** | Pending | Distribution direct APK vs Google Play AAB + install-time asset pack; ABI splits; device floor 2–3 GB vs 4 GB+. | Decide after PoC size/performance measurements. |
| **D4** | Pending | Portrait rights strategy: license photos, verify Wikimedia, commission, or user-supplied custom effects. | Owner/legal asset plan; no bundled portraits until cleared. |

---

## Q. GO / CONDITIONAL GO / NO-GO decision

### Decision: **NO-GO for Phase 5 implementation under current evidence.**

**Why NO-GO:**
- Requirement: “**GO only if a viable combination can legally redistribute code/weights/assets**, run fully local, include models at install, need no external service, maintain reasonable quality, and have realistic performance expectations.”
- Today **no swap weights + identity dependency + dataset chain is demonstrated legally redistributable** to the required certainty:
  - `inswapper_128`/`buffalo_l` explicitly non-commercial/no redistribution permission (InsightFace).
  - GHOST generator has an Apache-2.0 maintainer statement, but unresolved **CelebA-HQ non-commercial/derived-data**, **NVIDIA CC BY-NC-SA 4.0 code conflict**, **InsightFace ArcFace/antelope non-commercial weights**, and **FaceFusion conversion** questions; thus weight/bundle permission is **NO VERIFICADO** for an APK.
  - **All 27 portrait images and 13 thumbnails are unresolved**; only `beasts` has an unverified README attribution claim. The 13 original effects cannot legally ship with the current assets.
  - YuNet's model-file MIT is clear, but dataset CC BY-NC-ND + RetinaFace relabel provenance needs legal sign-off; still the most viable component.
- ORT 1.32.0 adds telemetry/network permissions by default; mitigable technically (1.28.0 or manifest removal+disable), but must be verified and is an additional privacy gate.
- No alternative face-swap model with explicit clean weights+dataset redistribution for mobile was found.

**Exact evidence needed to move to CONDITIONAL GO (then Phase 5 bounded PoC):**
1. **GHOST gate:** written legal opinion/clarification from/with rights counsel that the distributed GHOST weight artifact (and chosen conversion) may be redistributed in an Android app, covering (a) NVIDIA-derived CC BY-NC-SA 4.0 code conflict, (b) CelebA-HQ non-commercial/derived-data clause, (c) VGGFace2 attribution/ShareAlike, (d) InsightFace ArcFace embedding dependency and antelope removal, (e) FaceFusion ONNX conversion term. If GHOST cannot be cleared, obtain a different model with clean explicit weight+dataset licences or abandon on-device swap requirement.
2. **YuNet gate:** legal acceptance of OpenCV MIT model-file grant vs WIDER FACE CC BY-NC-ND/RetinaFace-derived annotation provenance, or choose a detector with clean training terms.
3. **Effects gate:** asset-by-asset rights clearance for all 13 effects' source faces (or owner-approved replacement/re-scope, knowing replacement means effects are not the original named identities). At minimum, no original portrait JPEG/thumbnail bundled until cleared; removal of originals from web repo not done here.
4. **Runtime gate:** ORT privacy configuration chosen and provably clean (prefer 1.28.0 pre-telemetry or 1.32.0 with manifest provider/permissions removal + telemetry disabled + no network test), retained in Phase 5.
5. Then Phase 5 bounded PoC (§N) on authorized synthetic images; after real measurements + quality review, decide Phase 6.

**If the owner insists on keeping exact `inswapper_128`/current models or exact 13 original portrait effects without licensing:** the requirement set is **legally impossible**; the only honest alternatives are (a) obtain written InsightFace/licence rights and portrait rights, (b) re-scope effects to user-consented/synthetic faces and change model, or (c) return to a licensed/remote service (contrary to fully local requirement). Do not force GO.

---

## R. Primary sources and references (all fetched/accessed 2026-12-15)

**Local verification:**
- Android `/home/vaca/proyectos/kirkify-android` @ `b4f8a72` (before this commit): `docs/PHASE4-FEASIBILITY-REPORT.md`, `docs/decisions/*`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/ghostalex07/kirkify/**` (read-only).
- Web `/home/vaca/proyectos/kirkify.me-main` @ `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`: `LICENSE.md`, `README.md`, `Dockerfile`, `kirkifier.py`, `public/script.js`, `public/index.html`, `public/effects/*`, `kirks/*`, `beasts/*`, `tamames/*`, `speed/*`, `willyrex/*`, `netanyahu/*`, `vegeta777/*`, `vinicius/*`, `yamal/*`, `rosalia/*`, `elonmusk/*`, `rubius/*`, `listo/*` (read-only; hashes/dimensions/EXIF/git history inspected).
- Local Docker image `kirkify.me:latest`: `/app/inswapper_128.onnx` (554,253,681 bytes, sha256 `e4a3f08c…`); `/opt/insightface/models/buffalo_l/*` (sizes/hashes); installed insightface 0.7.3 source.
- Small model files downloaded to temporary directory only (not repo), SHA-256 verified: OpenCV Zoo YuNet 2023mar & 2026may.
- Maven AAR 1.32.0/1.29.0/1.28.0/1.20.0 read via HTTP range/central directory; 1.32.0 AAR classes/sources/ARM64 native library inspected in temp; no dependency added to app.

**GHOST / datasets:**
- https://github.com/ai-forever/ghost (repo, `LICENSE`, `README.md`, `download_models.sh`, `train.py`, `preprocess_vgg.py`, `inference.py`, `utils/training/Dataset.py`, `models/networks/*.py`)
- https://github.com/ai-forever/ghost/issues/88 (`what is a model license?`; maintainer Apache-2.0/commercial comment 2024-01-15; CC BY-NC-SA/ArcFace comments 2024-01-17, 2024-10-24, 2026-10-24)
- https://github.com/ai-forever/ghost/releases and https://api.github.com/repos/ai-forever/ghost/releases (asset sizes; `sber-swap-v2.0`, `arcface` “InsightFace arcface model”, `antelope` “detection insightface model”, `awl_detector`, `super-res`)
- https://github.com/sberbank-ai/sber-swap (redirects/same license) and `LICENSE`
- Habr technical article “Как работает FaceSwap. Часть 2. Разработка от Sber AI” — https://habr.com/ru/company/sberbank/blog/645919/ (published 2022-01-25; training datasets VGGFace2 + CelebA-HQ; no FFHQ quote found)
- VGGFace2 official page (current, no downloads/licence): https://www.robots.ox.ac.uk/~vgg/data/vgg_face2/
- Wayback snapshot VGGFace2 2020 page: https://web.archive.org/web/2020…/https://www.robots.ox.ac.uk/~vgg/data/vgg_face2/ (page states CC BY-SA 4.0 commercial/research)
- Wayback archived VGGFace2 licence text: https://web.archive.org/web/20191017051555id_/http://www.robots.ox.ac.uk/~vgg/data/vgg_face2/files/licence_vggface2.txt (says CC BY 4.0, modification/redistribution conditions, citation)
- CelebA official agreement: https://mmlab.ie.cuhk.edu.hk/projects/CelebA.html (non-commercial research only; no commercial exploitation of images or derived data)
- WFLW dataset/licence not verified in this session **[NV]**.

**InsightFace:**
- https://github.com/deepinsight/insightface ; raw `README.md` (code MIT; models/training data non-commercial research only; 2025-11-24 licensing contacts); `model_zoo/README.md` (“ALL models are available for non-commercial research purposes only”); `LICENSE` file 404 on master at fetch time (README is primary licence statement).
- Installed insightface 0.7.3 source in Docker: `app/face_analysis.py`, `model_zoo/inswapper.py`, `arcface_onnx.py`, `retinaface.py`, `utils/face_align.py`, `app/common.py`.

**Alternative model sources:**
- FaceFusion: https://github.com/facefusion/facefusion (`LICENSE.md` OpenRAIL-AS; `facefusion/processors/modules/face_swapper/core.py` model metadata; `face_detector.py`, `face_recognizer.py`, `face_landmarker.py`, `face_helper.py`); https://github.com/facefusion/facefusion-assets/releases/tags/models-3.0.0 (ghost/inswapper/simswap/uniface sizes), `models-3.4.0` (yunet 232,475, crossface 22,083,800), `models-3.9.0` (alphaface 555,624,110)
- SimSwap: https://github.com/neuralchen/SimSwap (`LICENSE` CC BY-NC 4.0; `README.md` academic/non-commercial; `docs/guidance/preparation.md` Google Drive/release checkpoints)
- SimSwapPlus: https://github.com/neuralchen/SimSwapPlus (supplementary only; no weights/code)
- FaceDancer: https://github.com/felixrosberg/FaceDancer (`LICENSE` CC BY-NC-SA 4.0; README model links); https://huggingface.co/api/models/felixrosberg/FaceDancer (gated terms, commercial prohibition including outputs); https://huggingface.co/api/models/felixrosberg/ArcFace (MIT tag)
- E4S: https://github.com/e4s2022/e4s (`LICENSE` MIT; `README.md`, `INSTALLATION.md` pretrained Google Drive; dependency checkpoints)
- REFace: https://github.com/Sanoojan/REFace (`LICENSE` MIT; README License notes: Paint-By-Example CreativeML OpenRAIL-M; CelebAMask-HQ non-commercial, commercial use strictly prohibited; HF `last.ckpt`)
- AlphaFace: https://github.com/andrewyu90/Alphaface_Official (`LICENSE` MIT; `Readme.md` Google Drive weights; no weight LICENSE); https://arxiv.org/abs/2601.16429
- MobileFSGAN: https://github.com/HoiM/MobileFSGAN (`LICENSE` MIT; tree has only `params/RGB_model_mobilefacenet.pth` 4,936,677 bytes borrowed from InsightFace_PyTorch; no swap generator weights)
- MobileFaceSwap: https://github.com/Seanseattle/MobileFaceSwap (README “Code will be released soon”)
- StyleSwap: https://github.com/Seanseattle/StyleSwap (README “Code will be released soon”; skeleton tree)
- UniFace/HyperSwap/HiFiFace/BlendSwap/FaceFusion labels: FaceFusion `core.py` metadata (Unknown / ResearchRAIL / Non-Commercial)
- Hugging Face reuploads inspected via API: `Jonny001/Face-swapper-128`, `shizuka2000/faceswap`, `yusiff/FaceSwap_V1_Model`, `foduucom/Headshot_Generator-FaceSwap`, `ModernoTech/FaceSwap-Models` (files include inswapper/InsightFace-named models; licence tags not upstream grants)
- DeepFuze: https://github.com/SamKhoze/ComfyUI-DeepFuze (README models external Google Drive; no per-model licence)
- DreamID-V: https://github.com/bytedance/DreamID-V ; https://huggingface.co/api/models/XuGuo699/DreamID-V (tag license apache-2.0; Wan2.1/DWPose dependencies; huge diffusion)

**YuNet/SFace:**
- OpenCV Zoo: https://github.com/opencv/opencv_zoo/tree/main/models/face_detection_yunet (`README.md`, `LICENSE` MIT; LFS pointers/sizes/hashes); `models/face_recognition_sface` (`README.md`, `LICENSE` Apache-2.0; LFS pointer sizes)
- Model source: https://github.com/ShiqiYu/libfacedetection.train (`README.md`; LICENSE at commit `a61a428929148171b488f024b5d6774f93cdbc13` = MIT; current repo LICENSE = BSD-3-Clause; `tasks/task1/` training uses WIDER FACE; relabelled with InsightFace RetinaFace)
- WIDER FACE official: http://shuoyang1213.me/WIDERFACE/ (License section: Creative Common License (cc by-nc-nd))
- SFace related: https://github.com/zhongyy/SFace (LICENSE fetch 404; OpenCV directory Apache-2.0 explicit)

**ONNX Runtime:**
- Maven Central: https://repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/maven-metadata.xml (latest/release 1.32.0); AAR versions 1.32.0 (59,335,382), 1.29.0 (51,897,836; 2026-08-12), 1.28.0 (45,634,470; 2026-07-27), 1.27.0, 1.20.0; POM MIT license.
- AAR inspection 2026-12-15: 1.32.0/1.29.0 manifest (minSdk24, INTERNET, ACCESS_NETWORK_STATE, `ai.onnxruntime.TelemetryInitializer` provider); 1.28.0/1.27.0/1.20.0 manifest (minSdk24/21, no permissions/provider); ABI `.so` sizes and telemetry classes/strings; 1.32 source jar `TelemetryInitializer.java`, `telemetry/HttpClient.java`; 1.32 source repo `onnxruntime/core/platform/telemetry_1ds.cc` (`enabled_{true}`, `telemetry_disabled_{false}`, `ORT_DISABLE_TELEMETRY`, collector URL, Android provider requirement, session telemetry fields), `include/onnxruntime/core/session/onnxruntime_c_api.h` (“Telemetry events are on by default since they are lightweight”), `onnxruntime/core/session/onnxruntime_c_api.cc` (`Enable/DisableTelemetryEvents`).
- Official docs (fetched 2026-12-15): https://onnxruntime.ai/docs/install/#install-on-android ; https://onnxruntime.ai/docs/get-started/with-java.html ; https://onnxruntime.ai/docs/api/java/ai/onnxruntime/OrtEnvironment.html ; https://onnxruntime.ai/docs/api/java/ai/onnxruntime/OrtSession.SessionOptions.html ; https://onnxruntime.ai/docs/execution-providers/ ; https://onnxruntime.ai/docs/execution-providers/Xnnpack-ExecutionProvider.html ; https://onnxruntime.ai/docs/execution-providers/NNAPI-ExecutionProvider.html ; https://onnxruntime.ai/docs/performance/model-optimizations/quantization.html ; https://onnxruntime.ai/docs/performance/model-optimizations/float16.html ; https://onnxruntime.ai/docs/performance/tune-performance/memory.html ; https://onnxruntime.ai/docs/performance/tune-performance/threading.html ; https://onnxruntime.ai/docs/reference/compatibility.html ; https://onnxruntime.ai/docs/build/android.html ; repo `LICENSE` MIT and `ThirdPartyNotices.txt` 334,795 bytes; AAR `META-INF/LICENSE-1DS` Apache-2.0.
- Android docs: https://developer.android.com/ndk/guides/neuralnetworks (NNAPI API 27+, recommended 28+, deprecated in Android 15); Play size limits https://support.google.com/googleplay/android-developer/answer/9859372?hl=en (base module 500 MB compressed; feature 500 MB; asset pack 1.5 GB; modules+install-time 4 GB; on-demand/fast-follow 30 GB; total 34 GB; legacy APK 100 MB; >200 MB warning); https://developer.android.com/guide/playcore/asset-delivery (delivery modes, install-time/fast-follow/on-demand).

**Honest limitations:**
- This report is not legal advice; no counsel or rightsholder was contacted.
- No GHOST or other swap weights downloaded/inspected at graph level; GHOST ONNX operator list is **[PT]**.
- No Android build/inference/benchmark with ORT; no telemetry-free merged-manifest test; no APK/AAB compression measurement; all size/performance estimates labelled.
- Dataset terms were fetched from public pages/archives; VGGFace2 current page removed terms and archived pages conflict (CC BY vs CC BY-SA); WFLW and other optional dataset/component licences not fully verified.
- Portrait identities/sources were not verified by reverse image search or external ownership evidence; EXIF is preserved metadata and not proof of current licensing.
- Third-party licence metadata (e.g. FaceFusion model labels, HF tags) is documentary evidence only, not a licence grant by the original rightsholder.
