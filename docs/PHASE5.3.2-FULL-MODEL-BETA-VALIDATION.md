# Phase 5.3.2 — Full-Model Charlie Kirk Beta Validation

**Date:** 2026-12-16
**Phase:** 5.3.2 — full-model validation of the private Charlie Kirk-only beta on a hardware-accelerated Android emulator. **Stopped at the end of Phase 5.3.2; no Phase 5.4, no additional effects, no physical-device validation claimed.**

**Outcome: PASS (accelerated emulator scope only).** The real Android app pipeline executed end-to-end with real ONNX models and the existing Charlie Kirk embeddings on a KVM-accelerated API 36 x86_64 emulator: single face, 7-face group, strong-profile rejection, cancellation/typed-error handling, repeated stability/session reuse, JPEG result creation/decode, MediaStore export, offline execution (airplane mode), and actual Android-generated JPEG visual QA all completed and were accepted for the private beta with documented non-blocking quality observations. **Physical POCO F7 Pro validation was NOT performed** (device cannot be connected this phase) and is not claimed.

---

## A. General result

- Verified all Phase 5.3.1 artifacts before work: repo clean at `431fa32087eefb36fd01650457d999306ce589ea`, original web repo clean/read-only at `b0eba76`, private beta and validation bundles intact, 3 finite Charlie Kirk embeddings matching recorded SHA-256s, GHOST/SCRFD hashes unchanged, beta APK metadata unchanged.
- Investigated KVM: CPU AMD-V/SVM present; `kvm_amd`/`kvm` loaded; `/dev/kvm` accessible to user `vaca` (`user:vaca:rw-` ACL); `emulator -accel-check` reports KVM usable. Earlier `KVM_CREATE_VM errno 16` failures were consistent with an active `VirtualBoxVM` competing for AMD-V; at this phase no VirtualBox/QEMU process was running (none was killed), KVM initialized successfully and the emulator opened `/dev/kvm`, `kvm-vm` and six `kvm-vcpu` FDs.
- Booted AVD `appium_api36` with hardware acceleration (`-no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot`); cold boot completed in ~20–25 s (versus ~1050 s TCG in Phase 5.3.1). No TCG full-model runs were used.
- Ran real instrumented tests with validation build (same app code and same Charlie Kirk effect/embeddings as the beta bundle plus authorized test images): **all 23 instrumented tests OK (0 failed; 19 passed, 4 skipped via JUnit assumptions: 3 fixture-only tests + 1 legacy synthetic-model test)** in 37.62 s. All 8 `CharlieKirkBetaInstrumentedTest` tests passed.
- Captured the exact Android-generated single-face Charlie Kirk JPEG privately (outside Git), inspected it at normal and zoomed scale against the original target and existing host reference renders, and confirmed it is visually acceptable for private beta use with minor documented mouth-softness/beard-shadow observations (no blocking defects; no production-quality claim).
- Rebuilt no beta APK because app implementation did not change: existing private beta APK sha256 `5a8dee44f9281441d8128bdd93d0d0f5e6e739765cc7a52fb70a9c1e9c9dbc7e` remains the artifact; verified package/version/ABI/signing/embedded private bundle and installed/launched it offline in airplane mode on the accelerated emulator.
- Final local checks: **220 JVM tests, 0 failures/errors/skipped**; lint **0 errors** (7 warnings); clean weight-free debug/release/androidTest builds succeed and contain no private resources. Source/test/docs commits pushed; CI verified separately (see §L).

---

## B. Initial repository, artifact and environment verification

| Item | Verified state |
|---|---|
| Android repo | branch `main`, clean at `431fa32087eefb36fd01650457d999306ce589ea` (`Record Phase 5.3.1 commit and CI results`); latest code commits `4c6b541`, `e5e06d8`, `431fa32`; no uncommitted files at phase start. **[V]** |
| Original web repo | `/home/vaca/proyectos/kirkify.me-main` clean/read-only at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`; untouched throughout. **[V]** |
| Private models | GHOST `~/models/kirkify/ghost/ghost_1_256.onnx` 514,902,950 B SHA-256 `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`; SCRFD `~/models/kirkify/experiments/phase5.2.4/assets_src/models/scrfd_10g_bnkps.onnx` 16,923,827 B SHA-256 `5838f7fe053675b1c7a08b633df49e7af5495cee0493c7dcf6697200b85b5b91`; unchanged, no downloads. **[V]** |
| Beta bundle | `~/models/kirkify/phase5.3.1-charlie-kirk-beta-bundle`; manifest SHA-256 `4736b05fe3cad85bb9abe9d1ba661b0bb28cb251eef5655a4eae62ef75c0049b`; bundle version `phase5.3.1-charlie-kirk-beta-bundle`; effect manifest version `phase5.3.1-charlie-kirk-beta-1` (6,233 B SHA `bee79f62e9e67dbb746343d936f8c98ee8be273cc62ee3625c88893d90583aae`); embeddings 6,144 B SHA `ca17b77a9f9389764f276631b4e47dc779e7e534a0ed085bbbfcf992a789eceb`. All 4 manifest entries size/SHA verified. **No `test/` directory, no fixture, no NASA embedding for Kirk.** **[V]** |
| Embedding content | Parsed `effect_embeddings.bin` as float32-le: 3×512 vectors, all finite; norms 20.5922 / 21.2539 / 18.2319; per-embedding SHA-256 `2dba0cae…`, `a93b651b…`, `5a159d68…` match Phase 5.3.1 inventory. **[V]** |
| Effect status | 13 official effects in catalog order; only `kirk` is `available_private`, `isTestOnly=false`, `embeddingStartIndex=0`, `embeddingCount=3`, private-beta provenance; 12 others `pending_resources`, count 0; no `test_only_fixture`/test-only entry. **[V]** |
| Validation bundle | `~/models/kirkify/phase5.3.1-charlie-kirk-validation-bundle`, manifest SHA `724ca0c04254eab3737a0e875c5d925ab70245ba680ca4ee667dd3d211171c73`; identical Kirk effect manifest/embeddings/model hashes; adds only the 12 authorized test images under `test/`. **[V]** |
| Existing beta APK | private `~/models/kirkify/experiments/phase5.3.1/apk/kirkify-charlie-kirk-beta-phase5.3.1-debug.apk`, 413,054,651 B, SHA `5a8dee44…`; package `com.ghostalex07.kirkify.debug` 0.1.0/1; minSdk 26/target 37; ABIs `arm64-v8a`, `x86_64`; V2 debug-signed `CN=Android Debug` cert SHA-256 `a3fa2b3d11f7569a07de83539e08748c20699f583f1bd147e8fccf2b5162f3c2`; embedded private assets exactly the 5 bundle files (no `test/`/fixture), internal hashes match beta bundle. **[V]** |

No resources were modified to make tests pass. No production source changes were needed; only test validation code was strengthened (see §K).

---

## C. KVM investigation and acceleration outcome

Safe diagnostics performed without changing BIOS/UEFI, kernel modules, or unrelated processes:

- CPU: `AMD Ryzen 5 PRO 5675U with Radeon Graphics`; `lscpu` shows `Virtualization: AMD-V` and `svm` flag; `/sys/module/kvm_amd/parameters/nested=1`.
- Modules: `kvm`/`kvm_amd` loaded; `vboxdrv`/`vboxnetadp`/`vboxnetflt` loaded with no active VirtualBox VM process at recheck.
- Device/permissions: `/dev/kvm` is `crw-rw----+ root:kvm`; POSIX ACL grants `user:vaca:rw-`; `vaca` can open it.
- `emulator -accel-check`: `accel: 0` / `KVM (version 12) is installed and usable.`
- Earlier failed attempts logged `KVM_CREATE_VM: Device or resource busy (errno 16)` and kernel `kvm: enabling virtualization on CPU0..11 failed`. Phase 5.3.1 process state showed an active `VirtualBoxVM --comment dsadas --startvm ...` using CPU while those failures occurred; VirtualBox and KVM both require AMD-V, explaining `EBUSY`/failed CPU virtualization enable.
- At Phase 5.3.2 start, `ps` showed **no** `VirtualBoxVM` or `qemu-system` process; no unrelated process was stopped or killed. Recheck of `dmesg` showed no new KVM enable failure from the Phase 5.3.2 launch; no host changes were made.
- Launched emulator without `-accel off`; verified `/proc/<emulator-pid>/fd` had `/dev/kvm`, `anon_inode:kvm-vm`, and six `anon_inode:kvm-vcpu:0..5` descriptors. Cold boot reached `sys.boot_completed=1` in ~20–25 s.
- **Outcome:** KVM acceleration available and used for all Phase 5.3.2 validation; TCG was not used. If an unrelated VirtualBox VM/lock is active in a future session, it can block KVM again; do not kill unrelated VMs — wait for/close it explicitly or document blocker.

---

## D. Emulator configuration

| Item | Value |
|---|---|
| AVD | `appium_api36` (`~/.android/avd/appium_api36.avd`), system image Android 16 / Google APIs, API 36, `x86_64` |
| Hardware | 6 vCPUs (`hw.cpu.ncore=6`), 4 GB RAM (`hw.ramSize=4G`), Pixel 7 profile, display 720×1600 320 dpi |
| Launch command | `~/Android/Sdk/emulator/emulator -avd appium_api36 -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot` |
| Acceleration | KVM (default accel on; no `-accel off`); `/dev/kvm` + kvm-vm + 6 kvm-vcpu FDs confirmed |
| Network/offline | airplane mode `1`; `dumpsys connectivity` showed `Active default network: none` before tests and beta launch |
| Test build | Private validation build with `-PkirkifyPrivateBundleDir="$HOME/models/kirkify/phase5.3.1-charlie-kirk-validation-bundle"`: `validation-app-debug.apk` 413,274,897 B SHA `8a45fb476c3fff6aff18d73394b8356dee3b1618b261e27977af01ebaf376c49`; final `validation-androidTest.apk` 1,213,899 B SHA `f2f6a8114a6c7b22e763ee626e357f231fa23f4da65843eafb9484c9be3db752` (private, outside Git) |
| Emulator cleanup | emulator stopped via `adb emu kill` after validation; no QEMU/VirtualBox process left |

---

## E. Full-model Charlie Kirk validation results

All runs used the actual Android app container/pipeline with real GHOST/SCRFD ONNX models and real Charlie Kirk embeddings (no mocks/fakes for inference), offline in airplane mode. Test output/logs preserved privately under `~/models/kirkify/experiments/phase5.3.2/logs/`.

### E1. Single face + export (real cold run)
- Command: `am instrument -w -r -e class 'com.ghostalex07.kirkify.CharlieKirkBetaInstrumentedTest#charlieKirkProcessesAuthorizedSingleFaceAndExports' com.ghostalex07.kirkify.debug.test/androidx.test.runner.AndroidJUnitRunner` (after `pm clear`, fresh app data).
- Result: **PASS**, `Time: 8.436`, `OK (1 test)`.
- Targets/inputs: authorized `williams_target.jpg` (960×1200), effect `kirk`; real stages `LoadingAssets, Detecting, SwappingFace(index=1,total=1), BlendingFace(index=1,total=1), Saving`.
- Counts/metadata: `effectId=kirk`, `isTestOnly=false`, `facesDetected=1`, `facesSwapped=1`, `facesRejected=0`, `rejectionReasons=[]`, dimensions 960×1200; result JPEG **255,533 B**, metadata sidecar verified schema/hash/size, result bitmap decoded at full dimensions; no `.tmp` files left.
- Export: MediaStore success `Pictures/Kirkify/kirkify-result-c2132c7b-c6c1-4ad9-8ae1-50f376faad4c.jpg`; host `adb shell sha256sum` of exported file matched result JPEG SHA-256 `a45107a5f6ece01c42e811449df6935231a3f28620338b180d5f729e20913e2f` exactly.
- Cold state timing: `stateMs=5433` (first effect-repository state after `pm clear`, including private model extraction/verification/effect load) followed by first pipeline `totalMs=2934`; PSS snapshots `pssBefore=103,361 kB`, `pssAfter=892,294 kB`.

### E2. Multiple faces (7-face group)
- Test: `charlieKirkProcessesMultiFaceGroupOnOneSession` with authorized `sts47_crew.jpg` (1280×1029), effect `kirk`, same app container/runtime session.
- Result: **PASS** — `facesDetected=7`, `facesSwapped=7`, `facesRejected=0`; result JPEG 377,886 B SHA-256 `6776d7f1ec1bef0e38274f0913fcf9832d98c8de6d4789797a07ef377e067a4c` (captured from the cold full-suite pass), metadata `facesDetected=7/facesSwapped=7/facesRejected=0/effectId=kirk/isTestOnly=false`, dimensions 1280×1029.
- Stage sequence confirmed sequential processing for every face on the single runtime/session: `SwappingFace(1..7, total=7)` + `BlendingFace(1..7, total=7)` in order, between `Detecting` and `Saving`; no silently skipped faces, no fallback effect; one source embedding selection per job is reused for all accepted faces by the processor; result visually inspected at normal size (group composition/background/suits preserved, all 7 faces processed without gross artifacts).

### E3. Strong-profile rejection
- Test: `charlieKirkRejectsStrongProfileTargetWithoutSaving` with `bigfoot_profile.jpg` (481×768).
- Result: **PASS** — failure `LocalProcessingError.NoUsableFace(reasons=[STRONG_PROFILE])`; `savedDelta=0`; no temp files; no result written. Existing JVM `DefaultLocalPhotoProcessorTest` additionally covers per-face strong-profile rejection while other faces in the same image continue to be accepted/processed; accepted real-model faces verified in §E1/§E2.

### E4. Cancellation and typed errors / cleanup
- Cancellation: `cancellationBeforeSwapReturnsNoResultAndSavesNothing` — **PASS**: cancellation requested at `SwappingFace(index=1,total=1)`; coroutine cancelled; stages `[LoadingAssets, Detecting, SwappingFace(1,1)]`, no `BlendingFace`/`Saving`; `savedDelta=0`, no `.tmp` files. (Cooperative cancellation is observed after the currently blocking ORT swap returns — existing documented architecture behavior; no corrupted/partial result.)
- Disabled resource: `unavailableEffectReturnsTypedErrorAndDoesNotSave` with effect `beast` — **PASS**: `LocalProcessingError.EffectUnavailable`, `savedDelta=0`, no temp files.
- Invalid input: `missingPreparedPhotoReturnsTypedErrorAndDoesNotSave` with a nonexistent prepared file — **PASS**: `LocalProcessingError.InvalidInput("Prepared photo missing")`, `savedDelta=0`, no temp files.
- Private intermediate cleanup: repeated-run test deleted its three result JPEG/JSON pairs via `ResultStore.delete` and asserted both files removed; results directory had no `.tmp` files; MediaStore exported files had final names/visible sizes matching source hashes; no `.pending` leftovers observed under `/sdcard/Pictures/Kirkify`.

### E5. Result preview / export
- Single-face test decoded the saved result JPEG via `BitmapFactory` at exact expected dimensions (preview decode path), verified metadata sidecar and full result hash, then exported via MediaStore and verified the exported file hash equals the app-private result hash on host. Existing Compose/ViewModel tests cover result card preview/state and save UI.

### E6. Full suite + repeated stability / session reuse
- Cold/accelerated `CharlieKirkBetaInstrumentedTest` full class: `Time: 15.021`, `OK (8 tests)`, 0 failures; final full test-APK run: `Time: 37.62`, `OK (23 tests)`, 0 failures (see §J).
- Repeated warm single-face runs in one process/session (`charlieKirkRepeatedSingleFaceRunsStayStableAndCleanupDeletesResults`): **PASS**, 3 runs each returned success with `effectId=kirk`, `isTestOnly=false`, 1 detected/1 swapped/0 rejected, valid metadata/JPEG; ran in 1111 / 1163 / 1135 ms; PSS `948,121 kB` before → `999,321 / 998,437 / 1,001,893 kB` after; results deleted cleanly.
- Final full-suite rerun repeated test timings were 1080 / 1629 / 2490 ms and PSS plateau ~1,019,644 kB (no crash/OOM); overall all runs stable across cold/warm/repeated/group/error paths.

---

## F. Visual QA — actual Android-generated JPEG

**Exact artifact preserved privately outside Git:** `~/models/kirkify/experiments/phase5.3.2/qa/android_single_williams_kirk.jpg`, 255,533 B, SHA-256 `a45107a5f6ece01c42e811449df6935231a3f28620338b180d5f729e20913e2f`, metadata `android_single_williams_kirk.json` (`effectId=kirk`, `isTestOnly=false`, 960×1200, faces 1/1/0). This is the real Android full-model result produced in §E1; no private image is committed.

**Inspection performed:** viewed original target vs Android result full frame and 3× face closeup (`android_vs_target_full.jpg`, `android_vs_target_closeup.jpg`, both private), compared with existing host Charlie Kirk reference renders (`~/models/kirkify/experiments/phase5.3.1/visual_qa/charlie_host_kirk_{0,1,2}_E_color_lum.jpg`) and host fixture reference. Android output vs host Charlie renders mean absolute pixel difference was **1.161–1.337 / 255** (closest `kirk_0` 1.161), confirming the Android pipeline output closely matches the validated host reference behavior.

**Findings (accepted for private beta, non-blocking):**
- **Identity resemblance:** clear, recognizable Charlie Kirk face swap with target long hair/suit/background preserved; consistent with host reference and the selected Kirk embedding behavior.
- **Alignment/proportions:** face aligns accurately with head/hair opening; eyes, eyebrows, nose and mouth positions match target; natural gaze; no double face/eyes/mouth, no wrong mirror; target hairline/silhouette retained.
- **Eyes/mouth:** eyes clean and natural; **mouth/teeth slightly soft/blurred** at zoom (teeth edges less crisp, mild blending softness at lips), typical of 256-px GHOST face output/alpha blend; no severe deformation, gaps or teeth artifacts visible at normal viewing size.
- **Beard/neck shadows:** mild bluish-gray beard/stubble shadowing along lower jaw/chin/neck; subtle enough at normal size, visible at closeup; not a mask/hole bug.
- **Blending boundaries:** forehead/hairline, cheeks and jaw boundaries are smooth with no visible rectangular/elliptical mask edge, no halo/ghost outline, no background changes. Existing mask/ROI tests and actual result are consistent.
- **Skin tone/luminance:** natural match to target lighting/skin; no strong color cast, uncanny white/patchy region or full-frame shift.
- **Background preservation:** flags, suit, helmet, hands and backdrop look preserved to normal inspection; only the face region changes.
- **Artifacts:** no corrupted pixels, black/white blocks, NaN/banding, crash or JPEG corruption; metadata/hash/dimensions verified; image decodes cleanly full-size.
- **Multi-face visual check:** 7-face group result (`android_multi_sts47_crew_kirk.jpg`, 377,886 B, SHA `6776d7f1…`) inspected at normal size: all 7 faces processed, group composition/uniforms/background preserved, no gross artifacts; each face follows same quality characteristics as single face.

**Root-cause assessment / corrections:** no alignment, mask, blending or production pipeline defect requiring code correction was found; the acceptable private-beta quality matches the host reference. Mouth softness/beard shadow are expected limitations of the existing GHOST 256 model/blend and source/target mismatch; no single-photo optimization or production-quality acceptance is claimed. No source photos or IDs were substituted; private renders remain outside Git.

---

## G. Performance and memory (accelerated emulator actual measurements)

All measurements from the KVM-accelerated API 36 x86_64 AVD (6 vCPU/4 GB; not POCO; do not extrapolate to phone). `Debug.getPss()` gives current PSS snapshots (kB), not a continuous peak sampler; max observed PSS sample is listed as peak-observable.

| Scenario | Measured result |
|---|---|
| Cold first effect state after `pm clear` (includes private bundle effect load + model extraction/SHA verification; observed model files 514,902,950 B + 16,923,827 B extracted under app-private storage) | **5,433 ms** (`stateMs=5433`) |
| Cold first single-face pipeline (includes first ORT runtime/session initialization + SCRFD + alignment + GHOST + blend + JPEG save; result 255,533 B) | **2,934 ms** (`totalMs=2934`) |
| Cold PSS snapshots | before 103,361 kB (~101 MiB), after 892,294 kB (~871 MiB) |
| Subsequent fresh-process suite first single-face (models already extracted; session init included) | 3,767 ms; PSS before 103,338 kB, after 891,719 kB; result 255,501 B |
| Warm repeated single-face runs (same app process/runtime session, 3 runs) | **1,111 / 1,163 / 1,135 ms**; PSS after **999,321 / 998,437 / 1,001,893 kB** (~976–979 MiB); cleanup deleted results |
| Final full-suite repeated runs (same-process warm) | 1,080 / 1,629 / 2,490 ms; PSS after ~1,019,648 kB (~996 MiB max observed; noise/system contention included) |
| 7-face group (one runtime/session; 7 sequential swaps/blends) | **4,690 ms** (cold full-suite result 377,886 B); PSS before 996,363 kB, after 994,255 kB |
| Final full-suite 7-face rerun | 4,935 ms; PSS before 1,024,410 kB, after 1,017,311 kB; detected 7/swapped 7/rejected 0 |
| Session reuse | single GHOST/SCRFD runtime session reused across all 7 faces and across warm repeated runs; no per-face session reload observed |
| Stability | cold run + full 8-test suite + all 23 instrumented tests + repeated 3-run tests all passed; no crash/OOM; memory plateaus ~994–1,020 MB after warmup |
| Extraction cleanup/space | model files extracted once per clear; ~532 MB app-private storage required; temp extraction `.tmp` replaced atomically by final model files |

No thermal/battery/unplugged or physical-device performance claims; Phase 5.2.4/5.2.5 POCO historical numbers remain reference only.

---

## H. Offline verification

- Airplane mode was `1` and `dumpsys connectivity` reported `Active default network: none` before the cold single-face run, the full Charlie suite, the all-instrumented run, and clean beta APK launch. **[V]**
- In airplane mode the real pipeline completed: app-private model extraction + SHA-256 verification, ORT CPU initialization, SCRFD detection, InsightFace-style alignment, GHOST Charlie Kirk inference, inverse warp/mask/blending/reconstruction, JPEG encode/save, metadata write, bitmap decode, MediaStore export with matching SHA-256, and beta app launch/UI rendering. No backend/HTTP call, remote model download or network access was required. **[V]**
- Clean beta APK install (unchanged artifact, hash `5a8dee44…`) then `pm clear` + `am start -W` offline returned `Status: ok`, `LaunchState: COLD`, `TotalTime: 2152 ms`; UI screenshot shows only Kirk selected/enabled with checkmark, other visible official tiles `PENDING`, no test-only fixture; private screenshot `~/models/kirkify/experiments/phase5.3.2/qa/beta_main_kvm.png`. **[V]**
- Local pipeline source still has no HTTP imports; existing Phase 2 `INTERNET` permission/OkHttp/HTTP seams remain untouched/deferred to R7. No network packet capture claim is made; offline proof is airplane-mode execution + absence of network dependency in local flow.

---

## I. Beta APK status

- **Not rebuilt** because app implementation/source was unchanged (only instrumentation tests and docs changed; the validation build used the same app code and Charlie effect/embeddings as the beta bundle). The existing private Phase 5.3.1 beta APK remains the deliverable and was re-verified:
  - Path: `~/models/kirkify/experiments/phase5.3.1/apk/kirkify-charlie-kirk-beta-phase5.3.1-debug.apk` (private, outside Git; not published).
  - Size / SHA-256: **413,054,651 B** / **`5a8dee44f9281441d8128bdd93d0d0f5e6e739765cc7a52fb70a9c1e9c9dbc7e`**.
  - Package `com.ghostalex07.kirkify.debug`, version `0.1.0` (code `1`), minSdk `26`, target/compile SDK `37`, ABIs `arm64-v8a`, `x86_64`.
  - Signing: APK Signature Scheme **V2**, debug cert `CN=Android Debug`, cert SHA-256 `a3fa2b3d11f7569a07de83539e08748c20699f583f1bd147e8fccf2b5162f3c2`; debug-signed local beta only, no release keystore.
  - Permissions: `android.permission.INTERNET` (inherited, unused by local pipeline) + dynamic-receiver permission; no new permission.
  - Embedded private bundle: exactly 5 files (`assets/private-bundle/models/ghost_1_256.onnx`, `models/scrfd_10g_bnkps.onnx`, `effects/effect-manifest.json`, `effects/effect_embeddings.bin`, `bundle-manifest.json`); internal manifest SHA `4736b05f…`, embeddings SHA `ca17b77a…`, effect manifest SHA `bee79f62…`; only Kirk `available_private` count 3; 12 pending; **no test assets/fixture**.
- Installed/launched clean beta APK offline on the accelerated emulator to verify the actual deliverable (see §H). Private bundle/APK/QA images remain outside Git; no private resources in repo. No GitHub release/publication performed.

---

## J. Automated checks (local and CI)

- **Instrumented (accelerated emulator, validation bundle):** final all-tests run `Time: 37.62`, `OK (23 tests)`, 0 failures; 19 assertion-passing tests + 4 assumption-skipped tests (3 `LocalPipelineInstrumentedTest` fixture-only tests because validation bundle has no fixture; 1 legacy synthetic GHOST test because `GHOST_MODEL_BUNDLED=false`). All 8 `CharlieKirkBetaInstrumentedTest` tests passed, including single-face+export, 7-face group, strong-profile rejection, cancellation, unavailable effect, missing input, beta state/3 embeddings/no fixture, repeated stability/cleanup. Detailed logs: `logs/all_instrumented_tests2.txt`, `logs/all_instrumented_logcat2.txt`, `logs/charlie_full_suite.txt`, `logs/cold_single_face_test.txt`.
  - Note: an earlier full-suite run exposed a fixture-only test guard ordering bug (`LocalPipelineInstrumentedTest` asserted all-pending before checking `testFixture != null`, failing on the validation bundle); fixed by moving the fixture `assumeTrue` before fixture-only state assertions and rerun cleanly. No production code was affected.
- **JVM:** `./gradlew clean :app:testDebugUnitTest --rerun-tasks` — 25 suites, **220 tests, 0 failures/errors/skipped**.
- **Lint:** `:app:lintDebug` — **0 errors**, 7 non-blocking warnings.
- **Weight-free default builds:** `./gradlew clean :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest --rerun-tasks` — **BUILD SUCCESSFUL**; `unzip -l` confirmed no `private-bundle`/private models/photos/test assets:
  - debug `78,709,581 B` SHA `1db6acde463523a4837f9299942e8d5b5026795e0b77ece3e2aa3c06e3dc0b21`
  - unsigned release `30,343,045 B` SHA `81a2036df231bfef51d6897cbe1248d807161b2c3e480213952efd993c9a32d4`
  - debug androidTest `1,167,478 B` SHA `6f6752c6cee11cc108177eb212913423a26c9ee2e5cf5743324198cd4c1822af`
- **CI:** pushed commits checked via GitHub Actions Android CI; see §L/final report for run IDs and weight-free CI status.

---

## K. Modified test files / private evidence

- `app/src/androidTest/java/com/ghostalex07/kirkify/CharlieKirkBetaInstrumentedTest.kt` — strengthened full-model validation: state/export timing, result metadata/hash/temp checks, full stage sequence for 7-face group, strong-profile no-save check, cancellation stage/no-save check, missing-input typed-error test, 3-run repeated stability + result cleanup test.
- `app/src/androidTest/java/com/ghostalex07/kirkify/LocalPipelineInstrumentedTest.kt` — moved fixture `assumeTrue` before fixture-only state assertions so validation/beta bundles skip fixture-only test cleanly.
- No production/app-source changes; no new dependencies; no HTTP/manifest/Gradle changes; no private assets in Git.
- Private evidence (outside Git): `~/models/kirkify/experiments/phase5.3.2/` (`logs/`, `qa/`, `apk/`); exact Android QA JPEG and metadata under `qa/`; validation APK/test APK under `apk/`; private images/models/bundles remain outside repo.

---

## L. Commits, push, CI and clean state

- Source/test commit(s) and Phase 5.3.2 documentation commit are on `main` and pushed to `origin` (exact hashes/CI run IDs recorded in the follow-up verification note/final report).
- Local verification before push: 220 JVM tests / 0 failures; lint 0 errors; clean weight-free builds verified; all 23 available instrumented tests OK on KVM-accelerated API 36 emulator with validation bundle under airplane mode; clean beta APK launched offline; private artifacts remain outside Git; original web repo clean/read-only.
- CI Android workflow runs without private bundle and must remain weight-free; final CI run result recorded after push in the verification note/final report.
- Emulator stopped; Android worktree clean after final verification/documentation commit.

---

## M. Remaining limitations and risks

1. **Physical POCO F7 Pro validation: NOT PERFORMED.** Device cannot be connected this phase; no POCO latency/memory/thermal/battery/manual-device claims. All performance numbers are from accelerated API 36 x86_64 emulator only.
2. **Visual quality limitations:** actual Android result is acceptable for private beta but shows expected minor mouth/teeth softness and subtle beard/jaw shadow from GHOST 256/blending; no production-quality/identity-accuracy guarantee; manual owner review on real device remains useful. Only single authorized target + 7-face group were visually inspected; other scenes/poses/lighting unassessed.
3. **Provenance/licensing unchanged:** Charlie Kirk beta embeddings are private-use-only under owner instruction; `kirk_0` PARTIAL EXIF hint only, `kirk_1/2` UNVERIFIED; not legal clearance; no public/commercial redistribution; no model/photo downloads or new embeddings generated.
4. **Only Kirk enabled:** other 12 official effects remain disabled/pending; no fixture/NASA identity in beta bundle; no Phase 5.4/effects added.
5. **Cancellation semantics:** cancellation is cooperative between blocking stages; a blocking ORT swap completes before observed cancellation; no corrupted output, but latency-to-cancel includes current native call. Not tested on API 26–35 or other devices/OEMs.
6. **Emulator environment:** accelerated emulator local AVD (6 vCPU/4 GB) had Google packages disabled from prior local validation; not representative of production device; KVM can be blocked if an unrelated VirtualBox VM runs (do not kill unrelated VM; document/reschedule).
7. **HTTP/INTERNET remains:** Phase 2 INTERNET/OkHttp/HTTP seams unchanged/deferred to R7; local flow verified offline and does not require backend; final no-INTERNET cleanup/re-verification remains future work.
8. **Private-debug beta artifact:** debug-signed ~413 MB APK, local/private only; not published; requires private bundle/testers' explicit handling. Peak PSS not continuously sampled; PSS snapshots and observed max documented only.

---

## N. Physical POCO statement

**Physical POCO F7 Pro validation was NOT performed in Phase 5.3.2.** The physical phone could not be connected during this work; no adb/device checks were used to wait for it. All results and performance figures are from the locally accelerated Android API 36 x86_64 emulator with real models. Do not claim physical-device validation, thermal/battery results, or POCO latency/memory from this phase.

---

## O. Next action

**Stop after Phase 5.3.2.** Do not start Phase 5.4 and do not add effects. Next phase work, when separately requested, should be a KVM-capable emulator/device rerun of the same instrumented suite if hardware changes, optional owner visual review on a physical device, and the dedicated R7 HTTP/INTERNET cleanup plan; otherwise no further action is taken in this phase.
