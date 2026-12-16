# Phase 5.4 — Progressive Expansion of Android Effects (First Additional Effect)

**Date:** 2026-12-16
**Phase:** 5.4 — inventory the 13 official effects, select and implement the first additional private local effect using existing local resources, validate it end-to-end, build a new private beta APK, and stop. **No Phase 5.5, no implementation of the remaining 11 effects, no downloads, no public release, no original web repo changes.**

**Outcome: PASS (Phase 5.4 scope).**
- Full 13-effect inventory completed with detection/alignment diagnostics and visual contact-sheet inspection.
- Selected **`beast`** (Android label `Beast`; original web label `MrBeast`, effect ID `beast`) as the first additional READY effect: 3 clear, high-resolution, single-face, near-frontal local source portraits with documented caveat.
- Generated 3 new Beast embeddings with the validated original GHOST ArcFace pipeline and appended them to a new private Phase 5.4 bundle while preserving all 3 Charlie Kirk embeddings byte-for-byte and GHOST/SCRFD unchanged.
- **Kirk and Beast are both enabled/selectable**; other **11 official effects remain `pending_resources`/disabled**; no test fixture/test images in the clean beta bundle.
- Accelerated API 36 x86_64 emulator validation passed: **24 instrumented tests OK** (20 passed + 4 JUnit-assumption skips), including real full-model Charlie regression (deterministic JPEG SHA unchanged) and real full-model Beast single-face processing/export with actual Android JPEG visual QA inspected and accepted for private beta with documented limitations.
- **170 JVM tests / 0 failures**; lint **0 errors / 7 non-blocking warnings**; clean weight-free debug/release/androidTest builds pass; **CI passed**; new private beta APK built cleanly outside Git; old Phase 5.3.3 APK preserved unchanged as rollback.
- **Physical POCO F7 Pro was not connected/used by this phase.** User-reported manual testing of the earlier Phase 5.3.3 beta on the POCO (app and GHOST model working correctly) is recorded separately as user-reported only, not independently measured or extrapolated.

---

## A. Initial repository and artifact state

| Item | Verified state |
|---|---|
| Android repo | `~/proyectos/kirkify-android`, branch `main`, clean at `536fa7a1c63f15ebd7dc5c4257a19bb6c84a235c` (`Record Phase 5.3.3 commit and CI results`); latest code commits `184b995`, `75fcb3d`, `536fa7a`; no uncommitted changes at phase start. **[V]** |
| Original web repo | `/home/vaca/proyectos/kirkify.me-main` clean/read-only at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`; read only, never modified. **[V]** |
| Existing private bundles | `~/models/kirkify/phase5.3.1-charlie-kirk-beta-bundle` (`bundleVersion` `phase5.3.1-charlie-kirk-beta-bundle`, manifest SHA-256 `4736b05fe3cad85bb9abe9d1ba661b0bb28cb251eef5655a4eae62ef75c0049b`, embeddings SHA `ca17b77a…` 6,144 B) and validation bundle preserved unchanged. **[V]** |
| Existing models | GHOST `~/models/kirkify/ghost/ghost_1_256.onnx` 514,902,950 B SHA-256 `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`; SCRFD `~/models/kirkify/experiments/phase5.2.4/assets_src/models/scrfd_10g_bnkps.onnx` 16,923,827 B SHA-256 `5838f7fe053675b1c7a08b633df49e7af5495cee0493c7dcf6697200b85b5b91`; unchanged, no downloads. **[V]** |
| Rollback APK | `~/models/kirkify/experiments/phase5.3.3/apk/kirkify-charlie-kirk-beta-phase5.3.3-debug.apk`, 409,715,476 B SHA-256 `85a6b84b4f8ae491b115bf91ca7f791828053d28758bad89fa8960ecfb3fb92f`, preserved unchanged; old Phase 5.3.1 APK also preserved. **[V]** |
| Current app state | Local SCRFD/GHOST pipeline; no HTTP/backend/network permission; only Kirk enabled previously; camera/gallery/preview/progress/cancel/result/MediaStore export; generic manifest-driven `EffectRepository`/`EffectCatalog`. **[V]** |

---

## B. Full 13-effect inventory

**Method:** inspected Android `EffectCatalog`, `PrivateEffectRepository`/manifest loader, original web app (`src/routes/upload.js` effect validation/prefixes, `public/script.js` effect list/display labels, `kirkifier.py` per-effect source directories/load logic and README files) and the read-only web source directories; inspected every local portrait file's size/SHA-256/dimensions/EXIF metadata and generated a private contact sheet; ran the validated SCRFD detector on all 27 source files in detection/alignment-diagnostic mode (no embeddings generated except the selected effect later). Commissioned diagnostics: `~/models/kirkify/experiments/phase5.4/logs/source_diagnostics.json`, `source_diagnostics_run.txt`, private contact sheet `qa/all_sources_contact_sheet.jpg` (outside Git).

**Classification criteria:** `READY` = technically sufficient for this private prototype with existing local resources and documented provenance caveat(s); `PARTIAL` = local source exists but source-quality/pose/ambiguity issue or missing usable source needs care/alternative before enabling; `BLOCKED` = no usable local resource. **All provenance below is UNVERIFIED/private-use-only with caveats; none is legal clearance.**

| # | Effect ID | Display name (Android / web) | In original web app | Android `EffectSpec` | Local source portraits (web dir/files) | Existing embeddings (pre-Phase 5.4) | Pipeline/provenance status | Readiness / blockers |
|---|---|---|---|---|---|---|---|---|
| 1 | `kirk` | Kirk / Kirk | Yes (`kirks`) | Yes | 3: `kirk_0.jpg` 2454×3274, `kirk_1.jpg` 474×355, `kirk_2.jpg` 474×553; all 1 face, pose 2 | 3 embeddings in Phase 5.3.1 bundle; **preserved unchanged byte-for-byte** | Validated original GHOST ArcFace pipeline; `kirk_0` PARTIAL EXIF hint (Gage Skidmore), `kirk_1/2` UNVERIFIED | **READY — implemented/validated** (Phase 5.3; current beta) |
| 2 | `beast` | Beast / MrBeast | Yes (`beasts`) | Yes | 3: `beast_0.jpg` 2136×2847, `beast_1.jpg` 838×1017, `beast_2.jpg` 534×712; all 1 face, pose 2, eye distance 361/109/111 px, scores 0.861/0.828/0.889 | None (pre-phase); **3 generated in Phase 5.4** | Validated original GHOST ArcFace pipeline; README aggregate claim only (`beasts/*.jpg` from Wikimedia Commons CC BY-SA; attribution if redistributed; no per-file pages/authors/versions); UNVERIFIED | **READY — implemented/validated in Phase 5.4** (selected) |
| 3 | `tamames` | Tamames / Tamames | Yes (`tamames`) | Yes | 1: `tamames_0.jpg` 700×875; 1 face, pose 2, eye 82.8 px, score 0.835 | None | No file metadata; UNVERIFIED provenance | **READY (eligible for later phase; embedding pending)** |
| 4 | `speed` | Speed / Speed | Yes (`speed`) | Yes | 3: `speed_0.jpg` 800×1200 (3 detected faces), `speed_1.jpg` 800×1200 (2 detected faces), `speed_2.jpg` 800×1200 (1 face); primary face pose 2, eye 146.9–148.0 px, scores 0.794–0.869 | None | No metadata; UNVERIFIED provenance | **PARTIAL** — `speed_0`/`speed_1` contain additional faces; intended dominant-face crop must be verified before batch embedding (not blindly assume detector face) |
| 5 | `willyrex` | Willyrex / Willyrex | Yes (`willyrex`) | Yes | 5: `willyrex_0.jpg` 1080×1350, `_1` 990×557 (XMP `Artist: Picasa` hint only), `_2` 640×640, `_3` 1200×675, `_4` 1920×1080; all 1 face, pose 2, eye 77.0–142.8 px, scores 0.796–0.844 | None | Picasa XMP hint only; no licence evidence; UNVERIFIED | **READY (eligible; embedding pending)** — multiple clear single-face sources |
| 6 | `netanyahu` | Netanyahu / Netanyahu | Yes (`netanyahu`) | Yes | 3: `netanyahu_0.jpg` 883×1200, `_1` 900×1200, `_2` 824×1200; all 1 face, pose 2, eye 178.0/177.0/104.1 px, scores 0.891/0.866/0.832 | None | No metadata; UNVERIFIED provenance | **READY (eligible; embedding pending)** — multiple clear high-res single-face sources |
| 7 | `vegeta777` | Vegeta777 / Vegeta777 | Yes (`vegeta777`) | Yes | 1: `vegeta777_0.jpg` 960×1200; 1 face, pose 2, eye 84.6 px, score 0.828 | None | No metadata; UNVERIFIED provenance | **READY (eligible; embedding pending)** — single-source caveat |
| 8 | `vinicius` | Vinícius / Vinicius | Yes (`vinicius`) | Yes | 3: `vinicius_0.jpg` 800×1200 (0 faces detected — action shot unusable), `vinicius_1.jpg` 835×1200 (1 face, pose 2, eye 120.6, score 0.822), `vinicius_2.jpg` 800×1200 (1 face, pose 2, eye 111.9, score 0.799) | None | No metadata; UNVERIFIED provenance | **READY (eligible; embedding pending)** — 2 usable sources; skip `vinicius_0` (no face) |
| 9 | `yamal` | Lamine Yamal / Lamine Yamal | Yes (`yamal`) | Yes | 1: `yamal_0.jpg` 558×783; 1 face, pose 1, eye 87.3 px, yaw proxy −0.353, score 0.793 | None | Canon EXIF with empty Artist/Copyright; UNVERIFIED | **PARTIAL** — single moderate-yaw pose-1 source; needs embedding/visual QA or better local source |
| 10 | `rosalia` | Rosalía / Rosalía | Yes (`rosalia`) | Yes | 1: `rosalia_0.jpg` 1280×2117; 1 face, pose 2, eye 157.9 px, score 0.882 | None | No metadata; UNVERIFIED provenance | **READY (eligible; embedding pending)** — single high-res frontal source |
| 11 | `elonmusk` | Elon Musk / Elon Musk | Yes (`elonmusk`) | Yes | 1: `elonmusk_0.jpg` 377×503; 1 face, pose 2, eye 66.3 px, score 0.920 | None | Canon/Photoshop EXIF, no author/licence; UNVERIFIED | **READY (eligible; embedding pending)** — modest source resolution caveat |
| 12 | `rubius` | El Rubius / El Rubius | Yes (`rubius`) | Yes | 1: `rubius_0.jpg` 380×507; 1 face, pose 2, eye 49.3 px, score 0.717 | None | No metadata; UNVERIFIED provenance | **PARTIAL** — low resolution/small face and lowest detection score; needs better local source or careful visual QA |
| 13 | `listo` | Listo / Listo | Yes (`listo`) | Yes | 1: `listo_0.jpg` 540×360; 1 face, pose 2, eye 34.0 px, score 0.866 | None | No metadata (web commit mention "provided" only); UNVERIFIED | **PARTIAL** — very small source face (79×108 px box / 34 px eye distance) in tiny image; needs better local source |

**Inventory totals:** 13/13 exist in original web app and Android `EffectCatalog`; 13/13 effect source directories/files exist locally (27 files total, matching R3 counts); only Kirk had validated embeddings before this phase; Beast now implemented in this phase; **9 READY** (2 implemented: Kirk, Beast; 7 eligible pending future phases) and **4 PARTIAL** (speed, yamal, rubius, listo); **0 BLOCKED** (all have at least local source files, though partial ones need care). All provenance is documented honestly as PARTIAL/UNVERIFIED; no legal clearance claimed; no downloads/substitutions.

---

## C. Selected effect and reason

**Selected: `beast` (Beast; web label MrBeast).**
- **Why:** simplest technically viable candidate with **3 clear, high-resolution, single-face, frontal (pose 2) local portraits**; detector scores 0.828–0.889 and eye distances 109–361 px, all three cleanly detected/aligned without multi-face ambiguity (unlike speed) or tiny/low-res faces (unlike rubius/listo); README provides an aggregate provenance hint (Wikimedia Commons CC BY-SA attribution note) though still UNVERIFIED/not clearance; original web config/ID (`beast`, `mrbeastified` prefix) and Android `EffectSpec` already exist. No model/photo downloads or substitutions.
- Charlie Kirk remains unchanged; only `beast` added this phase. No other effects enabled.

---

## D. Source provenance and Beast embedding generation

**Pipeline version:** exact validated original GHOST ArcFace pipeline already used for Kirk and Phase 5.2.2A/5.3.1 (`phase5.2.2a` common code): SCRFD 10G bnkps detection at 640, InsightFace 0.2.1 five-pose 224 alignment via `crop_face_original`, original GHOST ArcFace model (`load_arcface`/`source_embedding_from_crop_rgb`), raw 512-d float32 output with **no extra L2 normalization**; original layout/conventions unchanged. No model/detector/alignment/blending/inference code modified. Script: private `~/models/kirkify/experiments/phase5.4/script/generate_beast_embeddings.py`; result log `logs/beast_diag_run.txt`, `logs/beast_diag.json`.

**Sources (read-only web repo commit `b0eba76`, `beasts/`):**
- `beast_0.jpg`: 651,498 B, 2136×2847, SHA-256 `5ab90107db318890053f0acc7fefdd90ed665cf6e187e57a741b4958edcd75b6`; 1 face, pose 2, eye 361.35 px, yaw proxy −0.155, score 0.861, finite 512 float32, norm 22.0852, repeat max abs diff 0.0, embedding SHA-256 `968bc596f67d08d45873e0269398612c2500aa9b39a76e11e5fd560959cf90b3`.
- `beast_1.jpg`: 122,287 B, 838×1017, SHA-256 `78177f123f547baa46c970e1230667b667080f31bf0d9e0b2749754ba72e46d7`; 1 face, pose 2, eye 109.34 px, yaw proxy −0.295, score 0.828, finite 512 float32, norm 24.3874, repeat max abs diff 0.0, embedding SHA-256 `7f8fb911f72d1c687555058f85b91cddaf535e439d2f9549f2f8e5eb91243215`.
- `beast_2.jpg`: 55,347 B, 534×712, SHA-256 `431e54c31b60a6690c7ca270f9968b78304262d187d8c895aee72a3866bd2ff8`; 1 face, pose 2, eye 110.79 px, yaw proxy 0.038, score 0.889, finite 512 float32, norm 22.4295, repeat max abs diff 0.0, embedding SHA-256 `3eba5d02969a32eeea7099202ec8ab70559792bba577c8c8e2cf28222d87c4e4`.
- Pairwise Beast cosine: `beast_0/1` 0.7135, `beast_0/2` 0.6995, `beast_1/2` 0.7328 (consistent identity cluster). Cross-cosine vs Kirk embeddings: −0.0255 to 0.0376 (clearly distinct, not reused/substituted).
- Beast concatenated bytes SHA-256 `1f60e6474db8a32970766d6170c6fbe30e00a7065bb56622783f60a1e14ce4e2`.
- **Provenance status:** original web repo README states `beasts/*.jpg` are from Wikimedia Commons (CC BY-SA) and require attribution if redistributed; no individual file pages/authors/versions/licence evidence were found/verified; metadata absent on all 3 files. UNVERIFIED/private-use-only; **not legal clearance**; do not redistribute publicly. No downloads/new portraits; source files not copied into repo; embeddings/private bundle stay outside Git.

**Private bundle creation (outside Git):**
- New clean beta bundle `~/models/kirkify/phase5.4-charlie-beast-beta-bundle` (mode 700/600): hard-linked unchanged GHOST/SCRFD models; `effects/effect_embeddings.bin` **12,288 B** = original Kirk 6,144 B **byte-for-byte preserved** + appended 3×2,048 B Beast vectors; first 6,144 B SHA-256 remains `ca17b77a9f9389764f276631b4e47dc779e7e534a0ed085bbbfcf992a789eceb`; new total embeddings SHA-256 `ab64b6739dfcb67c6ec82d496bdc963526e87f19aeea1da76bf0faa9cfd131b1`.
- `effects/effect-manifest.json` version `phase5.4-charlie-beast-1` (7,058 B SHA-256 `5f3efa1697391b5f0e35d356f4ed6c2cf3285e8c9f50fca308c999a4e5c338bd`): 13 official entries in catalog order; **Kirk `available_private` count 3 (start 0)** provenance preserved; **Beast `available_private` count 3 (start 3)** with provenance including sources/SHA/README aggregate caveat/private-use not clearance; other 11 `pending_resources` count 0 with updated status reason; no `test_only_fixture`/test-only entry.
- Bundle manifest `bundleVersion` `phase5.4-charlie-beast-beta-bundle`, SHA-256 `ce34fd3210590fd1b40fd7f5a013a5715c4fb863bed152d06000ead481d02e19` (1,191 B); no `test/` or fixture entries.
- New validation bundle `~/models/kirkify/phase5.4-charlie-beast-validation-bundle` (same effects/models + existing 12 authorized test images; no fixture), manifest SHA-256 `b9e21af664c2f8ee920c7e07cb022552466f3e1bb2c140ebfe1d84b113b5d667`.
- Private inventory/logs: `~/models/kirkify/experiments/phase5.4/logs/phase5.4_bundle_inventory.json`.

---

## E. Technical implementation

- The existing generic architecture already supports multiple effects through the manifest/embedding ranges (`PrivateEffectRepository.parseEffectManifest`, `EffectRepository.embeddingsFor(effectId)`, `DefaultLocalPhotoProcessor` selecting/using only requested effect embeddings, catalog-driven UI). **No production pipeline or architecture rewrite was needed and no inference component was modified.**
- New private bundle manifest enables `beast` as `available_private` (3 embeddings) alongside `kirk`; unavailable effects remain `pending_resources`/disabled. Selecting Kirk loads vectors 0–2; selecting Beast loads vectors 3–5; unavailable effects return `EffectUnavailable` without fallback.
- Production code changes: only UI footer copy updated to `Phase 5.4`; no network/HTTP/backend/permission changes; no new dependencies; camera/gallery/preview/progress/cancel/error/result/MediaStore export unchanged; no fake loading.
- Test changes: `PrivateEffectRepositoryTest` adds two-effect range/isolation/no-fallback/no-test-fixture coverage; `DefaultLocalPhotoProcessorTest` verifies requested effect ID is passed exactly and unavailable does not fall back; `CastingScreenTest` adds Kirk+Beast enabled/11 pending/no-fixture selection test (existing single-effect and generic tests preserved); `CharlieKirkBetaInstrumentedTest` updates Phase 5.4 bundle assertions (Kirk+Beast 3+3 embeddings distinct, disabled effect returns `EffectUnavailable`), adds real-model Beast single-face+export test, switches disabled-effect test from now-enabled Beast to pending `tamames`; all Charlie Kirk single/multi/repeat/cancel/strong-profile/missing-input regression tests remain. `LocalUiInstrumentedTest` generic manifest-driven assertions pass.

---

## F. Tests, emulator regression and CI

**Accelerated emulator environment:** AVD `appium_api36`, API 36, Google APIs x86_64, 6 vCPU/4 GB, KVM hardware acceleration (`/dev/kvm` + kvm-vm + 6 kvm-vcpu FDs confirmed; no VirtualBox conflict), launched `-no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot`; airplane mode `1`, `Active default network: none`. Private validation build (outside Git): `validation-app-debug.apk` 412,955,983 B SHA `cf75b2be41a7faeb650d2a429c145a6e859f3b27f22e1daef2ddb322062519f9`; `validation-androidTest.apk` 1,224,365 B SHA `78d802ac3fc341ff2acf51d21741a51673488fdf8e3b566d9119701e530f3681`.

**All available instrumented tests:** `am instrument -w -r com.ghostalex07.kirkify.debug.test/androidx.test.runner.AndroidJUnitRunner` — **`OK (24 tests)`**, `Time: 49.639`, 0 failures; 20 assertion passes + 4 JUnit-assumption skips (3 fixture-only `LocalPipelineInstrumentedTest` because validation bundle has no fixture + 1 legacy synthetic GHOST test). **[V] emulator**

**Full-model results:**
- **Charlie Kirk regression (unchanged behavior/output):** single face on `williams_target.jpg` result 255,533 B SHA-256 `a45107a5f6ece01c42e811449df6935231a3f28620338b180d5f729e20913e2f` — identical deterministic output to Phase 5.3.2/5.3.3; stages `LoadingAssets, Detecting, SwappingFace(1,1), BlendingFace(1,1), Saving`; 1/1/0; cold `stateMs=5299`, `totalMs=7814`, PSS before 125,436 kB / after 916,731 kB; export hash matched. Charlie 7-face group `detected=7/swapped=7/rejected=0`, stages 1..7 sequential, result 377,886 B SHA `6776d7f1…`, `totalMs=7051`; strong-profile rejected `NoUsableFace([STRONG_PROFILE])` savedDelta 0; cancellation at swap leaves no Saving/result/tmp; repeated 3 runs 1155/1138/1939 ms PSS ~1,012,775 kB cleanupDeleted=true; missing input typed error. All Charlie tests passed. **[V] emulator**
- **Beast full-model single face:** real SCRFD → alignment → GHOST with Beast embedding → inverse/blend/reconstruction → JPEG save → bitmap decode → MediaStore export: **PASS**, effect `beast`, `isTestOnly=false`, 1 detected/1 swapped/0 rejected, stages `LoadingAssets, Detecting, SwappingFace(1,1), BlendingFace(1,1), Saving`, result JPEG **255,444 B** SHA-256 **`1100e67faeb142604c9857ef0549e29962136efe74947eca57b7215e907a3d3f`**, metadata effectId `beast`, 960×1200; exported file hash matched; `totalMs=1332` (warm run after Charlie/session init), PSS before 977,963 kB / after 1,012,543 kB. **[V] emulator**
- Bundle availability/embeddings: 13 options in catalog order; Kirk 3 finite 512-d embeddings norms 20.5922/21.2539/18.2319; Beast 3 finite 512-d embeddings norms 22.0852/24.3874/22.4295; Beast vector 0 ≠ Kirk vector 0; 11 pending; no fixture; disabled `tamames` returns `EffectUnavailable`. **[V] emulator**
- **JVM:** `./gradlew :app:testDebugUnitTest --rerun-tasks` — **22 suites, 170 tests, 0 failures/errors/skipped** (includes new repository isolation, processor no-fallback, and Compose Kirk+Beast selection tests). **[V]**
- **Lint:** `:app:lintDebug` — **0 errors, 7 non-blocking warnings** (`UsableSpace`×4, `NewerVersionAvailable`, `PluralsCandidate`, `ChromeOsAbiSupport`). **[V]**
- **Clean weight-free builds:** `./gradlew clean :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest --rerun-tasks` — **BUILD SUCCESSFUL**, no private entries in APKs:
  - debug `77,804,754 B` SHA-256 `f9a25d82e3712d20b6179818158df3f66560dfbbd00341154f9f620e65cd0c2c`
  - unsigned release `30,280,719 B` SHA-256 `37422788a686a4368b1ea24464a640b0845ff05e5b3f1521b4d3454246b0b65e`
  - debug androidTest `1,171,030 B` SHA-256 `a897704385ef2b043eab6801cd1c77b4c493a48cc9a65ad82e99cb0580f87d98`
- **CI:** pushed commits verified in GitHub Actions Android CI (weight-free; unit tests/lint/debug/unsigned release/upload debug APK); exact run IDs/status recorded in final verification note/final report.

---

## G. Visual QA of actual Android Beast result

**Exact Android-generated artifact preserved privately outside Git:** `~/models/kirkify/experiments/phase5.4/qa/android_beast_williams.jpg`, 255,444 B, SHA-256 `1100e67faeb142604c9857ef0549e29962136efe74947eca57b7215e907a3d3f`, metadata `android_beast_williams.json` (effectId `beast`, isTestOnly false, 960×1200, 1/1/0). Inspected original target vs Android result full frame and 3× face closeup (`qa/android_beast_vs_target_full.jpg`, `qa/android_beast_vs_target_closeup.jpg`, private). Host reference check: rendered the same target with the 3 Beast embeddings via Phase 5.2.2B host pipeline (`qa/host_beast_{0,1,2}_williams.jpg`); Android vs host reference MAE **1.160–1.375 / 255** (closest beast_0 1.160), host output embedding cosine to Beast source **0.869–0.875** and to target **−0.048 to 0.034** — objective confirmation the Android output used the correct Beast embedding and matches the validated reference rendering (not Kirk/fallback).

**Findings (accepted for private beta with documented non-blocking limitations):**
- **Identity:** clearly a different masculine MrBeast/Beast-style face versus original target and versus Kirk result; consistent with host reference; long target hair/suit/background preserved; recognizable resemblance to Beast source though target's long hair makes it stylized.
- **Alignment/proportions:** face centered in the hair opening; eyes/nose/mouth/chin proportioned plausibly; no double face, no gross distortion or wrong mirror.
- **Eyes/expression:** subtle gaze asymmetry/upward-looking expression from source-vs-target gaze/pose mismatch; mild uncanny look at closeup, less visible at normal size; consistent with host reference, not an alignment-code bug.
- **Mouth/teeth:** slightly soft/uneven smile and teeth blending (typical GHOST 256 output/alpha blend); no severe gap/corruption.
- **Beard/neck shadows:** visible mustache/stubble/jaw shadowing (brownish-gray) from source beard/stubble and luminance blend; acceptable stylized result, slightly heavy at closeup.
- **Blending boundaries:** smooth face/hairline/cheek/jaw transition, no visible mask edge, rectangular/elliptical seam, halo, or background change.
- **Skin tone/luminance/artifacts:** skin tone/luminance close to target lighting; no full-frame color shift, holes, black/white blocks, NaNs, banding, or JPEG corruption; decode/dimensions/hash verified.
- **Charlie Kirk result:** deterministic output unchanged (same SHA as previously approved Phase 5.3.2 QA) — no regression in previous visual baseline.

---

## H. Offline verification

- Airplane mode `1` and `Active default network: none` verified for full instrumented run and final beta launch. All full-model processing (model extraction/SHA, ORT init, SCRFD, alignment, GHOST with Kirk and Beast embeddings, blending, JPEG save/decode, MediaStore export) succeeded offline. **[V]**
- New beta APK and weight-free default APKs request **no INTERNET/ACCESS_NETWORK_STATE**; only AndroidX internal `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` remains; no HTTP/backend code/config reintroduced. `dumpsys package` confirmed requested permissions on new beta only dynamic receiver permission. No packet-level audit performed; offline proof is airplane-mode execution + manifest/APK/source/dependency checks. **[V]**

---

## I. New private beta APK, rollback and APK details

**New Phase 5.4 private beta APK (rebuilt cleanly from final source, outside Git):**
- Path: `~/models/kirkify/experiments/phase5.4/apk/kirkify-charlie-beast-beta-phase5.4-debug.apk` (mode 600, not published)
- Size **409,623,761 B**; SHA-256 **`56e4666e4b3c3142f7509de57bfcafa007f03cda6a9d6656727d0dd1d001c885`**
- Package `com.ghostalex07.kirkify.debug`, versionName `0.1.0` / versionCode `1`; minSdk `26`, target/compile SDK `37`; ABIs `arm64-v8a`, `x86_64`
- Signing: APK Signature Scheme **V2**, debug cert `CN=Android Debug`, cert SHA-256 `a3fa2b3d11f7569a07de83539e08748c20699f583f1bd147e8fccf2b5162f3c2`; debug-signed private beta only (no release keystore/signing work)
- Permissions: only `com.ghostalex07.kirkify.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; no network permission; no network security config
- Embedded private bundle: exactly 5 files — GHOST 514,902,950 B SHA `4eac2802…`, SCRFD 16,923,827 B SHA `5838f7fe…`, effect manifest 7,058 B SHA `5f3efa16…`, effect embeddings 12,288 B SHA `ab64b673…` (first 6,144 B Kirk SHA `ca17b77a…` byte-for-byte preserved + 6,144 B Beast SHA `1f60e647…`), bundle manifest 1,191 B SHA `ce34fd32…`; **no `test/`, fixture or source portraits**. Bundle inventory private `logs/phase5.4_bundle_inventory.json`.
- Installed/launched offline on KVM API 36 emulator: `Status: ok`, `LaunchState: COLD`, `TotalTime: 3392 ms`; Home screenshot shows Kirk selected/enabled, Beast enabled with white dot (not pending), Tamames and following tiles `PENDING`; selecting Beast shows Beast selected with checkmark and Kirk still enabled/unselected, no fixture. Private screenshots `qa/phase54_beta_home.png`, `qa/phase54_beta_beast_selected.png`, `qa/final_phase54_beta_home.png`. **[V] emulator**
- Note: an intermediate non-clean Phase 5.4 beta build was discarded and rebuilt from clean due stale incremental packaging padding; the path/hash above is the final clean verified artifact.

**Preserved rollback APK (untouched):** `~/models/kirkify/experiments/phase5.3.3/apk/kirkify-charlie-kirk-beta-phase5.3.3-debug.apk` — 409,715,476 B SHA-256 `85a6b84b4f8ae491b115bf91ca7f791828053d28758bad89fa8960ecfb3fb92f`; older Phase 5.3.1 APK also untouched. Existing Phase 5.3.1 bundles remain unchanged and usable as Charlie-only rollback (new bundle requires Phase 5.4 manifest/embeddings for Beast + Kirk). No public release/upload.

---

## J. User-reported POCO physical-device validation (not measured by us)

The user reports having manually tested the **Phase 5.3.3 beta on the physical POCO F7 Pro** and that the app and GHOST model work correctly. **This is recorded strictly as user-reported validation only:** the device was not connected during Phase 5.4, no ADB checks were run against it, no logs/screenshots were collected by this agent, and no latency/memory/thermal/battery or Beast-on-POCO measurements are claimed or invented. Physical POCO validation of the new Phase 5.4 Beast effect was not performed by this work.

---

## K. Status distinctions, remaining blockers and next recommendation

| Area | Status |
|---|---|
| 13-effect inventory and diagnostics | Implemented/documented (all 13 inspected; 27 source files locally checked; 9 READY, 4 PARTIAL, 0 BLOCKED) |
| Charlie Kirk | Implemented Phase 5.3; emulator-tested and visually inspected earlier (deterministic SHA unchanged Phase 5.4); user-reported working on POCO (not independently measured) |
| Beast/MrBeast | Implemented Phase 5.4; full-model emulator-tested; actual Android JPEG visually inspected/accepted with caveats; **not physically validated** |
| Other 11 effects | Inventory/diagnostics only; not implemented/tested; no embeddings generated |
| Offline/no-network | Verified on emulator + manifest/APK/dependency audit |
| Physical POCO Phase 5.4 | Not performed by agent (user-reported Phase 5.3.3 only, no numbers) |

**Remaining limitations/blockers:**
- Only 2 of 13 effects are implemented (Kirk, Beast); 11 remain `pending_resources`; no final 27 embeddings exist (6/27 vectors generated privately).
- Provenance/licensing unresolved for all private portraits (Kirk PARTIAL/UNVERIFIED; Beast README aggregate Wikimedia CC BY-SA claim only, no per-file evidence; others UNVERIFIED); private-use-only beta, not legal clearance/redistribution.
- Beast visual QA has non-blocking GHOST 256/style limitations (slight gaze asymmetry, soft/uneven teeth, stubble/jaw shadow); not production quality; only single authorized target image visually tested for Beast (no multi-face/other-scene Beast visual QA yet).
- PARTIAL effects need source care: speed multi-face ambiguity; yamal single moderate-yaw pose1; rubius low-res; listo tiny face; vinicius has one no-face source skipped.
- Private debug-signed APK (~410 MB) requires external private bundle staging; no private release signing; no public release.
- No independent physical-device validation/performance/thermal measurements for Phase 5.4; no packet-level network capture.

**Recommended next effect for a future authorized phase (Phase 5.5 not started):** **`netanyahu`** — 3 clear, high-resolution, single-face, frontal local portraits with strong detector scores (0.832–0.891) and good eye distances (104–178 px); alternative simplest `tamames` (single clean frontal) or `willyrex` (5 clear local sources). All require private-use/provenance caveats and batch embedding/visual QA, and no next-phase work should start without explicit authorization.

---

## L. Source/private-resource hygiene, commits, push and CI

- **Private resources outside Git:** no models, source portraits, embeddings, private bundles, QA images or APKs are tracked (`git ls-files` scan clean); all private artifacts remain under `~/models/kirkify/` (`phase5.4-charlie-beast-*` bundles, `experiments/phase5.4/{apk,embeddings,logs,qa,script}`). Original web repo `/home/vaca/proyectos/kirkify.me-main` untouched/clean at `b0eba76`.
- **Commits on `main`:**
  - `81f8e5e` — `Enable Beast effect alongside Charlie Kirk with Phase 5.4 bundle tests` (5 files changed: footer copy + JVM repository/processor/Compose tests + instrumented Phase 5.4/Beast tests).
  - `bfb90c5` — `Document Phase 5.4 effect expansion and Beast validation` (3 files: new Phase 5.4 report, README status/docs index, architecture note).
- Pushed `main` `536fa7a..bfb90c5` (`bfb90c5bf0a58b73cd4c8532aa398435d019647e`) to `origin`; final verification commit records these results and CI run.
- **CI run `49819706390` — SUCCESS** (Android CI `Test, lint and build`, 5m08s, head `bfb90c5`): Gradle validation, unit tests, lint, assemble debug, assemble unsigned release and upload weight-free debug APK all passed; CI had no private bundle/models and remained weight-free/offline. Final verification commit CI status recorded in final report; emulator stopped; Android worktree clean; **no Phase 5.5 started**.
