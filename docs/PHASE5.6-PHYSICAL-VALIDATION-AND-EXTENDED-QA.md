# Phase 5.6 — Physical Device Validation & Extended QA

**Date:** 2026-12-16
**Phase:** 5.6 — extended host/emulator QA across all 13 effects, physical POCO checklist preparation, and honest physical-validation status. **No Phase 5.7 started; no redesign/working inference changes; no new APK; no public release; original web repo untouched.**

## Outcome

- **Physical POCO F7 Pro validation is PENDING / NOT PERFORMED in this session:** initial `adb devices -l` showed no devices attached (no POCO serial available). No physical measurements or claims are invented; a concrete manual checklist is provided below.
- **Emulator extended QA: PASS for available scope.** All 13 effects were tested across multiple authorized target types (frontal single-face, different portrait, 2-face, mask/hand occlusion, rotated +45°, 7-face crew, plus runtime-derived mixed profile+frontal), strong-profile rejection, no-face typed error, cancellation, small/tiny/border targets, repeated processing, export/cleanup and offline airplane-mode operation. All actual Android JPEGs were reviewed via contact sheets/closeups and host identity analysis.
- **No production/inference bugs found; no app code, bundle or APK change required.** Only a new extended-QA instrumented test file and docs were added. Existing private Phase 5.5 reference APK verified intact and preserved unchanged.
- **Tests:** JVM **22 suites / 171 tests / 0 failures**; instrumented **`OK (32 tests)`**, Time 304.093 s on KVM API 36 x86_64 emulator in airplane mode; lint **0 errors / 7 warnings**; clean weight-free debug/release/androidTest builds pass; CI pending/verified after push (recorded below).
- User-reported earlier Phase 5.3.3 app + GHOST working on physical POCO remains **user-reported only**, not measured here.

---

## A. Initial repository and artifact state

| Item | Verified state |
|---|---|
| Android repo | `~/proyectos/kirkify-android`, branch `main`, clean at `07d9b364d6f6e8c90dfde6567aa784a09d8c6833` (`Record Phase 5.5 commit and CI results`); no uncommitted changes before Phase 5.6 test/docs additions. **[V]** |
| Original web repo | `/home/vaca/proyectos/kirkify.me-main` clean/read-only at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`; untouched. **[V]** |
| Private Phase 5.5 beta bundle | `~/models/kirkify/phase5.5-all-effects-beta-bundle`: 13 effects `available_private`, 26 embeddings / 53,248 B SHA `557b1c15…`, effect manifest SHA `73afa068…`, bundle manifest SHA `823ebe9c…`; preserved unchanged. **[V]** |
| Validation bundle | `~/models/kirkify/phase5.5-all-effects-validation-bundle` (same effects + 12 authorized test images); preserved unchanged. **[V]** |
| Reference APK (Phase 5.5) | `~/models/kirkify/experiments/phase5.5/apk/kirkify-all-effects-beta-phase5.5-debug.apk` — exists, **409,663,341 B**, SHA-256 **`724fe626a6d9b798dd092ca021dad905ca83d6c09c98751cf31618d16f4613e7`** matches expected; package `com.ghostalex07.kirkify.debug`, 0.1.0/1, minSdk 26/target 37, ABIs `arm64-v8a` + `x86_64`, V2 debug-signed cert SHA-256 `a3fa2b3d…`, only AndroidX internal `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (no INTERNET), embedded 5 private bundle assets (manifest SHA `823ebe9c…`, effect manifest 12,523 B SHA `73afa068…`, embeddings 53,248 B SHA `557b1c15…`, GHOST/SCRFD unchanged), all 13 enabled, no fixture/test assets. **[V]** |
| Older rollback APKs | Phase 5.4 APK 409,623,761 B SHA `56e4666e…`; Phase 5.3.3 APK 409,715,476 B SHA `85a6b84b…`; Phase 5.3.1 APK 413,054,651 B SHA `5a8dee44…`; all preserved untouched. **[V]** |
| Emulator validation build | App source identical to reference; built with Phase 5.5 validation bundle for tests: `validation-app-debug.apk` 412,395,470 B SHA `473da270e39ef203f2d37fabe5d39f12fd2221001666c0a25960a2ea5b28de3b`; `validation-androidTest.apk` 1,264,988 B SHA `365d01103b1ae0a5a136353f9993c152ce9836112b7de34a7514c99497a53714` (private outside Git). |

---

## B. Physical device availability and install/startup results

- **Initial availability check:** `adb devices -l` returned `List of devices attached` with **no devices** — POCO F7 Pro was not attached. Per instruction, no waiting/polling for the device was done afterwards.
- **Physical install/startup results:** **PENDING / NOT PERFORMED** — no APK was installed on a physical device and no startup/processing/timing/memory/thermal results were captured in Phase 5.6.
- **User-reported prior result (not measured by this phase):** user previously reported manually testing the Phase 5.3.3 beta on physical POCO F7 Pro and that the app and GHOST model worked correctly. This remains user-reported only; no data invented; all Phase 5.6 metrics below are emulator-only.

---

## C. Extended QA environment and method

- KVM-accelerated AVD `appium_api36` (API 36, Google APIs x86_64, 6 vCPU / 4 GB RAM, `/dev/kvm` + kvm-vm + 6 kvm-vcpu FDs confirmed), launched with `-no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot`; airplane mode `1`, `Active default network: none` verified before runs.
- New test class `app/src/androidTest/.../Phase56ExtendedQaInstrumentedTest.kt` (private validation bundle required; skipped in weight-free CI):
  1. `extendedMatrixAcrossAllEffectsAndAuthorizedTargets`: every enabled effect × 7 authorized bundle targets (Williams frontal repeated twice, Jemison different portrait, two-face group, mask-occlusion derived, hand-occlusion derived, rotated +45°, 7-face crew) + runtime-derived mixed profile/frontal composite; asserts result success/effectId/counts/stages/metadata/JPEG decode/dimensions/MediaStore export/hash/temp absence; logs per-run latency/PSS/SHA/stage list; asserts all 13 effects produce distinct outputs for each target.
  2. `strongProfileRejectedForEveryEffectWithoutSavingOrTemp`: all 13 effects reject `bigfoot_profile.jpg` as `NoUsableFace(["STRONG_PROFILE"])`, no output/temp; policy not weakened/forced.
  3. `noFacesDetectedReturnsTypedErrorForEveryEffectWithoutSaving`: all 13 effects return `NoFacesDetected` on `aldrin_b.jpg`, no output/temp.
  4. `cancellationAtSwapForEveryEffectLeavesNoResultOrTemp`: all 13 effects cancel at `SwappingFace`, no Saving/result/temp.
  5. `mixedProfileAndFrontalTargetSwapsOnlyAcceptedFaceForEveryEffect`: runtime-composed 832×600 JPEG from authorized `williams_target` crop + `bigfoot_profile` (created at runtime in app cache, not committed/added to bundle); all 13 effects detect 2 faces, swap 1 frontal, reject 1 profile (`STRONG_PROFILE`), export 1 result; visually verified profile side remains unchanged.
  6. `smallTinyAndBorderTargetsProcessWithPolicyBehaviorRecorded`: `jemison_small.jpg`, `jemison_tiny.jpg`, `jemison_border_left.jpg` with Kirk; all detect/swap 1/1/0, metadata/export/results verified, warnings recorded (all empty because default numeric warning thresholds are null/calibration-gated per R2 and these targets align to pose 2; no policy change).
- Existing suites also rerun: `Phase55AllEffectsInstrumentedTest`, `CharlieKirkBetaInstrumentedTest`, `LocalPipelineInstrumentedTest` (fixture-only tests skip), `LocalUiInstrumentedTest`, `GhostOnnxInstrumentedTest` (legacy synthetic model test skips), `AppSmokeTest`, `PhotoPreparerInstrumentedTest`.
- Actual Android result JPEGs pulled privately from app result store via `adb exec-out run-as ...` into `~/models/kirkify/experiments/phase5.6/qa/extended_results/` (107 files: 104 matrix distinct cases + 3 edge cases), hashes matched test logs; contact sheets in `qa/phase56_sheet_*.jpg`; runner logs `logs/extended_matrix.tsv`, `logs/extended_class_logcat.txt`, `logs/all_instrumented_logcat_final.txt`. All private/outside Git.

---

## D. 13-effect target matrix and results

**Per-effect test coverage:** every effect ran **7 authorized validation-bundle photos** (Williams single frontal ×2 runs, Jemison second portrait, Two-face authorized, mask-occlusion, hand-occlusion, rotated +45°, 7-face crew) = **8 successful output runs / 7 distinct authorized photos**, plus **1 runtime-derived mixed profile/frontal composite** = **8 distinct target images / 9 successful output runs**; plus 1 strong-profile reject, 1 no-face error and 1 cancellation call = **12 pipeline calls per effect** (Kirk additionally 3 small/tiny/border edge targets =15 calls). Total matrix = **117 successful target runs** (`13×9`) + **3 edge outputs** + 13 strong-profile rejects + 13 no-face errors + 13 cancellations across 13 effects. Every run passed assertions (correct effectId, detected/swapped/rejected counts, stage sequences, metadata, JPEG decode/dimensions, MediaStore export path/hash, no `.tmp`). All 117 matrix outputs had unique hashes within each target across effects; no temp files remained.

| Effect | Target images / runs tested | Runtime/logic outcome | Host intended-identity cosine × extended targets (min / avg / max; intended best) | Visual QA summary (extended + Phase 5.5 baseline) | Status |
|---|---|---|---|---|---|
| `kirk` | 7 authorized bundle photos (Williams, Jemison, two-face, mask-occlusion, hand-occlusion, rot+45, 7-face crew) + 1 derived mixed composite = **8 distinct target images**; 9 successful runs (Williams repeated) + strong-profile/no-face/cancel checks = **12 pipeline calls** (15 incl. 3 edge targets for Kirk) | 117-run matrix: this effect **9/9 success** (all expected counts/stages), strong-profile rejected, no-face typed error, cancel no output, mixed per-face reject/skip passed | 0.673 / 0.758 / 0.918 (best-match all True) | Recognizable Charlie Kirk; minor mouth/teeth softness and subtle jaw/beard shadow; smooth boundaries across all target types. |
| `beast` | 7 authorized bundle photos (Williams, Jemison, two-face, mask-occlusion, hand-occlusion, rot+45, 7-face crew) + 1 derived mixed composite = **8 distinct target images**; 9 successful runs (Williams repeated) + strong-profile/no-face/cancel checks = **12 pipeline calls** (no edge extras) | 117-run matrix: this effect **9/9 success** (all expected counts/stages), strong-profile rejected, no-face typed error, cancel no output, mixed per-face reject/skip passed | 0.758 / 0.836 / 0.915 (best-match all True) | Distinctive masculine Beast/MrBeast-style face; slight gaze asymmetry/teeth softness, mustache/jaw shadow; good across targets. |
| `tamames` | 7 authorized bundle photos (Williams, Jemison, two-face, mask-occlusion, hand-occlusion, rot+45, 7-face crew) + 1 derived mixed composite = **8 distinct target images**; 9 successful runs (Williams repeated) + strong-profile/no-face/cancel checks = **12 pipeline calls** (no edge extras) | 117-run matrix: this effect **9/9 success** (all expected counts/stages), strong-profile rejected, no-face typed error, cancel no output, mixed per-face reject/skip passed | 0.717 / 0.791 / 0.892 (best-match all True) | Older masculine stylized face, smooth skin, teeth softness/jaw shadow; identity less crisp than high-res sources but consistent; acceptable with caveat. |
| `speed` | 7 authorized bundle photos (Williams, Jemison, two-face, mask-occlusion, hand-occlusion, rot+45, 7-face crew) + 1 derived mixed composite = **8 distinct target images**; 9 successful runs (Williams repeated) + strong-profile/no-face/cancel checks = **12 pipeline calls** (no edge extras) | 117-run matrix: this effect **9/9 success** (all expected counts/stages), strong-profile rejected, no-face typed error, cancel no output, mixed per-face reject/skip passed | 0.641 / 0.762 / 0.864 (best-match all True) | Masculine face coherent across targets; selected intended subject embedding; mild eye asymmetry/teeth softness; good. |
| `willyrex` | 7 authorized bundle photos (Williams, Jemison, two-face, mask-occlusion, hand-occlusion, rot+45, 7-face crew) + 1 derived mixed composite = **8 distinct target images**; 9 successful runs (Williams repeated) + strong-profile/no-face/cancel checks = **12 pipeline calls** (no edge extras) | 117-run matrix: this effect **9/9 success** (all expected counts/stages), strong-profile rejected, no-face typed error, cancel no output, mixed per-face reject/skip passed | 0.745 / 0.807 / 0.896 (best-match all True) | Masculine face with goatee/mustache shadow; minor teeth softness; consistent across targets. |
| `netanyahu` | 7 authorized bundle photos (Williams, Jemison, two-face, mask-occlusion, hand-occlusion, rot+45, 7-face crew) + 1 derived mixed composite = **8 distinct target images**; 9 successful runs (Williams repeated) + strong-profile/no-face/cancel checks = **12 pipeline calls** (no edge extras) | 117-run matrix: this effect **9/9 success** (all expected counts/stages), strong-profile rejected, no-face typed error, cancel no output, mixed per-face reject/skip passed | 0.653 / 0.752 / 0.900 (best-match all True) | Older face with wrinkles/age cues preserved; slightly uncanny eye/smile area, soft teeth; lowest extended average identity but intended match always best; acceptable with quality caveat. |
| `vegeta777` | 7 authorized bundle photos (Williams, Jemison, two-face, mask-occlusion, hand-occlusion, rot+45, 7-face crew) + 1 derived mixed composite = **8 distinct target images**; 9 successful runs (Williams repeated) + strong-profile/no-face/cancel checks = **12 pipeline calls** (no edge extras) | 117-run matrix: this effect **9/9 success** (all expected counts/stages), strong-profile rejected, no-face typed error, cancel no output, mixed per-face reject/skip passed | 0.738 / 0.798 / 0.867 (best-match all True) | Coherent masculine smile; slightly generic/smooth; stubble/jaw shadow; acceptable. |
| `vinicius` | 7 authorized bundle photos (Williams, Jemison, two-face, mask-occlusion, hand-occlusion, rot+45, 7-face crew) + 1 derived mixed composite = **8 distinct target images**; 9 successful runs (Williams repeated) + strong-profile/no-face/cancel checks = **12 pipeline calls** (no edge extras) | 117-run matrix: this effect **9/9 success** (all expected counts/stages), strong-profile rejected, no-face typed error, cancel no output, mixed per-face reject/skip passed | 0.731 / 0.796 / 0.879 (best-match all True) | Masculine face with tan skin; mild teeth softness; coherent across targets; good. |
| `yamal` | 7 authorized bundle photos (Williams, Jemison, two-face, mask-occlusion, hand-occlusion, rot+45, 7-face crew) + 1 derived mixed composite = **8 distinct target images**; 9 successful runs (Williams repeated) + strong-profile/no-face/cancel checks = **12 pipeline calls** (no edge extras) | 117-run matrix: this effect **9/9 success** (all expected counts/stages), strong-profile rejected, no-face typed error, cancel no output, mixed per-face reject/skip passed | 0.717 / 0.783 / 0.850 (best-match all True) | Young masculine face coherent despite moderate-yaw pose-1 source; slight gaze asymmetry/teeth softness; acceptable with caveat. |
| `rosalia` | 7 authorized bundle photos (Williams, Jemison, two-face, mask-occlusion, hand-occlusion, rot+45, 7-face crew) + 1 derived mixed composite = **8 distinct target images**; 9 successful runs (Williams repeated) + strong-profile/no-face/cancel checks = **12 pipeline calls** (no edge extras) | 117-run matrix: this effect **9/9 success** (all expected counts/stages), strong-profile rejected, no-face typed error, cancel no output, mixed per-face reject/skip passed | 0.764 / 0.823 / 0.892 (best-match all True) | Coherent female face, eyes/brows/hair natural; minor teeth softness; high identity consistency; good. |
| `elonmusk` | 7 authorized bundle photos (Williams, Jemison, two-face, mask-occlusion, hand-occlusion, rot+45, 7-face crew) + 1 derived mixed composite = **8 distinct target images**; 9 successful runs (Williams repeated) + strong-profile/no-face/cancel checks = **12 pipeline calls** (no edge extras) | 117-run matrix: this effect **9/9 success** (all expected counts/stages), strong-profile rejected, no-face typed error, cancel no output, mixed per-face reject/skip passed | 0.697 / 0.769 / 0.888 (best-match all True) | Recognizable older masculine face; mild smile/gaze softness; good with caveat. |
| `rubius` | 7 authorized bundle photos (Williams, Jemison, two-face, mask-occlusion, hand-occlusion, rot+45, 7-face crew) + 1 derived mixed composite = **8 distinct target images**; 9 successful runs (Williams repeated) + strong-profile/no-face/cancel checks = **12 pipeline calls** (no edge extras) | 117-run matrix: this effect **9/9 success** (all expected counts/stages), strong-profile rejected, no-face typed error, cancel no output, mixed per-face reject/skip passed | 0.682 / 0.782 / 0.861 (best-match all True) | Softer/generic masculine face due low-res small source; teeth/jaw softness; identity consistency lower; acceptable with quality caveat. |
| `listo` | 7 authorized bundle photos (Williams, Jemison, two-face, mask-occlusion, hand-occlusion, rot+45, 7-face crew) + 1 derived mixed composite = **8 distinct target images**; 9 successful runs (Williams repeated) + strong-profile/no-face/cancel checks = **12 pipeline calls** (no edge extras) | 117-run matrix: this effect **9/9 success** (all expected counts/stages), strong-profile rejected, no-face typed error, cancel no output, mixed per-face reject/skip passed | 0.617 / 0.726 / 0.881 (best-match all True) | Glasses preserved coherently, but softest/most generic identity (lowest extended min identity cosine 0.617); teeth/glasses-edge softness; acceptable with strongest source-quality caveat. |

**Extended host identity verification:** 182 face outputs across the 7 authorized targets (single-face targets + 2-face ×2 + 7-face ×7 per effect) were aligned with target geometry and evaluated with host ArcFace: **182/182** had the intended effect as the closest source-effect match (intended cosine **0.617–0.918**; target cosine low; details private `logs/host_identity_extended.json`). This corroborates that multi-face/occlusion/rotation targets used the correct effect embedding and did not silently fall back.

**Target-level visual findings (actual Android JPEGs):**
- `williams_target` (frontal): consistent with Phase 5.5 full/closeup QA; all 13 coherent, background preserved; existing per-effect caveats.
- `jemison_a` (different portrait, orange suit): all 13 swapped correctly, suit/background preserved; identities coherent; slight source-dependent softness/generic look for weaker sources; no double faces/mask edges.
- `two_faces_authorized` (two separate portrait panels): both faces swapped by every effect (2/2/0), consistent identity in both panels, backgrounds preserved, no skipped panel/double face.
- `williams_mask_occlusion` (derived white mask covering nose/mouth): all 13 still detected/swapped the visible face and preserved the white occlusion rectangle; artifact is target-derived occlusion, not a code bug; no crash/corruption. Quality limited by occlusion as expected.
- `williams_hand_occlusion`: all 13 coherent, hand/occlusion preserved, no boundary anomalies.
- `williams_rot_p45` (rotated +45° with white triangle padding): all 13 handled rotation correctly via five-template alignment, face orientation/background triangle preserved, no wrong mirror/double face.
- `sts47_crew` (7 faces): all 13 swapped all 7 faces sequentially (7/7/0); group composition/uniforms/background preserved; host identity intended best for all 91 face outputs; small faces naturally softer at contact-sheet scale; no skipped/double faces.
- `mixed_profile_frontal` (derived composite): all 13 swapped only frontal side and left profile side untouched; 2 detected, 1 swapped, 1 rejected `STRONG_PROFILE`; visually confirmed profile panel unchanged.
- `jemison_small` / `jemison_tiny` / `jemison_border_left` (Kirk): processed 1/1/0/exported; tiny/small target outputs limited by input resolution; border-left face swapped near edge; warnings empty due null numeric thresholds.

---

## E. Multi-face, rejection, warning, cancellation and edge-case results

- **Two-face (`two_faces_authorized`)**: 13/13 effects → 2 detected, 2 swapped, 0 rejected, stage sequence `SwappingFace(1,2), BlendingFace(1,2), SwappingFace(2,2), BlendingFace(2,2)`, Saving; distinct outputs.
- **7-face crew (`sts47_crew`)**: 13/13 effects → 7 detected, 7 swapped, 0 rejected, sequential stages 1..7 + Saving; 5,569 ms avg (4,425–7,010 ms); single runtime session reuse; all 91 face identities matched intended source best.
- **Mixed per-face reject/skip**: 13/13 effects → 2 detected, 1 swapped, 1 rejected `STRONG_PROFILE`, rejectionReasons `[STRONG_PROFILE]`, accepted frontal swapped and profile untouched; no save/temp leak; JVM unit tests additionally cover mixed rejection/acceptance orchestration.
- **Strong-profile rejection**: 13/13 effects rejected `bigfoot_profile.jpg` with typed `NoUsableFace(["STRONG_PROFILE"])`, savedDelta 0, no temp; policy preserved, not forced through.
- **No-face target**: 13/13 effects return typed `NoFacesDetected` on `aldrin_b.jpg`, savedDelta 0, no temp.
- **Cancellation**: 13/13 effects cancel at `SwappingFace(1,1)` after detection (current blocking swap completes then cooperative cancel), no Blending/Saving, savedDelta 0, no temp.
- **Warnings**: all matrix and edge warnings arrays were empty; default `QualityPolicy` numeric thresholds are intentionally null/calibration-gated (Phase 5.2.6 R2); pose-2 targets trigger no template warnings; strong-profile template 0/4 rejection works. No policy weakened or modified.
- **Edge targets**: Kirk succeeds on small/tiny/border-left targets with valid metadata/export; no crash; not used for effect-quality judgment.

---

## F. Performance, memory and thermal observations (emulator only, not POCO)

**Full instrumented suite:** `am instrument -w -r com.ghostalex07.kirkify.debug.test/androidx.test.runner.AndroidJUnitRunner` — **`OK (32 tests)`**, Time **304.093 s** (22 assertion passes + 4 JUnit-assumption skips + 6 new extended tests all passed), airplane mode.

**Per-effect extended matrix timing/PSS (9 warm runs per effect across targets; includes cold first run in overall min/max; emulator-only):**

| Effect | Matrix runs | Latency min / avg / max | PSS after range |
|---|---|---|---|
| `kirk` | 9 | 1131 / 2184 / 5526 ms | 935809–999037 kB |
| `beast` | 9 | 1158 / 1950 / 6052 ms | 989462–998933 kB |
| `tamames` | 9 | 1033 / 1950 / 7010 ms | 989543–1002003 kB |
| `speed` | 9 | 1080 / 1962 / 5297 ms | 989543–998959 kB |
| `willyrex` | 9 | 999 / 1827 / 5573 ms | 989474–1004098 kB |
| `netanyahu` | 9 | 1100 / 1764 / 4425 ms | 989482–999038 kB |
| `vegeta777` | 9 | 1068 / 1819 / 5337 ms | 989562–998957 kB |
| `vinicius` | 9 | 1086 / 1896 / 5703 ms | 989574–998828 kB |
| `yamal` | 9 | 1054 / 1672 / 4616 ms | 989574–1002159 kB |
| `rosalia` | 9 | 1010 / 1567 / 4913 ms | 989566–999067 kB |
| `elonmusk` | 9 | 1024 / 1851 / 5848 ms | 989541–1002006 kB |
| `rubius` | 9 | 1071 / 1851 / 5555 ms | 989537–1004230 kB |
| `listo` | 9 | 1062 / 1961 / 6537 ms | 990710–1004090 kB |

- **Cold first real pipeline in extended class:** Kirk derived mixed composite (first test in process) 2,868 ms, PSS 264,083 → 935,809 kB (includes first model/session initialization in process); subsequent runs settle to ~990–1,004 MB PSS plateau.
- **Warm target averages (all effects):** Williams 1,359 ms avg (999–2,047 ms); Jemison 1,177 ms; two-face 1,776 ms; mask-occlusion 1,218 ms; hand-occlusion 1,309 ms; rot+45 1,705 ms; mixed composite 1,321 ms; 7-face crew 5,569 ms (4,425–7,010 ms) — KVM API 36 x86_64 emulator only.
- **Repeated processing stability:** Williams processed twice per effect (26 runs): all succeeded with metadata/export; e.g., Kirk 1,900 → 1,544 ms, Beast 1,158 → 1,264 ms, Listo 1,417 → 1,077 ms; PSS ~990–999 MB with no upward growth/crash/OOM; Phase 5.5 Charlie 3-run repeat also remains in suite and passes.
- **Memory:** post-warm PSS plateau ~989,000–1,004,000 kB (~966–980 MiB) across all 13 effects and multi-face targets; no leak/accumulation observed in repeated runs; app-private result store holds pulled QA results only on local emulator; temp files none.
- **Thermal:** emulator does not provide meaningful phone thermal/battery measurements; **no thermal/battery or POCO performance claim** (no throttling/crash observed during 5-minute extended run). Physical thermal measurement is on the POCO checklist.

---

## G. Offline / privacy verification

- Airplane mode `1` and `Active default network: none` confirmed before all extended tests. All 117 matrix outputs + 3 edge outputs, MediaStore exports and model extraction/inference succeeded offline. **[V]**
- Reference APK permissions verified only AndroidX internal `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; no `INTERNET`/`ACCESS_NETWORK_STATE`/network security config; no backend/HTTP/network code reintroduced. No packet-level capture performed; offline proof is airplane-mode execution + manifest/APK/source/dependency inspection. **[V]**

---

## H. Bundle integrity, extraction, errors, cleanup

- Reference APK embedded private bundle verified (5 files, hashes unchanged from Phase 5.5; all 13 effects `available_private`, 26 embeddings, no fixture/test images; GHOST/SCRFD hashes unchanged).
- Existing automated coverage passes: JVM `PrivateBundleRepositoryTest` (manifest/SHA/size, extraction, verified reuse, corruption repair, integrity failure, storage, unsafe paths) and `PrivateEffectRepositoryTest` (13 effects, availability/count/range/finite/provenance, disabled/unknown effect `EffectUnavailable`, no fallback); instrumented `GhostOnnxInstrumentedTest` missing-model blocked error/offline/telemetry checks; Phase55 all-13 embedding/state tests; Phase56 mixed/strong/no-face/cancel/error tests.
- No bundle modification/extraction bug observed; no corrupted/partial outputs or temp files left in any run. All result metadata SHA matched actual JPEGs and exported MediaStore files.

---

## I. Bugs / failures found and corrections

- **Product/inference bugs: none found.** No changes made to GHOST, SCRFD, alignment, blending, runtime/session reuse, bundle format, permissions or offline handling.
- Test implementation issues corrected during authoring only (test-only, no production change): fixed Kotlin loop variable typing and suspend helper declaration in `Phase56ExtendedQaInstrumentedTest`; used cv2/SCRFD host probe to choose a reliable mixed profile+frontal composite layout (832×600) that preserves pose-2 frontal + pose-4 profile detection on device; no test assertion weakened/deleted.
- No APK rebuild required because app source, manifest, resources, bundle and runtime are unchanged; Phase 5.5 reference APK remains valid and untouched.

---

## J. Remaining limitations / physical vs emulator distinction

| Area | Status |
|---|---|
| Emulator extended QA (API 36 x86_64, KVM, airplane mode) | **PASS** — all 13 effects across matrix/edge/multi-face/errors/cancellation; actual JPEG visual QA; host identity verification; timings/PSS recorded; **emulator-only, not phone performance** |
| Physical POCO F7 Pro validation | **PENDING / NOT PERFORMED** — device not attached; no physical measurements; user-reported earlier Phase 5.3.3 app/GHOST result only |
| Visual QA depth | Phase 5.5 full-size + 3× closeups for all 13 on Williams; Phase 5.6 extended contact-sheet/full-frame inspection across 7 targets + mixed/edge + host ArcFace identity (182/182 intended best); multi-face closeups not individually zoomed for every face/effect (contact-sheet + identity metrics); GHOST 256 softness/gaze/teeth/stubble caveats remain per effect |
| Source provenance/licensing | Private personal-use only, unresolved/UNVERIFIED; not legal clearance; no public redistribution; no downloads |
| APK/signing | Debug-signed private beta (~410 MB) requiring external private bundle; no release signing/publication |
| Warning thresholds | Numeric warning/reject thresholds calibration-gated/null (R2); default policy only rejects strong profiles and warns template 1/3; observed warnings empty on pose-2 targets; strong-profile rejection verified unchanged |
| Network/privacy | No network permission/code; no packet capture claim |
| Failures/artifacts | None in production; occlusion mask target retains white rectangle by design; tiny/small targets limited by input resolution; output quality per source/effect caveats |

**Clear distinction:** everything in this phase was executed on the KVM-accelerated API 36 x86_64 **emulator** in airplane mode, except the initial `adb devices -l` availability check (empty). Physical POCO behavior/performance/thermal remains unmeasured in Phase 5.6; only the user-reported Phase 5.3.3 working app/GHOST note is recorded separately.

---

## K. Manual physical POCO F7 Pro test checklist (for when device is attached)

**Setup / integrity**
1. Confirm `adb devices -l` lists the physical POCO (not an emulator); record serial/model/Android/build/ABI `arm64-v8a`.
2. Verify private reference APK outside Git matches SHA-256 `724fe626a6d9b798dd092ca021dad905ca83d6c09c98751cf31618d16f4613e7` (409,663,341 B); do not publish/copy to Git/Releases.
3. Enable airplane mode; install `adb install -r <private-apk>`; record install result; clear app data first for cold-start checklist; note first launch extracts ~532 MB models.
4. Verify package permissions only internal dynamic receiver (no INTERNET/ACCESS_NETWORK_STATE) via `adb shell dumpsys package com.ghostalex07.kirkify.debug`; verify app has all 13 official effects selectable, no PENDING, no test-only fixture; inspect About local-only copy; open/close app and rotate device.

**Per-effect functional + visual checklist (all 13: kirk, beast, tamames, speed, willyrex, netanyahu, vegeta777, vinicius, yamal, rosalia, elonmusk, rubius, listo)**
5. For each effect, choose a suitable local single-face photo from gallery; confirm preview; select effect; process; verify progress stages `LoadingAssets→Detecting→SwappingFace→BlendingFace→Saving`, result counts `1 detected · 1 swapped · 0 rejected`, result preview and Save result; verify saved JPEG in `Pictures/Kirkify` via gallery/MediaStore; review full-size and zoomed result for identity consistency, eyes/mouth/teeth, jaw/beard/hair, mask boundaries, skin/luminance, double face/artifacts, background preservation; record per-effect notes.
6. Repeat per effect with a second target photo (different face/skin/hair/lighting) to judge consistency; note any effect with severe visual failure and report exact target/effect.
7. Test camera capture flow (`TakePicture`), gallery picker cancel, choose-another-photo cleanup, and preview orientation.

**Multi-face / edge / error checklist**
8. Two-face group photo: verify both faces swapped (`2 detected · 2 swapped · 0 rejected`) with sequential processing; 7-person group photo: verify all 7 processed (`7 detected · 7 swapped · 0 rejected`), no skipped face; review group image for artifacts/identity consistency.
9. Strong-profile target: verify typed rejection (`No usable faces`/strong profile), no result file saved, no crash; do not bypass policy.
10. Occlusion (mask/hand covering face), rotated +45°, small/tiny face, border-cropped face, and no-face photo: verify warnings/errors behave according to policy, capture result or typed message, no temp/leaks.
11. Cancellation: start processing on a larger/group photo, press Cancel during progress; verify return to preview, no partial result saved, no temp files; repeat once.
12. Repeated stability: process several effects back-to-back and repeat one effect 3×; verify no crash/ANR/OOM, memory returns, images saved correctly.

**Performance / thermal / privacy / logs**
13. Record per-effect cold/warm processing wall time and `dumpsys meminfo` PSS before/after on the **POCO** (separate from emulator numbers; do not copy emulator claims as phone results). Note device temperature/battery start/end and any throttling if measurable; run a 5–10 minute mixed-effect loop to observe stability (no invented numbers; record only measured values).
14. Keep airplane mode on throughout; verify no backend/URL configuration is required; optionally capture logcat app errors and screen recordings/screenshots locally (do not upload private photos/results to public places; keep private artifacts outside Git).
15. Record build/device/test metadata, any failures with exact effect/target/steps, and results in a private local log; report physical PASS only if all 13 effects and flows actually pass on the device.

---

## L. Git / CI record

- Added test-only class `app/src/androidTest/.../Phase56ExtendedQaInstrumentedTest.kt` (382 lines, 6 extended QA tests); no production source/bundle/APK change.
- Coherent commits on `main`:
  - `1871e36` — `Add Phase 5.6 extended QA instrumented tests`
  - `ce60670` — `Document Phase 5.6 extended QA and physical validation pending`
  - Final verification commit records these results and CI run.
- Pushed `main` `07d9b36..ce60670` (`ce60670d8661fd08b807556fa79b97b43454d50d`) to `origin`; **CI run `49835716307` — SUCCESS** (Android CI `Test, lint and build`, head `ce60670`): Gradle validation, unit tests, lint, assemble debug, assemble unsigned release and upload weight-free debug APK all passed; weight-free/offline with no private bundle/models.
- Local checks before commit: JVM 22 suites/171 tests/0 failures; lint 0 errors/7 warnings; clean weight-free builds — debug `77,804,754 B` SHA `7645368c1b42290c650769896c442661c8af3230b45cd5f87a0e351cf32e85f8`; unsigned release `30,280,719 B` SHA `143c93938dfdab4b57f5eb04129bdbceef36a82a7e622273216abefa300f0c61`; androidTest `1,199,258 B` SHA `13b7fd61ff8d2a05ef9deebe1e4c6d963e1af85fa9c1766768e33ffc506a23f9`; no private entries.
- Instrumented final: `OK (32 tests)`, 0 failures, Time 304.093 s on KVM API 36 x86_64 airplane mode; reference Phase 5.5 APK unchanged SHA `724fe626…`; **no new APK built**; **no production code or inference changes**; no public release.
- Private resources remain outside Git (`~/models/kirkify/`); original web repo clean at `b0eba76`; emulator stopped; worktree clean at final commit; final verification commit CI status recorded in final report; **no Phase 5.7 started**.
