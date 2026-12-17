# Phase 5.12 — Next-Generation Face Swapping Research & High-Fidelity Identity Reconstruction

**Date:** 2026-12-17  
**Branch:** `phase5.12-next-gen-research` (created from `phase5.11-reference-dataset` at `9c397ef`; `main` untouched at `17c0826`)  
**Repository:** `kirkify-android` (only this report is committed; no private models/photos/embeddings/scripts/logs/APKs in Git)  
**Private workspace:** `~/models/kirkify/experiments/phase5.12/`  
**Read-only web repo:** `/home/vaca/proyectos/kirkify.me-main` at `b0eba76` (untouched)

## 0. Decision and executive answer

**Decision: NO-GO for integrating any next-generation alternative into Kirkify now; CONDITIONAL GO for further offline research of diffusion identity architectures only on adequate GPU hardware (16GB+ VRAM) and with a human evaluation panel.** The phase **PASSES its research/deliverable criteria** with honest PoC results, but **no tested or studied model can replace GHOST-1 under the required constraints** (fully offline native Android, POCO F7 Pro 12GB, no server, no quality regression).

- **No tested alternative clearly beats GHOST-1.** On identical Phase 5.11 improved references and 9 held-out targets (13 characters × 9 = 117 outputs/model), GHOST-1 scored **0.8976 ArcFace centroid cosine / 0.7707 identity margin**; the 2025–2026 ONNX alternatives scored **0.4508–0.5460 / 0.3524–0.4408** (HyperSwap 1a/1b/1c, BlendSwap) and were visually far worse. GHOST-2 (0.8956/0.7385 in prior Phase 5.10 test) is a small/noise-level gain, not substantial.
- **Diffusion PoC (REFace, WACV 2025, 512px, 859.54M params) produced a sharper, more photorealistic face texture than GHOST-1 on one CPU test (Rubius / Williams smile) but did NOT improve identity**: ArcFace centroid cosine **0.5056 vs GHOST-1 0.9199**, margin **0.3800 vs 0.7693**, and visually the result looked less like Rubius; it took **303s** for 20 steps on CPU (512×512; ~13.1s/step; ~13–14.5 GiB RSS observed). This is evidence of diffusion naturalness, not demonstrated recognizability gain on our cast, and it is nowhere near Android-feasible.
- **Face restoration is cosmetic, not identity reconstruction**: GFPGAN 1.4 on GHOST-1 outputs raised Laplacian sharpness **126.7 → 627.0 (+395%)**, while identity centroid fell **0.8991 → 0.8635** and margin fell **0.7718 → 0.7481**; visual outputs looked smoothed/plastic. Rejected.
- **Hardware reality:** this environment is the Linux Mint laptop (AMD Ryzen 5 PRO 5675U 6C/12T, 30 GiB RAM, **no NVIDIA/CUDA device**; ONNX Runtime only CPU/Azure). The RTX 4060 Ti 8GB tower was **not reachable** (no host/credentials/desktop given; no GPU visible). All new experiments ran CPU-only. Android POCO F7 Pro (Snapdragon 8 Gen 3, 12GB shared RAM) cannot host the 0.86B–14B diffusion models tested/studied without a new runtime, quantization/distillation research and multi-GB memory/latency budgets; none was validated on-device.
- **Recommendation:** keep **GHOST-1 + Phase 5.10/5.11 mean_raw** as the only implementable on-device architecture; do not merge/integrate any new model; do not start Phase 5.13. If a future phase gets access to a 16GB+ GPU and rights-cleared diverse photos (currently only **38 selected photos / 13 characters, mean 2.92, max 7**), the most promising research direction is **DreamID/DreamID-V-class explicit-ID-supervised diffusion** (not a drop-in; huge/distillation problem), or a properly evaluated **REFace/DreamID still-image path** with full 50-step inference and human panel. PuLID/InstantID/PhotoMaker/InfiniteYou are identity-conditioned portrait generators, **not** target-preserving face swaps, and do not solve the Kirkify task without inpaint/pose/attribute control.

---

## 1. Hardware tested and feasibility boundaries

### 1.1 Actually available hardware

| Resource | Measured in this session | Consequence |
|---|---|---|
| Host | Linux Mint 22.3, `Granja`, AMD Ryzen 5 PRO 5675U, 6 cores / 12 threads | CPU only, ~30 GiB RAM |
| NVIDIA / CUDA | `nvidia-smi` absent, no `/dev/nvidia*`, `torch.cuda.is_available() == False`, ONNX Runtime providers `CPUExecutionProvider`, `AzureExecutionProvider` | **No local GPU experiments**; cannot measure GPU VRAM/latency |
| RTX 4060 Ti 8GB tower | Not accessible; no host/SSH/remote endpoint supplied/configured in this environment | All tower-specific feasibility below is analysis of official requirements, **not measured** |
| Free disk | ~329 GB at start; Phase 5.12 private workspace 12 GB after REFace/dependencies/models | Fine for downloaded models; not for all large base models |
| Test device POCO F7 Pro | Not attached in this phase; prior Phase 5.10 emulator evidence only | No new Android/APK tests; no production APK built |

**Exact blocker:** no NVIDIA driver/CUDA device is visible to this session (`nvidia-smi` command not found; `torch 2.16/2.15+cpu` and `onnxruntime 1.32 CPU`), and the RTX 4060 Ti tower is not reachable from the provided environment. Therefore GPU latencies/VRAM for diffusion are literature/official-requirement estimates, not our measurements.

### 1.2 Platform constraints (Kirkify)

- Stable Android integration: Kotlin/Compose app, `minSdk 26`, `targetSdk 37`, `arm64-v8a`, ONNX Runtime Android `1.28.0`; current private bundle includes **GHOST-1 `ghost_1_256.onnx` 514,902,950 B** plus SCRFD 16.9 MB and 38 embeddings; stable Phase 5.5 beta bundle 508 MB; Phase 5.10 experimental APK 409,859,631 B (sha `c8810cc9…`); earlier emulator E2E ~1.2–3.45 s/effect, PSS ≈1.01 GB (x86_64, not physical POCO).
- POCO F7 Pro: Snapdragon 8 Gen 3, ~12 GB shared system RAM. A 0.86B diffusion model in fp32 is ~3.4 GB weights + encoders/activations; 1.3B–14B DiTs are 2.6–28 GB plus T5/Qwen text encoders; **no on-device runtime/NPU graphs exist** for any alternative. NNAPI/QNN/Vulkan/MNN would require a new converter/runtime, quantization/distillation and thermal benchmarking; not a drop-in ONNX Runtime CPU asset.
- Requirement remains: fully offline native Android, all models packaged, no server/recurring payments. **Any model needing >~1–2 GB app budget or seconds-to-minutes per image is not currently viable on POCO.**

---

## 2. Architecture and model survey

### 2.1 Taxonomy (do not conflate these)

1. **Single-stage face swap (embedding-conditioned generator):** GHOST-1/2/3, HyperSwap 1a/1b/1c, BlendSwap, AlphaFace, SimSwap, HifiFace, UniFace, FaceDancer, DreamID (diffusion swap). Inputs: target image/crop + source identity embedding or frame; output: swapped face crop; preserves target pose/expression/lighting by construction (quality varies).
2. **Diffusion inpainting/swapping with explicit identity guidance:** REFace (SD1.4 inpainting + CLIP/landmark/ID), DreamID (SD Turbo 1-step + SwapNet/FaceNet/ID adapter + Triplet ID Group), DreamID-V (Wan2.1-1.3B DiT video), CVPR 2026 ID-constrained diffusion (paper only). Direct face swapping but heavy; GPU class.
3. **Identity-conditioned portrait/text-to-image generation (not face swap):** InstantID (SDXL IdentityNet ControlNet + IP-Adapter), PuLID/PuLID-FLUX (SDXL/FLUX), PhotoMaker (SDXL), IP-Adapter FaceID (SD1.5/SDXL adapter), InfiniteYou (FLUX), FLUX.2 Klein 9B + BFS LoRA (editing/LoRA). They synthesize a new face from prompts/reference; **they do not preserve the target photo's exact pose, expression, lighting and background without an additional inpainting/ControlNet/editing pipeline**.
4. **Identity-preserving video generation / reenactment with optional swap:** Stand-In (Wan2.1/2.2 +153M adapter; experimental face swap), DreamID-V (video swap). Video DiT-scale, not Android.
5. **Face restoration / super-resolution (cosmetic, not identity):** GFPGAN, CodeFormer, Real-ESRGAN, GPEN. They sharpen/restore but cannot invent the right identity; measured to reduce ArcFace identity slightly.

### 2.2 Researched models: papers, weights, licences, I/O, hardware, feasibility

| Model / architecture | Original paper / venue | Official code & weights | Params / I/O | Licence / restrictions (verified) | Hardware / memory (official unless marked) | ONNX/Android feasibility | Role / tested here? |
|---|---|---|---|---|---|---|---|
| **GHOST 1/2/3** (ai-forever) | 2022; no formal paper found; FaceFusion vendor metadata | FaceFusion models-3.0.0/Phase5.9 private `ghost_1/2/3_256.onnx` | 256×256 crop, 512-d ArcFace input | **Apache-2.0** (FaceFusion docs/repo) | CPU 0.24–0.57 s/image (ours); 492 MB/739 MB/856 MB models | **Yes — already integrated** | Baseline; GHOST-1 remains best tested; GHOST-2 slight noise-level gain |
| **HyperSwap 1a/1b/1c** (FaceFusion Labs) | 2025 release; no peer paper found | HF `facefusion/models-3.3.0` `hyperswap_1[a-c]_256.onnx` | 256; source 512-d + target crop; ONNX FP16 | **ResearchRAIL** | CPU 0.45–0.46 s/image (ours); 403 MB | Technically ONNX CPU (no app integration); quality poor | Tested in Phase 5.12 (all 13×9): centroid 0.45–0.546 vs GHOST 0.898; **rejected** |
| **BlendSwap 256** (mapooon; BlendFace) | BlendFace ICCV 2023, arXiv 2307.10854 | FaceFusion `models-3.0.0` `blendswap_256.onnx` | 256 target + 112×112 source frame; ONNX | **Non-Commercial** (FaceFusion docs); vendor mapooon | CPU 0.90 s/image (ours); **1.66 GB** | ONNX CPU; 1.66 GB already large for Android and worse quality | Tested Phase 5.12: centroid 0.537, margin 0.422 vs GHOST 0.898/0.771; **rejected** |
| **AlphaFace 256** (2026) | FaceFusion 3.9.0 release (Sep 2026); no verified peer paper | HF `facefusion/models-3.9.0` `alphaface_256.onnx` | 256; ONNX; source embedding input | **Non-Commercial** | CPU ~5.7 s/image in Phase 5.10 on old refs; 556 MB | ONNX CPU; slow, poor identity | Tested Phase 5.10 (65 runs, old refs): centroid 0.598/margin 0.464 vs GHOST-1 0.891/0.731; **rejected** (not rerun in 5.12) |
| **GFPGAN / CodeFormer / GPEN** | GFPGAN CVPR 2021; CodeFormer NeurIPS 2022; GPEN CVPR 2021 | FaceFusion `models-3.0.0` ONNX; GitHub TencentARC/GFPGAN, sczhou/CodeFormer | 512 crop restoration; GFPGAN 325 MB; CodeFormer 377 MB | **GFPGAN Apache-2.0**; **CodeFormer S-Lab 1.0 (non-commercial)**; GPEN Non-Commercial | CPU GFPGAN 3.4–7.1 s/face under load (ours); real-time on GPU | ONNX CPU possible; adds no identity | GFPGAN tested Phase 5.12 (13 chars): sharpness +395%, identity **down**; **rejected as identity solution** |
| **SimSwap / HifiFace / UniFace** | SimSwap ECCV 2020 (arXiv 2106.06340); HifiFace CVPR 2021 (arXiv 2106.09965); UniFace 2022 | FaceFusion ONNX models in prior Phase 5.10 private dir | 256/512; embedding-conditioned | **SimSwap Non-Commercial; HifiFace Unknown; UniFace None/unspecified** | Phase 5.10 CPU: 1.15 s/3.49 s/0.53 s approx; 203–512 MB | ONNX CPU possible; legacy | Prior Phase 5.10: centroid 0.640/0.577/0.349 vs GHOST 0.891; **rejected** |
| **FaceDancer** | arXiv 2210.10473 (2022/2023) | GitHub felixrosberg/FaceDancer; HF weights 85–104 MB per config | 256; single-stage TF/Keras; ArcFace Res50 source | **CC BY-NC-SA 4.0** (repo/HF, gated HF terms) | TF GPU/CPU; small 85–104 MB; older architecture | Not ONNX native; could convert but older/smaller and non-commercial | Older baseline; not run in 5.12 (less promising than 2025/26 diffusion/ONNX; non-commercial share-alike) |
| **REFace** | **WACV 2025 Oral**, arXiv 2409.07269 | GitHub Sanoojan/REFace (MIT code); HF `Sanoojan/REFace` `last.ckpt` 6,072,895,726 B + aux ArcFace/DLIB/face-parser/BFM | **859.54M** params; SD1.4-based latent inpainting; **512×512**; 50 DDIM steps default; source reference 224 CLIP+mask, target crop 1024→512 | Code MIT; **weights CC BY-NC-4.0**; trained with CelebAMask-HQ (non-commercial); derivative of SD1.4 OpenRAIL-M restrictions | GPU not measured by us; 859M model + CLIP/ArcFace/VAE; CPU measured **303 s / 20 steps** (~13.1 s/step), ~13–14.5 GiB RSS; 50-step estimate ~11 min per image uncontended (official default 50) | Not ONNX/Android; multi-step diffusion, far too slow/memory-heavy for POCO | **PoC 2:** one 20-step CPU swap (Rubius/Williams smile): sharp natural texture but **identity 0.506 vs GHOST 0.920**, visual less recognizable; no demonstrated gain |
| **DreamID (image)** | **SIGGRAPH Asia 2025**, arXiv 2504.14509, ByteDance | GitHub `superhero-7/DreamID` (project page only; **no code/requirements/weights/licence file found**); project page `superhero-7.github.io/DreamID` | Diffusion 1-step (SD Turbo init), **512×512**, paper claims 0.6s on GPU; SwapNet/FaceNet/ID Adapter, Triplet ID Group explicit supervision | **No public licence/code/weights found** (cannot verify licence/use) | Paper GPU-fast; no local weights available | Cannot run/convert; paper states SOTA identity but no open artifact | Not PoC-able (blocker exact: no public weights/code/licence; only project page). Highest literature potential for image swap |
| **DreamID-V** | **ECCV 2026 Oral**, arXiv 2601.01425, ByteDance/Tsinghua | GitHub `bytedance/DreamID-V` (Apache-2.0); HF `XuGuo699/DreamID-V` Apache-2.0: `dreamidv_faster.pth` 5,694,206,344 B, `dreamidv.pth` 6,855,782,629 B, plus DWPose ONNX; needs Wan2.1-1.3B VAE/T5 | Wan2.1-1.3B **DiT video face swapper**; 480P/720P (recommended 832×480 or 1280×720); 16/20 sampling steps; source cropped 512 face + target video/pose | **Apache-2.0** (GitHub/HF); base Wan2.1 also Apache-2.0 (check T5/VAE/dataset terms independently) | Official ComfyUI note supports **16GB VRAM GPUs**; faster version “lower VRAM” but no 8GB guarantee; needs CUDA/GPU; multi-GB checkpoints + T5 (large); **not run** (no GPU, tower 8GB insufficient/unreachable) | No ONNX/Android runtime; multi-GB video DiT; impossible on POCO without major distillation/quantization research | Not PoC-able on current hardware; **greatest documented potential** among publicly available high-fidelity face-swap models, but video-only and GPU-class |
| **DreamID-Omni** | ICML 2026 (announced in DreamID-V README) | Not independently verified/released in our environment | Omni variant of DreamID | Unknown | Unknown | Unknown | Not evaluated; monitor only |
| **ID-constrained diffusion face swap (He et al.)** | **CVPR 2026**, arXiv 2503.22179 | Paper only; no public code/weights found in CVPR/GitHub search | Diffusion; 512×512 eval; identity-constrained attribute tuning + ID/adversarial post-training; report SOTA ID/attribute | Not available for verification | Paper-only GPU training/inference | Not runnable/no weights | Research reference confirming identity/attribute conflict; not reproducible now |
| **InstantID** | CVPR 2024, arXiv 2401.07519, InstantX | GitHub InstantID/InstantID Apache-2.0; HF `InstantX/InstantID` Apache-2.0 (`ControlNetModel` 2.50 GB + `ip-adapter.bin` 1.69 GB); requires SDXL base + InsightFace antelopev2 | SDXL + IdentityNet ControlNet + IP-Adapter; single reference; **1024×1024 generation**, keypoint/pose ControlNet; not direct swap | Code/weights Apache-2.0; **antelopev2 InsightFace model has separate non-commercial/research terms**; SDXL OpenRAIL++-M terms | Community reports ~10–12 GB class at 1024; official says enable CPU offloading to save VRAM; 8GB tower unverified/borderline; no GPU here | no ONNX/NPU Android; multi-GB SDXL; no direct swap/background preservation | Not run (no GPU/size); not a drop-in swap |
| **PuLID / PuLID-FLUX** | **NeurIPS 2024**, arXiv 2404.16022, ByteDance | GitHub ToTheBeginning/PuLID Apache-2.0; HF `guozinan/PuLID` Apache-2.0 (`pulid_v1.1` 0.98 GB SDXL; `pulid_flux_v0.9.1` 1.14 GB) | SDXL or FLUX.1-dev ID adapter; single reference; 1024 generation; contrastive alignment reduces style leakage | Code/weights Apache-2.0; **FLUX.1-dev base is gated/non-commercial BFL terms**; InsightFace antelopev2/EVA-CLIP dependencies | Official README: PuLID-FLUX runs on 16 GB card; local demo supports 12 GB; SDXL variant 9 GB class estimated (not measured here); no GPU | no Android; FLUX 12B multi-GB; not direct swap; prompt/pose generation only | Not run; identity generation not target swap |
| **PhotoMaker V2** | CVPR 2024, arXiv 2312.04461, TencentARC | GitHub TencentARC/PhotoMaker; HF `TencentARC/PhotoMaker` Apache-2.0; `photomaker-v2.bin` 1.80 GB; SDXL base | SDXL multi-image identity adapter; 1024 generation; text prompts/stack of reference photos | Apache-2.0 with third-party exceptions; SDXL/InsightFace terms; check third-party exceptions | SDXL-class ~10–16 GB unoptimized; 8GB tight; not measured | no Android/ONNX; not direct swap | Not run; stale-vs-2026 quality and not swap |
| **IP-Adapter FaceID / Plus v2** | arXiv 2308.06721 (2023) | GitHub TencentARC/IP-Adapter Apache-2.0; HF `h94/IP-Adapter-FaceID` (no explicit licence metadata; FaceID-Plus v2 SDXL 1.49 GB) | Adapter for SD1.5/SDXL; InsightFace embedding + CLIP; 512/1024 generation | Code Apache-2.0; **InsightFace model terms apply; adapter repo licence not clearly tagged** | SD1.5 adapter fits small GPUs (~5–7GB); SDXL version 8–10GB; CPU slow; no GPU here | possible ONNX export of adapter but still needs a diffusion base; not direct swap | Not run; useful only as component, not immediate solution |
| **InfiniteYou** | ICCV 2025 Highlight, arXiv 2503.16418, ByteDance | GitHub bytedance/InfiniteYou Apache-2.0; HF `ByteDance/InfiniteYou` **CC BY-NC-4.0**; InfuseNet bf16 5.9 GB/fp8 2.95 GB; base FLUX.1-dev | FLUX.1-dev + InfuseNet identity control; 1024; single reference | **Weights CC BY-NC-4.0**, base FLUX.1-dev non-commercial; code Apache-2.0 | Official README peak VRAM: **bf16 ~43 GB; CPU offload ~30 GB; 8-bit ~24 GB; both ~16 GB** | no Android/8GB; not direct swap | Not run; fails 8GB and Android; not swap |
| **Stand-In** | **CVPR 2026**, arXiv 2508.07901, WeChatCV | GitHub WeChatCV/Stand-In Apache-2.0; HF `BowenXue/Stand-In` Apache-2.0; adapter ckpt ~629 MB; requires Wan2.1/2.2 **14B T2V** base + FlashAttention + antelopev2 | 153M (1% extra) adapter on Wan2.1-14B/2.2; video; experimental `infer_face_swap.py`; source high-res face | Apache-2.0 (code/weights); base Wan2.1 model terms; antelopev2 terms; FLASH attention dependency | 14B base requires 24GB+ class VRAM (Wan2.1 14B official full single-GPU ~69GB, quantized 18–24GB community); 8GB impossible; no GPU here | no Android; 14B+video; impossible | Not run; video research only, not 8GB/Android |
| **FLUX.2 Klein 9B + BFS FaceSwap LoRA** | Community 2026 workflow; BFL FLUX.2 Klein base (Nov 2025) | HF base `black-forest-labs/FLUX.2-klein-9b` is **gated/restricted, licence “other”**; 18.16 GB BF16 transformer + Qwen3 text encoder; BFS LoRA `Alissonerdx/BFS-Best-Face-Swap` MIT (rank 32–128, 1.2–1.5 GB) | 9B image-edit/MMDiT; LoRA face swap; ~1MP; requires base+text encoder | Base gated BFL licence; LoRA MIT; no redistribution without accepting BFL terms; not downloaded (no gate bypass) | Community GGUF claims ~6–8GB VRAM; BF16 far bigger; not measured; CPU impractical | no Android; multi-GB; requires ComfyUI/LoRA, not native | Not run (gated/licence/no GPU/size); research monitor only |

### 2.3 Key literature findings

- **Explicit identity supervision matters most.** DreamID reports state-of-the-art identity similarity via **Triplet ID Group** supervision and SD Turbo 1-step at 512 (0.6 s GPU claimed), but its code/weights are not public. DreamID-V open-weights and CVPR 2026 ID-constrained work confirm that decoupling identity vs target-attribute conditioning and adding ID/adversarial refinement is the current frontier; all available implementations are GPU/multi-step diffusion or video DiTs.
- **Identity-conditioned generators are not face swaps.** PuLID/InstantID/PhotoMaker/InfiniteYou/FLUX LoRA generate a new face from prompts and reference; preserving target pose/expression/lighting/background for Kirkify would require adding inpainting/ControlNet/adapter pipelines, increasing memory and failure modes. They do not meet the offline Android target.
- **Compact ONNX 2025–2026 “swappers” did not beat GHOST-1.** HyperSwap (ResearchRAIL), BlendSwap (Non-Commercial), AlphaFace (Non-Commercial) are small ONNX alternatives but identity metrics and visuals are far below GHOST-1 on our cast; sharper output (BlendSwap/GFPGAN) was not identity.
- **Licences are a hard blocker for production:** GHOST-1 is Apache-2.0 (only clear commercial-friendly tested option); REFace weights CC BY-NC + CelebAMask-HQ restriction; BlendSwap/AlphaFace/SimSwap/GPEN/CodeFormer non-commercial; HifiFace/UniFace unknown/none; HyperSwap ResearchRAIL; DreamID-V/Stand-In Apache-2.0 but huge; PuLID/InstantID/PhotoMaker Apache-2.0 code/weights but dependent on **non-commercial InsightFace antelopev2** and/or **FLUX.1-dev non-commercial terms**; InfiniteYou weights CC BY-NC; FLUX.2 Klein gated/BFL terms. No alternative with proved substantial gain has a clean production licence.

---

## 3. Real PoCs performed (CPU-only where possible)

All private artifacts are under `~/models/kirkify/experiments/phase5.12/`.

### 3.1 PoC 1 — 2025/26 ONNX swappers vs GHOST-1 on Phase 5.11 improved dataset

**Setup:** identical Phase 5.11 improved references (38 selected sources; `mean_raw` for GHOST-1; mean W600k ArcFace embedding for HyperSwap; best source frame for BlendSwap), identical 9 held-out targets from Phase 5.11 (`williams_smile`, `hadfield`, `jemison_a`, `jemison_b`, `glenn`, `whitson`, `williams_rot_p30`, `williams_rot_m30`, `williams_uneven`), 13 characters × 9 targets = **117 outputs per model**, original ArcFace/SCRFD evaluator (output face re-detected with SCRFD and aligned; fallback resize), canonical FaceFusion preprocessing, CPU only.

| Model (Phase 5.12 ONNX sweep) | Centroid cosine | Identity margin | Source mean cos | Target retention cos | Sharpness (Lap) | Latency median CPU |
|---|---:|---:|---:|---:|---:|---:|
| **GHOST-1 256 baseline** | **0.8976** | **0.7707** | **0.8329** | 0.0253 | 146.4 | **259 ms** |
| HyperSwap 1a 256 | 0.4508 | 0.3524 | 0.4168 | 0.1446 | 300.2 | 454 ms |
| HyperSwap 1b 256 | 0.5224 | 0.4200 | 0.4826 | 0.1072 | 275.9 | 452 ms |
| HyperSwap 1c 256 | 0.5460 | 0.4408 | 0.5047 | 0.0963 | 302.3 | 461 ms |
| BlendSwap 256 | 0.5371 | 0.4220 | 0.5002 | 0.1608 | 404.3 | 896 ms |

**Prior Phase 5.10 context (identical old 5-target protocol, 65 rows/model):** GHOST-1 0.8913/0.7307; GHOST-2 0.8956/0.7385 (small/noise-level gain only); GHOST-3 0.8784/0.7163; AlphaFace 0.5977/0.4637; HifiFace 0.5769/0.4274; HyperSwap 1a 0.3936/0.2757; SimSwap unofficial 512 0.6396/0.4995; UniFace 0.3493/0.2002.

**Visual review:** sheets `outputs/models_512_williams_smile.jpg`, `models_512_glenn.jpg` (GHOST-1 vs HyperSwap 1c vs BlendSwap for all 13 rows) and earlier 1a/1b comparisons. GHOST-1 visibly preserves the intended character best; HyperSwap/BlendSwap outputs collapse toward a pale/generic/elongated target-like face, lose identity, and BlendSwap's extra sharpness is cosmetic. **Rejected: no alternative substantially beats GHOST-1; all are worse.**

### 3.2 PoC 2 — REFace diffusion face swap (WACV 2025), CPU

**Setup:** cloned `sanoojan/REFace`, downloaded official 6.07 GB `last.ckpt` + ArcFace/DLIB/face-parser weights from `Sanoojan/REFace`; patched only local private inference for CPU/no-CUDA compatibility (`weights_only=False`, CPU face parser/DDIM buffers, no safety-checker download); exact repo preprocessing (dlib 1024 crop/resize 512, FFHQ face-parsing preserve masks, CLIP reference tensor, DDIM, scale 3.5). Model loaded cleanly (0 missing keys; 2 instance buffers unexpected), **859.54M params**. Target: `williams_smile`; identity: Rubius selected Sitges 2018 reference. Same source/target as GHOST-1 baseline.

| Metric (Rubius / Williams smile) | GHOST-1 256 | REFace 512, 20 DDIM steps CPU |
|---|---:|---:|
| ArcFace cosine to improved Rubius centroid | **0.9199** | 0.5056 |
| Identity margin (vs best other character) | **0.7693** | 0.3800 |
| Sharpness (Laplacian of 224 face crop) | 123.8 | 360.4 |
| Crop / integration | 256 face crop; needs app composite | 512 face crop; no full-photo inpainting composite in our PoC |
| Latency | 0.26 s model CPU (end-to-end desktop benchmark) | **303.3 s total** (model load 31.2 s; preprocess 3.7 s included within conditioning/encode ~11 s; **sampling 262.4 s**, 20 steps ≈13.1 s/step; decode remaining) |
| Memory observed | <~1 GB app class | **~13–14.5 GiB RSS** (observed via `ps`; not a `/usr/bin/time` peak) |

- **Visual result** (`outputs/reface_test/compare_rubius_williams.jpg`): REFace produces more natural skin/teeth/lighting detail and no obvious diffusion blur, **but the face looks less like Rubius than GHOST-1**: target long hair/smile dominate, face is elongated with a goatee-like chin artifact, identity not clearly transferred at 20 steps. It is not a visual identity win.
- **50-step official default:** attempted on the same pair; after 4/50 steps at 2m37s (~39 s/step under CPU contention with other jobs; uncontended 20-step was ~13 s/step) the run was terminated because a full 13-character evaluation would require many hours to tens of hours (±11 min/image uncontended at 50 steps). No 50-step result is claimed. Full-image compositing/blending was not implemented in this PoC; the crop-level comparison was used for identity.
- **Verdict:** REFace is a real, reproducible diffusion baseline but **does not demonstrate better identity on our cast** at tested settings, is far slower and heavier, non-commercial weights, and not Android-viable. Rejected as replacement; retained as research reference.

### 3.3 PoC 3a — Restoration/enhancement identity ablation (GFPGAN 1.4)

**Setup:** GHOST-1 13-character outputs on held-out `williams_smile` (same improved references) passed through FaceFusion GFPGAN 1.4 ONNX (512×512, Apache-2.0) resized face crop; no target blending. 13 rows.

| Metric (mean over 13 characters) | GHOST-1 base | + GFPGAN 1.4 | Change |
|---|---:|---:|---:|
| Identity centroid cosine | 0.8991 | 0.8635 | **−0.0356** |
| Identity margin | 0.7718 | 0.7481 | **−0.0237** |
| Sharpness | 126.7 | 627.0 | **+395%** |

Per-character: every character's identity cosine dropped or stayed similar; none improved meaningfully; GFPGAN took 3.4–7.1 s/face under CPU load (not mobile-friendly for its lack of identity gain), and visual sheet `outputs/poc_restoration_gfpgan_williams.jpg` shows smoother/plastic enhancement, not better likeness. **Confirms sharpness/super-resolution is not identity reconstruction; rejected.**

### 3.4 PoC 3b — Personalization/data-sufficiency analysis

- Improved selected dataset: **38 photos / 13 characters = 2.92 average**; **1 photo: 3 characters** (vegeta777, rubius, listo); **2 photos: 3** (vinicius, rosalia, elonmusk); **3 photos: 3** (speed, willyrex, yamal); **4 photos: 2** (beast, tamames); **5 photos: 1** (kirk); **7 photos: 1** (netanyahu). 12/13 have <8 good photos; none has ≥10.
- Leave-one-out (LOO) source identity centroid test: for every held-out selected photo in multi-source characters (35 photos), the leave-one-out centroid of its own character was closer than the best other character centroid (**35/35, 100%**) and ranked #1 among 13 centroids. LOO mean cosine per character ranged 0.6263 (rosalia, 2 photos) to 0.874 (kirk, 5); however, LOO is not a generator generalization test and 1-photo characters cannot be tested.
- **Training implication:** 38 photos total and 1–7 per identity are far below typical LoRA/DreamBooth identity-collection practice (typically ~10–30+ diverse, rights-cleared photos per identity for LoRA; hundreds–thousands for full generator/DreamID-scale training). Any per-character LoRA now would overfit backgrounds/expressions and cannot be validated; rights/consent are unresolved.
- **Hardware implication:** SD1.5-style LoRA training could fit ~6–8GB VRAM in theory (rank small, batch 1, gradient checkpointing) but is **not possible on this CPU-only session**; full REFace UNet fine-tuning (0.86B) is beyond 8GB comfortably/requires multi-GB optimizer states and hours; SDXL/FLUX/DreamID/Stand-In training requires ≥16–24GB+ (or more) and is not possible on an RTX 4060 Ti 8GB. On POCO Android, training is not applicable; even inference of a LoRA-based SDXL/FLUX pipeline is multi-GB/impractical offline.
- **Verdict:** do **not** train custom models for 13 characters now. First collect 10–30+ rights-cleared, diverse, high-res photos per character and secure GPU access; a lightweight per-identity adapter could be explored later only for identity-conditioned generation, not as a direct pose/expression-preserving swap without additional control/inpainting.

---

## 4. Identity evaluation, human review and limitations

- **Metrics used:** original ArcFace iResNet100 raw 512-d embeddings (no individual L2 normalization), cosine to Phase 5.11 improved reference centroid/sources, identity margin vs all other character centroids, target-identity retention (screening only), Laplacian output sharpness, latency, plus visual sheets. Reference centroid is the private Phase 5.11 improved selected dataset; it is a consensus label, not ground-truth human recognition.
- **Visual comparisons all 13:** ONNX sheets `outputs/models_512_williams_smile.jpg` and `models_512_glenn.jpg` (13 rows × GHOST-1/HyperSwap1c/BlendSwap); restoration sheet `outputs/poc_restoration_gfpgan_williams.jpg` (13 rows); REFace sample `outputs/reface_test/compare_rubius_williams.jpg`; condition sheets for all 13 from Phase 5.11 remain available. All private, not committed.
- **Human blind evaluation:** **not possible in this session (no human evaluators available); marked PENDING.** Single-reviewer (AI) visual inspection only; not blinded and not a substitute for a human panel. No human recognition scores are invented.
- **Honest visual conclusion:** GHOST-1 remains the most recognizable of tested models; HyperSwap/BlendSwap collapse identity; GFPGAN sharpens without identity; REFace 20-step is sharper/natural but not more recognizable and has structural/proportion artifacts; no tested model demonstrates a substantial recognizability improvement across characters/targets.
- **Limitations:** no GPU measurements (no NVIDIA/CUDA, tower unreachable); no physical POCO test; REFace 50-step and full compositing not completed; only one REFace character/target sample at 20 steps; AlphaFace/HifiFace/SimSwap/UniFace numbers are from preserved Phase 5.10 protocol (different target subset/old references) and not re-benchmarked in 5.12; PuLID/InstantID/PhotoMaker/InfiniteYou/DreamID-V/Stand-In/FLUX.2 Klein were not run due GPU/license/size blockers; DreamID image/CVPR 2026 have no public code/weights; no hands-on Android implementation was attempted because models do not fit; human panel pending.

---

## 5. Hardware feasibility and expected costs (measured vs official/estimated)

| Model / path | Disk/model size | RAM/VRAM | Time per photo (measured unless marked) | POCO F7 Pro 12 GB offline feasibility | RTX 4060 Ti 8GB tower feasibility |
|---|---|---|---|---|---|
| **GHOST-1 (current)** | 491 MiB model + ~17 MB SCRFD + 26 KB embeddings; stable bundle 508 MB | Emulator PSS ~1.01 GB; physical POCO not re-tested | 259 ms CPU model/run desktop; prior emulator E2E ~1.2–3.45 s/effect | **Yes — current production/stable path** | Yes trivially |
| GHOST-2 | 705 MiB (738,727,769 B) | ~1.2–1.5 GB PSS class | ~404 ms CPU median in Phase 5.10; slight identity gain only | Technically ONNX; ~+213 MB, moderate latency increase, not worth it | Yes; not substantial |
| HyperSwap 1b/1c / BlendSwap / AlphaFace | 385 MiB / 1.55 GiB / 530 MiB | ~1–2 GB | 0.45–0.90 s CPU (AlphaFace ~5.7 s in old test) | Technically ONNX CPU but **far worse identity**; not recommended | Yes; rejected quality |
| **REFace** | 6.07 GB checkpoint + 166 MB ArcFace + 51 MB parser + 96 MB DLIB; venv 2.2 GB private | CPU observed **~13–14.5 GiB RSS**; GPU estimate not verified (SD1.4 0.86B; fp16 offload maybe 6–8 GB class; tower unverified) | **303 s / 20 steps CPU (one image)**; ~13.1 s/step; 50 steps ≈11 min/img uncontended estimate | **No:** ~3–6 GB class weights + sequential diffusion + no ONNX/NPU runtime; multi-minute CPU/likely tens of seconds+ GPU-class on phone; memory/thermal fail | Maybe fits ff16 at 512 with offload, **unverified**; old PyTorch stack, 50 steps slower; not enough for 13-char 9-target study on CPU; would need GPU test |
| **DreamID-V** | 5.69–6.86 GB adapter ckpt + Wan2.1-1.3B VAE/T5 (large, multi-GB) | Official ComfyUI 16GB VRAM version; T5-XXL large; not 8GB | Not run (no GPU; GPU-only official); 16–20 steps video | **No** (multi-GB video DiT, no ONNX/NPU) | **No / not comfortably:** official targets 16GB VRAM; 8GB insufficient/unverified; no GPU here |
| DreamID (image), CVPR26 ID-constrained | Unknown/no public weights | Unknown/GPU | Not runnable | No weights | No weights; best future research target if released |
| InstantID / PuLID SDXL / PhotoMaker | SDXL base ~7 GB + adapter 1–2.5 GB; PuLID-FLUX + FLUX base 24+ GB | 8–16 GB+ class (community/official notes); PuLID FLUX 12–16 GB optimized; InstantID ~12GB class | Not run; generation-only not target swap | No (multi-GB + no native runtime) | InstantID/PuLID SDXL 8GB borderline/unverified; FLUX variants no |
| InfiniteYou | InfuseNet 2.95–5.9 GB + FLUX.1-dev >20 GB | Official: 43 GB bf16, 30 GB offload, 24 GB 8-bit, **16 GB offload+8-bit** | Not run | No | No (8GB < official 16GB minimum) |
| Stand-In | 629 MB adapter + Wan2.1 14B (~26+ GB bf16) | 24GB+ class (quantized Wan 14B ~18–24GB), FlashAttention | Not run; video | No | No (8GB impossible) |
| FLUX.2 Klein 9B + BFS LoRA | Base 18.16 GB BF16 + Qwen3-8B encoder + 1.2–1.5 GB LoRA; gated | Community GGUF 6–8 GB VRAM claims (unverified), BF16 far larger; 8GB tower not native | Not run (gated/no GPU) | No | Native BF16 no; gated GGUF/offload unverified, not Android |
| GFPGAN 1.4 | 325 MB ONNX | ~1 GB class | 3.4–7.1 s CPU/face under load (ours) | Could run likely (ONNX 325 MB) but **identity worse; pointless** | Yes; cosmetic only |
| LoRA/DreamBooth per character | Base 2–12+ GB (SD1.5/SDXL/FLUX); adapter ~50–500 MB ×13 | SD1.5 LoRA train ~6–8GB; SDXL/FLUX >8GB typically | Training minutes-hours on GPU; inference adds steps | No training; inference multi-GB/not direct swap | SD1.5 LoRA possible in theory; **no GPU here**; data far too small; not a target-preserving swap |

---

## 6. Desired final architecture vs reality

**Desired:** native Android/Kotlin, fully offline, no backend/recurring cost, all models packaged in private APK, ARM64, POCO F7 Pro, user picks any of 13, recognizable result, slower acceptable if quality greatly improves.

**Reality:** the only architecture that actually meets the offline on-device constraints is the current **compact 256px ONNX embedding-conditioned swapper (GHOST-1)**. No tested ONNX alternative beats it. Diffusion architectures capable of higher fidelity (DreamID/DreamID-V/REFace-class) are **0.86B–14B multi-step models** requiring GPU-class memory/compute, significant quantization/distillation and runtime work (ONNX/NNAPI/QNN, NPU kernels, thermal/latency optimization), and in REFace's case non-commercial weights. Dropping in a cloud/API or requiring a tower at runtime violates requirements. Distilling DreamID-class quality into a sub-1GB Android model is a separate multi-month research/engineering program, not justified by current evidence/data; do not promise it.

---

## 7. Final answers to required questions

1. **Does an alternative clearly beat GHOST-1?** **No, not on tested real PoCs.** GHOST-1 0.8976/0.7707 (117 runs); HyperSwap 1c 0.5460/0.4408, BlendSwap 0.5371/0.4220, AlphaFace 0.598/0.464 (prior), REFace 20-step sample 0.5056/0.3800 despite sharper texture, GFPGAN sharpness +395% but identity 0.899→0.863. GHOST-2 is only a small/noise-level gain. Literature models report better identity but are unrun/non-public/GPU-class.
2. **Which architecture offers greatest potential?** **Explicit-ID-supervised diffusion face swapping: DreamID (image, SIGGRAPH Asia 2025, 512 1-step, not public) and DreamID-V (ECCV 2026, public Apache-2.0 Wan2.1-1.3B DiT video, 16GB VRAM class).** REFace is the only public diffusion swap we could run, but at 20 CPU steps it failed to improve identity and is non-commercial/CPU-prohibitive. CVPR 2026 ID-constrained paper is research-only without weights.
3. **Which model can we actually run on POCO F7 Pro?** **Only GHOST-1 (current) is production-proven/feasible offline on POCO; GHOST-2/3 and HyperSwap/BlendSwap/AlphaFace ONNX are technically CPU-runnable but worse or not worth it.** No next-gen diffusion model can run natively on POCO today; no runtime/NPU/quantized build exists.
4. **What can we train with RTX 4060 Ti 8GB?** The tower is inaccessible here, so **nothing was trained**. The consensus expectation is: tiny SD1.5-style LoRA/adapters could fit 6–8GB with gradient checkpointing/offload; REFace UNet/SDXL LoRA is tight-to-infeasible at 8GB; FLUX/DreamID-V/Stand-In/InfiniteYou training is out of reach. Given current 38 photos, even SD1.5 LoRA would overfit; **no custom training is justified yet**.
5. **Does training a custom model for 13 characters make sense?** **Not now.** 2.92 average photos/character (3 single-source, max 7) is far too small; rights/consent unclear; training doesn't solve target pose/expression preservation without extra control/inpaint models; Android deployment impossible for multi-GB base models. First collect 10–30+ rights-cleared diverse photos/character and use a 16GB+ GPU, or focus on better source IDs/lightweight adapters only after human evaluation.
6. **How much space is needed?** Current GHOST-1 path: ~508 MB bundle/APK (~1 GB runtime). REFace private stack: **6.0 GB weights + ~2.2 GB venv + ~2.7 GB ONNX research models = 12 GB private workspace**; runtime RAM ~13–14.5 GiB observed. DreamID-V: 5.7–6.9 GB adapter + Wan2.1 base/VAE/T5 (multi-GB, >15–20 GB disk). InfiniteYou/FLUX/Klein: **18–40+ GB** base+adapter; Stand-In 14B: **25–60 GB**. LoRA: base 2–12+ GB + 50–500 MB/identity; Android cannot package these.
7. **How much RAM?** Laptop: 30 GiB total, REFace RSS **~13–14.5 GiB**; ONNX GHOST ~1 GB app class (emulator PSS 1.01 GB; POCO 12 GB total => app budget ~1–2 GB). Tower 8GB VRAM: GHOST/ONNX fits; InstantID/PuLID SDXL borderline; **DreamID-V needs 16GB+ class; InfiniteYou official 16 GB even with offload+8-bit, 43 GB full; Stand-In 14B >24 GB**. POCO diffusion: multi-GB weights + activations exceed practical 12 GB shared budget and currently no runtime.
8. **How long per photo?** Measured CPU: GHOST-1 **259 ms** model run; HyperSwap 0.45–0.46 s; BlendSwap 0.90 s; GFPGAN +3.4–7.1 s/face; **REFace 20 steps = 303 s total (~13.1 s/step; 50-step default estimated ~11+ min/image CPU)**. Prior emulator: GHOST ~1.2–3.45 s/effect. GPU REFace/DreamID-V latencies not measured (no GPU); DreamID paper claims 0.6 s GPU on its own setup, not reproducible here/Android.
9. **What visual quality can reasonably be expected?** With GHOST-1: current recognizable-ish/generic blend, limited by 256px model; no tested alternative improves it. Diffusion (REFace sample) gives **sharper, more natural skin/teeth/lighting** but can alter facial proportions/identity and is slow/heavy; GFPGAN gives plastic sharpening; HyperSwap/BlendSwap are generic. **Do not expect substantial recognizability from any currently viable on-device model.**
10. **Which architecture should be implemented in Kirkify?** **None of the new architectures now; retain GHOST-1 + Phase 5.10/5.11 mean_raw.** Do not merge/implement diffusion/alternative models; wait for owner approval and, if desired, a dedicated GPU research phase on DreamID/DreamID-V with 16GB+ VRAM, a rights-cleared expanded dataset and human panel. If no viable alternative emerges, improve data/evaluation rather than shipping cosmetic sharpening.

---

## 8. Evidence, reproducibility, preservation and limitations

- **Private scripts/data** (`~/models/kirkify/experiments/phase5.12/`):
  - `scripts/exp_models_512.py` (`logs/model_experiments_512.json`, `logs/model_blendswap_512.json`, `logs/model_sheet_512.json`); models under `models/` (HyperSwap 1b/1c, BlendSwap, GFPGAN; SHA-256 in JSON).
  - `scripts/infer_reface.py`, `scripts/eval_reface_sample.py`, `scripts/poc_restoration_512.py`, `scripts/data_sufficiency_512.py`; REFace clone/venv/checkpoint under `pocs/`; logs under `logs/`; visual sheets under `outputs/`.
  - PoC results: `logs/model_experiments_512.json` (GHOST-1 vs HyperSwap 1a/1b/1c, 117 each), `logs/model_blendswap_512.json`, `logs/restoration_poc_512.json`, `logs/reface_sample_metrics.json`, `logs/data_sufficiency_512.json`.
- **Model/source hashes:** recorded in JSON logs; GHOST-1 preserved `514,902,950 B`; stable Phase 5.5 beta bundle hashes `effect_embeddings.bin 557b1c15…`, `effect-manifest.json 73afa068…`, `ghost_1_256.onnx 4eac2802…` unchanged; Phase 5.10 experimental APK sha `c8810cc9…` unchanged. Phase 5.11 dataset/embeddings and read-only web repo untouched; prior models/photos/embeddings not deleted or modified.
- **No private resources in Git:** only this report is added on branch; weights/images/embeddings/logs/APK are excluded. No code/runtime/model integration in Android app; no production APK built; no merge to `main`; no Phase 5.13.

### 8.1 Commit, push and CI record

- **Report commit:** `PENDING_REPORT_COMMIT` on branch `phase5.12-next-gen-research` (base `9c397ef`); push to `origin/phase5.12-next-gen-research`; `main` remains `17c0826`.
- **CI:** `PENDING_CI`.
- **Worktree:** `PENDING_CLEAN`.
