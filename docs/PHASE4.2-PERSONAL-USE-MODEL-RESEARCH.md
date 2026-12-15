# Phase 4.2 — Personal-Use Model Research & Offline Android Architecture

**Date:** 2026-12-15
**Phase:** 4.2 — research and documentation only. No code, dependency, manifest, pipeline, HTTP layer, model, portrait, or original-web-repository changes; no Phase 5 implementation. No weights or images were added or downloaded in this phase (small MIT model files and Maven artifacts inspected in earlier Phase 4.1 research were used as evidence; no new app assets were added).
**Android repository HEAD before this report:** `aa11a9198001517a8f52c0918d1d83db1900c701` (`Review local model licensing and distribution`), parent `b4f8a72` (Phase 4), `05f951c` (Phase 3).
**Original web repository HEAD:** `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6` (read-only; untouched).

**Evidence labels:**
- **[V] Verificado** — directly checked in local repositories, local Docker image, model file metadata, or fetched primary files/artifacts.
- **[DT] Documentado por terceros** — stated by a primary/official source (repo, licence file, maintainer issue, model card, dataset terms, vendor docs) fetched on 2026-12-15; not legal advice or independent adjudication.
- **[I] Inferido** — technical or legal-risk inference from the evidence; not a measurement.
- **[PT] Pendiente de prueba** — requires execution/measurement or written clarification in a later step.
- **[NV] No verificable** — not established from available evidence; lack of prohibition is not permission.

**Disclaimer:** This report is not legal advice. No rightsholder, publisher, or lawyer was contacted. Determinations below are evidence classifications, not legal authorization.

---

## A. Executive summary

**Overall result: CONDITIONAL GO for a small, bounded Phase 5 personal-use PoC; NO-GO for any public/commercial release or for unverified public redistribution.**

1. **Scope change matters.** The product is now private, personal-use only on the owner's own Android devices, not a public/commercial app. Non-commercial licences and private-copy uses are analysed on their own terms; commercial/publication requirements are not automatically imported. However, "non-commercial research only" or "academic usage only" does not automatically authorize arbitrary personal entertainment use, and a code licence still does not grant weight rights. **[DT]/[I]**
2. **Best technical/personal-use swap candidate: GHOST `ghost_1_256.onnx` / `G_unet_1block.pth` (256×256, ~515 MB)**. The repo is Apache-2.0 and the maintainer explicitly answered in issue #88 (2024-01-15) that the **model licence is Apache 2.0 and commercial use is permitted** **[DT]**. Residual issues:
   - Repo contains NVIDIA-authored files explicitly under **CC BY-NC-SA 4.0** (9 files checked); this permits noncommercial use/adaptation, so private personal use fits the noncommercial branch, but redistribution/modification terms and attribution/sharealike must be respected; the Apache-2.0 relicense conflict was raised in issue #88 and not answered. **[DT]/[PT]**
   - Training used **VGGFace2** (archived official terms CC BY-SA 4.0 page / CC BY 4.0 licence text; commercial use allowed with attribution/sharealike) and **CelebA-HQ** (CelebA terms: non-commercial research only; no exploitation of “any portion of the images and any portion of derived data”; no further copying/distribution). The authors' Habr article states these datasets; GHOST issue #26 confirms a second training stage used eye loss, and `WFLW_4HG.pth` is the WFLW-trained eye detector downloaded by `download_models.sh`; archived WFLW page says **“Download (Academic usage only)”**. Private personal use is noncommercial, but "research only"/"academic only" wording and whether trained weights are "derived data" remain unresolved interpretations. **[DT]/[PT]**
   - Identity encoder release is explicitly an **InsightFace ArcFace model** (`arcface/backbone.pth` 261,223,796 bytes); InsightFace models are non-commercial research only, contact licensing. Issue #25 asks about ArcFace training data with no reply; issue #88 ArcFace question has no reply. Precomputing the 27 source embeddings privately avoids shipping ArcFace in the APK, but its private use/provenance remains a condition, not a clean permission. **[DT]/[PT]**
   - **Classification for GHOST generator in private personal use: APTO CON CONDICIONES** — private owner devices only; no public APK/weights upload; no commercial/public outputs; no shipping ArcFace/antelope/WFLW checkpoints; keep notices/attribution; accept unresolved dataset/code interpretations or obtain written permission. If strict written resolution of all dataset/third-party terms is required, classify **NO VERIFICADO** until clarified. **[DT]/[PT]**
3. **`inswapper_128.onnx`: NO VERIFICADO / NO APTO without permission.** InsightFace README says models and training data are available **“for non-commercial research purposes only”** and directs inswapper licensing to `contact@insightface.ai`; the original file is hosted on a third-party UFS link with only a SHA-256 pin, not an official grant. Private personal entertainment is not clearly "research"; multiple private APK copies on owner devices would still be reproduction of a model whose only stated permission is narrower. Do not claim it is authorized. However, it is technically the closest match to the original web effects (128×128, 554,253,681 bytes). **[DT]/[V]**
4. **`buffalo_l`: NO VERIFICADO.** InsightFace model zoo says “ALL models are available for non-commercial research purposes only”; `buffalo_l` licensing contact required. Not needed if YuNet is used. **ArcFace/Antelope:** same InsightFace policy; Antelope not needed, ArcFace needed only offline for source embeddings and stays outside the APK under GHOST condition path. **[DT]**
5. **FaceFusion conversion:** FaceFusion's own docs list **GHOST — Vendor ai-forever, Converter netrunner.exe, License Apache 2.0**; CrossFace is OpenRAIL-M; FaceFusion itself is OpenRAIL-AS (the repository `LICENSE.md` is only a 3-line “OpenRAIL-AS license / Copyright 2026 Henry Ruhs” header, no full terms found). Using the pre-converted `ghost_1_256.onnx` privately is plausible for personal use, but the converter/code terms are not fully documented; **self-conversion from the original GHOST release locally** or recording the conversion provenance is preferred for private use. **[DT]/[PT]**
6. **Best detector: OpenCV Zoo YuNet remains the simplest fit, classified APTO CON CONDICIONES.** Model directory explicitly licenses all files under **MIT**; ONNX files verified 232,589 bytes (`2023mar`, sha256 `8f2383e4…`) and 229,738 bytes (`2026may`, sha256 `ebafce4e…`), opset 11, ~53k params, boxes + 5 landmarks directly. Caveat: trained on **WIDER FACE** (official page licence **CC BY-NC-ND**) with train labels relabelled using InsightFace RetinaFace; private noncommercial use and no public sharing of adapted weights fit the noncommercial/no-derivatives restrictions as far as dataset terms apply; model-file MIT notice must be retained. **[DT]/[V]/[PT]**
   - **Better-licensed alternative found:** Google **MediaPipe BlazeFace (short/full range) and FaceLandmarker** model cards explicitly say **Apache License 2.0**; short-range BlazeFace says it was trained/evaluated on **consented images of people using a mobile AR application**, with 229,746-byte model; full-range 1,083,786 bytes; FaceLandmarker bundle 3,758,596 bytes (478 landmarks, 3 submodels). This avoids the WIDER FACE NC-ND question, but integration is heavier: BlazeFace alone gives 6 keypoints (not 2 mouth corners), FaceLandmarker needs deriving 5 alignment points from 478 landmarks; `com.google.mediapipe:tasks-vision` + `tasks-core` add large native libs (tasks-core 34,908,200-byte AAR, ARM64 JNI 17,020,632 bytes; latest tasks-core minSdk 28 > app minSdk 26) and include **`RemoteLoggingClient` using Google `datatransport`** (telemetry-risk audit/removal needed). **[DT]/[V]/[PT]**
7. **27 portraits:** unchanged and all **NO VERIFICADO** for redistribution. They are 27 photographic portraits of real people (total 8,877,294 bytes); no source URLs/licences/releases in repo. Only `beasts` has a README claim of Wikimedia CC BY-SA with no file pages/authors/versions; `kirk_0.jpg` EXIF Artist/Copyright `Gage Skidmore`; `willyrex_1.jpg` XMP creator `Picasa`; others no provenance. For private personal use, retaining original files locally on the owner's own devices is a decision with unresolved copyright/personality-rights risk (could be permitted by private-use exceptions in some jurisdictions, not guaranteed elsewhere); the current repo's MIT code licence does not cover the portraits. **Do not publish them to the public Android repo.** Keeping the 13-effect experience is technically straightforward (same pipeline + `EffectSpec` config, 27 embeddings ~55 KB); legal viability depends on owner's risk acceptance for private originals or replacing/clearing assets. **[V]/[DT]/[PT]**
8. **ONNX Runtime offline:** current latest `onnxruntime-android` **1.32.0** AAR (59,335,382 bytes) manifests `INTERNET`, `ACCESS_NETWORK_STATE`, and a startup `TelemetryInitializer` provider; native 1DS telemetry is on by default and points at `https://mobile.events.data.microsoft.com/OneCollector/1.0`. **Avoidable:** 1.29.0 introduced telemetry; **1.28.0** (AAR 45,634,470 bytes; ARM64 `.so` 28,637,280 bytes uncompressed, minSdk 24) has no telemetry classes, no extra permissions/provider. Alternatively 1.32.0 can have the provider/permissions removed with manifest `tools:node="remove"`, calls `OrtEnvironment.setTelemetry(false)`, and/or a custom build with `onnxruntime_USE_TELEMETRY=OFF` (default OFF in CMake; build complexity). For personal offline use, **pin 1.28.0** as primary runtime candidate after Phase 5 API/operator check; if 1.32 features are needed, verify patched manifest/no network. **[V]/[DT]/[PT]**
9. **Private model architecture:** public code repo stays free of restricted weights/assets; keep `ghost_1_256.onnx`, ArcFace/embedding-generation files, and originals in an untracked/ignored local `private-models/` directory outside GitHub. A local Gradle task copies a private model archive into the debug/release APK asset (only locally); first run extracts to private `filesDir/private_models/<version>/` with free-space check, atomic rename, SHA-256 manifest verification, corruption detection and stale-version cleanup; no encryption needed (app sandbox + private devices; encryption adds complexity without real secrecy benefit). Same signed APK transfers to owner's devices via USB/adb/local file manager; no Play/store/host; do not upload private APK to CI artifacts/public releases. **[I]/[PT]**
10. **Sizes/performance:** GHOST fp32 model ~515 MB raw + YuNet 232 KB + embeddings ~55 KB + ORT 1.28 ARM64 native ~28.6 MB uncompressed + app/assets → estimated **~0.55–0.65 GB installed**, with **~1 GB free during first-run extraction** (APK copy + extracted file); source portraits add ~8.9 MB. No Android benchmarks exist: GHOST load/inference latency, peak RAM, thermal stability, and 2–3 GB device viability are **[PT]**. Do not claim acceptable performance until measured. **[V]/[I]/[PT]**
11. **Decision:** **CONDITIONAL GO** for a bounded Phase 5 PoC with explicit conditions (private-only use, GHOST/YuNet personal-use risk acceptance, ORT telemetry-free config, authorized test images, no public weight/APK publishing) and explicit missing evidence/measurements. If the owner requires guaranteed written rights for every dataset/weight or all 27 portraits before any testing, the decision flips to **NO-GO** pending permissions. **[I]**

---

## B. Real project state (re-audited, 2026-12-15)

| Item | Verified state |
|---|---|
| Android Git | `/home/vaca/proyectos/kirkify-android`, `main` at `aa11a9198001517a8f52c0918d1d83db1900c701`; working tree clean before this report; Phases 0–3 implemented; Phase 4 and 4.1 docs only; Phase 5 not started. **[V]** |
| Android architecture | Single module `:app`, Kotlin 2.5.0/Compose BOM 2026.12.00, AGP 9.5.3, JDK 21/JVM 17, `minSdk 26`, `targetSdk 37`; manual DI (`DefaultAppContainer`); OkHttp 5.5.1/serialization still present; `ServerConfig`, `HttpUploadRepository`, `KirkifyApi`, `data/remote`, `core/network` still exist; `UploadRepository`/`ProcessingState` still include remote/upload states; `AndroidManifest.xml` still declares `android.permission.INTERNET`; release base URL empty. **[V]** |
| Android photo flow | Photo Picker/system camera, `AndroidPhotoPreparer` (EXIF upright, HEIC API 28+, max side 2560, JPEG quality ladder ≤10 MiB, metadata stripped, private cache cleanup), preview decoding, no local inference. **[V]** |
| Android 13 effects | `EffectCatalog.all` exact IDs/order: `kirk, beast, tamames, speed, willyrex, netanyahu, vegeta777, vinicius, yamal, rosalia, elonmusk, rubius, listo`. UI uses original procedural `FaceMark` artwork, not portraits. Strings/About still describe **remote server processing** (“Processed on a remote server”, “Upload arrives in Phase 4”, “The server does the face swapping; no model weights are bundled”). Placeholder “Process with `<effect>` · PHASE 4”. **[V]** |
| ADRs / reports | `docs/PHASE4-FEASIBILITY-REPORT.md` and `docs/PHASE4.1-MODEL-LEGAL-REVIEW.md` present; ADRs 0001–0014 present, ADR-0003 still “Keep processing remote”; ADR-0005 no fake processing; ADR-0006 security/unsigned release; ADR-0013/0014 photo prep/temp lifecycle. No new ADRs for 4.2 implemented. **[V]** |
| Original web repo | `/home/vaca/proyectos/kirkify.me-main` at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`, clean, untouched. **[V]** |
| 13-effect source assets | 27 JPEGs across 13 directories total 8,877,294 bytes (counts: kirk 3, beast 3, tamames 1, speed 3, willyrex 5, netanyahu 3, vegeta777 1, vinicius 3, yamal 1, rosalia 1, elonmusk 1, rubius 1, listo 1); 13 thumbnails total 125,360 bytes; worker chooses one random source per request and applies it to all target faces; no per-request randomness in Android yet. **[V]** |
| Prior CI | Run 49569564106 (Phase 4.1 commit) passed; report-only change. **[V]** |
| Current phase | Only this report is to be added; no weights/images/deps/config touched; Phase 5 remains unstarted. **[V]** |

**Important:** the current repository's public docs/strings still describe a remote server and `INTERNET` permission. That is implementation from Phases 1–3 and must be reworked only in a future implementation phase; Phase 4.2 does not change it. The new personal-use requirements supersede ADR-0003 conceptually, but no code/doc history is overwritten.

---

## C. New personal-use scope

**Definitive requirements (from owner):**
1. Native Android Kotlin + Jetpack Compose.
2. All face processing on-device.
3. Works without Internet, including first launch.
4. No servers/VPS/hosting/external APIs/recurring payments.
5. No photos uploaded anywhere.
6. Models available from APK install; no downloads on first use.
7. Install on several of the owner's own Android devices.
8. APK transferable between the owner's devices.
9. Keep 13 original effects if viable.
10. Public code repo may remain; weights/assets that must not be redistributed stay outside GitHub.
11. Private/personal use only; no commercial/public distribution.

**Analytical rules applied:**
- **Private personal, multiple own devices** is not the same as commercial/public distribution; noncommercial licences and private-copy provisions are considered rather than automatically rejecting them. **[I]**
- **Noncommercial ≠ unrestricted personal use:** clauses such as "non-commercial research purposes only" (InsightFace, CelebA) or "academic usage only" (WFLW) may exclude personal entertainment or hobby use; absence of a prohibition is not permission. **[DT]/[I]**
- **Code licence ≠ weight licence ≠ dataset licence:** each layer is evaluated separately. **[DT]**
- **No public redistribution:** transferring a private APK containing a restricted weight to the owner's own devices is still copying; whether it is permitted depends on the specific licence terms (Apache/MIT/CC NC/SA/ND, custom OpenRAIL). The design keeps such weights out of GitHub and avoids public endpoints; this reduces exposure but does not create a licence grant. **[I]**
- **Personal-use classification legend** (applied per model): **APTO PARA USO PERSONAL** (clear personal-use permission), **APTO CON CONDICIONES** (viable for private personal use under stated conditions/interpretations, with residual uncertainty), **NO APTO** (licence/restriction or technical fit blocks), **NO VERIFICADO** (permission cannot be demonstrated from primary evidence). **[I]**

---

## D. GHOST review (`ai-forever/ghost`, formerly `sberbank-ai/sber-swap`)

### D.1 Code and weights

| Aspect | Finding | Evidence / certainty |
|---|---|---|
| Repo/root licence | Apache License 2.0; GitHub license `apache-2.0`; `sberbank-ai/sber-swap` resolves to same repo/license hash. | **[DT]/[V]** |
| Maintainer model licence statement | Issue #88 “what is a model license?” (2024-01-15), collaborator/author `AlexanderGroshev`: “The model license is Apache 2.0. Commercial use is permitted under the Apache 2.0 license.” | **[DT]** |
| NVIDIA-derived code in repo | At least 9 files under `models/` have header: “Copyright (C) 2019 NVIDIA Corporation… Licensed under the CC BY-NC-SA 4.0 license”: `models/networks/{__init__,architecture,base_network,discriminator,encoder,generator,loss,normalization}.py`, `models/pix2pix_model.py`. Issue #88 2024-01-17 comment asked about this conflict; no maintainer answer found. CC BY-NC-SA 4.0 summary/legalcode: allows Share/Adapt for NonCommercial purposes with Attribution and ShareAlike; private personal noncommercial use fits NC, but relatives/attribution/ShareAlike apply if sharing adapted code/weights; unclear whether trained weights are Adapted Material. | **[DT]/[PT]** |
| Weights release | `sber-swap-v2.0`: `G_unet_1block.pth` 513,995,014; `G_unet_2blocks.pth` 737,523,486; `G_unet_3blocks.pth` 961,051,894; D models 133,868,073 each. `arcface` release (“InsightFace arcface model”): `backbone.pth` 261,223,796 + `iresnet.py`; `antelope` release (“detection insightface model”): `glintr100.onnx` 260,665,334, `scrfd_10g_bnkps.onnx` 16,923,827; `awl_detector/WFLW_4HG.pth` 193,670,248; `super-res/10_net_G.pth` 289,322,632; `2d106det` committed in `coordinate_reg/model/`. | **[DT]/[V]** |
| Private copies on own devices | Apache-2.0 grants reproduction/distribution/derivative rights (with notice); CC BY-NC-SA permits noncommercial reproduction; private APK copies among owner's own devices are not "Share" to public under CC definition (“provide material to the public”), so personal use is compatible with noncommercial branch if no public sharing/commercial use. Dataset/third-party limits still apply. | **[DT]/[I]** |
| Modification/conversion/quantisation | Apache-2.0 and CC BY-NC-SA both permit format conversion/modification for private noncommercial use (with notices/attribution; ShareAlike if applicable). No permission needed for private format conversion under those terms; keep converted files private. FaceFusion-converted ONNX has separate converter terms (§D.3). | **[DT]/[PT]** |
| Essential requested conditions | Keep private; no public APK/weights; no commercial/public outputs; retain Apache-2.0/NVIDIA CC BY-NC-SA notices and attributions; do not include ArcFace/antelope/WFLW artifacts in public repo; keep source portraits private/cleared; no claim of public/commercial clearance. | **[I]**

### D.2 Training data (detailed in §F)

- **VGGFace2:** authors' Habr article says main dataset; archived 2020 page: commercial/research under CC BY-SA 4.0, copyright remains original owners; archived `licence_vggface2.txt`: CC BY 4.0, same conditions for modification/redistribution; current page removed downloads/licence. Attribution/citation required; ShareAlike ambiguity for adapted weights; personal use compatible with either license (attribution if subject to terms). **[DT]/[PT]**
- **CelebA-HQ:** Habr article says used 30,000 high-quality images (≥250×250); official CelebA terms: “non-commercial research purposes only… not to reproduce, duplicate, copy, sell, trade, resell or exploit for any commercial purposes, any portion of the images and any portion of **derived data**… not to further copy, publish or distribute any portion of the CelebA dataset.” Private noncommercial owner use fits "non-commercial", but “research purposes only” and “derived data” applicability to weights are unclear; keep private, no sharing. **[DT]/[PT]**
- **WFLW / eye loss:** GHOST `download_models.sh` downloads `WFLW_4HG.pth` (AdaptiveWingLoss; code repo Apache-2.0, pretrained weights Google Drive with no separate licence stated). GHOST issue #26 (2022-03-16 maintainer) says second training stage set eye loss `--weight_eyes 1200`; archived WFLW page (2021) says “**Download (Academic usage only)**.” Whether personal non-academic hobby use is covered by the model's Apache statement or dataset's academic-only wording is **NO VERIFICADO/ambiguous**. **[DT]/[PT]**
- **InsightFace ArcFace / Antelope:** release bodies call them InsightFace models; InsightFace README/model zoo: all models/training data non-commercial research purposes only; contact licensing. Issue #25 asks ArcFace training dataset (no reply); issue #88 ArcFace question (no reply). Private use for precomputing embeddings is low-exposure but not a clear permission; do not ship them. **[DT]/[PT]**

### D.3 FaceFusion GHOST ONNX conversion

- FaceFusion docs “Licenses” page lists: **GHOST — Vendor ai-forever, Converter netrunner.exe, License Apache 2.0**; ArcFace — InsightFace/Non-Commercial; CrossFace — FaceFusion/OpenRAIL-M; FaceFusion itself under **OpenRAIL-AS**; repo `LICENSE.md` contains only “OpenRAIL-AS license / Copyright (c) 2026 Henry Ruhs.” with no further terms in that file. **[DT]/[V]**
- Asset `ghost_1_256.onnx` 514,902,950 bytes, hash file `53447f7f`; converted derivative of original `G_unet_1block.pth`. For private personal use, the upstream model statement Apache-2.0 + noncommercial personal use make private conversion/use plausible, but the exact converter/FaceFusion terms and whether converted weights preserve all upstream obligations are **APTO CON CONDICIONES / NO VERIFICADO** for public distribution. Keeping the file private and recording SHA/source is essential; self-converting original release locally avoids relying on FaceFusion's unspecified OpenRAIL-AS terms. **[DT]/[PT]**

### D.4 GHOST classification

**APTO CON CONDICIONES for strictly private personal use** of the generator (`G_unet_1block.pth` / `ghost_1_256.onnx`) on owner's own devices, **provided**:
- no public/commercial use or public APK/weights publication;
- no third-party ArcFace/Antelope shipment; source embeddings precomputed privately and documented;
- notices/attribution for Apache-2.0, NVIDIA CC BY-NC-SA, VGGFace2 citation/attribution, WFLW/CelebA source references maintained in private/credits;
- owner acknowledges unresolved “research/academic only” dataset interpretations and NVIDIA code/Apache conflict; if strict certainty is required, obtain written clarification from GHOST authors and/or classify generator **NO VERIFICADO** (not legal authorization).

---

## E. InsightFace / inswapper review

| Model/component | Code licence | Weight/licence text | Personal-use analysis | APK / multiple own devices | Classification |
|---|---|---|---|---|---|
| `inswapper_128.onnx` (web repo file 554,253,681 bytes, sha256 `e4a3f08c…`) | InsightFace code MIT; web repo code MIT | README: “training data… (and the models trained with these data) are available for **non-commercial research purposes only**”; 2025-11-24: “For inswapper series… contact contact@insightface.ai for licensing”; Model Zoo “ALL models… non-commercial research purposes only”; file downloaded from a third-party UFS URL with hash only **[DT]/[V]** | Noncommercial private use is not clearly “research”; personal face-swap entertainment may be low-risk privately in some jurisdictions, but permission is not demonstrated. Multiple private device APKs are reproduction; no explicit private-copy grant. Do not present as authorized. | Technically ONNX/opset11; original 128×128; if used privately would reproduce original effects most closely, but **NO VERIFICADO** for permission; do not include in public repo/APK distribution. | **NO VERIFICADO** (not approved for default path) |
| `buffalo_l` (`det_10g.onnx` 16,923,827; `w600k_r50.onnx` 174,383,860; other 3 files 150 MB unused) | InsightFace code MIT | InsightFace Model Zoo all models non-commercial research only; 2025-11-24 contact for buffalo_l licensing **[DT]** | Same “research only” ambiguity; not needed when using YuNet + precomputed embeddings. | Do not bundle; replacing detector removes need. | **NO VERIFICADO** |
| ArcFace `backbone.pth` (GHOST release 261,223,796) | InsightFace-derived `iresnet.py`; release body “InsightFace arcface model” | InsightFace model policy non-commercial research only; issue #25/#88 unanswered **[DT]** | Needed offline only to compute source identity embeddings for GHOST effects; private local execution is noncommercial but not clearly permitted; outputs/derivative status unresolved. Keep out of public repo/APK; document/condition. | Do not ship in APK; precompute 27 embeddings (512-d float; ~55 KB) privately; if owner requires clean rights, obtain InsightFace permission or classify **NO VERIFICADO**. | **NO VERIFICADO / APTO CON CONDICIONES only as private build-time tool under owner risk** |
| Antelope (`glintr100.onnx`, `scrfd_10g_bnkps.onnx`) | InsightFace-style wrapper | InsightFace model policy non-commercial research only **[DT]** | Not required; use YuNet instead. | Exclude entirely. | **NO APTO / NO VERIFICADO** (not needed) |
| FaceFusion `crossface_ghost.onnx` (22,083,800) | FaceFusion code OpenRAIL-AS/OpenRAIL-M CrossFace | Docs: CrossFace converter FaceFusion, License OpenRAIL-M; converter needed only if using FaceFusion's ArcFace w600k embeddings rather than GHOST's own ArcFace. **[DT]** | Avoid by precomputing embeddings with GHOST-compatible ArcFace directly; no CrossFace needed. | Exclude. | **APTO CON CONDICIONES only if used privately**; prefer avoid |

**InsightFace practical conclusion:** for the new private scope, `inswapper_128` is *technically* the closest match to the original web pipeline, but textually its licence is research-only and provenance is third-party re-hosted. The honest classification is **NO VERIFICADO**, not “personal use automatically allowed.” If the owner wants to prioritize original fidelity and accepts private personal-use ambiguity, that is a separate owner risk decision; the recommended workflow below uses GHOST instead because its maintainer explicitly stated Apache-2.0 model licensing. **[DT]/[I]**

---

## F. Weights and datasets review (personal-use conditions separated)

| Weight / dataset | Role | Licence / terms evidence | Personal-use condition / exactly what remains unclear |
|---|---|---|---|
| GHOST `G_unet_*` / `ghost_*_256.onnx` | Swap model | Root Apache-2.0; maintainer issue #88 says model Apache-2.0/commercial permitted **[DT]** | Dataset/NVIDIA-code/third-party limitations below; keep private/no public distribution; unclear whether Apache statement covers release assets arising from mixed CC BY-NC-SA code and dataset-derived weights. |
| NVIDIA-derived GHOST code | Generator/discriminator architecture | 9 files CC BY-NC-SA 4.0 **[DT]** | Noncommercial private use/adaptation allowed with attribution/ShareAlike; unclear whether ONNX weights are “adapted material”; private conversion/use fits personal noncommercial branch. |
| GHOST Conv/encoder/etc other code | Model code | Apache-2.0 root, except NVIDIA files above; third-party `apex` files own license **[DT]** | Keep root LICENSE and NVIDIA notices; private modifications must preserve notices; public code repo with derived NVIDIA files would need CC BY-NC-SA compliance or avoid publishing those files. |
| **VGGFace2** | Training data (main) | Archived 2020 page: commercial/research **CC BY-SA 4.0**; archived `licence_vggface2.txt`: **CC BY 4.0**, conditions for modification/redistribution; copyright remains original owners; current page removed downloads/terms **[DT]** | Attribution/citation required; SA applicability to weights unclear; personal private use compatible with both licenses; do not redistribute dataset images. |
| **CelebA-HQ** | Training data (30k images per Habr) | Derived from CelebA; official CelebA agreement: **non-commercial research purposes only**, no commercial exploitation of images or **“any portion of derived data”**, no further copy/publish/distribute dataset **[DT]** | Personal noncommercial owner use fits noncommercial branch, but “research purposes only” and whether model weights/embeddings are derived data remain unclear; keep model private, no sharing; if strict, obtain clarification. |
| **WFLW** | Eye-loss training data (maintainer issue #26 says second stage used eye loss; `WFLW_4HG.pth` downloaded) | Archived WFLW page: **Download (Academic usage only)**; AdaptiveWingLoss code Apache-2.0; pretrained WFLW_4HG weights Google Drive no separate terms; current page redirects/404 **[DT]** | Personal hobby not clearly “academic”; unclear whether trained GHOST weights incorporate WFLW-derived model/weights; private use only; do not bundle WFLW/AWL checkpoint; condition/uncertainty. |
| **FFHQ** | Sometimes mentioned by users; not stated by GHOST authors' Habr article | No evidence GHOST training used FFHQ; issue #26 user asked a combination, no maintainer answer **[DT]/[NV]** | Not assumed; if used, FFHQ has its own noncommercial/CC-BY-NC-SA dataset terms; mark unknown. |
| **InsightFace ArcFace / Antelope** | Identity embedding/loss + optional detector | InsightFace README/model zoo: all models/training data **non-commercial research only**; contact for licensing **[DT]** | Do not ship; private offline embedding precompute is noncommercial but research-only wording unresolved; antelope unused. |
| **WIDER FACE** | YuNet / CenterFace / Ultra-Light training data | Official WIDER FACE page: **CC BY-NC-ND** **[DT]** | Private noncommercial use allowed; ND allows private technical modification but not sharing adapted material; keep any modified/quantised detector private; attribution required; whether model weights are derivative is legally untested. |
| **YuNet model files** | Detector | OpenCV Zoo model dir: all files **MIT**; source commit MIT/current BSD-3-Clause **[DT]/[V]** | MIT permits private/any use/copy with notice; keep MIT notice; dataset caveat above. |
| **MediaPipe BlazeFace/FaceLandmarker** | Detector/landmarks alternative | Model cards **Apache 2.0**; HF litert-community tags apache-2.0; BlazeFace card says trained/evaluated on **consented images** captured via mobile AR app; FaceMesh V2 card Apache-2.0 **[DT]** | Apache permits private/any use with notice/patent terms; cleanest dataset provenance found; runtime privacy/telemetry/minSdk issues in tasks-core need handling. |
| **CenterFace** | Detector alternative | Repo MIT; ONNX weights committed under MIT repo (7,305,118–7,532,772 bytes) **[V]/[DT]** | MIT code/weights in repo; training WIDER FACE CC BY-NC-ND caveat same as YuNet; private use fine with notices. |
| **Ultra-Light face detector** | Detector alternative | Repo MIT; WIDER FACE trained/pre-trained weights in repo/MNN/Caffe; ~1.04–1.11 MB; **no 5 facial landmarks** **[DT]/[V]** | MIT; needs separate landmark model for alignment; WIDER caveat; not preferred. |
| **MTCNN (ipazc)** | Detector+5 landmark alternative | Repo MIT; weights committed (`pnet/rnet/onet.lz4` ~2 MB) under MIT repo; original weights kpzhang93 MIT? original repo license not verified; TensorFlow dependency **[DT]/[PT]** | Weight/dataset provenance partly unclear; conversion to ONNX/TFLite needed; cascade slower/complex; not preferred. |
| **MediaPipe tasks-core runtime** | Runtime if MediaPipe detector used | Apache-2.0 POM; contains `RemoteLoggingClient` + `com.google.android.datatransport:transport-*`; Native libs huge; latest minSdk 28; AAR size 34,908,200 **[V]/[DT]** | Needs telemetry/network audit/removal; violates minSdk26 for latest unless older version or minSdk bump; not preferred vs ORT/YuNet. |
| **SimSwap / FaceDancer / REFace etc.** | Swap alternatives | See §G | Noncommercial/restricted/heavy; not primary. |
| **Effect portrait files** | 13 effects source | No source/licence; README Beast note; EXIF details §I **[V]** | All **NO VERIFICADO**; private local retention is owner decision/risk; do not publish to public repo. |

---

## G. Face-swap alternatives (broader research)

All candidates evaluated for **personal private use**, practical Android ARM64 CPU feasibility, size, ONNX/conversion, quality and restrictions. No new weights downloaded; sizes from release docs/API/README.

| Model / author | Code licence | Weight licence / personal use | Restrictions | Format / real size | Android CPU / conversion | Quality / maintenance | Personal-use verdict |
|---|---|---|---|---|---|---|---|
| **GHOST 1-block / ai-forever** (`G_unet_1block.pth`, `ghost_1_256.onnx`) | Apache-2.0 + NVIDIA CC BY-NC-SA files; Apache-2.0 model statement issue #88 **[DT]** | Maintainer: Apache-2.0, commercial permitted; private personal use fits noncommercial branches; dataset/WFLW/CelebA ambiguity **[DT]/[PT]** | No public/commercial sharing; keep weights private; notices/attributions; dataset terms unresolved | PyTorch 513,995,014 / ONNX 514,902,950; 256×256 crop + 512-d embedding; template arcface_112_v1 | ONNX ops not inspected yet **[PT]**; 515 MB fp32 likely heavy; no Android benchmark; CPU ORT path planned | IEEE Access 2022; strong 256px quality relative to 128px; repo last push 2025 | **APTO CON CONDICIONES (private) — primary candidate** |
| **inswapper_128 / InsightFace** | MIT code | Non-commercial research only; licensing contact **[DT]** | Research-only wording; third-party host; no public/commercial | ONNX 554,253,681; 128×128 + 512 emap; known opset11 | Technically portable via ORT if licensed; 128px lower detail; no Android run | Original web model; mature; but permission unclear | **NO VERIFICADO** (original fidelity fallback only at owner risk) |
| **SimSwap / neuralchen** | CC BY-NC 4.0; README “technical and academic use only” **[DT]** | CC BY-NC allows noncommercial adaptation/sharing with attribution; README narrows to technical/academic; checkpoints via Google Drive / 512 release no separate weight terms; needs InsightFace/face-parsing **[DT]** | Noncommercial only; academic wording; dependencies restricted; no commercial | PyTorch/ONNX 256 (~220 MB FP32 FaceFusion `simswap_256.onnx` 220,368,724) / 512 unofficial 239,249,034; template arcface_112_v1; needs ArcFace embedding + FaceFusion converter | ONNX exists; FaceFusion converter OpenRAIL-M/ArcFace NC; Android not benchmarked; CPU plausible at 256 but unverified | GAN 2020, older artifacts/quality; repo active historically | **NO VERIFICADO / NOT RECOMMENDED** for private default; possible noncommercial personal research fallback but academic-only README and dependencies |
| **BlendSwap / mapooon** (FaceFusion) | N/A / converter netrunner.exe | FaceFusion docs: BlendSwap Non-Commercial; original repo not found **[DT]/[NV]** | Non-commercial; source/weights terms unclear | ONNX 1,661,432,957 bytes (>1.6 GB); template ffhq_512; takes source image directly (no embedder) | ONNX exists but huge; likely Android RAM/storage impractical **[I]** | Not practical | **NO APTO** (size/practicality; licence conditional) |
| **UniFace / xc-csc101** | No LICENSE file found in repo; no explicit code licence **[NV]** | README links Google Drive weights; FaceFusion docs License: None **[DT]/[NV]** | Unknown; CelebA-HQ/VoxCeleb2 data; StyleMapGAN/pSp code sources **[DT]** | PyTorch; FaceFusion `uniface_256.onnx` 406,964,143; takes source image directly; no embedder needed | ONNX exists; 407 MB; no Android test; dependency/terms unknown | ECCV 2022; code/weight licence missing | **NO VERIFICADO** (unknown licence; not recommended) |
| **HyperSwap / FaceFusion** (`hyperswap_1a/b/c_256`) | FaceFusion OpenRAIL-AS | FaceFusion docs: ResearchRAIL; 402,742,682 bytes each; fp16 ONNX; template arcface_128 **[DT]** | ResearchRAIL terms not fully published; research-oriented; likely no commercial/public | 3 × 402,742,682 bytes; fp16; 256 crop + embedding | ONNX exists; no Android benchmark; 402 MB | 2025; newer model, quality claims unverified | **NO VERIFICADO** (research licence terms; not primary) |
| **AlphaFace / andrewyu90** | MIT code; arXiv 2601.16429 **[DT]** | Weights Google Drive-only; no weights licence file; FaceFusion docs: AlphaFace Non-Commercial, converter FaceFusion **[DT]/[NV]** | Weight permission missing; noncommercial label | PyTorch + FaceFusion `alphaface_256.onnx` 555,624,110; 256 crop + embedding; real-time GPU claim | No Android/ONNX benchmark found; 555 MB; conversion exists but quality on ARM CPU pending | 2026 research; promising speed claim but unverified | **NO VERIFICADO** (weights unclear) |
| **FaceDancer / felixrosberg** | CC BY-NC-SA 4.0 **[DT]** | Repo CC BY-NC-SA 4.0; HF gated terms prohibit commercial use of weights **and produced images**; access requires approval/citation **[DT]** | Noncommercial only; gated access; citation; no commercial outputs; HF access approval required | TensorFlow `.h5` configs A–E, 256/512-ish; needs ArcFace-Res50 (HF MIT) + RetinaFace; no official ONNX found | TF→ONNX conversion nontrivial; heavy; no Android evidence | WACV 2023; high quality claim; old TF stack | **APTO CON CONDICIONES legales (noncommercial, gated approval), NO APTO práctico Android** |
| **REFace / Sanoojan** | MIT code **[DT]** | README notes Paint-By-Example CreativeML OpenRAIL-M restrictions; trained on CelebAMask-HQ non-commercial **commercial use strictly prohibited**; diffusion model **[DT]** | Noncommercial only; RAIL use restrictions; heavy diffusion/Stable Diffusion v1-4 base; FFHQ/CelebA data | Diffusion `.ckpt` (`last.ckpt` on HF); no mobile ONNX; GB-scale multi-step | Not feasible on ARM64 CPU phone **[I]** | WACV 2025 high quality; GPU diffusion | **NO APTO** for practical mobile (even though noncommercial personal wording not commercial) |
| **DreamID-V / ByteDance** | Apache-2.0 repo metadata **[DT]** | HF model card tag apache-2.0; depends on Wan2.1-T2V-1.3B + DWPose/YOLOX; base model licence separate **[DT]/[PT]** | Huge diffusion video; external base model/data terms; GPU required | Diffusion transformer (1.3B+), multi-GB; GPU/multi-step scripts | Not CPU/mobile feasible **[I]** | ECCV 2026 oral; high quality video | **NO APTO** (size/compute; not mobile) |
| **MobileFSGAN / HoiM** | MIT **[DT]** | Only `params/RGB_model_mobilefacenet.pth` 4,936,677 bytes (identity helper borrowed from InsightFace_PyTorch); no swap generator weights released **[V]** | Identity helper provenance unclear; no generator | Code only; paper claims 10.2+4.9 MB PyTorch / 15 MB CoreML | No usable swap model | ICME 2022; incomplete | **NO APTO** (no weights) |
| **MobileFaceSwap / Seanseattle** | Apache-2.0 repo metadata **[DT]** | README “Code will be released soon”; no code/weights **[V]** | N/A | None | None | AAAI 2022 stub | **NO APTO** (no artifact) |
| **StyleSwap / Seanseattle** | Apache-2.0 metadata **[DT]** | README “Code will be released soon”; skeleton repo **[V]** | N/A | None | None | ECCV 2022 no release | **NO APTO** (no weights) |
| **SimSwapPlus / neuralchen** | Apache-2.0 metadata **[DT]** | Supplementary material only; no code/weights released **[V]** | N/A | None | None | Not usable | **NO APTO** |
| **Hugging Face copies claiming Apache/MIT** (`Jonny001/Face-swapper-128`, `shizuka2000/faceswap`, `yusiff/FaceSwap_V1_Model`, `foduucom/Headshot_Generator-FaceSwap`, `ModernoTech/FaceSwap-Models`, etc.) | Uploader tags/README claims **[DT]** | Files are `inswapper_128.onnx`, `arcface_w600k_r50.onnx`, `retinaface_10g`, `hyperswap`, etc.; uploader cannot relicense upstream restricted models; ModernoTech core inputs/size match InsightFace/inswapper **[V]/[DT]** | Invalid/inconsistent reuploads; no upstream permission | ONNX copies ~277–555 MB | Technically ONNX; licence invalid/unverified | Reuploads/rebrands | **NO APTO / NO VERIFICADO** (do not use as licence authority) |
| **Traditional 3D/OpenCV/dlib swaps** | MIT examples; per-miss model terms | No neural general swap weights; dlib predictor/WFLW-type training terms need check **[PT]** | Not equivalent identity transfer | Small C++/OpenCV/dlib | Runs on Android in principle; poor occlusion/pose/lighting; not 13 original effect fidelity | Mature simple warps | **NO APTO as primary** (quality/effect expectation fails; possible toy fallback only) |

**Alternative conclusion:** GHOST 1-block remains the only practical private personal-use neural swap candidate with a direct model Apache-2.0 statement and existing ~515 MB ONNX. `inswapper_128` is technically closest to the original but permission is **NO VERIFICADO**. Others are noncommercial-heavy/restricted, weight-unreleased, unlicensed, huge, or diffusion-only.

---

## H. YuNet and alternative face detectors audit

| Detector | Code licence | Model/weight licence | Training data / terms | Personal use / 5 landmarks / alignment | Android + CPU | Accuracy / multi-face / limitations | Verdict |
|---|---|---|---|---|---|---|---|
| **OpenCV Zoo YuNet** | Source commit MIT; current train repo BSD-3-Clause; OpenCV Zoo root Apache-2.0 **[DT]** | Model directory README/LICENSE explicitly **MIT** for all files; ONNX files verified 232,589 / 229,738 bytes, opset11, 53,121 params, 52 conv/relu/etc, 12 outputs incl. 5 landmark pairs **[V]/[DT]** | **WIDER FACE** official licence CC BY-NC-ND; train set relabelled using InsightFace RetinaFace (source README) **[DT]** | Personal noncommercial private use fits MIT + private NC-ND use if dataset terms apply; no public sharing of adapted model; direct 5 keypoints → alignment simple; 3 templates/affine warp | Tiny ORT model (ONNX) + same ORT runtime; Android not yet benchmarked **[PT]**; 640×640 fixed or dynamic input; CPU expected fast; multi-face NMS top-N straightforward | Documented WIDER val AP 0.8844/0.8656/0.7503; model card notes faces ~10–300 px due training; direct 5 points; active 2026 model | **APTO CON CONDICIONES — primary detector** |
| **MediaPipe BlazeFace short/full range + FaceLandmarker** (Google) | Apache-2.0 MediaPipe repo/build **[DT]** | Model cards explicitly **Apache 2.0**; HF litert-community tags apache-2.0; short-range 229,746 B, full-range 1,083,786 B, FaceLandmarker bundle 3,758,596 B **[DT]/[V]** | Short-range card: trained/evaluated on **consented images captured via mobile AR app**; FaceMesh V2 card Apache 2.0; front-camera video domain; no WIDER NC-ND caveat found **[DT]** | Apache permits personal/private; BlazeFace gives **6 keypoints** (only one mouth point) not direct 5-point swap template; FaceLandmarker gives 478 landmarks → derive 5 alignment points (medium complexity + validation) | Official Android MediaPipe Tasks; `tasks-vision` AAR 459,594 B (1.4.0) + `tasks-core` AAR 34,908,200 B (ARM64 JNI 17,020,632 B); latest tasks-core **minSdk 28** > app 26; CPU/GPU/XNNPACK; contains `RemoteLoggingClient` + Google `datatransport` (privacy/telemetry audit required; app must strip/disable and no INTERNET permission) **[V]/[DT]** | Card claims ~275 FPS short-range Pixel2 CPU/XNNPACK; docs Pixel6 2.94ms CPU; optimized for selfie/front camera up to ~2–5 m, not group/wild photos; max ~10 detections; FaceLandmarker 478 landmarks; no Android app benchmark here **[DT]/[PT]** | **APTO CON CONDICIONES (model/dataset clean; heavier runtime + telemetry/minSdk work)** — fallback if WIDER NC-ND provenance unacceptable |
| **CenterFace** (`Star-Clouds/CenterFace`) | MIT repo **[DT]** | ONNX weights committed in MIT repo: `models/onnx/centerface.onnx` 7,532,772 B / `centerface_bnmerged.onnx` 7,304,518 B; root LICENSE MIT covers repository (weight-specific statement absent) **[V]/[DT]** | WIDER FACE training; labels/RetinaFace comparison; official page still CC BY-NC-ND **[DT]** | Similar WIDER caveat; outputs boxes + 5 landmarks (code decodes 10 lm coords) **[V]** | ONNX works with ORT; 7.3 MB; last push 2021; CPU latency only GPU table in README (5.5 ms RTX2080TI) — Android unmeasured **[PT]** | README WIDER val 0.935/0.924/0.875 (multi-scale/flip) vs YuNet single-scale; older inactive; larger than YuNet | **APTO CON CONDICIONES** (MIT repo/weights; WIDER caveat; inactive; backup) |
| **Ultra-Light-Fast-Generic-Face-Detector-1MB** (Linzaer) | MIT **[DT]** | Pre-trained ONNX/models in repo/MNN/Caffe; MIT repo; ~1.04–1.11 MB FP32 (int8 ~300 KB) **[DT]** | Trained on cleaned WIDER FACE labels via RetinaFace **[DT]** | WIDER caveat; **no facial landmarks** → needs separate 5-point landmark detector/alignment; extra model/licence work **[DT]** | ONNX export provided; very small/fast CPU; Android not benchmarked **[PT]** | WIDER val single-scale 0.787/0.698/0.438 (RFB 320) / 0.855/0.822/0.579 (640); weaker than YuNet; alignment difficulty high | **APTO CON CONDICIONES but NOT PREFERRED** (no landmarks) |
| **MTCNN (`ipazc/mtcnn`)** | MIT repo **[DT]** | Weights committed (`pnet/rnet/onet.lz4`, ~2.08 MB total) under MIT repo; README references original kpzhang93 MTCNN weights; original weight/data licence not separately verified **[V]/[PT]** | Training datasets (WIDER FACE/CelebA/etc.) not documented in README; original MTCNN research terms unclear **[PT]** | Private personal use likely okay under repo MIT for code/weights, but weight provenance uncertain; gives 5 landmarks | TensorFlow library originally; conversion to ONNX/TFLite needed; multi-stage cascade slower/more complex; Android integration not demonstrated **[PT]** | Older accuracy; 3 cascaded networks + NMS; CPU latency higher than single-shot; maintained 2024 | **APTO CON CONDICIONES / NO VERIFICADO for provenance; not preferred** (conversion + extra runtime) |

**Detector conclusion:** For private personal use, **YuNet is the best practical fit** for the existing ONNX Runtime architecture: smallest/simplest ONNX, direct 5 landmarks, active, MIT model-file licence, private-use conditions for WIDER FACE. **MediaPipe FaceLandmarker** is the best-licensed alternative with cleaner consent-based training provenance, but requires a second runtime (large native libs, latest minSdk 28 vs app 26) and telemetry/privacy work plus 478→5 landmark mapping; it is a fallback/Phase 6 option, not the simplest Phase 5 detector. CenterFace is a plausible second ONNX option with MIT repo and 5 landmarks, but larger, older/less maintained and same WIDER caveat.

---

## I. 27-portrait audit

**Method/results verified in Phase 4.1, re-checked 2026-12-15:** 27 JPEGs across 13 effect directories, total **8,877,294 bytes**; 13 thumbnails **125,360 bytes**. All 27 are photographic portraits of real people (visual inspection; identities not externally authenticated). No source URL, photographer licence, subject consent/model release, or attribution manifest exists in the repo. EXIF/XMP remains in some files; `kirk_0.jpg` EXIF Artist/Copyright `Gage Skidmore` (Canon EOS 5D Mark IV, Photoshop, GPSInfo); `willyrex_1.jpg` XMP creator `Picasa`; `yamal_0.jpg` Canon EOS R6m2 no author; `elonmusk_0.jpg` Canon EOS 5D Mark III/Photoshop no author; others no provenance metadata. Only README statement: `beasts/*.jpg` from Wikimedia Commons (CC BY-SA) requiring attribution, with no file pages/authors/versions recorded. **[V]/[DT]**

| Effect | Source files (bytes; W×H; added commit) | Provenance evidence | Private personal-use status |
|---|---|---|---|
| `kirk` | `kirk_0.jpg` 3,951,927; 2454×3274; `a27d475`; `kirk_1.jpg` 15,709; 474×355; `kirk_2.jpg` 33,741; 474×553 | EXIF `Gage Skidmore` on 0; others unsourced | **NO VERIFICADO** |
| `beast` | `beast_0.jpg` 651,498; 2136×2847; `beast_1.jpg` 122,287; 838×1017; `beast_2.jpg` 55,347; 534×712; `ed8236c` | README Wikimedia CC BY-SA claim only; no pages/authors/versions | **NO VERIFICADO** |
| `tamames` | `tamames_0.jpg` 71,291; 700×875; `1f878b3` | No source/licence metadata | **NO VERIFICADO** |
| `speed` | `speed_0.jpg` 217,783; 800×1200; `speed_1.jpg` 213,601; 800×1200; `speed_2.jpg` 192,271; 800×1200; `544a514` | No metadata | **NO VERIFICADO** |
| `willyrex` | `willyrex_0.jpg` 507,523; 1080×1350; `a3edcf7`; `willyrex_1.jpg` 211,865; 990×557; `willyrex_2.jpg` 123,619; 640×640; `willyrex_3.jpg` 66,379; 1200×675; `willyrex_4.jpg` 232,401; 1920×1080; `b0eba76` | `willyrex_1` XMP creator Picasa/Photoshop 2019; no licence | **NO VERIFICADO** |
| `netanyahu` | 3 files: 187,043 (883×1200), 179,114 (900×1200), 175,335 (824×1200); `8ded412` | No metadata | **NO VERIFICADO** |
| `vegeta777` | 166,023; 960×1200; `cc5aad8` | No metadata | **NO VERIFICADO** |
| `vinicius` | 170,195 (800×1200), 184,432 (835×1200), 265,058 (800×1200); `cc5aad8` | No metadata | **NO VERIFICADO** |
| `yamal` | 128,600; 558×783; `4958789` | Canon EOS R6m2/2025 date; no author | **NO VERIFICADO** |
| `rosalia` | 575,558; 1280×2117; `4958789` | No metadata | **NO VERIFICADO** |
| `elonmusk` | 123,139; 377×503; `4958789` | Canon/Photoshop metadata; no author | **NO VERIFICADO** |
| `rubius` | 17,617; 380×507; `4958789` | No metadata | **NO VERIFICADO** |
| `listo` | 37,938; 540×360; `d06d0cc` | Commit says provided `listo.png`; no source/licence | **NO VERIFICADO** |

**Private-use assessment:** For purely private local use on the owner's own devices, keeping the original files locally (not in the public repo, not in a distributed app) is the lowest-effort way to preserve the original effect identities, but it still carries copyright/personality-rights risk and may not be covered by a private-use exception in every jurisdiction. This report does **not** instruct copying them to a public repo or public APK. The public Android repo currently does not include them; keep it that way unless rights are cleared. **[V]/[DT]/[PT]**

---

## J. Viability of keeping the 13 effects

**Technical viability:** yes, trivially one pipeline + `EffectSpec` configuration, 13 entries, 27 source embeddings (~55,296 bytes at 512×4 bytes), random one source per request, same source to all target faces; optional local source images/thumbnails add ~8.9 MB + 125 KB. No separate models or duplicate implementations. **[V]/[I]**

**Resource decision per effect (do not automatically replace):**

| Effect | Original assets status | Recommended private personal-use handling |
|---|---|---|
| All 13 | Existing 27 files all **NO VERIFICADO**; no rights manifest | **Option A (preserve originals privately if owner accepts risk):** keep original files outside public GitHub, include only in private local APK; do not publish; record that rights are unverified. **Option B (clean/verify):** for `beast`, identify exact Wikimedia file pages/authors/licences and attribution; for `kirk`, verify claimed Gage Skidmore source/licence; for others obtain photographer/subject permissions or replace. **Option C (replace only unusable):** replace a single unverifiable effect's source faces with owner-created/consented or properly licensed images while keeping effect ID/UI; or **Option D (new owned assets):** create new original/synthetic portraits or use owner/consenting friends' photos (with privacy/consent), preserving effect-slot experience/aesthetic without copying protected photos; may need effect name/identity change if not the original person. **Option E (user/source selfie flow):** let owner supply their own source face per effect slot; preserves app mechanics but not original named identities. |
| `kirk` | 3 photos; `kirk_0` EXIF Gage Skidmore; two unsourced | Verify exact photographer file/licence (Gage Skidmore often publishes CC-licensed photos; exact file still unverified) or keep private/owner risk; replace if needed. |
| `beast` | 3; README claims Wikimedia CC BY-SA | Most plausible to verify via Commons file pages; record authors/licence/attribution; still personality rights review; keep private until verified. |
| `tamames`, `speed`, `willyrex`, `netanyahu`, `vegeta777`, `vinicius`, `yamal`, `rosalia`, `elonmusk`, `rubius`, `listo` | No provenance/licences | Keep private/owner risk, or license/replace individually; do not publish originals; synthetic/owned replacements preserve 13-slot UI but change identities (not original effects). |

**Preserving the 13-effect experience:** The Compose UI, catalog order/IDs/labels, effect contact sheet, random-source behavior, and multi-face pipeline can all remain identical. The only issue is the identity/likeness source assets. A practical private personal-use choice is to keep the 27 originals locally and out of the public repo while explicitly acknowledging they are **NO VERIFICADO**; if the owner wants defensible rights, replace only those that cannot be cleared, or use owned/consented/synthetic images as new effect artwork (which preserves the 13-effect UI experience but not the original named identities). **No images were added/replaced in this phase.** **[V]/[DT]/[I]**

---

## K. ONNX Runtime offline compatibility

### K.1 Versions, artifacts and real sizes (Maven Central, fetched 2026-12-15)

| Version | Release date (Maven) | AAR size | ARM64 `libonnxruntime.so` compressed/uncompressed | Manifest / telemetry | Personal-use/offline suitability |
|---|---:|---:|---|---|---|
| **1.32.0 (latest)** | 2026-11-13 | 59,335,382 B | 13,739,663 / 36,307,784 B | minSdk 24; `INTERNET`, `ACCESS_NETWORK_STATE`; `TelemetryInitializer` provider; 1DS telemetry default on **[V]** | Not acceptable unmodified; only with provider/permissions removed + telemetry disabled + verified |
| 1.31.1 / 1.30.0 / 1.29.0 | 2026-08–11 | 55.1 / 53.0 / 51.9 MB | 1.29: 12,122,455 / 32,120,992 B | Same network permissions/provider/telemetry classes **[V]** | Same; avoid |
| **1.28.0** | 2026-07-27 | **45,634,470 B** | **10,573,089 / 28,637,280 B** | minSdk 24; **no permissions/provider/telemetry classes**; no telemetry strings found in ARM64 lib **[V]** | **Preferred runtime candidate**; API/operator compatibility to validate in Phase 5 **[PT]** |
| 1.27.0 / 1.20.0 | 2026-06 / 2024-10 | 44.5 MB / 27.9 MB | 1.20: 6,283,488 / 17,571,160 B | No telemetry classes/provider; minSdk 24 (1.20 minSdk 21) **[V]** | Older fallback options |

- **ABIs:** 1.32.0 AAR includes `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`; release should ship **arm64-v8a only** (split/filters), x86_64 debug optional. 32-bit armeabi-v7a is memory-risky for a 515 MB model. **[V]/[I]**
- **API 26+:** ORT manifest minSdk 24; docs report tested API 28, may support API 21+; API 26/28 physical/emulator validation pending. **[V]/[DT]/[PT]**
- **Licence:** ONNX Runtime MIT (repo/POM); AAR includes `META-INF/LICENSE-1DS` (Apache-2.0) for telemetry SDK and Microsoft ThirdPartyNotices (334,795 B at repo fetch); include MIT/third-party notices. **[V]/[DT]**

### K.2 Telemetry/network avoidability (verified)

- **1.28.0:** no telemetry classes, no provider/permissions, no telemetry strings in native ARM64 library; MIT licence; best privacy baseline. **[V]**
- **1.32.0 unmodified:** `TelemetryInitializer` ContentProvider auto-runs at app start, creates Java `HttpClient`, reads app/device info including Android ID when enabled, registers network/battery callbacks; native 1DS default enabled (`enabled_{true}`), C API header says telemetry events on by default; endpoint `https://mobile.events.data.microsoft.com/OneCollector/1.0`; session events include model file/name, graph/weight hashes, metadata, EP IDs, hardware info. Declares INTERNET. Not acceptable for this project unmodified. **[V]/[DT]**
- **1.32.0 mitigation options [V/tools]/[PT]:**
  1. In app manifest, remove library-declared provider and permissions with `tools:node="remove"` (`ai.onnxruntime.TelemetryInitializer`, `android.permission.INTERNET`, `android.permission.ACCESS_NETWORK_STATE`); standard Android manifest merge removal documented by Android. On native side `Initialize()` checks `HttpClient_Android::GetClientInstance()` and returns with warning if absent; no Java transport initialized; no logger created; no session events uploaded. Call `OrtEnvironment.getEnvironment().setTelemetry(false)` before creating sessions as defence-in-depth. Verify merged release manifest, no network socket/traffic, no telemetry logs, airplane mode in Phase 5. **[V source]/[PT]**
  2. Or use 1.28.0 (simplest; no telemetry code in package).
  3. Or build custom Android AAR from source with `onnxruntime_USE_TELEMETRY=OFF` (CMake option exists; default OFF in source; build script passes `--use_telemetry` flag; official prebuilt 1.32 has it enabled). Custom build requires Android NDK/CMake/vcpkg-ish toolchain, JNI/Java packaging and maintenance; can also reduce binary size/providers but not required for personal use. Complexity **medium-high [I]**; document build reproducibility if chosen. **[V]/[PT]**
- **Other network libraries:** remove Phase 2 OkHttp/kotlinx.serialization network code/ServerConfig in implementation phase; final manifest zero INTERNET/ACCESS_NETWORK_STATE permissions; no analytics/telemetry/ad SDKs. Do not add MediaPipe in this phase (its tasks-core includes `RemoteLoggingClient` + Google `datatransport`, adding another privacy audit need). **[V]/[DT]**

### K.3 Operators/performance notes

- **YuNet verified graph:** opset 11, 106 nodes, operators 53×Conv, 15×Relu, 4×MaxPool, 2×Resize, 2×Add, 12×Transpose, 12×Reshape, 6×Sigmoid; inputs fixed `[1,3,640,640]` (2023mar) or dynamic H/W (2026may); 12 outputs. CPU EP standard operator kernels expected; Android execution pending. **[V]/[PT]**
- **GHOST `ghost_1_256.onnx`:** ONNX graph/opset/operator list not inspected (weight not downloaded); Phase 5 must inspect file SHA/opset/operators/IO before runtime commit. **[PT]**
- **`inswapper_128` (if ever privately reconsidered):** verified opset 11 standard operators incl. reflect `Pad`; CPU/XNNPACK support theoretical; NNAPI Pad only constant-mode so fallback; no Android run. **[V]/[DT]/[PT]**
- **XNNPACK:** recommended for non-quantised CPU models; supported Conv/Gemm/Resize/MatMul etc.; mixed CPU fallback for other ops; tune threads/spinning per docs; actual GHOST gain unmeasured. **[DT]/[PT]**
- **NNAPI:** deprecated in Android 15; API 27+/recommended 28+; vendor dependent; not required; do not rely on it. **[DT]**
- **Threads/memory:** one swap session, sequential jobs, set intra-op threads empirically, disable spinning for thermal/battery; close Result/tensors/sessions; ORT Java API accepts model path, `byte[]`, `ByteBuffer`; use private file path after extraction. **[V]/[DT]/[PT]**
- **FP16/quantisation:** no official GHOST fp16/int8 file; ORT docs warn CPU ORT lacks float16 ops and quantisation needs calibration/quality checks; do not assume size/speed reduction until tested. **[DT]/[PT]**

---

## L. Private model architecture (public code, private weights)

### L.1 Repo/model separation

- **Public GitHub repo** `/home/vaca/proyectos/kirkify-android` keeps Kotlin/Compose source, tests, docs, build scripts, notices, public UI artwork; it must **not** contain GHOST/InsightFace/ArcFace/portrait files unless separately cleared. **[Requirement]/[V]**
- **Local private model directory** outside git, e.g. `/home/vaca/proyectos/kirkify-private-models/` or `private-models/` ignored in `.gitignore` (Phase 5 implementation will define exact path/build wiring; no changes now). Contains `ghost_1_256.onnx` (or locally converted `G_unet_1block.onnx`), YuNet `.onnx`, source embeddings JSON/bin generated from private source portraits, optional private portrait images/thumbnails, checksum manifest, source/licence notes. **[I]**
- **Build injection:** local Gradle task/property (e.g. `-PkirkifyPrivateModelsDir=/path`) copies only needed files into a build-time generated asset/archive for local builds; if property absent, build produces model-free app/tests (CI remains green and publishes no weights). Never commit private files, APKs with restricted weights, or checksums that leak private content; build-time validation checks required files exist/hash. Public repo can hold a tiny placeholder/synthetic test model? Better tests use mocks/no-op engine; no restricted weights in CI. **No app/CI changes in Phase 4.2.** **[I]/[PT]**

### L.2 Packaging/extraction/integrity/multi-device

- **Included at install:** private APK contains compressed model archive/assets under `assets/` (e.g. `assets/private_models/models_v1.zip` with `ghost_1_256.onnx`, `yunet_2023mar.onnx`, `embeddings.bin`, `manifest.json`). Direct sideload APK has no Play size limit; file is large (~0.5 GB) but owner's own transfer via USB/adb/local file share is offline. No download first use. **[I]**
- **First launch:** show extraction/preparation if not ready; preflight free space (estimate ~1.0–1.1 GB needed: APK installed + extracted model + headroom); extract to `filesDir/private_models/<version>.tmp/` with progress; compute SHA-256 per file/zip against bundled manifest (verify manifest expected values after extraction? To protect accidental corruption, bundled manifest hashes in code/assets are acceptable; not secret); atomic rename to `filesDir/private_models/<version>/`; write ready marker with version/hash; on any failure delete partial and return typed `ModelUnavailable/ModelIntegrityFailure`. No network. **[I]/[PT]**
- **Corruption/accidental modification detection:** verify file sizes/SHA-256 before loading; if mismatch, delete/reextract from unchanged APK asset; model files in app-private storage not user-editable; optionally set read-only via app logic (internal filesystem); `allowBackup=false` already prevents cloud backup; no need to treat as secret. For launch cost, full SHA-256 of 515 MB every launch may add time; verify once on extraction plus header/size/fast hash or full verify at load in Phase 5; benchmark and choose; corruption fallback re-extract. **[I]/[PT]**
- **Versioning/updates:** manifest `{modelId, version, sha256, size, source/licence-ref, embeddingVersion}`; new APK increments app version/model version; after successful new extraction remove old version directories; if update fails keep previous or re-extract; same signing key required for APK updates across owner's devices. No remote update mechanism. **[I]**
- **No encryption:** weights are only useful to owner's private app; app sandbox + APK signature + no public distribution already protect accidental leakage; encryption key would reside in app/obfuscation, not real secret, adds complexity. Skip encryption; protect by `.gitignore`, not publishing APK/artifacts, keeping private repo/branch. **[I]**
- **Multiple owner devices:** build once locally with debug or owner-generated release keystore outside repo; transfer `kirkify-private.apk` via USB/MTP/local file/adb install; enable unknown sources/installer or `adb install -r`; all devices ARM64; same APK contains models and works first launch offline; device A/B both extract locally; no server/account/license check. Android 8+ (minSdk 26) support; verify on owner's devices; keep signing keystore backup outside public repo. **[I]/[PT]**
- **Public repo code licence (future):** original Kotlin code can be public; avoid adding NVIDIA-derived GHOST Python conversion code to public repo unless complying CC BY-NC-SA (noncommercial + attribution/ShareAlike) or keep conversion scripts private/local; public notices/credits can mention upstream sources without shipping weights. **[I]**

---

## M. Install size (measured facts vs estimates)

**Measured [V]:** current Android release APK 1,548,154 B; debug 14,931,885 B; 27 source portraits 8,877,294 B; 13 thumbnails 125,360 B; YuNet 232,589 B (2023mar) / 229,738 B (2026may); GHOST ONNX 514,902,950 B and PyTorch 513,995,014 B **[DT via HEAD/API]**; ORT 1.28.0 AAR 45,634,470 B, ARM64 `.so` 28,637,280 B uncompressed / 10,573,089 B compressed; ORT 1.32.0 AAR 59,335,382 B, ARM64 libs 36,429,976 B uncompressed; MediaPipe tasks-vision 1.4.0 AAR 459,594 B + tasks-core 1.4.0 34,908,200 B (ARM64 JNI 17,020,632 B); BlazeFace 229,746 / 1,083,786 B, FaceLandmarker 3,758,596 B **[DT]**; embeddings 27×512×4 = 55,296 B **[I arithmetic]**.

**Estimates for private APK (no new APK measured; compression/first-run timing [PT]):**

| Component | Estimate |
|---|---|
| GHOST `ghost_1_256.onnx` fp32 | 514.9 MB raw **[DT]**; APK compressed size unknown (probable poor compression like float ONNX **[I]/[PT]**); keep raw estimate for installed extracted file |
| YuNet + source embeddings | 0.23 MB + 0.055 MB **[V]/[I]** |
| ORT 1.28 ARM64 native + Java classes | ~28.6 MB uncompressed native + small classes **[V]**; 1.32 ~36.4 MB uncompressed if patched |
| App baseline + fonts/resources | ~1.5–3 MB (release APK 1.5 MB currently plus models excluded) **[V]/[I]** |
| Portraits/thumbnails if private originals bundled | +8,877,294 B +125,360 B **[V]** (optional; procedural artwork already present) |
| **Estimated installed after extraction** | **~0.55–0.65 GB** (GHOST 515 MB + ORT ~29 MB + app/assets/portrait option); **first-run peak free space ~1.0–1.1 GB** (installed APK compressed copy + extracted model + headroom) **[I]/[PT]** |
| If MediaPipe detector instead of YuNet (not recommended primary) | +3.8 MB models + tasks-core ARM64 JNI 17 MB + other deps; minSdk28 issue; **not included in estimate** |

No Play/store size limits apply to a private sideloaded APK transferred directly; however phone storage and APK copy/transfer time matter. 2–3 GB devices may have insufficient free storage/headroom especially during extraction; require free-space preflight and clear error. **[I]/[PT]**

---

## N. Expected performance and risks

**No Android measurements exist for GHOST or YuNet/ORT in this project.** All performance statements below are estimates/risks, not benchmarks. **[PT]**

| Area | Expected/risk analysis |
|---|---|
| Memory | GHOST fp32 515 MB weights + ORT runtime/activation/arena + image/bitmap buffers + blend/JPEG encode; estimated process peak likely several hundred MB to >1 GB **[I]/[PT]**. 2–3 GB RAM phones: high OOM/background-kill risk; 4–6 GB: borderline, needs measurement/device limit; 8 GB+: more likely viable. Numeric Android limits/OOM behavior must be measured. **[I]/[PT]** |
| Model load/init | Reading/mapping 515 MB from private storage + ORT session creation/graph optimization likely noticeable simple seconds-range to tens of seconds on phone; exact init/copy time unmeasured. Cache extracted model to avoid copy every launch; load session lazily once. **[I]/[PT]** |
| First-run extraction | Copy 515 MB from APK asset to private storage + SHA-256 verification; tens of seconds on flash; depends on device/storage; UI progress/free-space check required. **[PT]** |
| Detection | YuNet 232 KB, small conv net; CPU inference expected fast (model card/OpenCV only desktop/validation metrics; no Android measurement here). 640×640 input; Android CPU/XNNPACK timing **[PT]**. |
| Swap inference | GHOST 256×256 1-block model 515 MB params; CPU per-face inference likely several seconds to tens of seconds on mid-range phone **[I]/[PT]**; 8 GB modern may be faster; no claims until measured. Multi-face sequential scales roughly linearly; 10 faces can be very slow; consider max faces limit (original 10) and cancel between faces. |
| Alignment/blending | Kotlin/Android math cheap relative to swap; full-image blends/allocations could add memory/time; ROI-bounded blend; JPEG encode fine. **[I]/[PT]** |
| Thermal/battery | Sustained CPU inference can heat/throttle; large model load memory pressure; disable ORT spinning for thermal; battery drain significant for multi-face; measure 10–20 sequential runs. **[DT]/[PT]** |
| Cancellation | Blocking native ORT `run` cannot be interrupted mid-call; cancellation cooperative between faces/stages (worst-case latency one inference). Document/measure. **[I]/[PT]** |
| Reliability | Model corruption/partial extraction/OutOfMemory; first-run storage full; device update/stale versions; handle typed errors/cleanup. **[I]/[PT]** |
| Privacy | ORT telemetry/manifest; ensure 1.28.0 or patched 1.32, no INTERNET/ACCESS_NETWORK_STATE, no telemetry provider/traffic; remove Phase2 HTTP layer later; no logs of photos/embeddings/paths. **[V]/[PT]** |
| Legal/practical | GHOST dataset/NVIDIA/ArcFace ambiguity; portraits private risk; public repo must stay weight-free/model-free (except public MIT YuNet if chosen? YuNet model is public MIT; keeping GHOST/ArcFace/portraits out is key). **[DT]/[PT]** |

---

## O. Phase 5 PoC design (not implemented now)

**Goal:** bounded, offline, private-on-device PoC proving runtime/model/detector/swap/composition feasibility and collecting real measurements before any production implementation. **Do not start until owner accepts Phase 4.2 conditions and explicitly authorizes Phase 5.**

**Preconditions / authorized inputs:**
- Owner confirms **private personal use only**; no public repo weights/APK publication; no CI artifact upload containing models; no INTERNET/telemetry permission.
- Local private model artifacts (kept outside public repo): `ghost_1_256.onnx` or locally converted `G_unet_1block.onnx` with recorded SHA-256/source; YuNet MIT ONNX with SHA; private source embeddings (27 vectors; generated privately with documented method/not included in public repo); optional private portraits only within APK/private test, never published.
- Use **authorized test images** only: synthetic images or photos created/owned/consented with written permission; **do not use 13 third-party portraits** in PoC test fixtures; do not commit test photos with personal data. Could generate a simple synthetic face-like target or use project-owned/consented sample; verify faces detected on one/multiple faces. No third-party personal data.
- Runtime candidate: **ORT 1.28.0** primary; optionally compare 1.32.0 patched manifest (remove provider/permissions) with telemetry disabled; no dependency change before authorization.
- Isolated PoC branch/harness or debug-only test module; no UI pipeline implementation; no HTTP layer removal yet; no Phase 6+ work.

**PoC scope/tests:**
1. **Runtime/manifest/offline:** build debug PoC (and inspect merged release manifest if possible) with ORT 1.28.0; assert **no** `INTERNET`, `ACCESS_NETWORK_STATE`, no `TelemetryInitializer`/network libraries/permissions; run in airplane mode; verify no network calls/sockets; verify model loads from private file path; verify APK can be installed on two owner devices/MULTIPLE emulators/physical devices via adb/USB (no network).
2. **Model load/integrity:** extract/verify SHA; load YuNet session and GHOST session on CPU EP; verify input/output names/shapes/dtypes, model opset/operator execution (inspect GHOST graph externally too); corrupt/truncate model → typed error; missing model → error; free-space simulation.
3. **Detection/alignment:** run YuNet on authorized test images; decode boxes + 5 landmarks; NMS/top-10; compare with reference; map 5 keypoints to alignment template; time detect/align.
4. **Swap/composition:** align target face crop (256×256 template matching GHOST/reference), run GHOST CPU inference with source embedding; paste/blend into target; JPEG encode; produce valid output on 1 face and multi-face (2/5/10 if memory allows); sequential processing; cancellation between faces.
5. **Measurements (real, documented):** device model/Android/ABI; APK size/install size/extracted size; cold start/extraction/copy time; session init time; detection time; alignment/blend/encode time; GHOST per-face inference time (cold/warm median/p95); total per image; peak PSS/RSS/native memory; OOM thresholds; thermal/battery during repeated runs; multi-face scaling. No acceptable-performance claims until measured and owner reviews.
6. **Device matrix:** at least one emulator API 36, one low-end 2–3 GB RAM ARM64 physical/owned device if available, one mid-range 4–6 GB, one modern 8 GB+; if owner lacks low-end physical device, document gap; test same APK transferred to multiple owner devices offline.

**PASS criteria (bounded PoC):** models run CPU offline end-to-end on authorized test image(s) including multi-face; no crash/OOM on chosen test set; no INTERNET/telemetry/network activity; valid output image; measurements recorded for all stages; legal/personal-use conditions documented and no restricted weights in public repo/public artifacts. **FAIL/STOP:** ORT/GHOST incompatible/OOM on target devices; no-network/telemetry-free configuration not achievable; model output unusable; owner unwilling to accept personal-use conditions/assets limits.

---

## P. Compatibility matrix

| Candidate | ARM64/Android API | Runtime/format | Size (model/runtime) | 13 effects/embeddings | Personal-use status | Phase 5 priority |
|---|---|---|---|---|---|---|
| **GHOST 1-block** (`ghost_1_256.onnx`) | ORT Android 1.28 (minSdk24; test API26/28/36) **[PT]** | ONNX; operators pending inspection **[PT]** | 514.9 MB model; ~29 MB ORT native | 512-d embedding config; 27 embeddings 55 KB | **APTO CON CONDICIONES** (private; maintainer Apache-2.0 statement; NVIDIA/CelebA/WFLW/VGGFace2 caveats) | **Primary** |
| **YuNet** (`2023mar`/`2026may`) | ORT Android same; opset11 verified | ONNX 232 KB/230 KB | 0.23 MB | Detector returns 5 landmarks; no identity embedding | **APTO CON CONDICIONES** (MIT model file; WIDER NC-ND private-use caveat) | **Primary detector** |
| **inswapper_128** | ORT Android theoretically | ONNX 554 MB, 128px | 554 MB | Original 512-d emap; matches original web effects | **NO VERIFICADO** (InsightFace research-only, third-party host) | Not primary; only if owner accepts risk + explicit decision |
| **buffalo_l** | ORT Android theoretically | ONNX det+rec ~191 MB used | 191 MB | Not needed | **NO VERIFICADO** (noncommercial research only) | Exclude/replace by YuNet |
| **ArcFace `backbone.pth`** | Desktop build-time only; not shipped in APK | PyTorch 261 MB | Offline generator only | Used to precompute embeddings | **NO VERIFICADO / private condition** | Local build-time tool under owner risk; not in APK |
| **FaceFusion `ghost_1_256.onnx`** | Same as GHOST ONNX | ONNX 514.9 MB | same | same | **APTO CON CONDICIONES** (converter terms unclear; private only) | Alternative to self-conversion |
| **MediaPipe BlazeFace/FaceLandmarker** | MediaPipe Tasks Android; tasks-core 1.4 minSdk28 (>26), large native libs; telemetry/datatransport audit needed **[V]/[DT]** | TFLite/task bundle; 6 kps or 478 landmarks→5 mapping | 0.23 MB/1.08 MB/3.76 MB + ~17 MB ARM64 native | Detector/alignment alternative; more complexity | **APTO CON CONDICIONES** (models Apache 2.0/consented data; runtime privacy work) | Fallback if WIDER provenance unacceptable |
| **CenterFace** | ORT Android; opset/Android untested; last push 2021 | ONNX 7.3 MB, 5 landmarks | 7.3 MB | Detector/alignment alternative | **APTO CON CONDICIONES** (MIT repo/weights; WIDER caveat) | Backup detector |
| **SimSwap / FaceDancer / REFace / AlphaFace / BlendSwap / UniFace / HyperSwap / LLM etc.** | Various; heavy/non-ONNX/unreleased/unknown | see §G | 200 MB–multi-GB | Various embeddings/direct source | **NO VERIFICADO/NO APTO** mostly | Excluded/backup only |
| **ORT 1.28.0** | Android minSdk24, API26+ likely; arm64/x86 libs | MIT; no telemetry/permissions **[V]** | AAR 45.6 MB; arm64 28.6 MB uncompressed | Runtime | **APTO PARA USO PERSONAL** (MIT; no telemetry) | **Primary runtime** |
| **ORT 1.32.0** | Android minSdk24; telemetry/permissions/provider by default **[V]** | MIT; 1DS telemetry default | AAR 59.3 MB; arm64 36.4 MB uncompressed | Runtime | **NO APTO unmodified; APTO CON CONDICIONES with provider/permissions removed + telemetry disabled + verified [PT]** | Optional comparison only |
| **Effect portraits/thumbnails** | N/A | JPEG 27 files/8.9 MB + 13 thumbnails 0.125 MB | Optional local assets | Preserve 13 effects identities if privately kept | **NO VERIFICADO** (private personal use = owner risk; no public repo) | Owner decision; do not publish |

---

## Q. Pending risks and decisions

| ID | Risk / pending item | Evidence/status | Mitigation / decision needed |
|---|---|---|---|
| **L1** | GHOST datasets: CelebA-HQ “non-commercial research only/derived data”; WFLW “academic usage only”; VGGFace2 attribution/CC BY vs BY-SA ambiguity | **[DT]/[PT]** | Private personal use condition; owner acceptance or written clarification from GHOST authors/rights holders; keep weights private; if strict clearance required, obtain permission or switch (no equally clean mobile alternative found). |
| **L2** | GHOST NVIDIA CC BY-NC-SA 4.0 files vs Apache-2.0 | **[DT]/[PT]** | Private noncommercial use/attribution/ShareAlike condition; do not publish derived weights/code in public repo; get clarification if public distribution ever considered. |
| **L3** | ArcFace/Antelope InsightFace noncommercial research-only; issue #25/#88 unanswered | **[DT]/[PT]** | Do not ship ArcFace/Antelope; precompute embeddings privately; owner accepts residual risk or obtains InsightFace permission; keep source embeddings/model out of public repo. |
| **L4** | 27 portraits/13 effects unverified; private-use exceptions vary by jurisdiction; personality rights | **[V]/[DT]/[PT]** | Keep originals local/private only if owner accepts risk; do not put in public repo; clear/replace individually or use synthetic/owned/consented assets; no public APK distribution. |
| **L5** | FaceFusion OpenRAIL-AS terms not fully published/verified; conversion asset third-party derivative | **[DT]/[PT]** | Prefer self-conversion privately from original GHOST release; record provenance/hash; keep private. |
| **L6** | YuNet WIDER FACE CC BY-NC-ND + RetinaFace relabel provenance | **[DT]/[PT]** | Private noncommercial use with MIT notice/attribution; do not publicly share adapted detector; MediaPipe/FaceLandmarker Apache-2.0 + consented-data model is backup if strict. |
| **T1** | No Android load/inference/memory/latency/thermal measurements; GHOST ONNX operators not inspected | **[PT]** | Execute bounded Phase 5 PoC; inspect ONNX graph; measure on low/mid/high-end ARM64 devices. |
| **T2** | 515 MB fp32 GHOST likely OOM/heavy on 2–3 GB and maybe 4–6 GB devices; first-run extraction ~1 GB free; long CPU latency likely | **[I]/[PT]** | Measure; require free-space preflight; consider device floor/optional smaller model/quantisation only after verified; do not promise performance. |
| **T3** | ONNX Runtime 1.32 telemetry/network; 1.28 older release; custom build complexity | **[V]/[PT]** | Use 1.28.0 or patched 1.32 verified; add CI manifest/network tests; consider custom build only if needed. |
| **T4** | MediaPipe alternative adds telemetry/datatransport, large native libs, minSdk28 | **[V]/[DT]** | Do not adopt unless needed; audit/strip telemetry and compatibility if chosen. |
| **T5** | Private APK build/injection of weights outside GitHub; accidental commit/artifact upload/signing | **[I]/[PT]** | `.gitignore`/private dir, local-only build task, no model upload in CI, external keystore, checklist before push; never store weights in public repo/releases. |
| **T6** | Multiple owner devices install/update compatibility/signing/storage | **[PT]** | Same locally signed APK with same keystore; adb/USB transfer; test install/update on each owner device; backup keystore offline. |
| **T7** | Current app still remote/INTERNET/OkHttp/ServerConfig; UI says remote | **[V]** | Future implementation phase replaces remote with local pipeline and removes network stack/permission after PoC approval; not done in 4.2. |
| **D1** | Owner acceptance of private personal-use ambiguity for GHOST datasets/ArcFace/portraits vs requiring written permissions | Pending owner/legal decision | If no risk acceptance/strict rights required → **NO-GO** until permissions or replacement assets/model. |
| **D2** | Keep 13 original portraits privately vs replace with cleared/owned/synthetic assets | Pending owner | Preserve originals privately (NO VERIFICADO risk) or replace only unusable effects; no publishing; design effect config supports either. |
| **D3** | Runtime choice 1.28.0 vs patched 1.32/custom build; device floor/RAM support | Pending Phase 5 | Validate 1.28.0 first; all owners' device specs needed. |
| **D4** | Optional inclusion of MediaPipe detector vs YuNet | Pending Phase 6/fallback | YuNet primary; MediaPipe only if WIDER provenance unacceptable and runtime privacy work accepted. |

---

## R. GO / CONDITIONAL GO / NO-GO decision

### Decision: **CONDITIONAL GO for a small bounded Phase 5 personal-use PoC.**

**Conditions that must be satisfied/acknowledged before and during Phase 5:**
1. **Private personal-only scope:** app/APK/models/portraits stay on owner's own devices; no public/commercial distribution; no publishing restricted weights/APK to GitHub/Play/any host; public repo remains code/docs only.
2. **Model/dataset personal-use conditions acknowledged:** GHOST generator maintainer Apache-2.0 statement + NVIDIA CC BY-NC-SA attribution/ShareAlike/noncommercial + VGGFace2 attribution + CelebA-HQ/WFLW noncommercial/research/academic ambiguity; if the owner requires strict written clearance for every dataset/third-party item, this decision becomes **NO-GO** until clarification/permissions.
3. **Runtime privacy:** use ONNX Runtime **1.28.0** (primary) or **1.32.0 with provider/permissions removed + telemetry disabled + verified no network**, final app no `INTERNET`/`ACCESS_NETWORK_STATE`, no telemetry, no downloads, no external services; remove/disable MediaPipe telemetry if that alternative is chosen.
4. **Detector:** YuNet MIT model files with notices/WIDER CC BY-NC-ND private-use conditions; MediaPipe Apache-2.0/FaceLandmarker is backup with privacy/runtime work.
5. **13 effects:** effect configuration can remain 13 slots; private original portrait files may be kept locally only if owner accepts `NO VERIFICADO` rights risk and never publishes them; otherwise verify/license/replace per effect (use owned/consented/synthetic faces; note replacement changes named identities). No portraits added in this phase.
6. **Authorized test images only** (synthetic/owned/consented; no third-party portraits) and no restricted weights in public repo/CI artifacts during PoC.
7. **Measurements before promises:** real Android measurements of load/init/RAM/latency/thermal/storage/multi-face on devices; no acceptance claims before data.

**What remains missing / precisely why conditional:**
- No Android benchmark/test has run; GHOST ONNX opset/operator compatibility and actual ARM64 CPU feasibility/memory are unmeasured.
- Dataset/academic-only wording and NVIDIA code/weights derivative status not resolved by written rightsholder statements; ArcFace/Antelope/portrait permissions not obtained; no rightsholder contacted.
- Private-test assets/test images not yet prepared; multi-device owner device list/test results not yet collected.
- Telemetry-free ORT configuration not yet built/verified in this phase (code/deps unchanged).

**If owner rejects any condition above or requires clear written rights for all weights/datasets/portraits:** **NO-GO** until permissions/clean models/assets are obtained; no alternative with equally practical mobile quality and clean terms was found.

---

## S. Primary sources and references (accessed 2026-12-15)

**Local repositories/files:**
- `/home/vaca/proyectos/kirkify-android` @ `aa11a91`: `docs/PHASE4-FEASIBILITY-REPORT.md`, `docs/PHASE4.1-MODEL-LEGAL-REVIEW.md`, `docs/decisions/0001`–`0014`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/ghostalex07/kirkify/**`, `app/src/main/res/values/strings.xml` (read-only).
- `/home/vaca/proyectos/kirkify.me-main` @ `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`: `LICENSE.md`, `README.md`, `Dockerfile`, `kirkifier.py`, `public/script.js`, 13 effect directories (27 JPEGs, 8,877,294 bytes) and `public/effects/` thumbnails (read-only).
- Local Docker image `kirkify.me:latest`: `inswapper_128.onnx` (554,253,681 B, sha256 `e4a3f08c…`), `buffalo_l` files (`det_10g` 16,923,827; `w600k_r50` 174,383,860; total used 191,307,687 B); installed insightface 0.7.3 source.
- Small MIT model metadata (YuNet) and Maven/MediaPipe AAR/classes inspected in temporary `/tmp/opencode` (not added to repo).

**GHOST and datasets:**
- GHOST repo/license/readme/releases: https://github.com/ai-forever/ghost , https://github.com/ai-forever/ghost/blob/main/LICENSE , https://github.com/ai-forever/ghost/blob/main/README.md , https://github.com/ai-forever/ghost/blob/main/download_models.sh , `train.py`, `preprocess_vgg.py`, `models/networks/*.py`; releases API: https://api.github.com/repos/ai-forever/ghost/releases (former `sberbank-ai/sber-swap`).
- Maintainer model licence statement: https://github.com/ai-forever/ghost/issues/88 (2024-01-15 `AlexanderGroshev` collaborator; CC BY-NC-SA/ArcFace follow-up questions unanswered on fetched page).
- Training configuration/eye loss: https://github.com/ai-forever/ghost/issues/26 (2022-03-16 maintainer reply: `--weight_eyes 1200`).
- ArcFace dataset question: https://github.com/ai-forever/ghost/issues/25 (no reply found).
- Authors' technical article (datasets VGGFace2 + CelebA-HQ, 2022-01-25): https://habr.com/ru/company/sberbank/blog/645919/
- NVIDIA-derived files (headers CC BY-NC-SA 4.0): `models/networks/__init__.py`, `architecture.py`, `base_network.py`, `discriminator.py`, `encoder.py`, `generator.py`, `loss.py`, `normalization.py`, `models/pix2pix_model.py`.
- CC BY-NC-SA 4.0 deed/legalcode: https://creativecommons.org/licenses/by-nc-sa/4.0/ ; CC BY 4.0: https://creativecommons.org/licenses/by/4.0/ ; CC BY-SA 4.0: https://creativecommons.org/licenses/by-sa/4.0/ ; CC BY-NC 4.0: https://creativecommons.org/licenses/by-nc/4.0/ ; CC BY-NC-ND 4.0: https://creativecommons.org/licenses/by-nc-nd/4.0/
- VGGFace2 current (downloads removed/no licence text): https://www.robots.ox.ac.uk/~vgg/data/vgg_face2/
- VGGFace2 archived 2020 page (CC BY-SA 4.0 commercial/research): https://web.archive.org/web/2020…/https://www.robots.ox.ac.uk/~vgg/data/vgg_face2/ ; archived licence text (CC BY 4.0): https://web.archive.org/web/20191017051555id_/http://www.robots.ox.ac.uk/~vgg/data/vgg_face2/files/licence_vggface2.txt
- CelebA official agreement (non-commercial research only; no derived-data commercial exploitation): https://mmlab.ie.cuhk.edu.hk/projects/CelebA.html
- WFLW archived page (“Download (Academic usage only)”): https://web.archive.org/web/20210622230104id_/https://wywu.github.io/projects/LAB/WFLW.html ; current URL 404.
- AdaptiveWingLoss code (Apache-2.0) and WFLW pretrained Google Drive note: https://github.com/protossw512/AdaptiveWingLoss (no separate weight licence page found).

**FaceFusion conversion / model licenses:**
- FaceFusion repo/licence header: https://github.com/facefusion/facefusion (`LICENSE.md`: “OpenRAIL-AS license / Copyright 2026 Henry Ruhs” only 3 lines); model list docs: https://docs.facefusion.io/introduction/licenses (GHOST/ai-forever/netrunner.exe/Apache 2.0; CrossFace OpenRAIL-M; ArcFace/RetinaFace/SCRFD/INswapper/SimSwap etc Non-Commercial; YuNet MIT; UniFace None; HyperSwap ResearchRAIL; AlphaFace Non-Commercial); https://docs.facefusion.io/introduction/licenses.md ; assets releases metadata: https://api.github.com/repos/facefusion/facefusion-assets/releases/tags/models-3.0.0 (ghost_1_256.onnx 514,902,950; uniface 406,964,143; blendswap 1,661,432,957; simswap 220,368,724; inswapper 555,303,150; inswapper fp16 277,680,829; yunet 232,475), `models-3.1.0`, `models-3.3.0`, `models-3.4.0`, `models-3.9.0`.

**InsightFace:**
- https://github.com/deepinsight/insightface ; README license policy (code MIT; training data/models non-commercial research only; 2025-11-24 contacts) ; `model_zoo/README.md` (“ALL models … non-commercial research purposes only”); release/install source; local Docker model inspection.

**Face-swap alternatives:**
- SimSwap: https://github.com/neuralchen/SimSwap , `README.md` (“technical and academic use only”), `LICENSE` (CC BY-NC 4.0), `docs/guidance/preparation.md` (Google Drive checkpoints/InsightFace/face-parsing).
- FaceDancer: https://github.com/felixrosberg/FaceDancer (`LICENSE` CC BY-NC-SA 4.0; README); https://huggingface.co/api/models/felixrosberg/FaceDancer (gated noncommercial terms incl. produced images); https://huggingface.co/api/models/felixrosberg/ArcFace (MIT tag).
- REFace: https://github.com/Sanoojan/REFace (MIT code; README license notes: Paint-By-Example RAIL-M; CelebAMask-HQ noncommercial, commercial prohibited); https://huggingface.co/Sanoojan/REFace.
- AlphaFace: https://github.com/andrewyu90/Alphaface_Official (MIT code; Google Drive model links; no weight licence); https://arxiv.org/abs/2601.16429.
- UniFace: https://github.com/xc-csc101/UniFace (no LICENSE; README Google Drive swap/reenact weights; CelebA-HQ/VoxCeleb2 data; FaceFusion docs license None).
- MobileFSGAN: https://github.com/HoiM/MobileFSGAN (MIT; only `params/RGB_model_mobilefacenet.pth` 4,936,677 B borrowed from InsightFace_PyTorch; no swap generator weights).
- MobileFaceSwap: https://github.com/Seanseattle/MobileFaceSwap (“Code will be released soon”).
- StyleSwap: https://github.com/Seanseattle/StyleSwap (“Code will be released soon”).
- SimSwapPlus: https://github.com/neuralchen/SimSwapPlus (supplementary only; no weights/code).
- DreamID-V: https://github.com/bytedance/DreamID-V ; https://huggingface.co/api/models/XuGuo699/DreamID-V (`apache-2.0` tag; Wan2.1/DWPose dependencies; diffusion transformer, GPU).
- Hugging Face reupload evidence: `Jonny001/Face-swapper-128`, `shizuka2000/faceswap`, `yusiff/FaceSwap_V1_Model`, `foduucom/Headshot_Generator-FaceSwap`, `ModernoTech/FaceSwap-Models` (file lists/model cards via HF API 2026-12-15).
- Other searches/candidates (not approved): `Seanseattle/MobileFaceSwap`, `Sanoojan/REFace`, `RichardErkhov/FastFaceSwap` (uses third-party models; not standalone), `SamKhoze/ComfyUI-DeepFuze` (external model downloads, no clear per-model licence), `idootop/TinyFace`/`MagicMirror` (wrappers using FaceFusion third-party models).

**Detectors:**
- OpenCV Zoo YuNet: https://github.com/opencv/opencv_zoo/tree/main/models/face_detection_yunet (`README.md`, `LICENSE` MIT; LFS pointer sizes/hashes); source: https://github.com/ShiqiYu/libfacedetection.train (commit `a61a428…` README/LICENSE; current repo BSD-3-Clause; WIDER FACE relabelled using InsightFace RetinaFace); WIDER FACE official page http://shuoyang1213.me/WIDERFACE/ (“Creative Common License (cc by-nc-nd)”).
- MediaPipe: https://ai.google.dev/edge/mediapipe/solutions/vision/face_detector , https://ai.google.dev/edge/mediapipe/solutions/vision/face_landmarker (Android docs, tasks-vision reference); model cards PDFs: `https://storage.googleapis.com/mediapipe-assets/MediaPipe BlazeFace Model Card (Short Range).pdf` (Apache 2.0; consented mobile AR images; 229,746 B), `(Full Range).pdf` (Apache 2.0; 1,083,786 B), Face Mesh V2 PDF (Apache 2.0; 478 landmarks, 256×256, front-camera video domain); LiteRt-community HF cards/files: `litert-community/MediaPipe-FaceDetector-BlazeFace-Short-Range`, `-Full-Range`, `litert-community/MediaPipe-FaceLandmarker` (license apache-2.0; file sizes/hashes); `com.google.mediapipe:tasks-vision` Google Maven metadata (latest 1.4.0; 0.10.26 AAR 5,847,431 B / 14,340,448 B ARM64 JNI; 1.4.0 AAR 459,594 B) and `tasks-core` 1.4.0 AAR 34,908,200 B / ARM64 JNI 17,020,632 B, POM Apache-2.0 + Google datatransport deps, `RemoteLoggingClient` class, manifest minSdk 28.
- CenterFace: https://github.com/Star-Clouds/CenterFace (MIT; ONNX models `centerface.onnx` 7,532,772 B, `centerface_bnmerged.onnx` 7,304,518 B; WIDER Face AP table; last push 2021).
- Ultra-Light-Fast-Generic-Face-Detector-1MB: https://github.com/Linzaer/Ultra-Light-Fast-Generic-Face-Detector-1MB (MIT; ~1MB WIDER-trained models, no landmarks, WIDER labels via RetinaFace).
- MTCNN: https://github.com/ipazc/mtcnn (MIT; weights in repo `mtcnn/assets/weights/*.lz4`; references kpzhang93 original MTCNN; TensorFlow).
- ONNX Model Zoo: https://github.com/onnx/models (Apache-2.0 repo; deprecation notice; UltraFace/ArcFace entries).

**ONNX Runtime:**
- Maven metadata latest/release 1.32.0 (lastUpdated 2026-11-13): https://repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/maven-metadata.xml ; AARs 1.32.0 (59,335,382 B), 1.29.0 (51,897,836 B, 2026-08-12), 1.28.0 (45,634,470 B, 2026-07-27), 1.27.0, 1.20.0; POMs MIT.
- AAR/manifest/classes/sources inspected 2026-12-15: 1.32.0/1.29.0 manifest minSdk24, INTERNET, ACCESS_NETWORK_STATE, `TelemetryInitializer` provider; 1.28.0/1.27.0/1.20.0 no permissions/provider/telemetry classes; ABI `.so` sizes; 1.32.0 source jar `TelemetryInitializer.java`/`telemetry/HttpClient.java`; 1.32 native ARM64 library strings (`OneCollector/1.0`, `ORT_DISABLE_TELEMETRY`, `Java_ai_onnxruntime_telemetry_*`); 1.28 native strings no telemetry.
- ONNX Runtime source v1.32.0: `onnxruntime/core/platform/telemetry_1ds.cc` (enabled_ true, collector URL, `HttpClient_Android::GetClientInstance()` check, `DisableTelemetryEvents`), `onnxruntime/core/platform/telemetry_environment.h` (`ORT_DISABLE_TELEMETRY` env truthy check), `include/onnxruntime/core/session/onnxruntime_c_api.h` (telemetry on by default), `onnxruntime/core/session/onnxruntime_c_api.cc` (Enable/DisableTelemetryEvents); v1.28.0 has no `telemetry_1ds.cc` file; CMake `onnxruntime_USE_TELEMETRY` option default OFF, build.py `--use_telemetry`; official AAR built with telemetry enabled.
- Official docs: https://onnxruntime.ai/docs/install/#install-on-android ; https://onnxruntime.ai/docs/get-started/with-java.html ; https://onnxruntime.ai/docs/api/java/ai/onnxruntime/OrtEnvironment.html ; https://onnxruntime.ai/docs/api/java/ai/onnxruntime/OrtSession.SessionOptions.html ; https://onnxruntime.ai/docs/execution-providers/ ; https://onnxruntime.ai/docs/execution-providers/Xnnpack-ExecutionProvider.html ; https://onnxruntime.ai/docs/execution-providers/NNAPI-ExecutionProvider.html ; https://onnxruntime.ai/docs/performance/model-optimizations/quantization.html ; https://onnxruntime.ai/docs/performance/model-optimizations/float16.html ; https://onnxruntime.ai/docs/performance/tune-performance/memory.html ; https://onnxruntime.ai/docs/performance/tune-performance/threading.html ; https://onnxruntime.ai/docs/reference/compatibility.html ; https://onnxruntime.ai/docs/build/android.html ; repo LICENSE MIT and `ThirdPartyNotices.txt` (334,795 B); AAR `META-INF/LICENSE-1DS` Apache-2.0.
- Android docs: manifest merge removal `tools:node="remove"` https://developer.android.com/build/manage-manifests ; NNAPI deprecation https://developer.android.com/ndk/guides/neuralnetworks .

**Honest limitations:**
- Not legal advice; no lawyer, rightsholder, dataset owner, or maintainer was contacted in Phase 4.2.
- No large weights were downloaded/inspected in Phase 4.2; GHOST ONNX opset/operators and actual Android runtime/performance are unmeasured **[PT]**.
- Dataset terms were gathered from current/archived public pages; VGGFace2 current page removed terms and archived snapshots conflict (CC BY-SA vs CC BY); WFLW current page is 404 and archived page only says “Academic usage only”; FFHQ use by GHOST is not evidenced.
- Portrait identities/sources were not reverse-searched or authenticated; EXIF is not proof of licence; private-use exceptions are jurisdiction-specific.
- MediaPipe privacy class inspection shows `RemoteLoggingClient`/datatransport presence; exact runtime behavior/enablement was not tested.
- No owner device list was supplied; device compatibility/results need actual hardware in Phase 5.
- Only this new report is added; no app code, dependencies, manifest, HTTP layer, pipeline, models, or images were changed; Phase 5 is not started.
