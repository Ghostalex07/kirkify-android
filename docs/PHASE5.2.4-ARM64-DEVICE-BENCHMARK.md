# Phase 5.2.4 — Physical ARM64 Device Benchmark and Runtime Feasibility

**Date:** 2026-12-15
**Phase:** 5.2.4 — experimental benchmark only.
**Device:** physical POCO F7 Pro (`Xiaomi 24117RK2CG`, product `zorn_eea`, device `zorn`), connected via USB/ADB at start and end of session, Android 17/API 37, arm64-v8a, Qualcomm SM8650.

**Scope:** device verification, private model verification/transfer, isolated ONNX Runtime Android 1.28.0 CPU benchmark of GHOST `ghost_1_256.onnx` and SCRFD `scrfd_10g_bnkps.onnx`, sequential GHOST-only multi-face simulation, memory/stability, temperature/battery sampling, airplane-mode/offline execution, and feasibility decision. All detailed scripts/logs remain privately under `~/models/kirkify/experiments/phase5.2.4/` outside Git.

**Explicitly not done:** no production Android pipeline implementation; no production UI/behavior/dependency/manifest/APK changes; no HTTP removal; no 13 effects; no definitive 27 embeddings; no new model weights downloaded; no private models/images/embeddings in Git or report; no original web repository changes; no Phase 5.3 start. Production app in the repository remains untouched.

**Result classification / decision:** **CONDITIONAL GO** for POCO/SM8650-class ARM64 offline runtime feasibility, subject to documented limitations. The physical device executed real GHOST and SCRFD inference fully offline from local files, but APK installation was blocked by MIUI (`INSTALL_FAILED_USER_RESTRICTED`), so the benchmark ran via an isolated `app_process` harness rather than an installed app/private app storage; full detection+alignment+blend+reconstruction pipeline and other devices remain unmeasured. **[V]/[P]**

**Evidence labels:** **[V] Verified/measured**, **[E] Estimate/extrapolation**, **[P] Pending**. No emulator measurement is mixed into physical-device results; earlier emulator results are explicitly labeled emulator.

---

## A. Overall result

- **Device:** physical POCO F7 Pro, Xiaomi `24117RK2CG` / `zorn_eea` / `zorn`, Snapdragon SM8650, arm64-v8a (only ABI listed), Adreno 750, Android 17/API 37, 11,367,916 kB total RAM, 479G `/data` filesystem (~384G available initially), 8 CPU cores. Verified via ADB commands and saved in private logs. **[V]**
- **Models:** existing private GHOST `ghost_1_256.onnx` (514,902,950 B, SHA-256 `4eac2802…b3e924`) and SCRFD `scrfd_10g_bnkps.onnx` (16,923,827 B, SHA-256 `5838f7fe…5b5b91`); both copied to device temp storage with SHA-256 verification and loaded by ONNX Runtime Android **1.28.0** CPUExecutionProvider. No new weights downloaded. **[V]**
- **GHOST real inference (physical ARM64 CPU, 2 intra threads, 1 inter thread, CPU arena on, output 0 only):** ORT init 44.6 ms; model copy+SHA verify 1,094.5 ms; session create 921.0 ms; first inference total 475.6 ms (run 465.2 ms); 30 warmed iterations median **414.70 ms**, p90 416.66 ms, p95 418.70 ms, range 409.21–422.15 ms; 40 sustained iterations median **413.18 ms**, p95 439.25 ms, max 568.75 ms; output0 shape/finiteness validated. All 197 benchmark inference runs completed without crash/OOM; first GHOST run was fully validated finite, subsequent GHOST iterations were shape-checked/copied without a full per-iteration NaN scan. **[V]**
- **SCRFD real inference:** session create 45.0 ms; model copy+SHA verify 34.8 ms; counts matched host reference exactly for all 4 authorized images × 4 input sizes (single face 1; profile 0/1/1/0 at 320/480/640/960; 7-face crew 7 at all sizes; no-face 0), consistent over 3 repeats; detection session.run medians **74.8 ms (320), 166.3 ms (480), 285.8 ms (640), 654–656 ms (960)**; total including Android Bitmap preprocess/decode/postprocess medians **76–78 / 171–172 / 295–296 / 673–677 ms** respectively. Loop latency at 640 is ~0.30 s; 960 is ~0.67 s. **[V]**
- **Memory:** shell-harness baseline PSS 52,270 kB (51 MiB), RSS 91,664 kB; after SCRFD session/load/runs peak PSS 327,571 kB, VmHWM 412,796 kB; after SCRFD close PSS 188,615 kB residual; after GHOST load PSS 703,149 kB / RSS 737,924 kB; peak observed PSS **833,371 kB (~814 MiB)** and peak VmHWM **887,516 kB (~867 MiB)**; after all sessions closed PSS 98,239 kB / RSS 123,512 kB / native heap allocated 9,280 kB vs peak native allocated 909,368 kB. No monotonic leak observed across ~197 runs; native peak ~888 MiB. **[V]**
- **Multi-face GHOST-only sequential simulation (one session, same source embedding, precomputed target tensors; no detection/alignment/blending/reconstruction):** 1/2/5/10 faces trial medians **450.09 / 918.75 / 2,344.90 / 4,731.30 ms** (per-face medians 450.09 / 459.12 / 469.49 / 472.88 ms). This is not full-pipeline timing; full Android pipeline not implemented/measured. **[V]**
- **Thermal/battery:** thermal service status remained **0** throughout 33 samples (~84 s benchmark); HAL CPU max rose **42.0→85.3→47.5 °C** (mean 75.2), GPU max **34.9→62.8→45.9 °C**, battery HAL **28.9→31.2 °C**, skin **33.2→39.6 °C**; battery service temperature **28.5→31.0 °C**; battery level stayed **56%** while **AC powered/charging** (status 2), so battery consumption could not be reliably measured. No explicit thermal throttling status change; late sustained block showed modest latency increase (last 10-run median 424.77 ms vs ~411–412 ms earlier; one 568.75 ms outlier), but short 84 s run is not a long soak. **[V]/[P]**
- **Airplane mode/offline:** benchmark ran with `airplane_mode_on=1` and WiFi/mobile data disabled; `dumpsys connectivity` reported `Active default network: none` and `ip` showed no non-loopback addresses; all model verification/ORT sessions/SCRFD/GHOST runs completed offline. No network code was used by the harness. After benchmark, original state was restored (`airplane_mode_on=0`, WiFi/data enabled, mobile data active) and experimental device staging files were deleted. **[V]**
- **Key blocker/limitation:** the isolated benchmark APK (364,633,714 B, SHA-256 `86b81ad8…13c67`) built locally, but **ADB install failed with MIUI `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`** even with screen awake/unlocked; installation was not bypassed. The benchmark was therefore executed through a compiled Java `app_process` shell harness (uid 2000) using the same ORT Android 1.28 native libs and private model files transferred via ADB to `/data/local/tmp/bench` (removed after run). This means **APK install, AssetManager extraction, app-private `filesDir` storage, and installed-app/Compose baseline memory were not validated**. The device must be owner-enabled for USB/ADB installation (or confirm the install prompt) before final APK validation. **[V]/[P]**

---

## B. Real hardware and configuration

Measured from device via `adb shell` on 2026-12-15 (private log `logs/device_initial.txt` and `logs/bench_result.json`):

| Property | Measured value |
|---|---|
| `adb devices -l` | device connected/authorized; product `zorn_eea`, model `24117RK2CG`, device `zorn` |
| Manufacturer / brand | Xiaomi / POCO |
| Model | `24117RK2CG` (POCO F7 Pro) |
| Product / device / hardware / board | `zorn_eea` / `zorn` / `qcom` / `zorn` |
| SoC | Qualcomm `SM8650` (Snapdragon 8 Gen 3), platform `pineapple` |
| ABI list | `arm64-v8a` only |
| Android / API / patch | Android **17** / API **37** / security patch `2026-11-01` |
| CPU | 8 cores, 4 cpufreq policies: policy0 (CPUs 0–1, 364.8–2265.6 MHz), policy2 (CPUs 2–4, 499.2–3148.8 MHz), policy5 (CPUs 5–6, 499.2–2956.8 MHz), policy7 (CPU7, 480–3302.4 MHz) |
| GPU / graphics | Adreno (TM) 750; OpenGL ES 3.2 V@0762.49; Vulkan reported 4.2.0 (`ro.opengles.version=196610`) |
| Display | physical 1440×3200, override 1080×2400, physical density 600 / override 450, 60/90/120 Hz modes |
| RAM total | **11,367,916 kB** (`/proc/meminfo`, ~10.84 GiB / 11.64 GB decimal; matches owner-reported ~11.37 GB as displayed kB) |
| RAM available at initial check / benchmark start | **4,854,584 kB** initial (`MemAvailable`, ~4.63 GiB) / **5,248,316 kB** in harness device snapshot |
| Storage `/data` | total **514,118,889,472 B** (~478.8 GiB; `df` 479G), usable **410,049,183,744 B** (~381.9 GiB; `df` 384G) initially; after model copy 409,516,888,064 B |
| Initial airplane/network | `airplane_mode_on=0`; WiFi + LTE active initially (restored after benchmark) |
| Initial battery | AC powered true, USB powered false, status 2 (charging), level 53% at device verification; during benchmark level 56%, temp 28.5→31.0 °C, charge counter ~3,134,000 µAh |
| Initial thermal | Thermal Status **0**; HAL CPU cores ~33–37 °C (cached values stale/higher ignored), GPU ~32–34.9 °C, battery ~27.9–28.9 °C, skin ~30.8–33.2 °C; `socd` HAL value ~44–47 °C constant/not a reliable SoC thermometer |

**Device serial is not repeated in this report**; ADB authorization was confirmed before and after; no device settings were changed permanently; airplane/network state was restored and temporary `/data/local/tmp/bench` deleted. **[V]**

---

## C. Android / Kotlin / ONNX Runtime versions

- **Production app unchanged:** Android repo `~/proyectos/kirkify-android` at `a1d5e00` (Phase 5.2.3 docs); current production versions remain Kotlin 2.5.0 / AGP 9.5.3 / Compose BOM 2026.12.00 / minSdk 26 / targetSdk 37 / compileSdk 37.2 / ONNX Runtime Android **1.28.0**. No production code/deps/APK changed in this phase. **[V]**
- **Experimental harness:** isolated private Gradle project under `~/models/kirkify/experiments/phase5.2.4/harness/` (outside Git) using AGP 9.5.3, Java 17 bytecode, Android SDK 37.2, ORT Android `com.microsoft.onnxruntime:onnxruntime-android:1.28.0`; APK built as `~/models/kirkify/experiments/phase5.2.4/kirkify-bench-524-debug.apk` (364,633,714 B, SHA-256 `86b81ad844f34fe6040c9000f1b4e22e4eda69cc694ca81666a3530b43213c67`), package `com.ghostalex07.kirkify.bench`, minSdk 26, targetSdk 37, arm64-v8a only, **no permissions** (`aapt2 dump permissions` shows none; no INTERNET; no network security config). APK installation failed due MIUI user restriction (see §L). **[V]**
- **Fallback in-device runtime:** compiled Java `BenchMain` dex (`classes.dex`, 172,672 B) executed via Android `app_process` (uid 2000 shell) on the device with the exact cached ORT Android **1.28.0** native libraries:
  - `libonnxruntime.so` **28,637,280 B**
  - `libonnxruntime4j_jni.so` **111,648 B**
  - `LD_LIBRARY_PATH=/data/local/tmp/bench/lib`, `CLASSPATH=/data/local/tmp/bench/bench.dex`
  - `OrtEnvironment.getVersion() = 1.28.0`; available providers `[CPU, NNAPI, WEBGPU, XNNPACK]`; only **CPU** explicitly configured/used (no NNAPI/WebGPU/XNNPACK execution provider added); ORT initialization **44.60 ms**.
  - Shell dex compiled with OpenJDK 21 `javac --release/source/target 17` + Android build-tools 37.0.0 `d8` against `android-37.2/android.jar` and ORT runtime jar. **[V]**
- **No new production dependency:** experimental harness uses existing ORT 1.28.0; no OpenCV/MediaPipe/second runtime added to Android app. **[V]**

---

## D. Models, hashes and contracts

Models were read from the existing private experiment locations; no new model weights were downloaded. They were transferred over ADB to experimental `/data/local/tmp/bench/bundle` and copied/verified into `/data/local/tmp/bench/bundle/work/models` before session creation.

| Model | Private source | Size | SHA-256 (verified on host and in device harness) | ONNX/ORT metadata |
|---|---|---:|---|---|
| GHOST 1-block | `~/models/kirkify/ghost/ghost_1_256.onnx` | **514,902,950 B** | `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924` (matches Phase 5.1.1) | producer `pytorch`, graph `torch_jit`; inputs `target` FLOAT `[1,3,256,256]`, `source` FLOAT `[1,512]`; 9 FLOAT outputs `0 [1,3,256,256]`, `1 [1,1024,2,2]`, `2 [1,2048,4,4]`, `3 [1,1024,8,8]`, `4 [1,512,16,16]`, `5 [1,256,32,32]`, `6 [1,128,64,64]`, `7 [1,64,128,128]`, `8 [1,64,256,256]`; loaded/ran on ORT Android 1.28 CPU ARM64. |
| SCRFD 10G bnkps | `~/models/kirkify/experiments/phase5.2.2a/src/ghost/src/insightface_func/models/antelope/scrfd_10g_bnkps.onnx` | **16,923,827 B** | `5838f7fe053675b1c7a08b633df49e7af5495cee0493c7dcf6697200b85b5b91` | producer `pytorch`, graph `torch-jit-export`; input `input.1` FLOAT `[1,3,-1,-1]` dynamic; 9 FLOAT outputs: `448 [12800,1]` etc. shapes depend on input size (320/480/640/960 executed); loaded/ran on ORT Android 1.28 CPU ARM64. |

- **Test inputs (authorized, no new images downloaded):**
  - Source embedding: `jemison_a.f32` from Phase 5.2.2A private embeddings (512 float32 raw, no L2 normalization; SHA-256 `d74f57435bf68c038dd81c30310a69a1503abc26238d58bc0f0d07291e024f0d`; norm 21.8669; finite). **[V]**
  - Target tensors: generated on host using exact Phase 5.2.2B original SCRFD alignment + GHOST target preprocessing from authorized public-domain NASA portraits (`williams_target`, `glenn_target`, `whitson_target`, `jemison_b`, `hadfield_a`); each `[1,3,256,256]` little-endian float32 raw = 786,432 B; all finite; hashes recorded privately (`logs/benchmark_tensor_manifest.json`), no images/embeddings copied to repo. Used cycled across 1/2/5/10-face GHOST-only simulation. **[V]**
  - SCRFD test JPEGs: authorized public-domain NASA/historical portraits from prior experiments: `jemison_a.jpg` (single face), `bigfoot_profile.jpg` (profile), `sts47_crew.jpg` (7 faces), `aldrin_b.jpg` (no face). No 27 effect portraits, no private Downloads/images, no unknown-rights images. **[V]**
- **Operations/format compatibility:** GHOST and SCRFD both loaded and executed on ORT Android 1.28.0 ARM64 CPU; outputs finite/valid; no operator/runtime errors. Legal approval is **not** implied by technical success (SCRFD/portrait conditions from Phase 5.2.3/5.2.2A remain). **[V]/[P]**

---

## E. Reproducible procedure (private, outside Git)

All scripts/results are private under `~/models/kirkify/experiments/phase5.2.4/`; no private models/images/embeddings in Git.

1. **Initial device audit:** `adb devices -l`, `getprop` (manufacturer/model/device/product/ABI/SDK/SoC/OpenGL), `/proc/cpuinfo` + cpufreq policies, `/proc/meminfo`, `df -h /data`, `stat -f /data`, `dumpsys display`, `dumpsys SurfaceFlinger`/`dumpsys gpu`, `dumpsys battery`, `dumpsys thermalservice` + `/sys/class/thermal`, `dumpsys connectivity`/`settings get global airplane_mode_on`. Saved privately `logs/device_initial.txt`.
2. **Isolated harness build:** private Gradle project outside repo (`harness/`) and standalone Java `BenchMain`; assets staged privately under ignored harness build directory (APK private only); no production app/repo changes. APK built (`kirkify-bench-524-debug.apk`, 364,633,714 B).
3. **Install attempt / fallback:**
   - `adb install -r ~/models/kirkify/experiments/phase5.2.4/kirkify-bench-524-debug.apk` → `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`; also tried `adb push` + `pm install -r` → same MIUI restriction. Screen was awake/unlocked; no security bypass attempted.
   - Fallback isolated `app_process` harness: pushed `bench.dex`, ORT 1.28 ARM64 libs, and private authorized benchmark bundle to `/data/local/tmp/bench/` (chmod 600/700); no package install and no app-private storage used; device files removed after run.
4. **Offline mode:** enabled `airplane_mode_on=1`, `svc wifi disable`, `svc data disable`; verified active default network none and no non-loopback IP; preserved original airplane/network state for restoration.
5. **Execution:**

```text
adb shell:
cd /data/local/tmp/bench &&
LD_LIBRARY_PATH=/data/local/tmp/bench/lib \
CLASSPATH=/data/local/tmp/bench/bench.dex \
app_process /data/local/tmp/bench BenchMain \
  /data/local/tmp/bench/bundle /data/local/tmp/bench/bench_result.json
```

   Host orchestration (`scripts/run_benchmark_app_process.py`) sampled `dumpsys battery`, `dumpsys thermalservice`, cpufreq every ~2.5 s and captured stdout/result; full result JSON pulled to `logs/bench_result.json`, samples `logs/device_samples.json`, stdout/logs preserved privately. **[V]**
6. **Benchmark sequence (all in one process):**
   - Model copy+verify to work dir (streaming 1 MiB buffer, SHA-256, size check, free-space margin 64 MiB, atomic rename) — simulates asset extraction logic but from local file, not APK AssetManager.
   - Inputs load/verify; ORT init.
   - SCRFD session: options `ALL_OPT`, intra=2, inter=1, CPU arena true; session create; 4 images × 4 input sizes (320/480/640/960) × 1 warmup + 3 measured runs; counts/scores/latency; close session.
   - GHOST session: same thread/options; output0 only; 1 first validated run + 3 warmups + 30 warmed measured + 40 sustained consecutive + 5 secondary all-output runs + sequential GHOST-only multi-face simulation (1/2/5/10 faces × 3 trials with precomputed targets, one session); close session.
   - All tensor/result closes in `finally`; process exit; results JSON written atomically.
7. **Restore/cleanup:** removed `/data/local/tmp/bench`, restored `airplane_mode_on=0` + `svc wifi enable` + `svc data enable`, verified LTE/WiFi active; device still connected; no production app installed/modified. **[V]**

---

## F. GHOST results (physical POCO SM8650, ORT 1.28.0 CPU ARM64)

Options: `intraOpNumThreads=2`, `interOpNumThreads=1`, optimization `ALL_OPT`, CPU arena `true`, `session.run(inputs, {"0"})` output0 only. Timing includes input direct ByteBuffer/tensor creation (`prepMs`), `session.run` (`runMs`), output0 validation/copy+result/tensor close (`postMs`), and total; each iteration creates fresh input tensors and closes result/tensors in `finally`.

| Measurement | Result |
|---|---|
| Model copy + SHA-256 verification to work file | **1,094.5 ms** (514,902,950 B; memory/file copy on device filesystem, not compressed APK extraction) |
| ORT environment init | **44.60 ms** |
| Session creation | **920.96 ms** |
| Session close | **53.76 ms** |
| First inference (validated, output0 only) | total **475.62 ms** / `run` **465.22 ms** / prep 0.40 ms / post 9.99 ms |
| First output0 validation | shape `[1,3,256,256]`, finite `true`, min `-0.9992431`, max `0.9678884` |
| Warmup | 3 runs; e.g. logged total ~415 ms |
| Warmed runs | **30 iterations**: total median **414.70 ms**, p90 **416.66 ms**, p95 **418.70 ms**, min 409.21, max 422.15, mean 414.66; `session.run` median **413.75 ms**, p90 415.75, p95 417.72 |
| Sustained consecutive runs | **40 iterations** (~16.77 s wall): total median **413.18 ms**, p90 **425.81 ms**, p95 **439.25 ms**, min 407.80, max **568.75 ms**, mean 419.28; block medians 0–9 412.67, 10–19 411.04, 20–29 412.31, 30–39 **424.77 ms** |
| Secondary all-outputs comparison | 5 runs, total median **437.33 ms** (min 436.30, max 441.83), ~5.6% slower than output0-only; all 9 outputs materialized/closed by Java result; supports selective output0 |
| Memory after first / warmed / sustained | see §I; peak PSS 833,371 kB (~814 MiB), peak VmHWM 887,516 kB (~867 MiB) |
| Output validation | first run output0 fully scanned finite (min/max above), shape `[1,3,256,256]`; subsequent iterations shape-checked/copied without per-iteration full finite scan; no errors/crashes |

- **Interpretation:** on this POCO F7 Pro, GHOST 1-block FP32 CPU inference is viable at ~0.41–0.42 s per face (warmed) with one persistent session; first inference adds ~60 ms; sustained 40 runs showed mostly flat timing through 30 runs and a modest tail increase/outlier in the last block; original GPU CUDA not available on device runtime; ORT CPU 1.28.0 works. Timings are GHOST inference-only, not full image processing. **[V]**
- **Host vs emulator:** host CPU Phase 5.2.2B battery mean ~262 ms and emulator API36 synthetic ~366–377 ms are different hardware/configurations; POCO measurement is the physical ARM64 target evidence; do not treat them interchangeably. **[V]**

---

## G. SCRFD results (physical POCO SM8650, ORT 1.28.0 CPU ARM64)

Options: `ALL_OPT`, intra=2, inter=1, CPU arena true; SCRFD session create **44.99 ms**, close **12.39 ms**; input dynamic `input.1 [1,3,-1,-1]`; 9 outputs (score/bbox/kps at strides 8/16/32). Preprocessing on device: Android Bitmap decode + `createScaledBitmap` preserving aspect + top-left zero canvas + BGR→RGB mean `(127.5)/128` matching SCRFD `blobFromImage(scale=1/128, mean=127.5, swapRB=True)`; postprocess Java decode/NMS with threshold 0.6, NMS IoU 0.4.

**Detected face counts (3 measured runs each; all consistent run-to-run and matched Python host reference exactly for all 16 image/size combos):**

| Image (authorized) | 320×320 | 480×480 | 640×640 | 960×960 |
|---|---:|---:|---:|---:|
| `jemison_a` (single) | 1 | 1 | 1 | 1 |
| `bigfoot_profile` (profile) | 0 | 1 | 1 | 0 |
| `sts47_crew` (7 faces) | 7 | 7 | 7 | 7 |
| `aldrin_b` (no face) | 0 | 0 | 0 | 0 |

**Latency per input resolution (4 images, 1 warmup + 3 measured each; median values across runs; units ms):**

| Input size | `session.run` median (range across images) | Total (prep+run+post) median (range) | Preprocess median range | Count behavior |
|---:|---|---|---|---|
| 320 | **74.4–75.1** | **76.4–78.3** | 1.2–2.0 | exact host counts, consistent |
| 480 | **166.3–166.4** | **171.6–172.2** | 3.0–3.6 | exact, consistent |
| 640 | **285.6–286.0** | **295.1–296.2** | 5.2–6.8 | exact, consistent |
| 960 | **651.7–656.2** | **672.6–677.4** | 9.6–12.9 | exact, consistent |

- **Aggregate across 48 measured runs:** `session.run`/total min 76.1 max 677.8 ms, mean 304.8 ms, median 232.9 ms, p90 675.5 ms, p95 676.5 ms (aggregate dominated by mixed resolutions; use per-size rows).
- **Memory:** before load PSS 69,225 kB / RSS 110,976 kB; after load PSS 95,287 kB / RSS 137,052 kB; after runs PSS **327,571 kB** / RSS 375,156 kB / VmHWM **412,796 kB** (~403 MiB); after session close PSS 188,615 kB / RSS 236,424 kB (residual allocator/cache until process final close); native heap allocated after runs ~311,652 kB.
- **No-face/multi-face:** no-face returns 0; 7-face crew returns 7 consistently; `bigfoot_profile` illustrates resolution sensitivity (0 at 320, 1 at 480/640, 0 at 960) — not unanimous detection; host reference had same behavior. Legal/weight approval is not implied by technical detection success; SCRFD remains conditional only (Phase 5.2.3 R1). **[V]/[P]**

---

## H. Multi-face performance (explicitly separated)

1. **Repeated isolated GHOST inference** (same session, precomputed real target tensors + real source embedding): 30 warmed runs median **414.70 ms**; 40 sustained median **413.18 ms**; output0 only; see §F. This is not a multi-face pipeline.
2. **Sequential GHOST-only multi-face simulation** (one GHOST session, same source embedding applied to N faces, target tensors precomputed from authorized images and cycled across 5 images, 3 trials per N, each trial wall-timed; no detection/alignment/blend/reconstruction/save on device): **[V]

| Faces N | Trial wall total median (ms) | Per-face median (ms) | Notes |
|---:|---:|---:|---|
| 1 | 450.09 | 450.09 | 3 trials; one session reused |
| 2 | 918.75 | 459.12 | 3 trials; ~linear |
| 5 | 2,344.90 | 469.49 | 3 trials; ~linear |
| 10 | 4,731.30 | 472.88 | 3 trials; ~linear; ~4.7 s GHOST only |

   Per-face cost increases slightly from 450 to 473 ms (~5%) over longer sequences; peak memory remained within observed ~887 MB VmHWM; no repeated session creation (which costs ~921 ms) and only one 515 MB model session.
3. **Full detection+alignment+GHOST+blending+reconstruction pipeline on Android:** **not implemented/measured in this phase** (production pipeline forbidden by scope). Phase 5.2.2B full-pipeline validation was host Python only and is not a phone measurement. A rough component-based estimate for this POCO-class device is: one face ≈ SCRFD 640 (~0.30 s) + one GHOST (~0.42–0.45 s) + Kotlin alignment/blend/save (unmeasured, expected tens–low hundreds ms) ≈ **~0.8–1.0 s** plus JPEG save; 10 faces ≈ SCRFD (~0.30 s) + ~4.7 s GHOST + alignment/blend/save/skip (unmeasured) ≈ **>5 s** before thermal soak. These are **estimates**, not measured full-pipeline results. **[E]/[P]**

---

## I. Memory and stability

Measured inside `app_process` shell harness (`Debug.getPss()` and `/proc/self/status` VmRSS/VmHWM/VmSize; nativeHeap from `Debug`; Java heap from Runtime; `smaps_rollup` sampled but not relied on because values were inconsistent under app_process).

| Checkpoint | PSS kB (MiB) | VmRSS kB (MiB) | VmHWM kB (MiB) | native heap allocated kB | Java heap used kB |
|---|---:|---:|---:|---:|---:|
| Before any work | 52,270 (51.0) | 91,664 (89.5) | 91,664 | 1,157 | 4,000 |
| After ORT init | 69,125 (67.5) | 110,976 | 112,808 | 7,676 | 6,876 |
| SCRFD before load | 69,209 (67.6) | 110,976 | 112,808 | 7,696 | 6,956 |
| SCRFD after load | 95,287 (93.1) | 137,052 | 137,052 | 26,766 | 7,060 |
| SCRFD after 48 measured runs | 327,571 (319.9) | 375,156 | 412,796 (403.1) | 311,652 | 90,248 |
| SCRFD after close | 188,615 (184.2) | 236,424 | 412,796 | 23,241 | 90,328 |
| GHOST before load (after SCRFD close) | 188,663 (184.2) | 236,424 | 412,796 | 23,261 | 90,408 |
| GHOST after session load | 703,149 (686.7) | 737,924 (720.6) | 799,396 (780.7) | 638,997 | 91,260 |
| GHOST after first inference | **833,371 (813.8)** | 868,964 (848.6) | 868,964 | **909,368** | 92,878 |
| GHOST after 30 warmed runs | 803,234 (784.4) | 838,756 | 886,412 | 909,304 | 62,680 |
| GHOST after 40 sustained runs | 733,253 (716.1) | 768,300 | **887,516 (866.7)** | 895,326 | 20,994 |
| GHOST after 5 all-output runs | 737,237 | 772,236 | 887,516 | 895,346 | 25,008 |
| GHOST after 10-face simulation | 722,331 (705.4) | 747,196 | 887,516 | 895,325 | 10,140 |
| After GHOST close / final | 98,239 (95.9) | 123,512 | 887,516 (high-water remains) | 9,280 | 10,220 |

- **Peak observed in benchmark:** PSS **833,371 kB (~814 MiB)** after first GHOST inference; VmHWM **887,516 kB (~867 MiB)** during sustained runs; native heap allocated peak **909,368 kB (~888 MiB)**. Model weights 514.9 MB plus ORT graph/session/activations/arena account for the bulk; baseline shell harness PSS 51 MiB. This is **shell `app_process` measurement, not installed-app/Compose PSS**; production app baseline/Compose/GUI will add some memory, though shell uid baseline is not identical to app baseline. Plan for ≥1 GB process/peak headroom on this device class and benchmark the installed app. **[V]/[P]**
- **Stability/leaks:** ~197 inference runs total (64 SCRFD + 133 GHOST: first 1 + warmup 3 + warmed 30 + sustained 40 + all-output 5 + multi-face 54). No crash/OOM (first GHOST output validated finite; later iterations shape-checked/copied without per-iteration finite scan); memory did not grow monotonically over repeated runs; after sessions closed PSS dropped to 98 MB and native heap from ~909 MB peak to 9.3 MB. Session close measured 12.4 ms (SCRFD) / 53.8 ms (GHOST); some native allocator/OS residual remained temporarily after SCRFD close (PSS 184 MiB vs 68 MiB baseline) until final close, so allocator retention should be considered in memory budgeting. No intentional memory-pressure/OOM test performed (instruction: do not destabilize device); no app-lifecycle/background/rotation test; cancellation not implemented in app_process loop (session.run is blocking; cancellation between faces remains a design requirement, not measured here). **[V]/[P]**

---

## J. Temperature and battery

33 samples over ~84 s benchmark; thermal HAL "Current temperatures from HAL" values used instead of stale cached values; `Thermal Status` all **0**. Battery service temp is battery temperature, not SoC/CPU/GPU temperature; HAL CPU/GPU categories are vendor-reported sensor groups, not a single validated SoC die temperature.

| Metric | Initial (benchmark start) | Peak during run | Final (after run) | Mean |
|---|---:|---:|---:|---:|
| Thermal Status (thermal service) | 0 | 0 | 0 | 0 |
| CPU MAX HAL (°C) | 42.0 | **85.3** (t≈43.5 s) | 47.5 | 75.2 |
| GPU MAX HAL (°C) | 34.9 | 62.8 | 45.9 | 56.7 |
| Battery HAL (°C) | 28.9 | 31.2 | 31.2 | 29.8 |
| Skin HAL (°C) | 33.2 | 39.6 | 39.5 | 37.5 |
| Battery service temp (°C) | 28.5 | 31.0 | 31.0 | 29.6 |
| Battery level | 56% | 56% | 56% | 56% |
| AC powered / status | true / charging (2) | true / charging | true / charging | — |
| Charge counter | 3,134,000 µAh | up to 3,142,000 µAh | 3,134,000 µAh | — |

- **Sustained latency evolution:** 40 GHOST runs ~16.8 s; per-10-run medians 412.67, 411.04, 412.31, 424.77 ms; warm 30 median 414.70; one 568.75 ms outlier in sustained set; CPU max climbed to 85.3 °C by ~43 s then cooled; no thermal-status throttling event observed. Short 84 s session is not a long thermal soak; longer 5–10 min/10-face repeated tests on unplugged device remain needed. **[V]/[P]**
- **Battery consumption:** device was **AC powered/charging** (`dumpsys battery`: AC powered true, USB powered false, status 2, level 56% constant); therefore battery drain during benchmark could not be measured reliably; charge counter fluctuated slightly due charging. Battery temperature rose 2.5 °C; no battery-use claim. **[V]/[P]**

---

## K. Airplane mode / connectivity

- **Before benchmark:** initial device state `airplane_mode_on=0` with WiFi + LTE active (verified in `device_initial.txt`). For offline benchmark: executed `cmd connectivity airplane-mode enable`, `svc wifi disable`, `svc data disable`; verified `settings get global airplane_mode_on = 1`; `dumpsys connectivity` reported `Active default network: none`; `ip -o addr` showed no non-loopback IPv4/IPv6 addresses. **[V]**
- **During benchmark:** all local model copy/SHA-256 verification, ORT init, SCRFD and GHOST sessions/inference/memory/thermal sampling completed with airplane mode on and no active network interface; harness code contains no network/HTTP API and no INTERNET permission was declared in the isolated APK manifest (`aapt2 dump permissions` empty). No runtime model/image download occurred. **[V]**
- **Automation limitations:** `app_process` runs as shell uid 2000, not an installed app with an app manifest; the APK's absence of permissions was inspected statically, and no packet capture/firewall proof (`tcpdump`/network socket audit) was performed. This proves the local model/ORT inference path works offline with radios disabled; it is **not** a final production no-network guarantee for the main app, which still retains Phase 2 `INTERNET`/HTTP layer until R7 cleanup. Do not claim final app no-network from this test alone. **[V]/[P]**
- **Restore/cleanup:** after pulling results, removed `/data/local/tmp/bench` (including private models/images/embeddings), restored `airplane_mode_on=0`, enabled WiFi/data, verified LTE default network returned; device remained connected. No benchmark APK was installed (installation failed), so no app data remained; no device settings left changed. **[V]**

---

## L. Experimental limitations

1. **APK install blocked by MIUI:** `adb install` and `pm install` failed with `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user` even with device screen awake/unlocked. No MIUI/USB security restriction bypass was attempted. Therefore **installed APK, AssetManager compressed-asset extraction, app-private `filesDir` extraction, installed-app/Compose baseline memory, and app process lifecycle were not measured**. The benchmark ran via isolated `app_process` shell harness (uid 2000) with equivalent ORT Android 1.28.0 arm64 native libs and private files in `/data/local/tmp/bench` (cleaned after run). Device owner must enable/confirm USB installation (or manually approve on device) to test the actual APK path.
2. **One physical device only:** POCO F7 Pro/SM8650/Android 17/API 37; do not extrapolate results to 6 GB/4 GB/older/other SoC devices or declare minimum requirements. Only `arm64-v8a`; no 32-bit/API 26–36 testing.
3. **Full pipeline not measured on device:** GHOST and SCRFD benchmarked separately; detection+alignment+blending+reconstruction+JPEG result save not implemented in Android (per scope). Multi-face is GHOST-only sequential simulation with host-precomputed target tensors, not full-pipeline timing.
4. **Precomputed inputs:** source embedding and target tensors generated on host with authorized public-domain data; no ArcFace on device; no new images/weights downloaded. SCRFD test set is 4 authorized images across 4 resolutions; counts matched host reference, but broader detection quality/profile/group validation remains Phase 5.2.2B host evidence.
5. **Memory measurement context:** shell `app_process` baseline/process differs from installed Android app with Compose; peak ~833 MB PSS/~887 MB VmHWM is shell-harness evidence; actual app PSS may differ. No long soak >~197 runs; no memory-pressure/OOM injection; no cancellation measurement; no long thermal soak/unplugged battery use. Device was charging/AC-powered, so battery drain unavailable.
6. **Offline proof scope:** airplane mode + radios disabled + static no-permission/no-network harness + successful local inference; no packet capture; main app still has Phase 2 INTERNET/HTTP layer (untouched).
7. **Timing/config:** CPU EP 2 intra/1 inter threads, ALL_OPT, arena on; no thread-count tuning, no NNAPI/XNNPACK/WebGPU comparison (not claimed better); host/app_process overhead may differ slightly from installed app; Java SCRFD preprocessing uses Android Bitmap scaling; counts matched host but pixel-level diffs not quantified.
8. **Legal/licence conditions unchanged:** SCRFD/GHOST/ArcFace/27 portraits/MediaPipe/YuNet conditions from Phase 5.2.3 remain; technical success is not legal approval; no private data/personal network details in this report.

---

## M. Recommended Android architecture (updated with measured evidence)

No production implementation in this phase; refine Phase 5.2.3 architecture with POCO evidence:

- **Single persistent `LocalInferenceRuntime`/GHOST session:** session creation 921 ms is significant; keep one CPU session for the process and process all faces sequentially. Defer SCRFD/detector session creation; if detector and GHOST sessions coexist later, measure combined memory; alternatively keep detector session tiny (~93 MB after load/327 MB after runs in shell) and schedule sequential or recreate if memory pressure requires (not measured in app). No multiple GHOST copies.
- **Selective output `"0"`:** all-output secondary median 437 ms vs output0 413–415 ms (~5.6% slower) and retains extra output tensors; keep `session.run(inputs, setOf("0"))` and close result/tensors in `finally`.
- **Thread/options baseline:** intra=2/inter=1, ALL_OPT, arena=true verified on POCO; consider testing intra=4 or arena off in future installed-app benchmark only if memory/latency tradeoff measured; do not change defaults blindly.
- **Memory discipline:** shell harness peak ~887 MB VmHWM with 515 MB model; plan for ≥1 GB headroom on this device class; installed app with Compose will add baseline; keep ROI-only blending in one mutable output bitmap (avoid full-size float buffers), per-face 224/256 buffers small/released, one output result JPEG, no ArcFace on device, streaming SHA extraction and cleanup; verify installed-app PSS/AssetManager extraction once install is enabled.
- **SCRFD/detector timing implication:** 640×640 SCRFD measured ~0.30 s total on POCO with 2 threads; 960×960 ~0.67 s — choose detector input 640 (original) unless smaller images/quality needs justify; do not upscale unnecessarily; detector session load 45 ms; use one detector pass, deterministic sort, cap 10 faces; if later using MediaPipe backup, its runtime/mapping/telemetry still needs evaluation (not added).
- **Pipeline architecture:** retain Phase 5.2.3 components/contracts (ModelRepository, EffectRepository, FaceDetectionEngine, FaceAlignmentEngine, FaceSwapEngine, FaceBlendEngine, LocalPhotoProcessor, ResultStore, LocalInferenceRuntime), pure Kotlin alignment/blending, private APK asset bundle with verified SHA-256 extraction, sequential faces, real progress/cancellation/temp cleanup. Use measured data to size memory/storage plans, not to declare support for other devices.
- **Installation/packaging:** owner must allow ADB installs/confirm MIUI prompt for installed-app testing; keep local private bundle outside Git; production app remains weight-free CI; no private model/images in public artifacts.

---

## N. Offline processing feasibility

**Measured on this physical POCO F7 Pro (shell harness, airplane mode + radios disabled):**

- Model file copy + SHA-256 verify: GHOST **1,094.5 ms** (514.9 MB), SCRFD **34.8 ms** (16.9 MB); ORT init 44.6 ms; GHOST session 921.0 ms; SCRFD session 45.0 ms. Local model files load/verify/run with **no network access**, no implicit downloads, no external services. **[V]**
- GHOST warmed inference ~**414–415 ms** per face (2 threads, output0 only); SCRFD 640×640 ~**295–296 ms** total; one face estimate including detector+GHOST+alignment/blend/save ~**0.8–1.0 s** (full pipeline unmeasured; estimate); 10 GHOST-only sequential ~**4.73 s** (plus detection/alignment/blend/save unmeasured; estimate >5 s). **[V]/[E]**
- Peak shell-harness memory **~814 MiB PSS / ~867 MiB VmHWM**; after sessions close PSS ~96 MiB; storage free ~410 GB; private model/asset extraction needs ~0.55 GB working copies (GHOST 515 MB + SCRFD 17 MB) beyond APK. **[V]**
- Private APK size: harness debug APK including GHOST + SCRFD + inputs/images built at **364,633,714 B** (not installed; includes debug/test metadata); prior Phase 5.1.1 private GHOST-only debug APK 394.6 MB; production private APK estimate **~400–420 MB** compressed + extracted private model files ~532 MB + ORT/lib/app ~? → plan **~0.9–1.0 GB installed/extracted storage** and ≥1 GB free for extraction; exact production APK/extraction time pending installed-app test. **[E]/[P]**
- **Feasibility conclusion:** fully local offline GHOST+SCRFD runtime is **technically feasible on this high-end POCO/SM8650 device** with CPU ORT 1.28.0; memory is substantial (~0.8 GiB peak in shell harness), so device floor must be measured per device; no support claim for 6 GB/4 GB/other devices. Full app installed/AssetManager/Compose baseline + full pipeline remain to validate. **[V]/[E]/[P]**

---

## O. Remaining risks

1. **APK install restriction:** MIUI blocks `adb install` without owner enabling/confirming; installed APK, AssetManager extraction, app-private storage, and app-context memory are unmeasured. Owner action needed before final APK validation.
2. **Installed-app memory:** shell harness PSS peak ~814 MiB / VmHWM ~887 MiB; Compose/Android app baseline may add, and longer 10-face jobs/caches could increase; 6 GB devices may be at risk; no OOM injection or low-memory test.
3. **Full pipeline performance not measured:** detection+alignment+blending+reconstruction/result save on device absent; estimates only; multi-face full pipeline may exceed 5–7 s on this device and longer thermal soak needed.
4. **Thermal/battery:** short 84 s run with charging; CPU max 85.3 °C HAL; longer soak could throttle; battery drain unmeasurable while AC-powered; test unplugged on real device later.
5. **Other devices/architectures:** only one POCO SM8650 Android 17 API 37 arm64 device; no 4/6 GB, API 26–36, other OEM/SoC tests; no minimum device declaration.
6. **Config optimisation:** 2 threads/arena on tested; NNAPI/XNNPACK/WebGPU/other thread/arena settings not explored; do not assume faster/slower; revisit with measurements if needed.
7. **Offline claim scope:** main app still has Phase 2 HTTP/INTERNET; final no-network requires R7 removal and installed-app airplane-mode verification; harness `app_process` offline proof is not full-app proof.
8. **Legal/licence/portrait decisions:** SCRFD conditional private-use only; GHOST/ArcFace/dataset caveats; 27 portraits and final embeddings blocked pending rights/R1–R3/R8; technical benchmark does not resolve legal uncertainty.
9. **Model/input privacy:** benchmark models/inputs/embeddings stayed private and were deleted from device after run; report contains no images/weights/personal network details; keep same discipline for future APK/CI.

---

## P. GO / CONDITIONAL GO / NO-GO

**Decision: CONDITIONAL GO** for POCO/SM8650-class ARM64 offline runtime feasibility and next authorized implementation/validation work.

**Rationale:** on the physical POCO F7 Pro, real GHOST 1-block inference completed reliably at ~0.42 s/face warmed with ~0.8 GiB peak observation and real SCRFD 10G bnkps detection matched host face counts at 320/480/640/960 resolutions (~0.30 s at 640), all with ONNX Runtime Android 1.28.0 CPU under airplane mode/no network and no crash/NaN/OOM across ~197 runs. This is meaningful physical ARM64 evidence that the local runtime is viable on this high-end device.

**Conditions:** (1) owner enables/approves MIUI USB/ADB install so an installed private APK test covers AssetManager extraction/app-private storage/app-context PSS/Compose baseline; (2) full local pipeline must be implemented and measured end-to-end on the installed app, including 1/2/5/10 faces and thermal/battery on unplugged device; (3) do not declare support for 6 GB/4 GB/other devices or final minimum requirements from this one device; (4) legal/licence/portrait decisions R1–R3/R8 from Phase 5.2.3 remain blockers for public/commercial distribution and final effect assets; SCRFD stays conditional private-only; (5) maintain single GHOST session/selective output0/sequential faces/memory discipline and keep weights/private data outside Git/CI/public artifacts; (6) final app no-network claim requires R7 HTTP/INTERNET removal and verification in the installed app. **Not NO-GO**, because runtime feasibility on the physical high-end device is demonstrated within harness scope; **not unconditional GO**, because install/full-pipeline/other-device/battery/legal gaps remain.

---

## Q. Recommended next phase

**Stop here; no implementation/next phase without explicit owner authorization.**

Recommended next step sequence:

1. **Owner action (small, before next benchmark):** unlock device, allow MIUI USB/ADB installation (or approve install prompt) for an isolated private benchmark APK; re-run installed-APK benchmark to validate no-INTERNET manifest, APK asset extraction/SHA timing/free space, app-private storage, installed-app PSS/RSS baseline with Compose, and repeat GHOST/SCRFD/multi-face measurements. Do not bypass device security settings.
2. **Next authorized implementation/validation phase (not started):** implement the local pure-Kotlin pipeline/architecture per Phase 5.2.3/5.2.4 reports (approved detector + private GHOST model + precomputed embeddings if R1/R3 unblocked), behind existing domain interfaces, isolated from production UI; then run full installed-APK tests on the POCO with airplane mode, 1/2/5/10 faces, full pipeline latency, thermal soak unplugged, battery, cancellation/OOM/recovery, storage, and private APK packaging; keep CI weight-free and no private weights/images in Git.
3. **Owner decisions from Phase 5.2.3 remain required:** detector/licence (R1), blend/thresholds acceptance (R2), 27 portrait rights / final effect strategy (R3/R8), device minimum/benchmarks (R6), HTTP removal timing (R7); do not implement production UI/HTTP removal/13 effects/final 27 embeddings or start Phase 5.3 until explicitly authorized. Stop after this report.

---

## Private evidence files (outside Git)

```text
~/models/kirkify/experiments/phase5.2.4/
  logs/device_initial.txt            # device/CPU/RAM/storage/GPU/thermal/battery initial audit
  logs/device_samples.json           # 33 battery/thermal/cpufreq samples during benchmark
  logs/device_samples_summary.txt
  logs/bench_result.json             # full GHOST/SCRFD/memory statistics and logs
  logs/bench_result_summary.txt
  logs/scrfd_expected_host.json      # host reference counts
  logs/scrfd_expected_counts_host.txt
  logs/benchmark_tensor_manifest.json
  logs/apk_inspection.txt, apk_hash.txt
  logs/device_restore.txt            # restored network/airplane state + removed device staging
  scripts/run_benchmark.py           # APK install attempt/orchestration
  scripts/run_benchmark_app_process.py # app_process offline orchestration/sampling
  harness/                           # isolated private Gradle/Java benchmark sources + APK build
  kirkify-bench-524-debug.apk       # private local benchmark APK, not in repo/CI
```

No private model, image, embedding, APK or personal data is committed to the Android repository; only this report and README link/status are versioned.
