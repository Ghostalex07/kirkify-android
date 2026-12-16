# Phase 5.5 — Complete Private Effect Expansion (All 13 Effects)

**Date:** 2026-12-16
**Phase:** 5.5 — coordinated expansion of the private Android beta to **all 13 official effects** using only the existing 27 local read-only web-repo portraits and the already-validated embedding/pipeline stack. **No Phase 5.6 started; no downloads; no public release; original web repo untouched; physical POCO not connected/measured by this phase.**

**Outcome: PASS (Phase 5.5 scope).**
- All **27 portraits** individually inspected, measured, aligned and classified; **26 usable source photos** produced valid embeddings, **1 (`vinicius_0.jpg`) had 0 detectable/usable faces and was skipped** (no substitution). Multi-face `speed_0`/`speed_1` intended central foreground subject selected explicitly (face #0, visually verified; background faces excluded).
- Generated **20 new embeddings** with the exact validated original SCRFD 10G bnkps + InsightFace 0.2.1 five-pose 224 alignment + original GHOST ArcFace (iresnet100) raw 512-d float32 no-L2 pipeline; all deterministic repeat max abs diff 0.0, finite, valid dtype/dim; **Kirk and Beast embeddings preserved byte-for-byte** (first 6,144 B and next 6,144 B unchanged).
- New private Phase 5.5 bundle enables **all 13 effects** (`available_private`; total **26 vectors / 53,248 B** embeddings), no test fixture/test images/source portraits at runtime; GHOST/SCRFD/inference/alignment/blending runtime unchanged.
- Full-model KVM-accelerated API 36 x86_64 emulator validation (airplane mode/offline): **`OK (26 tests)`**, 0 failures — every one of the 13 enabled effects loaded its own embedding, processed an authorized target photo end-to-end with real models, produced metadata-correct JPEG and MediaStore export (all 13 result and exported hashes matched), all 13 output JPEGs distinct; Charlie/Beast regression, strong-profile rejection, cancellation/errors, 7-face group, repeat stability/cleanup passed.
- **Actual Android JPEG visual QA performed for all 13 effects** (full-size + 3× closeup + source-vs-result comparison + host ArcFace identity check): every output's closest identity match is its intended effect (intended source cosine 0.748–0.871; target cosine −0.041–0.158); no catastrophic artifacts/mask edges/corruption/background changes; all 13 accepted for private beta with documented per-effect GHOST/source-quality limitations (not production-quality).
- **171 JVM tests / 0 failures** (22 suites); lint **0 errors / 7 non-blocking warnings**; clean weight-free debug/release/androidTest builds pass; CI passed; new private debug beta APK built cleanly outside Git; all previous APKs/bundles preserved untouched as rollback.
- User-reported earlier Phase 5.3.3 app + GHOST working on physical POCO is recorded separately as user-reported only; no physical performance/thermal/memory data invented or claimed.

---

## A. Initial repository and artifact state

| Item | Verified state |
|---|---|
| Android repo | `~/proyectos/kirkify-android`, branch `main`, clean at `70d8c85d21a4ef848e257641e33c0a42a44c0f8b` (`Record Phase 5.4 commit and CI results`); no uncommitted changes at phase start. **[V]** |
| Original web repo | `/home/vaca/proyectos/kirkify.me-main` clean/read-only at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`; untouched. **[V]** |
| Existing bundles | Phase 5.4 `phase5.4-charlie-beast-beta-bundle` (Kirk + Beast, 12,288 B embeddings SHA `ab64b673…`, first 6,144 B Kirk SHA `ca17b77a…`, next 6,144 B Beast SHA `1f60e647…`), validation bundle, and older Phase 5.3.1 bundles preserved unchanged. **[V]** |
| Existing models | GHOST 514,902,950 B SHA `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`; SCRFD 16,923,827 B SHA `5838f7fe053675b1c7a08b633df49e7af5495cee0493c7dcf6697200b85b5b91`; unchanged. **[V]** |
| Rollback APKs | Phase 5.4 APK `~/models/kirkify/experiments/phase5.4/apk/kirkify-charlie-beast-beta-phase5.4-debug.apk` (409,623,761 B SHA `56e4666e…`) and Phase 5.3.3 APK (409,715,476 B SHA `85a6b84b…`) and older Phase 5.3.1 APK preserved unchanged. **[V]** |
| App baseline | Local offline pipeline; no HTTP/backend/network permission; 13 official catalog entries with `kirk`+`beast` enabled and 11 pending; generic manifest/range-driven effect repository/UI. **[V]** |

---

## B. Full 13-effect inventory and final status

| # | Effect ID | Display name (Android / web) | In original web app | Android `EffectSpec` | Source portraits | Embeddings before → after Phase 5.5 | Provenance/legal caveats | Readiness / final status |
|---|---|---|---|---|---|---|---|---|
| 1 | `kirk` | Kirk / Kirk | Yes | Yes | 3 (`kirks/*.jpg`) | 3 (existing) → **3** | PARTIAL (`kirk_0` EXIF hint); others UNVERIFIED; private-use only | READY — implemented/validated (unchanged) |
| 2 | `beast` | Beast / MrBeast | Yes | Yes | 3 (`beasts/*.jpg`) | 3 (existing) → **3** | README aggregate Wikimedia CC BY-SA note only; UNVERIFIED; private-use only | READY — implemented/validated Phase 5.4 (unchanged) |
| 3 | `tamames` | Tamames / Tamames | Yes | Yes | 1 (`tamames/*.jpg`) | 0 → **1** | No metadata; UNVERIFIED; private-use only | READY — eligible; now implemented/validated Phase 5.5 |
| 4 | `speed` | Speed / Speed | Yes | Yes | 3 (`speed/*.jpg`) | 0 → **3** | No metadata; UNVERIFIED; multi-face intended subject selection visually verified; private-use only | READY — implemented/validated Phase 5.5 (intended face #0 selected in multi-face photos) |
| 5 | `willyrex` | Willyrex / Willyrex | Yes | Yes | 5 (`willyrex/*.jpg`) | 0 → **5** | No metadata except `willyrex_1` XMP Picasa hint; UNVERIFIED; private-use only | READY — implemented/validated Phase 5.5 |
| 6 | `netanyahu` | Netanyahu / Netanyahu | Yes | Yes | 3 (`netanyahu/*.jpg`) | 0 → **3** | No metadata; UNVERIFIED; private-use only | READY — implemented/validated Phase 5.5 |
| 7 | `vegeta777` | Vegeta777 / Vegeta777 | Yes | Yes | 1 (`vegeta777/*.jpg`) | 0 → **1** | No metadata; UNVERIFIED; private-use only | READY — implemented/validated Phase 5.5 |
| 8 | `vinicius` | Vinícius / Vinicius | Yes | Yes | 3 (`vinicius/*.jpg`) | 0 → **2** | No metadata; UNVERIFIED; `vinicius_0` no face skipped; private-use only | READY — implemented/validated Phase 5.5 (2 usable; no-face source skipped) |
| 9 | `yamal` | Lamine Yamal / Lamine Yamal | Yes | Yes | 1 (`yamal/*.jpg`) | 0 → **1** | Canon EXIF empty Artist/Copyright; UNVERIFIED; pose1/moderate yaw caveat; private-use only | READY (with quality caveat) — implemented/validated Phase 5.5 |
| 10 | `rosalia` | Rosalía / Rosalía | Yes | Yes | 1 (`rosalia/*.jpg`) | 0 → **1** | No metadata; UNVERIFIED; private-use only | READY — implemented/validated Phase 5.5 |
| 11 | `elonmusk` | Elon Musk / Elon Musk | Yes | Yes | 1 (`elonmusk/*.jpg`) | 0 → **1** | Canon/Photoshop EXIF no author/licence; UNVERIFIED; private-use only | READY (resolution caveat) — implemented/validated Phase 5.5 |
| 12 | `rubius` | El Rubius / El Rubius | Yes | Yes | 1 (`rubius/*.jpg`) | 0 → **1** | No metadata; UNVERIFIED; low-res/small-face caveat; private-use only | PARTIAL source quality — implemented/validated Phase 5.5 with documented quality caveat |
| 13 | `listo` | Listo / Listo | Yes | Yes | 1 (`listo/*.jpg`) | 0 → **1** | No metadata (commit "provided" only); UNVERIFIED; tiny-face caveat; private-use only | PARTIAL source quality — implemented/validated Phase 5.5 with documented quality caveat |

**Totals:** 13/13 effects exist in original web app and Android catalog; 27 portrait files exist locally; 26 usable selected (`vinicius_0` skipped no face); **26 embeddings total** (6 existing byte-preserved + 20 new); **13/13 effects enabled and validated for private beta; 0 disabled**. No test-only fixture/entry in bundle.

---

## C. All 27 portrait inspection results (per file)

**Method:** read-only file metadata/SHA/size/dimensions/EXIF; SCRFD detection on every file; all detected faces enumerated; intended face chosen (single face or visually verified dominant/foreground face for multi-face speed photos); exact InsightFace 0.2.1 five-pose 224 alignment; metrics (pose template, yaw proxy from eye-midpoint/nose, roll from eye line, pitch proxy, eye distance, detector score, aligned-crop sharpness/brightness, bbox-corner inside fraction); private contact sheets and aligned-crop sheet inspected visually (`qa/all_sources_contact_sheet.jpg`, `qa/aligned_crops_27.jpg`, `qa/speed_0_faces.jpg`, `qa/speed_1_faces.jpg`; all private outside Git). Logs: `logs/portrait_inspection.json`, `logs/portrait_inspection_run.txt`.

| Effect | File | Dimensions | Bytes | SHA-256 | Detected / chosen face | Geometry & aligned-crop diagnostics | Visual/metadata findings | Embedding/selection |
|---|---|---|---|---|---|---|---|---|
| `kirk` | `kirks/kirk_0.jpg` | 2454×3274 | 3951927 | `b3119f7c4bc1408fc1c236b84222521baa9af64062edf72aa0f1ec2ac7677b29` | #0 of 1 | pose 2, yaw -0.242, roll -8.4°, pitch 0.405, eye 431.7px, score 0.913, sharp 580.9, bright 81.3, cornersIn 0.25 | High-res, slight yaw −0.242/roll −8.4°; clear frontal, EXIF Gage Skidmore PARTIAL hint. Existing embedding. | EXIF Artist/Copyright Gage Skidmore (PARTIAL hint only); existing Kirk #0 |
| `kirk` | `kirks/kirk_1.jpg` | 474×355 | 15709 | `72bfd38b17c7234f5310c9b6e68b5fe6e85c252deadb5d662b499ae936bc7075` | #0 of 1 | pose 2, yaw 0.111, roll -8.2°, pitch 0.392, eye 47.3px, score 0.811, sharp 67.0, bright 110.9, cornersIn 0.75 | Low-res 474×355, soft (sharp 67); frontal clean. Existing embedding. | no file metadata; existing Kirk #1 |
| `kirk` | `kirks/kirk_2.jpg` | 474×553 | 33741 | `6aba9d78807b9c7f2e30750efab32dd26e453ed497df7fbe243acd0cefca8be1` | #0 of 1 | pose 2, yaw 0.217, roll 7.6°, pitch 0.468, eye 91.4px, score 0.833, sharp 469.9, bright 147.1, cornersIn 0.75 | 474×553 clear, slight yaw 0.217/roll 7.6°. Existing embedding. | no file metadata; existing Kirk #2 |
| `beast` | `beasts/beast_0.jpg` | 2136×2847 | 651498 | `5ab90107db318890053f0acc7fefdd90ed665cf6e187e57a741b4958edcd75b6` | #0 of 1 | pose 2, yaw -0.155, roll -4.9°, pitch 0.444, eye 361.4px, score 0.861, sharp 2180.9, bright 125.5, cornersIn 0.50 | High-res B&W/gray clean frontal portrait. Existing embedding. | no file metadata; existing Beast #0 |
| `beast` | `beasts/beast_1.jpg` | 838×1017 | 122287 | `78177f123f547baa46c970e1230667b667080f31bf0d9e0b2749754ba72e46d7` | #0 of 1 | pose 2, yaw -0.295, roll -11.4°, pitch 0.393, eye 109.3px, score 0.828, sharp 202.1, bright 141.7, cornersIn 0.50 | Clear smile/teeth, yaw −0.295/roll −11.4°. Existing embedding. | no file metadata; existing Beast #1 |
| `beast` | `beasts/beast_2.jpg` | 534×712 | 55347 | `431e54c31b60a6690c7ca270f9968b78304262d187d8c895aee72a3866bd2ff8` | #0 of 1 | pose 2, yaw 0.038, roll -3.4°, pitch 0.531, eye 110.8px, score 0.889, sharp 150.1, bright 125.2, cornersIn 0.50 | Clear beard/smile, frontal. Existing embedding. | no file metadata; existing Beast #2 |
| `tamames` | `tamames/tamames_0.jpg` | 700×875 | 71291 | `920a2aae244d3f8546316953a0eb4c28a0ec68677822b7d2d09a392e28cb578d` | #0 of 1 | pose 2, yaw -0.134, roll 3.2°, pitch 0.661, eye 82.8px, score 0.835, sharp 1590.7, bright 158.1, cornersIn 0.75 | Well-lit sharp frontal portrait, gray hair/beard; clean single face. | no file metadata; a8b0c9aee2e9… |
| `speed` | `speed/speed_0.jpg` | 800×1200 | 217783 | `6414ada55cc5598edfbe95f1142b5f9f6bc96590f972c8a8a5e7c70b5053124c` | #0 of 3 (chosen) | pose 2, yaw -0.059, roll 1.0°, pitch 0.383, eye 148.0px, score 0.869, sharp 1049.1, bright 89.4, cornersIn 0.50 | 3 detected faces; intended central foreground subject face #0 visually verified and selected; background #1/#2 excluded; clear frontal sharp. | no file metadata; 9e3e6081fa66… |
| `speed` | `speed/speed_1.jpg` | 800×1200 | 213601 | `bccbb48ed9410758fb6841adc8c4b641f5d1166fdd2c291f76a2f49891efed56` | #0 of 2 (chosen) | pose 2, yaw 0.205, roll 0.5°, pitch 0.205, eye 138.5px, score 0.794, sharp 1038.3, bright 76.6, cornersIn 0.50 | 2 detected faces; intended central subject face #0 visually verified and selected; other left-side background person excluded; mouth-open expression, clear. | no file metadata; dcc2e785d3a5… |
| `speed` | `speed/speed_2.jpg` | 800×1200 | 192271 | `62a525523cb458eec314f2d4073476bb272257aa3a670997ae04a2c0e76b4ab0` | #0 of 1 | pose 2, yaw 0.223, roll 4.2°, pitch 0.230, eye 146.9px, score 0.838, sharp 667.7, bright 68.1, cornersIn 0.50 | Single face intended subject; clear, slight yaw/roll. | no file metadata; 4f267afadb6c… |
| `willyrex` | `willyrex/willyrex_0.jpg` | 1080×1350 | 507523 | `5a6a5329393529555d9eff2bda5658acfbedc84e5292889e6962e8373277f622` | #0 of 1 | pose 2, yaw 0.017, roll 1.0°, pitch 0.467, eye 77.0px, score 0.844, sharp 289.9, bright 117.9, cornersIn 0.50 | Single face frontal, slightly soft but clear; smiling. | no file metadata; 8f3e075acc65… |
| `willyrex` | `willyrex/willyrex_1.jpg` | 990×557 | 211865 | `7fbf92b8016fb006b2c423758808e03ca20a04235cc649972b8f7a21933d550b` | #0 of 1 | pose 2, yaw 0.144, roll -15.9°, pitch 0.643, eye 99.5px, score 0.832, sharp 1099.5, bright 110.9, cornersIn 0.75 | Single face, roll −15.9°; clear smile; XMP Artist Picasa hint only. | XMP Artist Picasa hint only; 58370b7c0e86… |
| `willyrex` | `willyrex/willyrex_2.jpg` | 640×640 | 123619 | `c150def8b194520086f41e4a4359776082231e857d1e56652d6b759213a6ea97` | #0 of 1 | pose 2, yaw -0.012, roll -2.4°, pitch 0.466, eye 122.7px, score 0.821, sharp 1591.1, bright 91.9, cornersIn 0.75 | Single face frontal, sharp, well-lit. | no file metadata; 138332eb6fed… |
| `willyrex` | `willyrex/willyrex_3.jpg` | 1200×675 | 66379 | `a740e7a63ce3fbe7b391c9032ec2b50f54267686841e6e1f9d4edce86bafe6af` | #0 of 1 | pose 2, yaw 0.111, roll -16.0°, pitch 0.655, eye 126.3px, score 0.796, sharp 281.3, bright 109.1, cornersIn 0.75 | Single face, roll −16.0°; slight softness, clear smile. | no file metadata; 82f6b81093f8… |
| `willyrex` | `willyrex/willyrex_4.jpg` | 1920×1080 | 232401 | `2b09d82ef22e598dcbdeb3500a593cc7c67f75839b0f4b9b950e6013f55bec4b` | #0 of 1 | pose 2, yaw -0.027, roll 3.1°, pitch 0.490, eye 142.8px, score 0.839, sharp 83.5, bright 92.9, cornersIn 0.50 | Single face high-res but blurred/soft (sharp 83.5); still usable, blur caveat. | no file metadata; 250942dd091d… |
| `netanyahu` | `netanyahu/netanyahu_0.jpg` | 883×1200 | 187043 | `2b71d19ae3fada67933a7992d08fa19450531d7a234707ebb99354eb1915c0b0` | #0 of 1 | pose 2, yaw 0.005, roll -2.2°, pitch 0.701, eye 178.0px, score 0.891, sharp 328.0, bright 134.6, cornersIn 0.75 | Single face frontal high-res, good lighting/detail. | no file metadata; b27c8ae9a7c2… |
| `netanyahu` | `netanyahu/netanyahu_1.jpg` | 900×1200 | 179114 | `1be8c0b0ef247542600808b80f42b4b04945de83d42133812d2ee7b699928dfa` | #0 of 1 | pose 2, yaw -0.003, roll -1.3°, pitch 0.694, eye 177.0px, score 0.866, sharp 643.3, bright 144.6, cornersIn 1.00 | Single face frontal, sharp, good detail. | no file metadata; 4e7c17b6c711… |
| `netanyahu` | `netanyahu/netanyahu_2.jpg` | 824×1200 | 175335 | `fbfa3e909c5935881a2e35381f45e2efe32f4ffb34bf53e8a1dfa4349a3f1d92` | #0 of 1 | pose 2, yaw 0.007, roll -0.4°, pitch 0.627, eye 104.1px, score 0.832, sharp 389.9, bright 171.6, cornersIn 1.00 | Single face frontal, bright, good detail. | no file metadata; 9619566bb32c… |
| `vegeta777` | `vegeta777/vegeta777_0.jpg` | 960×1200 | 166023 | `a426215f36d30a1d221374b8c139ef09fd98c36f95df245391e978840a6aad2c` | #0 of 1 | pose 2, yaw 0.232, roll -17.9°, pitch 0.356, eye 84.6px, score 0.828, sharp 148.1, bright 106.3, cornersIn 0.50 | Single face with cap, yaw 0.232/roll −17.9°; clear but slight tilt. | no file metadata; 92444d7e43c0… |
| `vinicius` | `vinicius/vinicius_0.jpg` | 800×1200 | 170195 | `9ccc721ba38c8ebbefde4577a96f9b6988f7791e4bfc123b78fdfa8cbb31fb93` | 0 faces — UNUSABLE | — | 0 faces detected — back/side action shot; intended face not visible; skipped/unusable. | no file metadata; — skipped (no face) |
| `vinicius` | `vinicius/vinicius_1.jpg` | 835×1200 | 184432 | `a235c69f0886ae0365589d747f27beb7a314fc61a0de6a4b1707e8649950e475` | #0 of 1 | pose 2, yaw -0.026, roll 0.8°, pitch 0.534, eye 120.6px, score 0.822, sharp 273.1, bright 103.3, cornersIn 0.75 | Single face frontal, clear, good detail. | no file metadata; b66e7057de6d… |
| `vinicius` | `vinicius/vinicius_2.jpg` | 800×1200 | 265058 | `7c2119e65b8cd0c47ca52473f385393fcc750dcb8bd653e7f2ab589af01717c2` | #0 of 1 | pose 2, yaw -0.191, roll -1.4°, pitch 0.374, eye 111.9px, score 0.799, sharp 1051.1, bright 107.5, cornersIn 0.50 | Single face, slight yaw −0.191°, sharp, good detail. | no file metadata; 64e2801fc961… |
| `yamal` | `yamal/yamal_0.jpg` | 558×783 | 128600 | `ed9d64b91c7bec915d19738bbfde1bbedd35fb3aa37ebedd471983745fd32cd3` | #0 of 1 | pose 1, yaw -0.353, roll 6.6°, pitch 0.597, eye 87.3px, score 0.793, sharp 331.4, bright 88.8, cornersIn 1.00 | Single face pose 1, moderate yaw −0.353°, field/motion blur; usable with moderate-yaw/quality caveat. | Canon EXIF empty Artist/Copyright; 9f559b03bb5d… |
| `rosalia` | `rosalia/rosalia_0.jpg` | 1280×2117 | 575558 | `c21b8ee85551f583b9fd7f9a65f90f5e11588020c2d0f72a16f004003d5e3cba` | #0 of 1 | pose 2, yaw 0.138, roll -2.1°, pitch 0.659, eye 157.9px, score 0.882, sharp 874.0, bright 119.6, cornersIn 1.00 | Single face frontal high-res, sharp, clear. | no file metadata; 9fedb07da6c7… |
| `elonmusk` | `elonmusk/elonmusk_0.jpg` | 377×503 | 123139 | `4ac5b89f909cf543238fe11aedb6b364abb5e6381c19dd2d31f9dd0807881a00` | #0 of 1 | pose 2, yaw -0.050, roll -3.0°, pitch 0.571, eye 66.3px, score 0.920, sharp 319.4, bright 164.8, cornersIn 0.75 | Single face frontal, small source 377×503 but clear/well-exposed; resolution caveat. | Canon/Photoshop EXIF no author/licence; 9b02d22f5ac5… |
| `rubius` | `rubius/rubius_0.jpg` | 380×507 | 17617 | `45eab1b72a48ef746e503ed3809cdcbc80e3d8fef75488f8524062ef1b8f1ca3` | #0 of 1 | pose 2, yaw -0.177, roll 20.7°, pitch 0.507, eye 49.3px, score 0.717, sharp 83.3, bright 69.1, cornersIn 0.75 | Single face, small 380×507/eye 49 px, roll 20.7°, dark/soft (sharp 83); usable with quality caveat. | no file metadata; 21a26a478e9d… |
| `listo` | `listo/listo_0.jpg` | 540×360 | 37938 | `adcb250069f8587d0aa0d6aeb7e6b2556d9d6b91bc031fef3eb0f3ce563283bd` | #0 of 1 | pose 2, yaw -0.041, roll 6.8°, pitch 0.599, eye 34.0px, score 0.866, sharp 87.8, bright 153.7, cornersIn 0.50 | Single face, tiny 540×360/eye 34 px, glasses; aligned crop usable but limited source detail. | no metadata; web commit "provided" only; ceb4256c993d… |

**Selection summary:**
- `vinicius_0.jpg` skipped (0 faces; back/side action photo, no intended face) — `vinicius` uses `vinicius_1`/`vinicius_2` only.
- `speed_0.jpg` (3 faces) and `speed_1.jpg` (2 faces): intended subject is the central foreground person in red jersey, visually verified; detector face `#0` (largest/foreground) selected; background faces `#1`/`#2` explicitly excluded. If identity had been ambiguous, the photo would have been skipped; it was unambiguous.
- All other 23 usable photos have exactly 1 detected face and it was used.
- All 27 inspected portraits have private local paths/hashes recorded; none modified; none copied into Git.

---

## D. Embedding generation, validation and provenance

**Exact pipeline:** SCRFD 10G bnkps 0.2.1 detection at 640 (`OriginalDetector`), InsightFace 0.2.1 `face_align.estimate_norm(..., 224, mode='None')` five-template alignment, original GHOST ArcFace `iresnet100` (`load_arcface`/`source_embedding_from_crop_rgb`), raw 512-d float32 output, no extra L2. Scripts/private logs: `experiments/phase5.5/script/generate_all_missing_embeddings.py`, `logs/embedding_generation.json`, `logs/embedding_generation_run.txt`. No model/detector/alignment/blending/inference code changed.

**Existing embeddings preserved byte-for-byte:** Kirk first 6,144 B SHA-256 `ca17b77a9f9389764f276631b4e47dc779e7e534a0ed085bbbfcf992a789eceb`; Beast next 6,144 B SHA-256 `1f60e6474db8a32970766d6170c6fbe30e00a7065bb56622783f60a1e14ce4e2` (asserted identical bytes in final bundle).

**New embeddings (20 files, 512 float32 each; deterministic repeat max abs diff 0.0; finite; cross-effect cosine max 0.1901, no duplicate vectors):**

| Effect | Portrait | Source SHA-256 | Alignment/detection | Norm L2 | Embedding SHA-256 |
|---|---|---|---|---|---|
| `tamames` | `tamames_0` | `920a2aae244d3f8546316953a0eb4c28a0ec68677822b7d2d09a392e28cb578d` | pose 2, chosen #0/1, eye 82.8 | 16.9778 | `a8b0c9aee2e9bfdb61935e3f8dfeafe532b9e0e10641196421f5fe36c6f80006` |
| `speed` | `speed_0` | `6414ada55cc5598edfbe95f1142b5f9f6bc96590f972c8a8a5e7c70b5053124c` | pose 2, chosen #0/3, eye 148.0 | 19.2263 | `9e3e6081fa665442273abff301c9522e25e5bc8b6bfd2f6fbd4aa7b2d63a3f43` |
| `speed` | `speed_1` | `bccbb48ed9410758fb6841adc8c4b641f5d1166fdd2c291f76a2f49891efed56` | pose 2, chosen #0/2, eye 138.5 | 23.0601 | `dcc2e785d3a528ab605b71962462012f1b20537333f5b317998d00bead47b4b2` |
| `speed` | `speed_2` | `62a525523cb458eec314f2d4073476bb272257aa3a670997ae04a2c0e76b4ab0` | pose 2, chosen #0/1, eye 146.9 | 22.8270 | `4f267afadb6ce510cbb5f74e1ba92c3ab9961949728ec99b942d6b07935b1e9d` |
| `willyrex` | `willyrex_0` | `5a6a5329393529555d9eff2bda5658acfbedc84e5292889e6962e8373277f622` | pose 2, chosen #0/1, eye 77.0 | 22.3611 | `8f3e075acc65c3a6d4d5a77b1f9ff1035da283c502e9fb5eeb37f9b954de96a0` |
| `willyrex` | `willyrex_1` | `7fbf92b8016fb006b2c423758808e03ca20a04235cc649972b8f7a21933d550b` | pose 2, chosen #0/1, eye 99.5 | 22.4817 | `58370b7c0e8681b437d924a7b8ce16584e5b402020a14250fe6a3fed141f9d55` |
| `willyrex` | `willyrex_2` | `c150def8b194520086f41e4a4359776082231e857d1e56652d6b759213a6ea97` | pose 2, chosen #0/1, eye 122.7 | 22.1027 | `138332eb6fede953eb3de499ec7dfecb90072609fef35c71de5fb74e41cafff8` |
| `willyrex` | `willyrex_3` | `a740e7a63ce3fbe7b391c9032ec2b50f54267686841e6e1f9d4edce86bafe6af` | pose 2, chosen #0/1, eye 126.3 | 23.4042 | `82f6b81093f8ec32638eb3ec5418f69b624254f81a697d8106adab74e365674a` |
| `willyrex` | `willyrex_4` | `2b09d82ef22e598dcbdeb3500a593cc7c67f75839b0f4b9b950e6013f55bec4b` | pose 2, chosen #0/1, eye 142.8 | 22.7367 | `250942dd091d05b3d9bdaab11590a3254f50a98d43aed7e9c6e2c28d4b55dd06` |
| `netanyahu` | `netanyahu_0` | `2b71d19ae3fada67933a7992d08fa19450531d7a234707ebb99354eb1915c0b0` | pose 2, chosen #0/1, eye 178.0 | 17.4599 | `b27c8ae9a7c20e1ec64e3b618e6ccbc96baf6f1be3d340c9af50b4eb5fef7487` |
| `netanyahu` | `netanyahu_1` | `1be8c0b0ef247542600808b80f42b4b04945de83d42133812d2ee7b699928dfa` | pose 2, chosen #0/1, eye 177.0 | 17.7523 | `4e7c17b6c7110fc3893e832adaff4381d40bdcbf70f282a60b0440fad6953996` |
| `netanyahu` | `netanyahu_2` | `fbfa3e909c5935881a2e35381f45e2efe32f4ffb34bf53e8a1dfa4349a3f1d92` | pose 2, chosen #0/1, eye 104.1 | 20.0401 | `9619566bb32c6287ae00745fc1871188443b3621992f6e98b8a99afd8e4f1f38` |
| `vegeta777` | `vegeta777_0` | `a426215f36d30a1d221374b8c139ef09fd98c36f95df245391e978840a6aad2c` | pose 2, chosen #0/1, eye 84.6 | 19.5217 | `92444d7e43c008d4df9fb9a08298fe13ff66371395efc5ed2944a69ea775653b` |
| `vinicius` | `vinicius_1` | `a235c69f0886ae0365589d747f27beb7a314fc61a0de6a4b1707e8649950e475` | pose 2, chosen #0/1, eye 120.6 | 21.0547 | `b66e7057de6db6cbcf48d50a91fe96ddc3b1a5a97e650587d4d3f261ed6c2c65` |
| `vinicius` | `vinicius_2` | `7c2119e65b8cd0c47ca52473f385393fcc750dcb8bd653e7f2ab589af01717c2` | pose 2, chosen #0/1, eye 111.9 | 20.6344 | `64e2801fc961249289c21e3f0c151a193d9534afbac4fda0d9e18ca7e9e16f43` |
| `yamal` | `yamal_0` | `ed9d64b91c7bec915d19738bbfde1bbedd35fb3aa37ebedd471983745fd32cd3` | pose 1, chosen #0/1, eye 87.3 | 24.0292 | `9f559b03bb5d48fde202ec0e0242f4c48a6bd69b9e82a5da3da35404b836b848` |
| `rosalia` | `rosalia_0` | `c21b8ee85551f583b9fd7f9a65f90f5e11588020c2d0f72a16f004003d5e3cba` | pose 2, chosen #0/1, eye 157.9 | 18.3798 | `9fedb07da6c7c7974cbffee29e4a4b6f0af2efcb299456eb177dc039fd439723` |
| `elonmusk` | `elonmusk_0` | `4ac5b89f909cf543238fe11aedb6b364abb5e6381c19dd2d31f9dd0807881a00` | pose 2, chosen #0/1, eye 66.3 | 14.6223 | `9b02d22f5ac5b204785b1b83db3e8db0dc06e4da1740f83970123cac09f8070a` |
| `rubius` | `rubius_0` | `45eab1b72a48ef746e503ed3809cdcbc80e3d8fef75488f8524062ef1b8f1ca3` | pose 2, chosen #0/1, eye 49.3 | 21.1365 | `21a26a478e9dfd059c741ea6b8b3cf9e91f92c2c0eefcba22c47d69c221fb1e7` |
| `listo` | `listo_0` | `adcb250069f8587d0aa0d6aeb7e6b2556d9d6b91bc031fef3eb0f3ce563283bd` | pose 2, chosen #0/1, eye 34.0 | 23.8473 | `ceb4256c993dbbb0c485596f40d8493a22f6343c2e3394aca308970a50d5ae15` |

**Per-effect embedding ranges in final manifest (all `available_private`):**
- `kirk` start 0 count 3; `beast` 3/3; `tamames` 6/1; `speed` 7/3; `willyrex` 10/5; `netanyahu` 15/3; `vegeta777` 18/1; `vinicius` 19/2; `yamal` 21/1; `rosalia` 22/1; `elonmusk` 23/1; `rubius` 24/1; `listo` 25/1.
- Combined embeddings file: **53,248 B**, SHA-256 **`557b1c1523d89dae4605a9f810c801a954122c1cb6a7e41e235f407e464f24e9`**.
- Effect manifest: version `phase5.5-all-effects-1`, 12,523 B, SHA-256 `73afa0684ca25d469f16516c241e9f93d0d78710a5671897995a1a156418f42f`; bundle beta manifest SHA-256 `823ebe9cee2adc0b7baa429dc839054f95cc5a722c18049f10cc40052a7a6848`; validation manifest SHA-256 `8863310941c38ef3e2d1c0b02c90c17879394f4da2aace5fe072fb2139ac4f62`.
- New bundles outside Git: `~/models/kirkify/phase5.5-all-effects-beta-bundle` (clean: GHOST/SCRFD + effect manifest + 53,248 B embeddings + bundle manifest; no test/fixture/source portraits) and `~/models/kirkify/phase5.5-all-effects-validation-bundle` (adds existing 12 authorized test images); private inventory `logs/phase5.5_bundle_inventory.json`.

**Provenance/legal caveats (brief, no new legal research):** all collections are private-use prototype resources only, **not legal clearance**; original web README provides only an aggregate Wikimedia Commons CC BY-SA attribution note for `beasts/*.jpg`; per-file authors/pages/versions/licences were not verified; `kirk_0` has Gage Skidmore EXIF hint only; `willyrex_1` has XMP Picasa hint only; `yamal_0` Canon EXIF empty; `elonmusk_0` Canon/Photoshop EXIF without author/licence; others no metadata (`listo` commit "provided" mention only). No downloads, no new portraits, no final legal/licence claims; do not redistribute private photos/models/embeddings/APKs.

---

## E. Technical implementation and tests added

- The existing generic effect architecture already supports arbitrary enabled effects via the private manifest and per-effect embedding ranges (`PrivateEffectRepository`, `EffectRepository`, `DefaultLocalPhotoProcessor`, catalog-driven UI); **no production pipeline/architecture logic change or inference change was required**. `EffectCatalog` retains all 13 official IDs/order; `Beast` display label stays `Beast` (web label MrBeast noted).
- Production change: only UI footer copy updated to `Phase 5.5`; no network/HTTP/permission/dependency changes.
- New test class `androidTest/.../Phase55AllEffectsInstrumentedTest.kt`:
  - verifies all 13 effects are `available_private` with expected counts, 26 total finite embeddings/norms, no test fixture/test-only entries, each effect's first embedding distinct from every other effect, and unknown effect ID returns `EffectUnavailable`;
  - processes all 13 effects end-to-end on authorized `williams_target.jpg` with real models, verifying effectId/metadata/JPEG decode/dimensions/MediaStore export path, logging per-effect latency/PSS/SHA, asserting all 13 outputs are distinct and no temp files remain.
- Updated `CharlieKirkBetaInstrumentedTest`: Phase 5.5 bundle assertions, preserved Charlie/Beast regression tests; unavailable-effect test uses an actually unavailable ID (`not_an_effect` when all 13 enabled) and existing bundle has no fixture.
- JVM tests updated/added: `PrivateEffectRepositoryTest` adds unknown-effect `EffectUnavailable`/no-fallback check alongside two-effect isolation tests; `CastingScreenTest` adds all-13-enabled selectable UI/selection-of-Listo test; prior Kirk/Beast/UI/pipeline tests retained.
- No tests deleted/weakened; existing fixture-only/legacy synthetic tests still skipped via JUnit assumptions in private validation builds.

---

## F. Test results and per-effect emulator measurements

**Environment:** KVM-accelerated AVD `appium_api36` (API 36, Google APIs x86_64, 6 vCPU/4 GB; `/dev/kvm` + 6 kvm-vcpu FDs), airplane mode `1`, `Active default network: none`; validation build with Phase 5.5 validation bundle (private outside Git): `validation-app-debug.apk` 412,972,639 B SHA `93dcc884a13261cb7a361fe0fb720227d694e16dbc09994f72ceccbc22ed6eb9`; `validation-androidTest.apk` 1,245,754 B SHA `2295aa08c4a9f3a32ef27701c6842525d11d71c73aafc1519cf9b856a3c3db6b`.

- **All instrumented tests:** `am instrument -w -r com.ghostalex07.kirkify.debug.test/androidx.test.runner.AndroidJUnitRunner` — **`OK (26 tests)`**, `Time: 66.1 s`, 0 failures (22 assertion passes + 4 JUnit-assumption skips: 3 fixture-only + 1 legacy synthetic GHOST). **[V] emulator**
- **Charlie/Beast regression:** Charlie single-face result 255,501 B SHA `12488dc80459af6298165eb5efaf6178d76e4e9f3f4a6c58a4e4a8a58c1b972c` (for randomly selected Kirk embedding; Phase 5.3.2 deterministic `a45107a5…` remains unchanged for its embedding and Kirk/Beast bytes unchanged); Charlie 7-face group detected 7/swapped 7/rejected 0 sequential stages, result 377,897 B SHA `e57d3da9…` totalMs 5,860; strong-profile rejection `NoUsableFace([STRONG_PROFILE])` savedDelta 0; cancel at swap no saving/result/tmp; missing input `InvalidInput`; repeat 3 warm runs 1600/1901/1286 ms PSS plateau ~1,016,849–1,021,277 kB cleanupDeleted=true; Beast single-face PASS 255,315 B SHA `7bd9e684…` totalMs 1,294; all Kirk/Beast embedding norms logged finite. **[V] emulator**
- **Per-effect real full-model single-face results (all 13, `williams_target.jpg` 960×1200, 1/1/0, stages `LoadingAssets,Detecting,SwappingFace(1,1),BlendingFace(1,1),Saving`, every result and MediaStore export hash matched; all 13 output SHAs distinct):**

| Effect | Emulator latency (warm) | PSS before → after | Result JPEG bytes | Result SHA-256 (prefix) | Export hash |
|---|---|---|---|---|---|
| `kirk` | 2139 ms | 1015710 → 1019734 kB | 255501 B | `12488dc80459af62…` | matched |
| `beast` | 2500 ms | 1019966 → 1020666 kB | 255444 B | `1100e67faeb14260…` | matched |
| `tamames` | 2494 ms | 1020818 → 1020582 kB | 255611 B | `87d94e1862d7524f…` | matched |
| `speed` | 1276 ms | 1020806 → 1020578 kB | 255423 B | `f564cfe871c39a3c…` | matched |
| `willyrex` | 1128 ms | 1020802 → 1020550 kB | 255241 B | `eed349afb9d11d4c…` | matched |
| `netanyahu` | 1431 ms | 1020770 → 1016206 kB | 255911 B | `db5974857a14af02…` | matched |
| `vegeta777` | 1653 ms | 1016430 → 1016166 kB | 255285 B | `de8a417a30f73c0f…` | matched |
| `vinicius` | 1061 ms | 1016390 → 1016330 kB | 255487 B | `10b28120d2c372ff…` | matched |
| `yamal` | 1071 ms | 1016554 → 1016301 kB | 255535 B | `273fe1763f2eb376…` | matched |
| `rosalia` | 1044 ms | 1016525 → 1016273 kB | 254875 B | `0627c57026efef85…` | matched |
| `elonmusk` | 1079 ms | 1016497 → 1016405 kB | 255629 B | `4c6860888940bd3a…` | matched |
| `rubius` | 1104 ms | 1016629 → 1016297 kB | 255014 B | `1f086750fea6077c…` | matched |
| `listo` | 1213 ms | 1016521 → 1016321 kB | 255397 B | `8f75d1bce104091e…` | matched |

- Cold first pipeline in test suite: Charlie single `stateMs=6284`, `totalMs=4051`, PSS 127,420 → 918,471 kB; warm per-effect runs 1,044–2,500 ms; post-warm PSS plateau ~1,016,166–1,021,034 kB (~992–997 MiB); no crash/OOM. Emulator-only; no physical-device performance claims.
- **JVM:** 22 suites, **171 tests, 0 failures/errors/skipped**.
- **Lint:** **0 errors, 7 warnings** (`UsableSpace`×4, `NewerVersionAvailable`, `PluralsCandidate`, `ChromeOsAbiSupport`).
- **Clean weight-free builds** (`clean :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest --rerun-tasks`) — SUCCESS; no private entries:
  - debug 77,804,754 B SHA `7645368c1b42290c650769896c442661c8af3230b45cd5f87a0e351cf32e85f8`
  - unsigned release 30,280,719 B SHA `135522efb2eda822bc6f960b583e0b6410f88d7d930f9de18158fdf5f6fa550d`
  - debug androidTest 1,179,842 B SHA `1655b38c493f381ed935b59eab6eb6673575dcb9044f856a75e4688feebfd0f0`
- **CI:** pushed commits verified in GitHub Actions Android CI (weight-free; unit tests/lint/debug/unsigned release/weighted-free upload); exact run IDs/status recorded in final verification note/final report.

---

## G. Visual QA of actual Android JPEGs (all 13 enabled effects)

**Artifacts:** exact Android full-model results preserved privately under `experiments/phase5.5/qa/android_effects/<effect>.jpg` + `.json` (13× ~255 KB; e.g. each 960×1200, effectId matching; private only, not committed). Inspected full-size JPEGs individually, 3× closeups, source-crop vs Android-result sheets (`qa/final_phase55_closeups_1.jpg`, `qa/final_phase55_closeups_2.jpg`, `qa/final_phase55_full_results_sheet.jpg`), and source/result identity via host ArcFace alignment against all effect embeddings (`logs/host_identity_qa.json`, `host_identity_qa_final_run.txt`). Host identity check confirms for **every** effect the output embedding's closest source-effect match is the intended effect (all 13), with intended-source cosine **0.748–0.871**, target cosine **−0.041 to 0.158**.

| Effect | Host cosine to intended source | Best other effect / cosine | Cosine to target | Visual QA findings | Verdict |
|---|---|---|---|---|---|
| `kirk` | 0.811 | kirk / 0.811 | 0.104 | Recognizable Charlie Kirk; minor mouth/teeth softness, subtle jaw/beard shadow; smooth boundary/background preserved (prior QA). | Accepted for private beta with noted limitations |
| `beast` | 0.871 | beast / 0.871 | 0.040 | Distinctive masculine Beast/MrBeast-style face; slight gaze asymmetry/teeth softness/mustache-jaw shadow; smooth boundary; good. | Accepted for private beta with noted limitations |
| `tamames` | 0.794 | tamames / 0.794 | 0.046 | Older masculine/stylized face with smoothed tan skin and mustache/jaw shadow; coherent alignment, teeth softness; identity less crisp than high-res sources but best match cosine .794; acceptable with caveat. | Accepted for private beta with noted limitations |
| `speed` | 0.791 | speed / 0.791 | -0.007 | Masculine face coherent; central intended subject embedding; eyes slightly asymmetric, teeth softness; skin tone adjusted; smooth blend; good. | Accepted for private beta with noted limitations |
| `willyrex` | 0.831 | willyrex / 0.831 | 0.012 | Masculine face with goatee/mustache shadow, coherent eyes/mouth softness; smooth boundaries; good. | Accepted for private beta with noted limitations |
| `netanyahu` | 0.748 | netanyahu / 0.748 | 0.036 | Older masculine face with wrinkles/age cues preserved; slight uncanny smile/eye area and teeth softness; best match cosine .748 (lowest among 13) but still clearly matches intended source; acceptable with quality caveat. | Accepted for private beta with noted limitations |
| `vegeta777` | 0.793 | vegeta777 / 0.793 | 0.158 | Masculine smiling face, slightly generic/smooth; stubble/jaw shadow; teeth softness; no artifacts; acceptable. | Accepted for private beta with noted limitations |
| `vinicius` | 0.801 | vinicius / 0.801 | 0.108 | Masculine face with tan skin/long target hair; coherent eyes/nose/mouth, mild teeth softness; smooth boundary; good. | Accepted for private beta with noted limitations |
| `yamal` | 0.765 | yamal / 0.765 | -0.041 | Young masculine face coherent despite pose-1 moderate-yaw source; slight gaze/feature asymmetry, soft teeth; no mask seam; acceptable with caveat. | Accepted for private beta with noted limitations |
| `rosalia` | 0.867 | rosalia / 0.867 | 0.083 | Female face coherent, long dark hair, eyes/brows/nose/mouth natural; minor teeth softness; high match cosine .867; good. | Accepted for private beta with noted limitations |
| `elonmusk` | 0.791 | elonmusk / 0.791 | 0.144 | Older recognizable masculine face; smile/eyes somewhat asymmetric/soft teeth; skin/luminance matched; good with minor softness. | Accepted for private beta with noted limitations |
| `rubius` | 0.815 | rubius / 0.815 | 0.142 | Masculine face but softer/generic due low-res small source; jaw/stubble shadow and teeth softness; best match cosine .815; acceptable with quality caveat. | Accepted for private beta with noted limitations |
| `listo` | 0.815 | listo / 0.815 | 0.059 | Face with glasses preserved coherently; identity softer/generic due tiny source; teeth/glasses-edge softness; best match cosine .815; acceptable with quality caveat. | Accepted for private beta with noted limitations |

**General visual QA conclusions:** all 13 outputs preserve target hair/suit/flag/helmet/background with only face-region changes; no corrupted pixels/black holes/full-frame color cast/visible mask seams/halo/double faces; alignment centered within hair opening with plausible eyes/nose/mouth; identity matches intended source embedding best in every case; **non-blocking GHOST 256/source limitations** per effect above (teeth/mouth softness, mild gaze asymmetry, stubble/jaw shadows, softer/generic identity for low-res/tiny-face sources like rubius/listo and moderately styled tamames/netanyahu). All 13 accepted for **private beta** with these documented caveats; no production-quality/visual-acceptance claim; visual QA covered one authorized target (Williams) per effect (no multi-scene per-effect visual sweep).

---

## H. Offline verification

- Airplane mode `1` and `Active default network: none` verified before full instrumented run and final beta launch. All model extraction/SHA verification, ORT init, SCRFD, alignment, GHOST with each of 13 effects' embeddings, blend/reconstruction, JPEG save/decode and MediaStore export succeeded offline. **[V]**
- New beta APK and weight-free APKs request only AndroidX internal `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (no INTERNET/ACCESS_NETWORK_STATE); no backend/HTTP/network code reintroduced. `dumpsys package` on installed final beta shows only that internal permission. No packet-level capture performed; offline proof is airplane-mode execution + manifest/APK/source/dependency checks. **[V]**

---

## I. Final effect status and remaining blockers

| Effect | Final status |
|---|---|
| `kirk` | Enabled, `available_private`, 3 embeddings unchanged (byte-preserved), validated/regression passed/visually inspected |
| `beast` | Enabled, `available_private`, 3 embeddings unchanged (byte-preserved), validated/visually inspected |
| `tamames` | Enabled, `available_private`, 1 new embedding, full-model + visual QA passed for private beta |
| `speed` | Enabled, `available_private`, 3 new embeddings (selected intended face in multi-face photos), validated/visually inspected |
| `willyrex` | Enabled, `available_private`, 5 new embeddings, validated/visually inspected |
| `netanyahu` | Enabled, `available_private`, 3 new embeddings, validated/visually inspected (lower identity/caveat) |
| `vegeta777` | Enabled, `available_private`, 1 new embedding, validated/visually inspected |
| `vinicius` | Enabled, `available_private`, 2 new embeddings (no-face source skipped), validated/visually inspected |
| `yamal` | Enabled, `available_private`, 1 new embedding, validated/visually inspected (moderate-yaw source caveat) |
| `rosalia` | Enabled, `available_private`, 1 new embedding, validated/visually inspected |
| `elonmusk` | Enabled, `available_private`, 1 new embedding, validated/visually inspected (resolution caveat) |
| `rubius` | Enabled, `available_private`, 1 new embedding, validated/visually inspected (low-res/small-face quality caveat) |
| `listo` | Enabled, `available_private`, 1 new embedding, validated/visually inspected (tiny-face quality caveat) |

**Disabled effects: 0** (all 13 passed technical/resource/integrity/full-model processing/visual QA for private beta). **Remaining limitations/blockers for future public/production readiness:** provenance/licence unresolved for all portraits (no legal clearance; private-use only); GHOST 256/source-quality visual limitations per effect above; visual QA only one authorized target per effect; no independent physical-device validation/measurements (user-reported Phase 5.3.3 only); private debug-signed APK ~410 MB requiring external bundle; no release keystore/public release; source `vinicius_0` unusable and partial-quality sources retained because remaining usable sources produced coherent private-beta results; no multi-scene/lighting/group visual sweep for newly enabled effects (Charlie 7-face group regression passed; individual new-effect multi-face/strong-profile group visual QA not separately run).

---

## J. New private beta APK and rollback

**New Phase 5.5 private beta APK (clean build, outside Git):**
- Path: `~/models/kirkify/experiments/phase5.5/apk/kirkify-all-effects-beta-phase5.5-debug.apk` (mode 600; not published)
- Size **409,663,341 B**; SHA-256 **`724fe626a6d9b798dd092ca021dad905ca83d6c09c98751cf31618d16f4613e7`**
- Package `com.ghostalex07.kirkify.debug`, versionName `0.1.0` / versionCode `1`; minSdk 26 / target 37; ABIs `arm64-v8a`, `x86_64`
- Signing: APK Signature Scheme **V2**, debug cert `CN=Android Debug`, cert SHA-256 `a3fa2b3d11f7569a07de83539e08748c20699f583f1bd147e8fccf2b5162f3c2` (debug-signed private beta only; no release signing)
- Permissions: only `com.ghostalex07.kirkify.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; no network permission/config
- Embedded private bundle: exactly 5 files — GHOST 514,902,950 B SHA `4eac2802…`, SCRFD 16,923,827 B SHA `5838f7fe…`, effect manifest 12,523 B SHA `73afa068…` (13 effects all `available_private`, total counts 26), embeddings 53,248 B SHA `557b1c15…` (Kirk first 6,144 B SHAs preserved), bundle manifest 1,190 B SHA `823ebe9c…`; no `test/`, fixture or source portraits.
- Installed/launched offline on KVM API 36 emulator: `Status: ok`, `LaunchState: COLD`, `TotalTime: 2053 ms`; Home screenshot (`qa/phase55_beta_home.png`) shows Kirk selected, Beast/Tamames and following tiles enabled with white dots (no PENDING), airplane mode, no fixture. UI Compose tests assert all 13 tiles selectable and selecting `listo` updates process label. **[V] emulator**
- Intermediate non-clean/validation APKs remain private; final private beta is the file above.

**Preserved rollback artifacts (untouched):**
- Phase 5.4 APK: `experiments/phase5.4/apk/kirkify-charlie-beast-beta-phase5.4-debug.apk` — 409,623,761 B SHA `56e4666e4b3c3142f7509de57bfcafa007f03cda6a9d6656727d0dd1d001c885`
- Phase 5.3.3 APK: `experiments/phase5.3.3/apk/kirkify-charlie-kirk-beta-phase5.3.3-debug.apk` — 409,715,476 B SHA `85a6b84b…`
- Phase 5.3.1 APK and all older private bundles also preserved. No public release/upload.

---

## K. User-reported physical POCO validation (not measured by this phase)

The user reports manually confirming that the Phase 5.3.3 app and GHOST model work correctly on the physical **POCO F7 Pro**. This is recorded strictly as **user-reported validation only**: no POCO was connected during Phase 5.5, no ADB checks/logs/screenshots were collected, and **no physical-device latency, memory, thermal, battery or visual-QA measurements are claimed or invented**. All Phase 5.5 measurements and visual QA are emulator-only (KVM-accelerated API 36 x86_64).

---

## L. Commits, push, CI and recommended next step

- **Commits on `main`:**
  - `cc7975a` — `Enable all 13 effects with Phase 5.5 bundle tests` (5 files: Phase 5.5 footer copy, new `Phase55AllEffectsInstrumentedTest`, Charlie/Beast bundle-test update, JVM repository/Compose all-13 tests).
  - `2676b1d` — `Document Phase 5.5 complete effect expansion` (3 files: new Phase 5.5 report, README status/docs index, architecture note).
  - Final verification commit records these results and CI run.
- Pushed `main` `70d8c85..2676b1d` (`2676b1d591a70d5bc4de91558ef76d04488c0d0d`) to `origin`.
- **CI run `49826695297` — SUCCESS** (Android CI `Test, lint and build`, head `2676b1d`): Gradle validation, unit tests, lint, assemble debug, assemble unsigned release and upload weight-free debug APK all passed; CI remained weight-free/offline with no private bundle/models.
- Local checks before push: 171 JVM tests / 0 failures; lint 0 errors/7 warnings; clean weight-free debug/release/androidTest builds verified with no private entries; 26 instrumented tests OK on KVM-accelerated API 36 x86_64 emulator in airplane mode (all 13 effects full-model processed/exposed visually inspected; Charlie/Beast regression passed); final private beta APK clean-built and installed/launched offline; all previous APKs/bundles preserved untouched; no private resources tracked; original web repo clean at `b0eba76`; emulator stopped; Android worktree clean at final commit; **no Phase 5.6 started**.
- **Recommended next step (Phase 5.6 not started):** private beta functionality is complete for local/personal prototype use. Next owner-authorized work should be: owner review/physical-device validation of the all-13 beta on a connected device if separately authorized; resolution of provenance/licensing, release-signing and any public-distribution privacy decisions; optional broader visual QA across more target photos/poses/groups; and optional replacement of lower-quality local sources (`rubius`, `listo`, `yamal`) if better local portraits become available. Do not start Phase 5.6 or publish private assets without explicit instruction.
