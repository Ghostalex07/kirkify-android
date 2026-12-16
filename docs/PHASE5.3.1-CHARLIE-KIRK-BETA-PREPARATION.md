# Phase 5.3.1 — Charlie Kirk Private Beta Preparation

**Date:** 2026-12-16
**Phase:** 5.3.1 — first private Kirkify Android beta preparation using only the **Kirk** effect from existing local sources. **Stopped at the end of Phase 5.3.1; no Phase 5.4, no web repo changes, no publication of private assets or APKs, and physical POCO validation was not available/required.**

**Baseline:** Android repo `~/proyectos/kirkify-android` clean at `44f80038f72a70c0263ff7006b2b3b625f39e0da` (`Record Phase 5.3 commit and CI results`); original web repo `~/proyectos/kirkify.me-main` clean/read-only at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6`. Phase 5.3.1 code/test/docs changes are committed on `main` after verification (see §L).

**Scope boundaries respected:** no new dependencies, no architecture churn, no other official effects enabled, no fake/placeholder processing, no NASA fixture substitution for Kirk, no invented embeddings, no downloads, no private models/photos/embeddings/keys/APKs committed or published, no HTTP removal in this phase.

---

## A. General result

- Verified the local Charlie Kirk source candidates, generated three real 512-d ArcFace embeddings privately with the validated Phase 5.2.2A/5.2.2B pipeline, and built two private bundles outside Git: a **clean beta bundle** (Kirk `available_private` with 3 embeddings; other 12 official effects `pending_resources`; no test fixture/test images) and a **validation bundle** (same Kirk resources + authorized test images, no fixture).
- Updated Android copy and tests so the beta build presents Kirk as selectable/on-set and keeps the other 12 official effects disabled/pending with no test-fixture card.
- **JVM unit tests:** 25 suites, **220 tests, 0 failures/errors, 0 skipped** (`./gradlew :app:testDebugUnitTest --rerun-tasks`).
- **Lint:** 0 errors, 7 pre-existing non-blocking warnings (`:app:lintDebug`).
- **Clean weight-free builds:** debug 78,709,581 B, unsigned release 30,343,045 B, androidTest 1,160,570 B; no `private-bundle`/model/photo entries. Default/CI builds remain weight-free.
- **Final private beta APK (outside Git):** `~/models/kirkify/experiments/phase5.3.1/apk/kirkify-charlie-kirk-beta-phase5.3.1-debug.apk`, 413,054,651 B, SHA-256 `5a8dee44f9281441d8128bdd93d0d0f5e6e739765cc7a52fb70a9c1e9c9dbc7e`; debug-signed V2 (`CN=Android Debug`, cert SHA-256 `a3fa2b3d11f7569a07de83539e08748c20699f583f1bd147e8fccf2b5162f3c2`); arm64-v8a + x86_64; package `com.ghostalex07.kirkify.debug` version `0.1.0` (1). **Debug-signed local beta only; no private release keystore exists in this workspace.**
- **Emulator validation (API 36 x86_64, airplane mode, no default network):** beta state/no-fixture/3-embedding test, disabled-effect typed-error test and beta UI catalog test **passed (3 tests, 0 failures, 179.4 s)** on the validation build; final clean beta APK was installed, launched and visually verified (Kirk selected/enabled, other visible effects pending, no fixture). **Full real-model inference could not be re-run in this session:** hardware KVM was unavailable (host `KVM_CREATE_VM` `errno 16`; kernel `enabling virtualization on CPUx failed`; VirtualBox VM active), and the TCG software-emulation fallback was far too slow — a real-model pipeline attempt remained inside `OrtSession.run` (SCRFD detector) after >30 minutes and was aborted. **No full-pipeline pass, result JPEG or latency measurement is claimed for this session's TCG emulator.**
- **Visual QA:** the exact Android Phase 5.3 fixture JPEG was not preserved in the AVD and a TCG re-run could not complete; visual QA was performed on the equivalent Phase 5.2.2B host reference (same models/source/target/alignment/default E_lum) and on private host renders of the three Charlie Kirk embeddings. Findings are in §D and limitations in §K. **Physical POCO validation: BLOCKED/NOT PERFORMED (not required this phase).**

---

## B. Initial state and inventory

| Item | Verified state |
|---|---|
| Android repo | clean at `44f8003`, branch `main`; Phase 5.3 commits `a63adcc`, `cb6b583`, `d1d5862` present. **[V]** |
| Original web repo | `~/proyectos/kirkify.me-main` clean/read-only at `b0eba76`; no edits; source photos read-only, not copied into Android repo. **[V]** |
| Private models | GHOST `~/models/kirkify/ghost/ghost_1_256.onnx` 514,902,950 B SHA-256 `4eac28021ae80128e9262080cf0da850e3190e41862650c9e805f9a516b3e924`; SCRFD `~/models/kirkify/experiments/phase5.2.4/assets_src/models/scrfd_10g_bnkps.onnx` 16,923,827 B SHA-256 `5838f7fe053675b1c7a08b633df49e7af5495cee0493c7dcf6697200b85b5b91`; unchanged, no downloads. **[V]** |
| Signing / emulator | no private release keystore found; debug signing keystore only; AVD `appium_api36` (API 36, x86_64, 4 GB) used locally and stopped after validation. **[V]** |
| Device | no physical POCO connected/required this phase; emulator only. **[V]** |

---

## C. Charlie Kirk source inventory, provenance and embeddings

**Selected local sources (original web repo `kirks/`, read-only):** `kirk_0.jpg`, `kirk_1.jpg`, `kirk_2.jpg`. Visual inspection confirmed all three are photographs of Charlie Kirk; all three were processed with the exact validated Phase 5.2.2A/5.2.2B pipeline (SCRFD 10G bnkps detection, InsightFace 0.2.1 five-template 224 alignment, ArcFace encoder, raw 512-d float32 embedding, no L2 normalization, no downloads). **[V]**

| Source | Size / dimensions | SHA-256 | Provenance status | Faces / pose | Eye dist | Embedding norm | Embedding SHA-256 |
|---|---|---|---|---|---|---|---|
| `kirk_0.jpg` | 3,951,927 B / 2454×3274 | `b3119f7c4bc1408fc1c236b84222521baa9af64062edf72aa0f1ec2ac7677b29` | **PARTIAL** — EXIF Artist/Copyright `Gage Skidmore`, Canon EOS 5D Mark IV, Photoshop 7, GPSInfo; no source URL/licence/model release found | 1 / pose 2 | 431.72 px | 20.592 | `2dba0caef5c51f6a3f139a4f54a4fa4892f77e593cc827ad790b9de43e0adff4` |
| `kirk_1.jpg` | 15,709 B / 474×355 | `72bfd38b17c7234f5310c9b6e68b5fe6e85c252deadb5d662b499ae936bc7075` | **UNVERIFIED** — no metadata | 1 / pose 2 | 47.26 px | 21.254 | `a93b651b32424680598395bc593c9e73037b5d8eb7e7d3f48a670e6b8f6dd514` |
| `kirk_2.jpg` | 33,741 B / 474×553 | `6aba9d78807b9c7f2e30750efab32dd26e453ed497df7fbe243acd0cefca8be1` | **UNVERIFIED** — no metadata | 1 / pose 2 | 91.39 px | 18.232 | `5a159d68e5e4c376c178d95fb173fbb13560ecdd01898eec0e9c3a9b64d438a4` |

- All three: finite 512 float32, deterministic repeat max abs diff **0.0**, single face detected; all originate from original web initial commit `a27d475`. Pairwise cosine: `kirk_0/kirk_1` 0.7969, `kirk_0/kirk_2` 0.8293, `kirk_1/kirk_2` 0.8435.
- **Rejected candidates:** desktop `charlie.png`, `charlie (copy).png`, `flancoykirk.jpg`, `tamamescharlie.png`, `charlitamames.png` were inspected and rejected (other people/historical or composite images, not clean Charlie Kirk sources). No NASA fixture embedding, synthetic embedding or invented vector was used for Kirk.
- Private diagnostics/inventory: `~/models/kirkify/experiments/phase5.3.1/logs/charlie_diag.json`, `charlie_bundle_inventory.json` (outside Git; no raw embedding values or private images in repo).
- **Provenance honesty:** this is a **private beta resource under owner instruction, not legal clearance**; no licence/model-release conclusion is claimed; do not redistribute publicly.

---

## D. Visual QA

**Status: PARTIAL / emulator result re-run blocked.** Visual QA could not inspect an exact newly generated Android Phase 5.3 fixture JPEG in this session:
- The Phase 5.3 exported photo path was recorded in `~/models/kirkify/experiments/phase5.3/logs/...fullPipeline...txt` (`Pictures/Kirkify/kirkify-result-447a10a4-...jpg`), but that file/directory no longer exists in the AVD storage (`/data/media/0/Pictures` contains only the earlier `kirkify_test_photo.jpg`), and no private copy was preserved in the Phase 5.3 experiment dir.
- The local TCG emulator rerun of `LocalPipelineInstrumentedTest#fullPipelineEndToEndOnAuthorizedPhotoWithTestFixture` extracted/verified models and loaded ONNX Runtime, but remained in `OrtSession.run` (detector) after >30 min of CPU and was aborted; no result JPEG was produced. KVM is unavailable in this session (see §A/§K).

**Performed QA (private local reference images; not committed):**
1. **Phase 5.3 fixture equivalent:** reviewed Phase 5.2.2B host reference `~/models/kirkify/experiments/phase5.2.2b/outputs/battery/frontal_jemison_williams__E_color_lum.jpg`, `...__closeup_methods.jpg`, and `...__montage.jpg`. This uses the same authorized NASA `jemison_a` source embedding, `williams_target.jpg`, SCRFD/ArcFace/GHOST models, 5-template alignment and default E_lum luminance-only blend implemented by the Android pipeline.
   - Findings: target body/hair/suit preserved; single face swapped to source identity; output is recognizable and plausible; mask/feather seam is reasonably clean around forehead/cheeks/jaw; no holes, black patches, corrupted pixels or full-frame color shift; **minor** softness and visible contrast/colour transition near jaw/chin and hair boundary, typical of E_lum; acceptable for a test-only validation fixture, not a production-quality/visual-acceptance claim.
2. **Charlie Kirk beta host sanity QA:** rendered all three Kirk embeddings onto `williams_target.jpg` privately with the same host pipeline/E_lum (`~/models/kirkify/experiments/phase5.3.1/scripts/host_qa_charlie.py`, outputs/JSON under `~/models/kirkify/experiments/phase5.3.1/visual_qa/` and `logs/host_qa_charlie.json`).
   - All three outputs finite; changed pixels 28,028–28,193; **0 pixels changed outside the mask**; cosine output embedding to source **0.8198–0.8353**, to target **0.1067–0.1311** (face moved toward Kirk identity); bbox `[363,270,525,486]`.
   - Visual findings: consistent recognizable Kirk-like face across the three embeddings on the long-haired target; target hair/body preserved; smooth blend, no holes/corruption; **minor** dark beard/stubble shadowing at jaw/neck and slight mouth/teeth softness; acceptable for a private beta test, not production polish. No new models/photos downloaded; renders are private only.
3. **Beta UI visual check:** installed the final clean beta APK on the API 36 emulator in airplane mode, launched `MainActivity` and captured private screenshots. Final screen shows Kirk tile green/selected with checkmark, Beast/Tamames and visible following tiles `PENDING`, updated honest hint copy, no test-only fixture; previous transient screen showed all `PENDING` only while first-launch model extraction was still completing. `~/models/kirkify/experiments/phase5.3.1/visual_qa/beta_main_screen3.png` (private only).

**Limitation:** exact Android JPEG pixel-level visual comparison remains pending on a KVM-capable emulator or physical device; do not claim visual acceptance from host references alone.

---

## E. Beta bundle, validation bundle and effect status

| Artifact | Location (private, outside Git) | Key facts |
|---|---|---|
| Clean beta bundle | `~/models/kirkify/phase5.3.1-charlie-kirk-beta-bundle` | Bundle manifest SHA-256 `4736b05fe3cad85bb9abe9d1ba661b0bb28cb251eef5655a4eae62ef75c0049b`; bundle version `phase5.3.1-charlie-kirk-beta-bundle`; hard-linked GHOST/SCRFD; effect manifest version `phase5.3.1-charlie-kirk-beta-1` (6,233 B, SHA `bee79f62e9e67dbb746343d936f8c98ee8be273cc62ee3625c88893d90583aae`); `effect_embeddings.bin` 6,144 B SHA `ca17b77a9f9389764f276631b4e47dc779e7e534a0ed085bbbfcf992a789eceb` = 3×512 float32-le; **no `test/` images and no `test_only_fixture`**. |
| Validation bundle | `~/models/kirkify/phase5.3.1-charlie-kirk-validation-bundle` | Same Kirk manifest/embeddings; adds 12 authorized test images; manifest SHA-256 `724ca0c04254eab3737a0e875c5d925ab70245ba680ca4ee667dd3d211171c73`; used to build the instrumented validation APK/test APK privately (`qa_apk/charlie-validation-app-debug.apk` 413,533,653 B SHA `403c15540338d28453d921423d1c10b0f23e2a51b6acb607e663c05ab13e588d`; test APK 1,205,565 B SHA `f4c923ef1663c8e0f7220cec4bd2f63d86c05f880ea57d7128866a2bdd5ab44c`). |
| Old Phase 5.3 test bundle | `~/models/kirkify/phase5.3-private-bundle` | retained unchanged for fixture regression; not used in beta APK. |

**Effect manifest:** all 13 official effects present in catalog order. **Only `kirk` is `available_private`, `isTestOnly=false`, `embeddingCount=3`**, provenance records source hashes and private-use caveat. **Other 12 (`beast`, `tamames`, `speed`, `willyrex`, `netanyahu`, `vegeta777`, `vinicius`, `yamal`, `rosalia`, `elonmusk`, `rubius`, `listo`) remain `pending_resources`, count 0, disabled.** No test-only entry.

---

## F. Code / tests changed (no production architecture change)

- `app/src/main/res/values/strings.xml` — copy updated from "authorized" effect resources to verified **private** resources; beta hint says only effects with verified private resources are selectable, unavailable official effects disabled, test-only fixture only in validation builds; About local-processing copy updated accordingly. Photo/gallery/camera/preview/progress/cancel/errors/MediaStore export flow unchanged.
- `app/src/androidTest/.../LocalPipelineInstrumentedTest.kt` — fixture-only tests skip cleanly via `assumeTrue` when `test_only_fixture` is absent (beta/clean bundles); fixture regression still runs with test bundle.
- `app/src/androidTest/.../LocalUiInstrumentedTest.kt` — dynamic bundle-aware UI assertions: fixture build branch (13 disabled + fixture badge/card) or Charlie beta branch (13 catalog tiles, only available effect enabled, Kirk enabled, no fixture badge).
- `app/src/androidTest/.../CharlieKirkBetaInstrumentedTest.kt` — new: beta status/3 embeddings/no fixture; single-face Williams + export; 7-face crew; strong-profile reject; unavailable-effect typed error; cancellation before swap.
- `app/src/test/.../PrivateEffectRepositoryTest.kt` — added 3-embedding `available_private` manifest coverage; fixed test helper ByteBuffer usage.
- `app/src/test/.../CastingScreenTest.kt` — added beta UI test `charlieKirkBetaStateEnablesOnlyKirkAndHidesTestFixture`.

No changes to HTTP seams, manifest permissions, Gradle dependencies, or pipeline engine code.

---

## G. Tests and builds (local)

- **JVM:** `./gradlew :app:testDebugUnitTest --rerun-tasks` — 25 suites, **220 tests, 0 failures/errors, 0 skipped**.
- **Lint:** `:app:lintDebug` — **0 errors, 7 non-blocking warnings** (pre-existing deprecation warnings etc.).
- **Clean default weight-free build:** `./gradlew clean :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest` — **BUILD SUCCESSFUL**. Outputs verified with `unzip -l` to contain **no** `private-bundle`, `private-models`, model, source-photo or test-image entries:
  - debug `78,709,581 B` SHA-256 `1db6acde463523a4837f9299942e8d5b5026795e0b77ece3e2aa3c06e3dc0b21`;
  - unsigned release `30,343,045 B` SHA-256 `0669ecdb1bd9fb396c9e3f18ab28802913f597ea1b44fb3cf794f4ef8b0e8205`;
  - debug androidTest `1,160,570 B` SHA-256 `3e5027e94f8c161fcd0be13edd0615afb196eb84611c7ed54c2057b7f2619d54`.
- **Note:** an incremental default build immediately after a private build produced a 413 MB sparse APK in the ignored build output (all extra bytes sampled zero-filled; no private entries/markers found) due to packaging offsets retained from removed private assets; a `clean` build produced the correct 78.7 MB weight-free debug APK. Always build default/CI artifacts from clean or CI; do not share local incremental outputs.

---

## H. Emulator validation (API 36 x86_64, airplane mode, offline)

**Environment:** AVD `appium_api36` (Android 16/API 36, x86_64, 4 GB RAM), booted via TCG because KVM failed (`KVM_CREATE_VM` errno 16; kernel `kvm: enabling virtualization on CPUx failed`; host VirtualBox VM active). Airplane mode `1`, connectivity `Active default network: none`. Emulator was stopped after validation. Heavy GMS/search/wellbeing packages were temporarily disabled on the local test AVD to make TCG usable; no repo change.

**Executed and passed — validation build** (`charlie-validation-app-debug.apk` + `charlie-validation-androidTest.apk`, bundle validation):
- `CharlieKirkBetaInstrumentedTest#betaBundleEnablesOnlyKirkWithThreeEmbeddingsAndNoTestFixture` — **PASS**: 13 official effects, only Kirk `available_private` with 3 embeddings; 12 pending; no fixture; 3 finite 512-d embeddings printed norms 20.5922 / 21.2539 / 18.2319; disabled `beast` returns `EffectUnavailable`. **[V]**
- `CharlieKirkBetaInstrumentedTest#unavailableEffectReturnsTypedErrorAndDoesNotSave` — **PASS**. **[V]**
- `LocalUiInstrumentedTest#privateBuildShowsCatalogAvailabilityHonestly` — **PASS**: beta UI shows Kirk enabled/on-set, all other 12 disabled/pending, no test-fixture badge. **[V]**
- Instrumentation summary: `Time: 179.404`, `OK (3 tests)`, log saved privately at `~/models/kirkify/experiments/phase5.3.1/logs/validation_fast_tests.txt` and `validation_logcat_relevant.txt`.

**Executed — final clean beta APK install/launch (offline):**
- `cmd package install -r -t` success; installed base.apk size matched 413,054,651 B; first launch extracted/verified GHOST/SCRFD into app files (observed 514,902,950 B + 16,923,827 B files) and then showed Kirk tile selected/enabled with checkmark, other visible official tiles `PENDING`, updated hint; captured private screenshot `visual_qa/beta_main_screen3.png`. Airplane mode remained on (`Active default network: none`). **[V] emulator**
- **Not claimed:** full pipeline processing/export/save/cancel performance on this session's emulator. Attempted fixture full-pipeline test under TCG was aborted after >30 min still in ONNX Runtime `OrtSession.run` (detector), no result JPEG/log completion. The four inference-heavy new tests (`charlieKirkProcessesAuthorizedSingleFaceAndExports`, `charlieKirkProcessesMultiFaceGroupOnOneSession`, `charlieKirkRejectsStrongProfileTargetWithoutSaving`, `cancellationBeforeSwapReturnsNoResultAndSavesNothing`) and the three fixture inference tests were therefore **not run to completion** this session; their JVM/orchestrator logic and Phase 5.3 KVM emulator results remain prior evidence only. Real-model full-pipeline execution on a KVM emulator/device remains required before shipping claims.

---

## I. Beta APK build and artifact metadata

- Built privately with `-PkirkifyPrivateBundleDir="$HOME/models/kirkify/phase5.3.1-charlie-kirk-beta-bundle"`: `./gradlew :app:assembleDebug`; copied outside repo; workspace clean/last default build weight-free.
- **Private artifact:** `~/models/kirkify/experiments/phase5.3.1/apk/kirkify-charlie-kirk-beta-phase5.3.1-debug.apk`, mode `600`, **413,054,651 B**, SHA-256 `5a8dee44f9281441d8128bdd93d0d0f5e6e739765cc7a52fb70a9c1e9c9dbc7e`.
- Package `com.ghostalex07.kirkify.debug`, versionName `0.1.0` / versionCode `1`; minSdk `26`, target/compile SDK `37`; native ABIs `arm64-v8a`, `x86_64`; permissions `android.permission.INTERNET` (inherited Phase 2) + Android dynamic-receiver permission; network security config disallows cleartext.
- Signature: APK Signature Scheme **V2 only** (v1/v3 false), `CN=Android Debug` debug certificate SHA-256 `a3fa2b3d11f7569a07de83539e08748c20699f583f1bd147e8fccf2b5162f3c2`; **not release-signed**; no private keystore committed or required.
- Embedded bundle verified (private): bundle manifest SHA `4736b05f…`; effect manifest 6,233 B SHA `bee79f62…`; embeddings 6,144 B SHA `ca17b77a…`; GHOST/SCRFD sizes and hashes unchanged; asset list contains only 5 private bundle files (`ghost_1_256.onnx`, `scrfd_10g_bnkps.onnx`, effect manifest, embeddings, bundle manifest) — **no `test/`, no test fixture**. Metadata log private `logs/beta_apk_metadata_final.txt`.
- Memory/size notes: debug APK is ~394 MiB because it embeds the two real models; runtime first-extraction writes ~532 MB model files under app-private storage (observed on emulator); this is a local debug/private beta artifact, not a publishable/public APK. No POCO latency/memory/thermal measurements were made or required this phase.

---

## J. Offline proof and HTTP cleanup assessment

**Offline behavior:** the beta local processing path (effect manifest/embedding load, model extraction/verification, local pipeline and result storage/export) has **no HTTP/OkHttp/ServerConfig/URL references** (`grep` over `core/face`, `core/inference`, `core/processing`, `data/processing`, `domain/processing`, `domain/model` found none). The validation tests and beta install/launch ran with airplane mode `1` and `Active default network: none`; no backend configured (default release/debug ServerConfig has no server URL). Airplane-mode runs prove absence of network dependency for the exercised paths, not a packet capture.

**Remaining HTTP references (left untouched, deferred to dedicated R7 cleanup per prior architecture decision):**
- Manifest: `android.permission.INTERNET`, `networkSecurityConfig` (cleartext false); `app/build.gradle.kts`: `okhttp` implementation + MockWebServer test dependency.
- `core/network/{HttpClientFactory,CallAwait}.kt`, `core/server/ServerConfig.kt`, `data/remote/{KirkifyApi, mapper/ResponseMappers}.kt`, `data/repository/HttpUploadRepository.kt` + `HttpBackendStatusRepository`, domain `UploadRepository`/`BackendStatusRepository`, `AppContainer` legacy lazy wiring + `HttpClientFactory.create` in `DefaultAppContainer`, `KirkifyApplication` ServerConfig, `AboutScreen` `BackendBlock`/serverConfig display, strings/tests.
- **Assessment:** beta does **not** require HTTP/backend; the local flow only uses `effectRepository`, `localPhotoProcessor`, `resultStore`, `resultExporter`. Removing HTTP now would touch DI/config/manifest/tests and add risk with no beta benefit; defer to R7/R6 cleanup. Render/About backend status block remains visible only on About; no network call is made by local processing. Documented as remaining risk/cleanup item, not a blocker for local private beta.

---

## K. Limitations, risks, and POCO status

1. **Physical POCO validation: BLOCKED / NOT PERFORMED / NOT REQUIRED this phase.** No physical device was connected or used; no POCO latency/memory/thermal/manual UI claims are made. Prior Phase 5.2.4/5.2.5 POCO numbers remain reference only. Emulator-only flow was used as instructed.
2. **KVM unavailable in this session:** TCG software emulation is orders of magnitude slower for real ONNX models; full pipeline instrumented runs (fixture/Charlie single-face, group, strong-profile, cancellation) did not complete and are not claimed as passed. Fast state/repository/UI tests and clean APK launch did pass. Re-run `:app:connectedDebugAndroidTest` with the validation/private bundle on a KVM-capable emulator or device before broader distribution/testing, and perform exact Android JPEG visual QA then.
3. **Visual QA:** exact Android fixture/Charlie JPEG not visually inspected this session; host reference renders reviewed and documented in §D. No production-quality or identity-accuracy claim.
4. **Provenance/licensing:** Charlie Kirk beta embeddings are private-use only under owner instruction; `kirk_0` PARTIAL EXIF hint only, `kirk_1/2` UNVERIFIED; not legal clearance; no public/commercial redistribution. Private models retain their documented caveats; no downloads occurred.
5. **Private beta scope:** debug-signed, ~394 MiB, local/private only; no publication; only Kirk enabled; other 12 disabled; `test_only_fixture` excluded from beta bundle; test bundle/validation bundle and APK/QA images remain outside Git.
6. **HTTP/INTERNET remains:** per R7 deferral, manifest `INTERNET`, OkHttp dependency/seams and About backend block remain; no HTTP call is part of local processing; future final cleanup should remove/re-verify offline/no-INTERNET build.
7. **Local incremental packaging caveat:** always run `clean` for weight-free default/CI APKs; a post-private incremental default build left sparse zero padding in the ignored output (no private entries found), while the clean build is 78.7 MB with no private entries.
8. **First-launch behavior:** app extracts/verifies 529 MiB models on first effect load, which on TCG took ~2 min and briefly showed all effects as pending until load finished; expected behavior on normal hardware is much faster but first-use latency/storage must be noted for beta testers.

---

## L. Commits, push, CI and clean state

- `4c6b541` — `Prepare Charlie Kirk private beta flow and tests` (6 files: strings copy and beta/JVM/instrumented tests including new `CharlieKirkBetaInstrumentedTest`).
- `e5e06d8` — `Document Phase 5.3.1 Charlie Kirk private beta preparation` (Phase 5.3.1 report + README status/doc index).
- Pushed `main` `44f8003..e5e06d8` (`e5e06d836c0efaf89b3eb12a4ad984d32f233c06`) to `origin`; original web repo untouched/clean; no private models/photos/embeddings/bundles/keys/APKs committed.
- **CI run `49787764478` — SUCCESS** (Android CI, `Test, lint and build` 2m56s, job `153387171747`, head `e5e06d8`): Gradle validation, unit tests, lint, assemble debug, assemble unsigned release and upload weight-free debug APK all passed. CI builds from clean without a private bundle and contains no private assets.
- Local checks before push: JVM 220/0 failures, lint 0 errors, clean weight-free debug/release/androidTest builds verified, private beta APK built and validated offline on emulator as described. A later docs-only commit records these results and is verified by its own CI run; emulator stopped; Android repo worktree clean at final commit.

---

## M. Final status summary

| Area | Status |
|---|---|
| Charlie Kirk local sources & 3 embeddings | **DONE** (private; deterministic; provenance recorded; 2 UNVERIFIED, 1 PARTIAL) |
| Clean beta bundle / effect manifest | **DONE** (`kirk available_private` count 3; 12 pending; no fixture/images) |
| Validation bundle (same Kirk + authorized test images) | **DONE** (private; tests passed fast subset) |
| UI copy/tests for beta | **DONE** (JVM 220 pass; beta UI/state instrumented 3 tests pass) |
| Full emulator real-model pipeline / exact JPEG visual QA | **BLOCKED on this session** (no KVM; TCG too slow; old result not preserved; host reference visual QA documented) |
| Private debug beta APK | **DONE locally** (413,054,651 B, SHA `5a8dee44…`, debug V2 signed, arm64+x86_64, clean bundle embedded, installed/launched offline) |
| HTTP cleanup | **DEFERRED to R7**; local flow verified independent of HTTP; remaining refs documented |
| Physical POCO validation | **BLOCKED / NOT PERFORMED / NOT REQUIRED this phase** |
| Docs / commit / push / CI | **DONE** (see §L and final report); stop before Phase 5.4 |
