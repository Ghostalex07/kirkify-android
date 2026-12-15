# Phase 5.2.5 — Installed Android Runtime Validation

**Date:** 2026-12-15
**Phase:** 5.2.5 — experimental installed-app validation only.
**Device:** physical POCO F7 Pro (`Xiaomi 24117RK2CG`, product `zorn_eea`, device `zorn`), USB/ADB connected at start and end of session, Android 17/API 37, arm64-v8a, Qualcomm SM8650.

**Scope:** install a separate minimal experimental diagnostic APK containing the private GHOST and SCRFD ONNX assets, verify real AssetManager extraction/SHA-256/atomic storage in app-private `filesDir`, load and run real GHOST and SCRFD inference in the installed app process with ONNX Runtime Android 1.28.0 CPU, measure latency/memory/stability/temperature/battery, background→foreground lifecycle, airplane-mode/offline operation, and compare with the Phase 5.2.4 app_process harness. Detailed scripts/results remain privately under `~/models/kirkify/experiments/phase5.2.5/` outside Git.

**Explicitly not done:** no production face pipeline implementation; no production UI/behaviour/dependency/manifest/APK changes; no HTTP removal; no 13 effects; no definitive 27 embeddings; no new model downloads; no private models/images/embeddings/APK committed or published; no original web repository changes; no Phase 5.3 start. The production app in the repository is unchanged.

**Result classification / decision:** **CONDITIONAL GO** — installed-app runtime gate passed on this physical POCO/SM8650 device for real GHOST and SCRFD inference, extraction, offline operation and lifecycle, subject to full-pipeline, other-device, longer soak/battery and legal/owner-decision conditions. **[V]/[P]**

**Evidence labels:** **[V] Verified/measured**, **[E] Estimate**, **[P] Pending**. Installed-app measurements below are from the installed APK process, not the Phase 5.2.4 `app_process` shell harness; emulator/host results are not mixed in.

---

## A. General result

- **Real APK installation succeeded and was verified:** package `com.ghostalex07.kirkify.installedvalidation`, version `5.2.5-validation` (versionCode 1), declared permissions **none**, arm64-v8a only, installed in the standard Android app process (UID 10704), verified with `pm list packages` and `dumpsys package`. The package was uninstalled after result extraction as cleanup; no production app or production data was touched. **[V]**
- **Model packaging/extraction:** both existing private models were packaged only inside the private experimental APK as Android assets (GHOST asset compressed to 316,039,726 B; SCRFD to 15,765,157 B). On device, real extraction from `AssetManager` into `/data/user/0/<experimental-pkg>/files/models/` streamed through SHA-256, checked size, fsynced, and atomically renamed from one temp file: GHOST **2,497.56 ms**, SCRFD **112.17 ms**, both `extracted_from_assets_verified` with matching SHA-256. Reuse verified existing extracts without copying. A same-size corruption of app-private SCRFD was detected by SHA-256 and repaired by deleting/re-extracting in **97.98 ms**. Low-space preflight logic was asserted with synthetic thresholds; physical disk was not filled. **[V]/[P]**
- **GHOST in installed app (main full run B, ORT CPU, 2 intra/1 inter threads, ALL_OPT, CPU arena on, output0 only):** ORT init **20.66 ms**; model reuse verify 357.72 ms; session create **753.12 ms**; first inference total **577.71 ms** (`run` 497.30 ms); 30 warmed iterations median **467.30 ms**, p90 469.38 ms, p95 **470.36 ms**, max 472.65 ms; 40 sustained iterations median **468.72 ms**, p95 471.09 ms, max 472.83 ms; after background→foreground cycle 5 runs completed on the same session (median 467.72 ms). First output0 shape `[1,3,256,256]`, finite, min `-0.9992431`, max `0.9678884`. A second full installed run (A) measured warmed median **442.96 ms**, p95 464.62 ms and sustained median 463.99 ms. Both runs completed without crash/OOM. **[V]**
- **SCRFD in installed app:** session create **24.38 ms** (run B) / 25.24 ms (run A); face counts matched the host reference exactly for all 4 authorized images × 4 input sizes and were consistent across 3 measured repeats per combination (single face 1; profile 0/1/1/0 at 320/480/640/960; 7-face crew 7; no-face 0). Run B total medians: **69.8–72.0 ms** at 320, **199.1–200.3 ms** at 480, **340.8–343.0 ms** at 640, **780.3–784.1 ms** at 960. Run A total medians: **69.9–78.5 / 170.4–171.4 / 294.6–296.5 / 674.8–678.7 ms**. Run A matched 5.2.4 closely; run B was ~15–17% slower at 480/640/960 while the device was warmer and sampled CPU frequencies were lower; cause not proven. **[V]**
- **Memory/stability:** installed-app baseline PSS 31,406 kB (~30.7 MiB) run B / 33,588 kB run A; talk/Activity/ORT/asset baseline differs from shell harness. Peak observed PSS **865,735 kB (~845.4 MiB)** and peak VmHWM **964,136 kB (~941.5 MiB)** in run B; run A peak PSS 863,898 kB (~843.6 MiB) / VmHWM 969,400 kB (~946.7 MiB). ~143 inference runs per full run × 2 full runs = 286 runs, plus extraction/corruption tests, with no crash, OOM or fatal error; first GHOST output fully finite-scanned, subsequent outputs shape-checked/copied without per-iteration full finite scan. After `OrtEnvironment.close()` and all sessions closed, PSS remained ~267–274 MB (native/Activity/process residual; process not exited) until cleanup force-stop/uninstall. **[V]**
- **Lifecycle/stability:** background→foreground test completed in both full runs: HOME launcher intent put Activity through `onStop`, then relaunching the existing singleTop Activity returned it to foreground (~1.03 s background); the already-loaded GHOST session remained usable for 5 subsequent inferences. **[V]**
- **Thermal/battery:** Thermal Status stayed **0** throughout both runs (24–26 host samples each, ~61–66 s); run A CPU HAL max 84.1 °C peak (first 61.6, final 64.6, mean 74.2), GPU max 61.3 °C; run B CPU HAL max 75.5 °C (first 62.7, final 58.8, mean 69.4), GPU max 58.5 °C; battery service temp 30.6→32.0 °C (A), 32.0→33.0 °C (B); skin 33.4→39.5 °C (A), 36.2→40.5 °C (B). Battery level 61–62%, **AC powered/charging** throughout (status 2), so battery drain was not measurable; no explicit thermal throttling status change; runs ~60–66 s are not long soaks. **[V]/[P]**
- **Offline:** all installed validation runs executed with `airplane_mode_on=1`, WiFi/data disabled, `Active default network: none` and no non-loopback addresses; installed app declared **no permissions** (no `INTERNET`), had no network code, and completed extraction, hash verification, ORT init, SCRFD and GHOST offline. No packet capture was performed; absence of INTERNET permission is not equivalent to full traffic capture. After cleanup, airplane mode was restored to 0, WiFi/data re-enabled and active network returned; experimental app/data were removed. **[V]/[P]**
- **Installation note:** the owner enabled USB/ADB installation, but the first install attempt while the device screen was off/locked still failed with MIUI `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`. After waking the screen with standard `cmd power wakeup` and dismissing the non-secure keyguard with `wm dismiss-keyguard` (no security bypass/disablement), `adb install -r` succeeded. MIUI also denied shell `input keyevent` injection (`INJECT_EVENTS`), so the background test used a HOME launcher intent via `am start`; this was a host-driver constraint, not an app issue. **[V]**

---

## B. Hardware and configuration

Measured via ADB on 2026-12-15 (private `logs/device_initial.txt`):

| Property | Measured value |
|---|---|
| Connection | `adb devices -l`: device authorized, product `zorn_eea`, model `24117RK2CG`, device `zorn` |
| Manufacturer / brand | Xiaomi / POCO |
| Model | `24117RK2CG` (POCO F7 Pro) |
| Product / device / hardware / platform | `zorn_eea` / `zorn` / `qcom` / `pineapple` |
| SoC | Qualcomm `SM8650` (Snapdragon 8 Gen 3) |
| ABI | `arm64-v8a` only |
| Android / API / security patch | **Android 17 / API 37** / `2026-11-01` |
| MIUI | `ro.miui.ui.version.name=V816` |
| GPU / display (prior verified device data) | Adreno 750; physical 1440×3200, override 1080×2400, 120 Hz modes |
| RAM | `MemTotal: 11,367,916 kB`; initial `MemAvailable: 4,916,796 kB` (~4.69 GiB) |
| Storage `/data/user/0` | filesystem 479G total, 382G available initially; app-private files usable **409,879,285,760 B** before fresh extraction (~381.7 GiB) |
| Battery initial | AC powered true, USB powered false, status 2 (charging), level 60%, temp 29.7 °C, charge counter 3,345,000 µAh |
| Thermal initial | Thermal Status **0** |
| Install settings | `adb_enabled=1`, `install_non_market_apps=1`, `development_settings_enabled=1`, `verifier_verify_adb_installs=null` |
| Initial network state | `airplane_mode_on=0`, active default network present; restored after cleanup |

The device serial is not repeated in this report. No global Android/MIUI security option was disabled or bypassed. Experimental app data was removed and the device network/airplane state restored after validation.

---

## C. Experimental APK and architecture

- **Separate experimental project outside Git:** private Gradle project at `~/models/kirkify/experiments/phase5.2.5/harness/` (not in the production repo, not part of production builds). AGP **9.5.3**, Kotlin sources compiled by AGP built-in Kotlin, bytecode Java 17, Android SDK 37.2 build (`compileSdk` release 37 minor 2), minSdk 26, targetSdk 37, only `arm64-v8a` native ABI filter.
- **Dependencies:** only `com.microsoft.onnxruntime:onnxruntime-android:1.28.0` (same ORT version as production/prior phases); no OpenCV, no MediaPipe, no networking/telemetry library, no other production dependency. Production app dependencies untouched.
- **Minimal diagnostic app (not a Kirkify UI):** plain Android `Activity` with diagnostic buttons: **Verify/Extract Models**, **Init ORT**, **Run SCRFD**, **Run GHOST**, **Run Full Validation**, **Release Resources**, status line and scrolling log. No production UI/flows reused.
  - `ModelStore.kt`: AssetManager streaming extraction, SHA-256/size verification, free-space preflight with 64 MiB margin, stale temp cleanup, same-directory `.tmp-<uuid>` + fsync + atomic move, reuse verification, corrupt-model detection/repair, asset input reading.
  - `RuntimeBench.kt`: ORT environment/session lifecycle, tensor metadata, SCRFD decode/NMS/preprocess, GHOST output0-only inference, memory sampling, lifecycle waiter.
  - `ValidationActivity.kt`: diagnostics UI, orchestration, background→foreground lifecycle flags, result JSON writing to app-private `files/`.
- **Package identity:** `com.ghostalex07.kirkify.installedvalidation` (different from production `com.ghostalex07.kirkify`), label `Runtime Check`, versionCode 1, versionName `5.2.5-validation`, debuggable debug build. Android manifest declares **no permissions** (no `INTERNET`), `allowBackup=false`, singleTop Activity.
- **Runtime options (matching 5.2.4):** CPUExecutionProvider configured only (available providers reported `[CPU, NNAPI, WEBGPU, XNNPACK]`); `ALL_OPT`, `intraOpNumThreads=2`, `interOpNumThreads=1`, CPU arena true; GHOST runs output `"0"` only. Optional outputs/NNAPI/WebGPU/XNNPACK were not executed.

---

## D. Model packaging process

- **Existing private models only, no downloads, no Git copies:** files hard-linked from the existing Phase 5.2.4 private assets directory into the external private Phase 5.2.5 assets directory (no additional full model copy there); Gradle stages them under its private `build/generated/validationAssets` for the local APK only.
  - GHOST: `ghost_1_256.onnx`, 514,902,950 B, SHA-256 `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`.
  - SCRFD: `scrfd_10g_bnkps.onnx`, 16,923,827 B, SHA-256 `5838f7fe053675b1c7a08b633df49e7af5495cee0493c7dcf6697200b85b5b91`.
- **Build command (private directory):**
  ```bash
  ./gradlew :app:assembleDebug -PvalidationAssetsDir=~/models/kirkify/experiments/phase5.2.5/assets_src
  ```
  Result: **BUILD SUCCESSFUL**. Gradle log privately saved (`logs/build_apk.log`).
- **APK:** `harness/app/build/outputs/apk/debug/app-debug.apk`, size **364,666,010 B** (~347.8 MiB), SHA-256 `651fbf7eafb70fc8c853a831d81ec814105f46762c7226b666bd8ebfef75ca67`.
  - Assets in APK: GHOST compressed `Defl:N 316,039,726`; SCRFD compressed `Defl:N 15,765,157`; authorized benchmark inputs/images also packaged only in this private APK for offline validation (no new images; embedding `jemison_a.f32` SHA-256 `d74f57435bf68c038dd81c30310a69a1503abc26238d58bc0f0d07291e024f0d`, 5 precomputed target tensors, 4 authorized public-domain test JPEGs from prior phases).
  - Native libs stored arm64-v8a only: `libonnxruntime.so` 28,637,280 B, `libonnxruntime4j_jni.so` 111,648 B. No permissions (`aapt2 dump permissions` output only the package line; `badging` shows `arm64-v8a` only).
- **Private/local only:** APK and assets remain under `~/models/kirkify/experiments/phase5.2.5/`; no model/image/embedding/APK was committed to Git, uploaded to GitHub/Releases, or included in production/CI builds.

---

## E. Installation, package and permissions

- **Install attempt:** with screen off/locked, `adb install -r` returned `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`; no bypass/security disablement was attempted. After `cmd power wakeup` + `wm dismiss-keyguard`, `adb -s a3105617 install -r <apk>` returned **Success** (`logs/install_result_attempt3_wake.txt`).
- **Verified installed while present:** `pm list packages` contained `package:com.ghostalex07.kirkify.installedvalidation`; `dumpsys package` (`logs/dumpsys_package.txt`) showed:
  - Package `com.ghostalex07.kirkify.installedvalidation`, UID 10704, `versionCode=1`, `versionName=5.2.5-validation`, `minSdk=26 targetSdk=37`, `primaryCpuAbi=arm64-v8a`, `secondaryCpuAbi=null`.
  - `codePath`/`resourcePath` under `/data/app/.../com.ghostalex07.kirkify.installedvalidation-...`, `legacyNativeLibraryDir`/`nativeLibraryDir` under `.../lib/arm64`; `dataDir=/data/user/0/com.ghostalex07.kirkify.installedvalidation`; `installed=true`.
  - **No requested/declared/runtime permissions:** app result `requestedPermissions: []`, `dumpsys package` has no requested permissions entries and empty runtime permissions; `aapt2 dump permissions` declares none. **No INTERNET permission.**
- **Normal Android process:** app run as `uid=10704` process `com.ghostalex07.kirkify.installedvalidation`, Activity `.ValidationActivity`, Linux `u0_a704`, PID recorded; not `app_process` shell. `installedApkSizeBytes=364,666,010`.
- **On-device storage location:** models extracted to app-private `/data/user/0/com.ghostalex07.kirkify.installedvalidation/files/models/` with mode `600`, owned by app UID; `files/` not readable by other apps. Installed footprint: APK 364,666,010 B plus app files `du -sk files` = 519,947 kB (~507.8 MiB; `files/models` 519,884 kB) ≈ **0.86 GiB total** while installed.
- **Cleanup:** after pulling results, experimental app was force-stopped and uninstalled (`adb uninstall` → **Success**); `pm list packages | grep ghostalex07` returned none and `/data/user/0/com.ghostalex07.kirkify.installedvalidation` was removed. Device restored: `airplane_mode_on=0`, WiFi enabled, mobile data enabled, active default network and non-loopback addresses returned; device still connected. **[V]**

---

## F. Model load and contracts

- **Access:** all installed runs read models from app-private `files/models/` after extraction/reuse verification; fresh extraction test deleted those app-private files first, and the app re-extracted them from installed APK assets. Test inputs/images were read directly from AssetManager streams (no extra extracted copies).
- **ORT:** `OrtEnvironment.getVersion()` = **1.28.0**; available providers `[CPU, NNAPI, WEBGPU, XNNPACK]`; only CPU configured/used. ORT init: **20.66 ms** run B, **21.66 ms** run A (previous harness 44.60 ms). No model load errors.
- **GHOST metadata (loaded from installed app-private file):** producer `pytorch`, graph `torch_jit`; inputs `target` FLOAT `[1,3,256,256]`, `source` FLOAT `[1,512]`; 9 FLOAT outputs, output0 `[1,3,256,256]`; output0 shape/finiteness validated. Session create **753.12 ms** run B / **746.90 ms** run A; close **43.30 / 36.51 ms**.
- **SCRFD metadata:** producer `pytorch`, graph `torch-jit-export`; dynamic input `input.1` FLOAT `[1,3,-1,-1]`; 9 FLOAT score/bbox/kps outputs at strides 8/16/32; session create **24.38 / 25.24 ms**; close **7.96 / 7.42 ms**.
- **Inputs (authorized, from prior phases only):** source embedding `jemison_a` 512 float32 raw (no L2 normalization, norm 21.87, SHA-256 verified from asset), 5 host-precomputed target tensors `[1,3,256,256]` from authorized public-domain NASA portraits, and 4 authorized public-domain SCRFD images decoded from assets: `jemison_a` 960×1200, `bigfoot_profile` 481×768, `sts47_crew` 1280×1029, `aldrin_b` 960×763. No ArcFace on device, no new images/weights. **[V]**

---

## G. GHOST installed-app results

Options: `ALL_OPT`, intra=2, inter=1, CPU arena true, `session.run(inputs, {"0"})` output0 only. Timing includes fresh input tensor creation (`prepMs`), `session.run` (`runMs`), output0 validation/copy + result/tensor close (`postMs`), total. Both full runs were offline.

**Run B (main installed full run; `logs/run2_reuse_result.json`):**

| Measurement | Result |
|---|---|
| Model reuse verification (SHA-256 + size, no copy) | **357.72 ms** (514,902,950 B) |
| ORT environment init | **20.66 ms** |
| Session creation / close | **753.12 ms / 43.30 ms** |
| First inference total / `run` / prep / post | **577.71 / 497.30 / 0.48 / 79.92 ms** |
| First output0 validation | shape `[1,3,256,256]`, finite `true`, min `-0.9992431402`, max `0.9678884149` |
| Warmup | 3 runs (~464.78–467.19 ms) |
| 30 warmed runs | total median **467.30 ms**, p90 **469.38**, p95 **470.36**, min 464.22, max 472.65, mean 467.32; `session.run` median 466.31 ms |
| 40 sustained runs | total median **468.72 ms**, p90 470.86, p95 **471.09**, min 464.66, max 472.83, mean 468.78; wall 18,754.4 ms; block medians 468.53 / 468.54 / 468.68 / 469.35 ms |
| Background→foreground check | went background true, returned foreground true, ~1.035 s background, waited 4.08 s for host cycle; 5 runs on same session median **467.72 ms** (min 413.24, max 481.22) |
| Memory after first / warmed / sustained | see §J; peak PSS **865,735 kB (~845.4 MiB)**, peak VmHWM **964,136 kB (~941.5 MiB)** |
| Output validity | first output fully finite-scanned; later iterations shape-checked/copied without per-iteration full finite scan; no errors/crash |

**Run A (repeat installed full run; `logs/pre_reuse_run/run1_fresh_result.json`):**

- Model reuse: GHOST 504.28 ms, SCRFD 13.46 ms; ORT init 21.66 ms; GHOST session create/close 746.90/36.51 ms; first total 497.23 ms / run 429.47 ms; first output finite identical range.
- 30 warmed total median **442.96 ms**, p90 464.56, p95 464.62, min 410.45, max 465.40 (mean 440.78); `session.run` median 442.03 ms.
- 40 sustained total median **463.99 ms**, p90 466.40, p95 466.71, min 460.52, max 467.02; wall 18,567.3 ms; block medians 464.02 / 464.13 / 464.00 / 463.95 ms.
- Background→foreground: true/true, ~1.030 s background, 5 subsequent runs median 469.53 ms.
- Interpretation: installed GHOST inference is viable at roughly **0.44–0.47 s per face** on this POCO under the tested configuration; run-to-run variation (~5.5% warmed median) was observed between installed runs on the same device without code change. This is GHOST inference only, not full image pipeline timing. **[V]**

---

## H. SCRFD installed-app results

Options same as GHOST (CPU only, `ALL_OPT`, intra=2, inter=1, arena true). Preprocessing uses Android Bitmap decode/scale/top-left zero canvas, BGR→RGB, `(px-127.5)/128`, Java NMS with threshold 0.6/IoU 0.4, matching Phase 5.2.4.

**Face counts (4 images × 4 sizes; 1 warmup + 3 measured runs each; all run-to-run consistent and matched Python host reference exactly across all 16 combinations in both runs):**

| Image (authorized) | 320 | 480 | 640 | 960 |
|---|---:|---:|---:|---:|
| `jemison_a` | 1 | 1 | 1 | 1 |
| `bigfoot_profile` | 0 | 1 | 1 | 0 |
| `sts47_crew` | 7 | 7 | 7 | 7 |
| `aldrin_b` | 0 | 0 | 0 | 0 |

**Latency medians across images (ms; total includes Bitmap preprocessing + `session.run` + postprocess):**

| Input size | Run B total median (range across images) | Run B `session.run` median | Run A total median (range) | Run A `session.run` median |
|---:|---|---|---|---|
| 320 | **69.77–72.02** | 67.43–69.11 | **69.87–78.50** | 67.30–75.34 |
| 480 | **199.07–200.25** | 193.22–193.57 | **170.36–171.42** | 165.33–165.64 |
| 640 | **340.77–343.00** | 330.25–331.53 | **294.63–296.49** | 284.87–285.42 |
| 960 | **780.30–784.07** | 756.26–757.52 | **674.75–678.74** | 654.50–656.58 |

- Aggregate across 48 measured runs: run B min 69.73, max 784.46, mean 348.82, median 270.37 ms; run A min 69.66, max 680.41, mean 303.98, median 232.95 ms (mixed-resolution aggregate; use per-size rows).
- Run A matched 5.2.4 closely at 320/480/640/960. Run B was slower at 480/640/960 (~15–17%) while ~similar/faster at 320; device was warmer at run B start and sampled CPU frequency means were lower, no Thermal Status throttle event; exact cause not isolated. **[V]**
- No-face and 7-face counts matched host behavior; `bigfoot_profile` resolution sensitivity matched host reference (0/1/1/0). Technical success does not imply SCRFD legal approval; Phase 5.2.3 conditions remain. **[V]/[P]**

---

## I. Extraction, storage and corruption handling

All results from installed app process using real `AssetManager`.

1. **Fresh extraction from compressed APK assets** (app-private model files removed first; `logs/extract_fresh_result.json`):
   - GHOST: action **`extracted_from_assets_verified`**, 514,902,950 B, SHA-256 `4eac2802…b3e924`; **2,497.56 ms**; `atomicMoveUsed=true`; `assetOpenFdSupported=false` (asset stored compressed; `AssetManager.open` decompressed the stream); free space before 409,879,281,664 B → after 409,363,787,776 B.
   - SCRFD: action **`extracted_from_assets_verified`**, 16,923,827 B, SHA-256 `5838f7fe…5b5b91`; **112.17 ms**; `atomicMoveUsed=true`; `assetOpenFdSupported=false`; free before 409,363,787,776 B → after 409,346,838,528 B.
   - Mechanism: one streaming copy from AssetManager to same-directory `.tmp-<uuid>` while computing SHA-256; size cap/check; `flush`+`fd.sync`; SHA/size/length validation; `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)` with fallback; temp deleted on failure; stale temp files cleaned on entry; no separate cache copy or extra model copy.
   - Low-space preflight: `StatFs.availableBytes < expectedSize + 64 MiB` throws `InsufficientStorageException`. Logic self-check passed sufficient case and threw expected error for insufficient synthetic case (`available=10,485,760 required=171,966,464`); **physical disk was not filled** (~382 GB free) — actual low-disk device behavior remains pending. **[V]/[P]**
2. **Reuse of already-extracted models:** GHOST SHA-256 re-verified 504.28 ms (run A) / 357.72 ms (run B); SCRFD re-verified 13.46 / 13.68 ms; action `reused_verified`; no extraction/copy/temp on valid reuse. `.tmp-*` stale cleanup implemented; results files written via own `.tmp` + atomic move. **[V]**
3. **Corrupt-model detection:** actual same-size corruption of app-private SCRFD (`CORRUPT!` written at offset 200; resulting SHA-256 `5b8fb3a66e33ec022d869c374a953a71a03931ab0d948519a65cd431fa330240`) was detected as `size_or_sha_mismatch`; app logged `MODEL_CORRUPT_DETECTED`, deleted the corrupt file, re-extracted from APK assets in **97.98 ms** with atomic move, and restored expected SHA `5838f7fe…5b5b91`; GHOST was reused verified (367.15 ms) unchanged. **[V]**
4. **Storage:** app-private `/data/user/0/<pkg>/files/models/` mode 600, app UID; actual models total 531,826,777 B (507.2 MiB); `du -sk files` 519,947 kB (block usage ~507.8 MiB). Installed APK 364,666,010 B; combined on-device footprint ~0.86 GiB. The compressed asset remains inside installed APK plus one extracted app-private copy — necessary duplication for installed-app offline extraction, no additional copies. **[V]**
5. **Low-space/corrupt limitations:** corruption was induced via debug `run-as` on the isolated debug app; process/system-level flash-full scenarios and interrupted-write crash recovery were not physically tested. All private device data was removed by uninstall after validation. **[P]**

---

## J. Memory, lifecycle and stability

Measured inside the installed app process via `Debug.getPss()`, `/proc/self/status` and `Debug` native heap (host `dumpsys meminfo` cross-check recorded). Values in kB unless noted. Run B main; run A repeat shown for range.

| Checkpoint | Run B PSS / RSS / VmHWM kB | Run A PSS / RSS / VmHWM kB | Native heap allocated B/A kB |
|---|---|---|---|
| Before any work (installed app baseline) | 31,406 / 139,096 / 139,096 | 33,588 / 139,420 / 139,420 | 12,486 / 12,053 |
| After ORT init | 123,579 / 202,640 / 202,640 | 134,513 / 219,004 / 219,004 | 20,999 / 22,316 |
| SCRFD after session load | 157,151 / 237,144 / 237,164 | 168,280 / 253,812 / 253,820 | 40,452 / 41,763 |
| SCRFD after 64 runs | 338,645 / 421,420 / 492,076 | 408,848 / 495,724 / 525,400 | 324,691 / 325,827 |
| After SCRFD session close | 223,701 / 306,616 / 492,076 | 293,908 / 381,112 / 525,400 | 22,425 / 23,565 |
| GHOST after session load | 729,060 / 866,000 / 899,520 | 703,942 / 935,884 / 969,400 | 638,055 / 639,292 |
| GHOST after first inference | 849,724 / 933,888 / 934,680 | 856,217 / 944,524 / 969,400 | 908,425 / 909,590 |
| GHOST after 30 warmed runs | 860,780 / 943,540 / 955,648 | 863,898 / 950,132 / 969,400 | 908,518 / 909,683 |
| GHOST after 40 sustained runs | **865,735 / 948,464 / 964,136** | 792,686 / 879,372 / 969,400 | 908,977 / 910,159 |
| After background→foreground 5 runs | 859,951 / 942,932 / 964,136 | 777,212 / 863,988 / 969,400 | 909,764 / 910,882 |
| After GHOST close + ORT env close (final) | 267,043 / 364,816 / 964,136 | 274,160 / 374,608 / 969,400 | 24,186 / 25,225 |

- **Peak observed installed app:** run B peak PSS **865,735 kB (~845.4 MiB)** / VmHWM **964,136 kB (~941.5 MiB)**; run A peak PSS 863,898 kB (~843.6 MiB) / VmHWM 969,400 kB (~946.7 MiB); peak native heap ~910 MB. Model weights 515 MB plus ORT session/arena/activations, Activity/UI/ART/native libs account for most; baseline PSS 31–34 MB is higher than shell harness (51 MB) in RSS but lower in PSS because process/library accounting differs.
- Host `dumpsys meminfo` after run B reported Total PSS 282,392 kB / RSS 411,324 kB (Activity still alive after result write) vs in-app 267,043 kB PSS; same order, different sampling moment/context.
- **Stability:** each full run completed 64 SCRFD + (1 first + 3 warmup + 30 warmed + 40 sustained + 5 post-foreground) = 79 GHOST = **143 inference runs**; two full runs = **286 runs**, plus extraction/corruption tests. No crash, OOM, fatal error or timeout; first output finite; later outputs shape-checked/copied without full NaN scan. Memory did not grow monotonically; after sustained/foreground PSS ~793–866 MB. Native allocator retained memory after SCRFD close (PSS ~224–294 MB vs ~123–135 MB after ORT init) and after final ORT env close residual stayed ~267–274 MB until force-stop/uninstall; note `OrtEnvironment.close()` logged `ORT_ENV_RELEASED ms=0.00`, i.e., it is not a full native allocator/GPU-loaded drop in this process. Production should plan for ~0.85 GiB peak PSS / ~0.95 GiB VmHWM headroom on this device plus process lifecycle cleanup. **[V]**
- **Background→foreground:** both runs went background (HOME launcher intent, Activity `onStop`) and returned to foreground (`onStart` after relaunch of existing singleTop task); background duration ~1.03 s; same loaded GHOST session served 5 subsequent inferences with no reload; memory after foreground runs remained similar (~777–860 MB PSS). Cancellation/memory-pressure/OOM injection/rotation were not tested; blocking `session.run` cancellation remains a design requirement. **[V]/[P]**

---

## K. Temperature and battery

Host sampled `dumpsys battery`, `dumpsys thermalservice` and cpufreq every ~2.5 s during runs. Thermal Status stayed **0** in every sample. HAL CPU/GPU are vendor sensor categories, not a single die thermometer; battery service temperature is battery, not SoC.

| Metric | Run A (24 samples, ~60.7 s) | Run B (26 samples, ~65.9 s) | 5.2.4 harness reference (33 samples, ~84 s) |
|---|---|---|---|
| Thermal Status | 0 throughout | 0 throughout | 0 throughout |
| CPU MAX HAL (°C) | first 61.6 / peak **84.1** (t≈23.8 s) / final 64.6 / mean 74.2 | first 62.7 / peak **75.5** (t≈44.8 s) / final 58.8 / mean 69.4 | first 42.0 / peak 85.3 / final 47.5 / mean 75.2 |
| GPU MAX HAL (°C) | first 42.8 / peak 61.3 / final 54.2 / mean 56.3 | first 44.4 / peak 58.5 / final 54.2 / mean 54.7 | first 34.9 / peak 62.8 / final 45.9 / mean 56.7 |
| Battery HAL (°C) | first 30.6 / peak 32.1 / final 32.1 / mean 31.1 | first 32.1 / peak 33.1 / final 33.1 / mean 32.5 | first 28.9 / peak 31.2 / final 31.2 / mean 29.8 |
| Skin HAL (°C) | first 33.4 / peak 39.5 / final 39.5 / mean 37.6 | first 36.2 / peak 40.5 / final 40.4 / mean 38.8 | first 33.2 / peak 39.6 / final 39.5 / mean 37.5 |
| Battery service temp (°C) | 30.6 → 32.0 | 32.0 → 33.0 | 28.5 → 31.0 |
| Battery level | 61% throughout | 61–62% | 56% throughout |
| AC/USB/status | AC true, USB false, status 2 charging | AC true, USB false, status 2 charging | AC true, status 2 charging |
| Charge counter | 3,443,000–3,446,000 µAh | 3,456,000–3,458,000 µAh | ~3,134,000–3,142,000 µAh |

- **Limitations:** device was charging on AC throughout, so battery drain cannot be reliably measured (level rose/tracked charging). Short ~60–66 s runs are not a long thermal soak; CPU HAL peaked 84 °C in run A but no explicit throttle status changed; sustained GHOST blocks in run A/B were flat (no latency collapse within 18.8 s), though run B overall was slower and warmer at start. Longer unplugged 5–10 min/10-face soaks remain pending. **[V]/[P]**

---

## L. Airplane mode and offline behavior

- **Before/through runs:** `airplane_mode_on=1`; WiFi and mobile data disabled; `dumpsys connectivity` reported `Active default network: none`; `ip -o addr` showed no non-loopback IPv4/IPv6 addresses. Both full runs and extraction/corruption runs executed with this offline state. **[V]**
- **APK permissions/network surface:** manifest declares **no permissions**; `aapt2 dump permissions` shows none; `dumpsys package` requestedPermissions empty and no runtime permissions; no INTERNET. Experimental source contains no HTTP/socket/network calls, no downloads, no telemetry, no external service; all model/test assets are inside the private APK. ORT Android 1.28.0 native providers reported but only CPU configured/used. All model extraction/verification, ORT initialization, SCRFD and GHOST runs succeeded offline. **[V]**
- **Scope caveat:** this proves the installed local model/ORT path works under airplane mode/radios-disabled with no INTERNET permission; it is **not** a packet-capture/firewall audit and not a final claim about production app traffic, which still retains Phase 2 `INTERNET`/HTTP until R7 removal. No packet capture was performed. **[V]/[P]**
- **Restore/cleanup:** after results pulled, `airplane_mode_on` restored to `0`, WiFi/data enabled, active default network and non-loopback addresses restored; experimental app uninstalled and app-private models/data removed; device remains connected. **[V]**

---

## M. Comparison with Phase 5.2.4 app_process harness

| Metric | 5.2.4 app_process harness reference | 5.2.5 installed APK run B (main) | 5.2.5 installed APK run A (repeat) |
|---|---:|---:|---:|
| ORT init | 44.60 ms | **20.66 ms** | 21.66 ms |
| GHOST session create | 920.96 ms | **753.12 ms** | 746.90 ms |
| GHOST session close | 53.76 ms | **43.30 ms** | 36.51 ms |
| GHOST first total | 475.62 ms | 577.71 ms | 497.23 ms |
| GHOST warmed median | 414.70 ms | **467.30 ms** | 442.96 ms |
| GHOST warmed p90 | 416.66 ms | 469.38 ms | 464.56 ms |
| GHOST warmed p95 | 418.70 ms | **470.36 ms** | 464.62 ms |
| GHOST sustained median | 413.18 ms | 468.72 ms | 463.99 ms |
| GHOST peak PSS | 833,371 kB (~814 MiB) | **865,735 kB (~845 MiB)** | 863,898 kB (~844 MiB) |
| GHOST peak VmHWM | 887,516 kB (~867 MiB) | **964,136 kB (~942 MiB)** | 969,400 kB (~947 MiB) |
| SCRFD session create | 44.99 ms | 24.38 ms | 25.24 ms |
| SCRFD 320 total median | 76.4–78.3 ms | **69.8–72.0 ms** | 69.9–78.5 ms |
| SCRFD 480 total median | 171.6–172.2 ms | **199.1–200.3 ms** | 170.4–171.4 ms |
| SCRFD 640 total median | 295.1–296.2 ms | **340.8–343.0 ms** | 294.6–296.5 ms |
| SCRFD 960 total median | 672.6–677.4 ms | **780.3–784.1 ms** | 674.8–678.7 ms |

- **Differences:** installed app had faster ORT init/session creation (~half ORT init, ~18% faster GHOST session create, ~45% faster SCRFD session create), while GHOST peak PSS/VmHWM were ~3–8% higher in memory terms (PSS +31 MB, HWM +75–82 MB vs shell harness) and final residual PSS was higher (~267–274 MB vs shell ~98 MB). Different process context/loading path/UI/ART/allocator and sampling explain plausible differences; these are not automatically attributable to Android/ORT, and the host-driver/system state also differed. Run B was slower than both run A and 5.2.4 on larger SCRFD sizes and GHOST; run A closely matched 5.2.4 timings, showing installed-app variation with device state (warmer start and lower sampled CPU frequencies in run B). No controlled causal isolation was performed. SCRFD counts/methodology matched across all three configurations. **[V]/[P]**

---

## N. Limitations

1. **One physical POCO device:** SM8650/Android 17/API 37/arm64-v8a only; no 6 GB/4 GB/API 26–36/other SoC or OEM devices; no minimum-device claim or extrapolation.
2. **No full face pipeline:** detection+alignment+GHOST+blending+reconstruction+JPEG save is not implemented on Android in this phase; only GHOST inference, SCRFD detection, extraction/storage and lifecycle were measured. Multi-face full pipeline/end-to-end app latency is unmeasured.
3. **Minimal diagnostic UI, not production Compose:** installed memory baseline/Activity overhead differs from production Compose UI; app is a debug-signed, debuggable isolated diagnostic package, not release-hardened or production-packaged. Installed-app AssetManager extraction was validated for this minimal app; production Compose baseline remains to measure.
4. **Installation requires awake/unlocked screen on this MIUI build:** first attempt with screen off/locked still returned `INSTALL_FAILED_USER_RESTRICTED` despite settings enabled; succeeded after normal wake/keyguard dismissal, no bypass. `input keyevent` injection was denied by shell security, so background test used HOME intent via `am start`; `pm clear` was denied (`CLEAR_APP_USER_DATA`), so fresh extraction test removed only experimental app-private files via debug `run-as`.
5. **Low-space physical behavior not tested:** preflight logic self-check only; disk was ~382 GB free and not filled. Interrupted-write/process-kill during extraction, filesystem-full and multi-process storage contention are pending.
6. **Corruption test used debug `run-as`:** actual same-size SHA mismatch repair was validated on app-private SCRFD, but not hardware bit-rot/flash corruption or release-build attack surface.
7. **Short thermal/charging runs:** ~60–66 s runs while AC charging, battery level 61–62%, battery drain unmeasurable; no long soak/unplugged battery/10-face stress; CPU HAL peak 84 °C but no thermal-status throttle observed; run B variation cause not isolated.
8. **Offline proof scope:** airplane mode + no active default network/no non-loopback IP + no INTERNET permission/no network code + local-only runs; no packet capture/firewall proof; production app still retains Phase 2 INTERNET/HTTP until R7. No runtime downloads occurred.
9. **Test assets/inputs:** same authorized public-domain assets/embedding/targets from prior phases; no new images/weights; no ArcFace on device; no 27 effect portraits/final embeddings; SCRFD/GHOST/ArcFace/dataset legal/licence conditions from Phase 5.2.3 remain unchanged and technical pass is not legal approval.
10. **Memory/final release residual:** after closing sessions/`OrtEnvironment.close()` residual PSS ~267–274 MB in the still-running Activity process; not full process exit; no OOM/memory-pressure/cancellation/rotation/background-kill test. Later production process lifecycle must handle cleanup.
11. **Result variation:** run A/B differences show device/thermal/scheduler variability; do not attribute automatically to Android/ORT or claim deterministic latencies from two short runs.

---

## O. Pending risks

1. **Full pipeline performance and memory:** total one-face/10-face latency, alignment/blending/reconstruction Kotlin CPU cost, intermediate bitmap/float buffers, result save and Compose UI baseline are still unmeasured; peak installed runtime ~845 MiB PSS / ~947 MiB VmHWM leaves little margin on smaller-RAM devices.
2. **Storage/low-disk/extraction resilience:** physical low-storage behavior, interrupted extraction atomic recovery, corrupt asset inside APK, free-space accounting with APK + extracted copies (~0.86 GiB) need stress tests; production private packaging size/install-time extraction (~2.6 s GHOST in diagnostic app) should be validated in release packaging.
3. **Long thermal/unplugged battery:** short charging runs only; 10-face repeated runs and unplugged soak may throttle or drain faster; battery consumption is unmeasured.
4. **Other devices/requirements:** no 6 GB/4 GB/older API/32-bit/other SoC evidence; minimum device floor remains open.
5. **Installation/MIUI workflow:** owner/device screen state affects ADB install; production distribution/private sideload steps need user-facing handling; not a blocker for local dev validation but documented.
6. **Lifecycle cancellation/robustness:** blocking `session.run` cancellation, process death/restart during a job, background kill, concurrent operations, memory-pressure/OOM recovery, orientation/rotation are not implemented/measured; residual native memory after release needs app-lifecycle review.
7. **Offline final claim:** production app still has Phase 2 INTERNET/HTTP; R7 removal plus installed-app airplane-mode/no-traffic validation and manifest/network audit remain before any final “no network” claim.
8. **Legal/portfolio decisions:** R1 detector licences (SCRFD conditional/MediaPipe backup), R2 blending thresholds, R3/R8 27 portrait rights/effect strategy, R6 device minimum, R7 HTTP removal timing remain owner decisions from Phase 5.2.3.
9. **Private data discipline:** private APK/models/inputs/results stayed outside Git and were removed from device after validation; any future installed private build must repeat no-Git/no-release/cleanup discipline.

---

## P. GO / CONDITIONAL GO / NO-GO

**Decision: CONDITIONAL GO.**

- **What passed:** real APK installed and verified on physical POCO F7 Pro (arm64-v8a, Android 17/API 37, ORT Android 1.28.0 CPU) with no permissions/INTERNET; real AssetManager extraction from compressed private assets with SHA-256/size/atomic move, reuse, corrupt-model detection/repair; real GHOST and SCRFD inference in the installed app process offline under airplane mode; SCRFD counts matched host reference all 16 image/size combinations consistently; GHOST ~0.44–0.47 s/face warmed and SCRFD 640 ~0.29–0.34 s total in two installed runs; ~286 inference runs no crash/OOM; background→foreground session reuse verified; peak installed memory measured (~845 MiB PSS / ~947 MiB VmHWM); thermal status 0 and no fatal issues; device restored and private app data removed.
- **Why conditional, not unconditional GO:** full face pipeline/Compose production baseline not implemented/measured; no other devices/minimum device claim; short charging-only thermal/battery runs; low-disk/interrupted-extraction and cancellation/OOM not exercised; legal/licence/portrait decisions R1–R3/R7/R8 remain; MIUI install needs awake/unlocked screen; run-to-run variation observed (~5.5% GHOST / ~15% larger SCRFD between installed runs) and not causally isolated.
- **Why not NO-GO:** the installed-app runtime gate previously blocked in 5.2.4 is now genuinely passed on the target physical device, including true APK asset extraction, offline operation, lifecycle and real inference.

---

## Q. Recommended next step

**Stop here; no production face pipeline/HTTP removal/13 effects/definitive embeddings/Phase 5.3 without explicit owner authorization.**

Recommended next sequence (only after explicit owner authorization):

1. **Resolve Phase 5.2.3 owner decisions** needed before production implementation: detector/licence R1 (SCRFD conditional vs MediaPipe backup), blend/threshold acceptance R2, portrait/effect rights R3/R8, device minimum R6, HTTP removal timing R7.
2. **Next authorized implementation phase:** implement the local pipeline behind existing domain interfaces per Phase 5.2.3/5.2.4/5.2.5 findings (pure-Kotlin alignment/blending, private asset extraction/SHA reuse, single persistent GHOST session, sequential faces, SCRFD at 640, cancellation/temp cleanup/progress) without production UI claims until tested; keep CI/APK weight-free and private models outside Git.
3. **Installed end-to-end validation on POCO:** once pipeline exists, run installed-APK offline airplane-mode tests for 1/2/5/10 faces including full pipeline latency/memory, warm/unplugged 5–10 min thermal soak, battery consumption, low-storage/interrupted-extraction/corrupt-asset recovery, cancellation/OOM/lifecycle, and production Compose baseline memory; compare against these two installed GHOST/SCRFD runs with controlled device state and repeat runs.
4. **Broader device validation** only if devices become available; do not extrapolate this POCO SM8650 result to 6 GB/4 GB/other SoCs or declare a minimum device floor from one device.
5. Keep private experimental scripts/results under `~/models/kirkify/experiments/phase5.2.5/` (outside Git) and repeat cleanup of private models/apps after each device test. No Phase 5.3 work until the owner authorizes it.

---

## Private evidence files (outside Git)

```text
~/models/kirkify/experiments/phase5.2.5/
  logs/device_initial.txt
  logs/build_apk.log
  logs/apk_permissions.txt, apk_badging.txt, apk_hash.txt
  logs/install_result.txt, install_result_attempt2.txt, install_result_attempt3_wake.txt
  logs/dumpsys_package.txt
  logs/extract_fresh_result.json, extract_fresh_logcat.txt, extract_fresh_samples.json
  logs/extract_corrupt_result.json, extract_corrupt_logcat.txt, corrupt_before.txt, corrupt_after_restore_hashes.txt
  logs/pre_reuse_run/run1_fresh_result.json, run1_fresh_logcat.txt, run1_fresh_samples.json
  logs/run2_reuse_result.json, run2_reuse_logcat.txt, run2_reuse_samples.json, run2_reuse_meminfo.txt
  logs/cleanup_restore.txt
  scripts/run_installed_validation.py
  harness/                         # private isolated Gradle/Java/Kotlin diagnostic app + private APK
  assets_src/                      # external private models/inputs/images (hard-linked from 5.2.4)
```

No private model, image, embedding, APK or model binary is committed to the Android repository; only this report and README index/status are versioned. Production Android app remains unmodified and CI remains weight-free.
