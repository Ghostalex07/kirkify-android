# Phase 5.8 — Holistic UX/UI Redesign, Responsive Experience & Product Review

**Date:** 2026-12-16
**Phase:** 5.8 — full review of the Android product from a first-time user perspective, prioritized audit, and a justified Compose UX/UI/responsive/accessibility/share/result redesign. No Phase 5.9 started; no model/embedding/inference-pipeline changes; no original web repository changes; no public APK publication; no network/backend/Internet reintroduced.

## Outcome

- **UX/UI redesign implemented on the real native app** while preserving all 13 effects, gallery/camera, preview, local processing, cancellation, typed errors, save/export, offline/no-network/no-backend guarantees and prior tests.
- **Feature-first workflow:** on an idle screen the photo CTA now appears immediately after a compact hero (`01 — Start with a photo`), with effect selection as the second step (`02 — Pick your cast`); when a photo flow is active, the hero collapses and the preview/processing/result workspace surfaces directly under the brand header.
- **Responsive/adaptive layout:** centered max widths, 640dp+ two-pane layout (workflow left / cast selection right), 2/3/4/5-column effect grid depending on width/font scale, stacked photo sources on narrow/large-font layouts, safe areas without double horizontal cutout insets in landscape, and large-font text that scales without clipping.
- **Accessibility & design-system pass:** constrained spacing/radius/elevation/layout tokens, capped display headlines under large font scale, contrast fixes for small labels, explicit 48dp text-action touch targets, heading/radio semantics preserved/added, TalkBack service bound and traversing the app, and verified semantics/labels/touch targets.
- **New safe local Share result flow:** `AndroidResultSharer` shares the current app-private result JPEG through the Android share sheet using the existing FileProvider with a temporary read grant and `ClipData`; no network permission, upload, backend or new dependency. Saved to app-private files only and exposed only while the user invokes Share.
- **Result/effect state fix:** changing effect after a completed result or local error now cancels any save job, deletes the stale result file, resets save status, and returns to Preview of the current photo with the new casting selected.
- **New private beta APK built and verified** (all 13 effects embedded, no test images) at `~/models/kirkify/experiments/phase5.8/apk/kirkify-all-effects-beta-phase5.8-debug.apk`; prior Phase 5.5 reference APK and private bundles remain untouched outside Git.
- Physical POCO F7 Pro validation remains **PENDING / NOT PERFORMED**; emulator-only validation is reported below, and a concrete manual POCO checklist is provided.

---

## A. Initial and final state

| Item | Initial state (Phase 5.8 entry) | Final state |
|---|---|---|
| Android repo | `~/proyectos/kirkify-android`, branch `main`, clean at `0288da1` (`Record Phase 5.6 commit and CI results`) | Phase 5.8 commits `2a57706` (implementation) and `20291e2` (docs) pushed `origin/main`; GitHub Actions Android CI run **`49871509617` SUCCESS** on `20291e2`; clean worktree (follow-up record commit pushed and CI verified) |
| Original web repo | `/home/vaca/proyectos/kirkify.me-main` clean/read-only at `b0eba76` | Untouched; only read-only `.better-web-ui.md` design context used |
| JVM tests | 22 suites / 171 tests / 0 failures | **23 suites / 177 tests / 0 failures** (171 preserved + 6 new; assertions strengthened, none deleted/weakened) |
| Instrumented tests | `OK (32 tests)` | **`OK (33 tests)`**, Time 295 s on KVM API 36 x86_64 emulator in airplane mode (final validation APK/test; new `Phase58UiInstrumentedTest` + all prior suites) |
| Lint | 0 errors / 7 warnings | **0 errors / 8 warnings** (new informational `core-ktx` newer-version warning; fixed unused-resource warning; no new lint errors) |
| Weight-free builds | debug/release/androidTest passed | **clean weight-free debug/release/androidTest builds pass**; hashes below |
| Reference private APK (Phase 5.5) | `~/models/kirkify/experiments/phase5.5/apk/kirkify-all-effects-beta-phase5.5-debug.apk`, 409,663,341 B, SHA-256 `724fe626a6d9b798dd092ca021dad905ca83d6c09c98751cf31618d16f4613e7` | **Preserved untouched; SHA-256 and size unchanged** |
| Private bundles | `~/models/kirkify/phase5.5-all-effects-beta-bundle` (manifest SHA `823ebe9c…`, effect manifest `73afa068…`, embeddings `557b1c15…`) and validation bundle | **Preserved unchanged**; no weights/test images/embeddings added to Git or CI |
| New private beta APK | None for 5.8 | `~/models/kirkify/experiments/phase5.8/apk/kirkify-all-effects-beta-phase5.8-debug.apk`, **409,752,407 B**, SHA-256 **`e956eef4c54ee4515eeca5dd5041189c0c8a1a0bd76679f2aedee26c78a5e6d5`** |
| Physical POCO | Not attached in Phase 5.6/5.8 | **Not attached / not measured**; manual checklist below; user-reported earlier Phase 5.3.3 success remains user-reported only |
| CI | Previous Phase 5.6 run `49836313535` SUCCESS on `0288da1` | Phase 5.8 Android CI run **`49871509617` SUCCESS** on `20291e2` (unit tests, lint, debug, release unsigned, upload debug APK); record-commit run verified |

---

## B. Prioritized audit and design decisions

### Audit findings (first-time user perspective, baseline screenshots + code/tests)

**Critical / high-impact usability**
1. **Workflow buried below brand content and the effect grid.** Baseline home was one long scroll: 64sp hero, 13-effect grid (5 rows of 3), selected-effect card, then the photo workspace/CTA. On 360x800 the user had to scroll past the catalog to discover the primary “Choose a photo” action.
2. **Share was listed in the validation flows but absent from the app.** Only gallery save existed; there was no safe local share sheet/FileProvider results path.
3. **Stale result after changing casting.** Changing the selected effect after a completed result kept the old result visible and labeled with the new effect; changing effect after a local error/save state also needed a clean transition back to Preview.

**Important responsive / accessibility issues**
4. **Large font stress.** Fixed tiny tile labels (7–8.5sp), fixed-height buttons/source cards, three-column tiles with long names, and uncapped 64sp display headline caused crowding/word breaks at 320dp and 1.3/1.5 font scale.
5. **No tablet/landscape adaptation.** No max width or two-pane layout; landscape showed a single tall stack. The explicit horizontal `safeDrawing` inset padding also duplicated the Scaffold's horizontal insets, shifting/contracting landscape content beside the display cutout.
6. **Contrast gaps.** Small CTA footnote/hints (`Ink` at 52–55% over `Cream` ≈ 3.73–4.11:1) and selected tile ID (`Ink` at 58% over `Lime` ≈ 4.42:1) were under 4.5:1; unavailable-effect text was heavily dimmed.
7. **About reading width/scale.** About hero was uncapped at large font scale and had no reading max width; footer still said Phase 5.5.

**Visual polish / consistency**
8. Spacing, radii and elevation were ad hoc literals; preview eyebrow string was unused; pending tile text used a hard-coded `PENDING` 7sp literal.
9. Global identity was already strong (warm dark studio/contact-sheet, cream paper, lime selection/primary, coral errors, Bricolage display) and was **preserved**, not replaced with a generic Material template.

### Operating model applied

- **Feature first:** primary photo action first on idle; active photo workspace first while processing/result is on screen; effect catalog remains a clear second step and stays visible beside the workflow on wide layouts.
- **Hierarchy:** strong display headline is compact and capped; cream paper CTA carries the primary action; selected casting uses lime fill + check glyph; errors use coral containers with typed copy.
- **Constrained systems:** added `KirkifyDimens.kt` with `KirkifySpacing` (4/8/12/16/20/28/36/48dp), `KirkifyRadius` (12/18/24dp/pill), `KirkifyElevation` (none/selected 8dp) and `KirkifyLayout` (48dp minimum touch target, 680dp reading, 760dp home, 640dp two-pane breakpoint, 840dp expanded). Typography keeps Bricolage; added `cappedDisplayStyle` so brand display text remains proportional at 1.3/1.5 font scales while body/label text still scales fully.
- **Personality through concrete levers:** warm studio backdrop, cream `01 — Start with a photo` paper card, lime-on-ink selected casting, numbered contact-sheet tiles, Bricolage headlines, and the existing face glyphs; no new assets, no fake preview photos, no new dependencies.
- **Polish last:** normalized card radii, button heights, pending badge copy, preview “READY TO PROCESS” eyebrow, CTA footnote contrast and section hierarchy after the flow was fixed.

---

## C. Implemented changes

### Production UI/UX
- **`CastingScreen.kt`**
  - Feature-first ordering: header → compact hero (idle) → photo workspace when active (hero hidden during preparing/preview/processing/completed/error so the workflow sits under the header) → photo CTA → selected effect card → effect picker → local processing notice → footer. Two-pane at `>= 640dp`: left column workflow/CTA, right column selected casting + picker + notice/footer.
  - Centered responsive content with horizontal padding 16dp on narrow widths and 20dp otherwise; max home width 760dp (1120dp content bound for two-pane), reading max width 680dp on About; removed duplicate horizontal `safeDrawing` padding so landscape cutout/navigation insets apply once.
  - Hero headline uses `cappedDisplayStyle(displayMedium, 42sp/50sp)`; meta pills wrap to two rows at `fontScale >= 1.3`.
  - Photo CTA: compact paper card, `heightIn(min=58dp)` button, Gallery/Camera source cards stack below 270dp content width or at `fontScale >= 1.3`, otherwise side-by-side; source cards use `heightIn(min=64dp)` with wrapping hints; footnote/hints contrast raised to `Ink` 70% on cream (6.82:1).
  - Effect picker: adaptive 2/3/4/5 columns (2 below 300dp or `fontScale >= 1.25`, 4 at >=560dp, 5 at >=840dp); tiles min 128dp high, 44dp face mark, readable wrapping names/IDs, pending short badge string instead of 7sp literal, disabled tiles at 82% opacity with `CreamDim` names and readable pending badge; selected ID contrast raised to `Ink` 68% on lime (6.16:1).
  - Preview card adds “READY TO PROCESS” eyebrow and keeps `Process with X`, caption and choose-another action; process/result cards use `heightIn` minimums (54dp), result adds **Share result** (secondary ink surface, 54dp min) beside Save result, and text actions (`choose another`, `cancel processing`, `try again`) use explicit 48dp minimum height.
  - All existing test tags/labels/contracts preserved; all 13 effects remain selectable with radio semantics/selected/pending state descriptions.
- **`AboutScreen.kt`**: centered max reading width 680dp, responsive padding, capped About hero, footer updated to Phase 5.8, duplicate horizontal inset removed.
- **`KirkifyDimens.kt`** (new, `core/designsystem`): spacing/radius/elevation/layout tokens.
- **`Type.kt`**: `cappedDisplayStyle` helper using current font scale and line-height ratio.
- **`strings.xml`**: step numbering `01 — Start with a photo` / `02 — Pick your cast`, `READY TO PROCESS`, short pending badge, share/chooser/unavailable strings, footer `Phase 5.8`. All copy remains local/offline; no fake claims.
- **Design context**: `/home/vaca/proyectos/kirkify.me-main/.better-web-ui.md` (read-only) informed the warm late-night casting-booth/contact-sheet direction; existing app visual system retained.

### Share flow (local, no network)
- **`AndroidResultSharer.kt`** (new, `data/processing`): checks result file exists, obtains `${packageName}.fileprovider` URI for the existing app-private `files/results/` file via `FileProvider`, launches `Intent.ACTION_SEND` (`image/jpeg`, `EXTRA_STREAM`, `ClipData`, `FLAG_GRANT_READ_URI_PERMISSION`) inside `Intent.createChooser`; adds `FLAG_ACTIVITY_NEW_TASK` when context is not an Activity; returns false on missing file/`ActivityNotFoundException`/`IllegalArgumentException`/`SecurityException`.
- **`file_paths.xml`**: added `<files-path name="results" path="results/" />` (app-private `filesDir/results`). Existing camera cache path unchanged. Provider remains non-exported and temporary-grant only.
- **Casting screen/route**: completed ResultCard exposes Share result; route calls `AndroidResultSharer` with the current completed result and shows the existing `share_result_unavailable` string via Toast if no target can receive it. No storage or network permission added.
- **`CastingViewModel.kt`**: `onEffectSelected` now cancels any active save job, deletes the stale local result, clears `currentResult`, resets `resultSaveState`, and transitions Completed/LocalError to Preview(currentPhoto) or Idle while still ignoring selection during `LocalProcessing`.

### Tests added/updated
- **JVM (177 tests / 23 suites, all passing)**
  - `CastingViewModelTest`: changing effect after completion discards stale result (`res-1`) and returns to Preview; changing effect after local error returns to Preview with the new casting; save state reset. All existing tests preserved.
  - `CastingScreenTest`: share button rendered/clickable in completed result (alongside save/choose another); 1.5 font-scale test verifying all 13 effects exist and photo actions remain enabled/at least 48dp; deterministic preview decode via new `LocalPhotoPreviewDecodeDispatcher` seam (`Dispatchers.Unconfined` in JVM UI tests; production default unchanged `Dispatchers.Default`); existing touch/target/large-font/navigation assertions strengthened, none weakened.
  - `AboutScreenTest`: 1.5 font-scale readability/scroll test.
  - `AndroidResultSharerTest` (new): missing file returns false without launching share sheet; existing private result launches chooser with `ACTION_SEND`, `image/jpeg`, read grant, `ClipData` and FileProvider result URI (clears FileProvider static cache for Robolectric isolation).
  - No test deleted; existing assertions retained.
- **Instrumented (33 tests, all passing on final validation APK)**
  - `Phase58UiInstrumentedTest` (new): completed result exposes Share result/Save result and all 13 effects at 1.5 font scale; callbacks wired; effect selection updates; primary photo action remains enabled/reachable.
  - All prior instrumented suites rerun including `Phase56ExtendedQaInstrumentedTest` (all-13 effects × authorized targets multi-face/occlusion/rotation/errors/cancellation/export), `Phase55AllEffectsInstrumentedTest`, `CharlieKirkBetaInstrumentedTest`, `LocalUiInstrumentedTest`, `PhotoPreparerInstrumentedTest`, `AppSmokeTest`, etc.
- **Seam note:** `LocalPhotoPreviewDecodeDispatcher` is an internal CompositionLocal in `CastingScreen.kt` only to make Robolectric bitmap-decode synchronization deterministic; it does not alter production behavior (default `Dispatchers.Default`).

---

## D. Responsive and functional verification (emulator, KVM API 36 x86_64, airplane mode)

Emulator: `appium_api36`, KVM, API 36 Google APIs x86_64, airplane mode `1`, `Active default network: none` (see `logs/offline_evidence.txt`). Validation build used the Phase 5.5 all-effects validation bundle for tests; final beta APK smoke used the beta bundle with all 13 effects and no test images.

### Layout matrix (portrait unless noted; `wm size`/`wm density`/`font_scale`/rotation on emulator)

| Target | Effective size / scale | Result | Screenshot (private) |
|---|---|---|---|
| Default phone | 720x1600 @320dpi = 360x800dp, font 1.0 | CTA visible on first screen after compact hero; Gallery/Camera side-by-side; effect grid 3 columns; selected card/effects below; no clipping | `after/default_home_top.png`, `default_home_mid1/2/bottom.png`, `final_beta_home_top/mid.png`; before: `before/default_home_*.png` |
| Small phone | 640x1280 @320dpi = 320x640dp, font 1.0 | Sources stack; 3-column grid switches to readable 2 columns (<300dp content width); no overflow/cut-off text; all controls reachable by scroll | `after/small320_home_top.png`, `small320_home_mid.png`, `small320_home_mid2.png`; before: `before/small320_home_*.png` |
| Large phone | 822x1782 @320dpi = 411x891dp | Single centered column; content fills comfortably; CTA and casting hierarchy clear | `after/std411_home_top.png`; before: `before/std411_home_top.png` |
| 600dp tablet | 1200x1920 @320dpi = 600x960dp | Centered single column constrained by max width; no stretched line lengths; CTA/cast visible | `after/tablet600_home_top.png`, `tablet600_home_mid.png`; before: `before/tablet600_home_*.png` |
| 840dp expanded tablet | 1680x1920 @320dpi = 840x960dp | **Two-pane**: workflow/CTA left, selected casting + 5-column/adaptive picker right; balanced hierarchy | `after/tablet840_home_top.png`, `tablet840_home_mid.png` |
| Landscape phone | rotation 1 = 1600x720px = 800x360dp (display cutout left inset 136px), font 1.0 | **Two-pane**, cutout respected once (initial duplicate-inset bug fixed), all content reachable by scroll | `after/landscape_home.png`; before: `before/landscape_home.png` (and debug captures `landscape_debug*.png`) |
| Large font portrait 1.3 | 360x800dp, font_scale 1.3 | Meta pills wrap to two rows; effect tiles switch to 2 columns so names do not break mid-word; sources stack; body scales; actions remain reachable | `after/font130_home_top.png`, `font130_home_mid.png` |
| Large font portrait 1.5 | 360x800dp, font_scale 1.5 | Capped display headline; 2-row meta pills; 2-column tiles; stacked sources; readable labels, no clipped/unusable controls | `after/font150_home_top.png`, `font150_home_mid.png`; before: `before/font150_home_*.png` |
| Landscape + font 1.3 | landscape, font_scale 1.3 | Two-pane remains usable; headline/body scale without overflow; content scrollable | `after/landscape_font130_home.png` |
| About | default portrait + large font (JVM/matrix) | Centered 680dp reading width, capped headline, version/privacy/credits readable, Phase 5.8 footer | `after/default_about_top.png`, `default_about_mid.png`, `default_about_mid2.png`, `default_about_bottom.png`; before: `before/default_about_*.png` |

### Full flows exercised on emulator (airplane mode, validation app, then final beta APK smoke)
1. **Open/photo picker/preview:** picker opened, target selected, prepared 960×1200 JPEG preview shown with metadata, privacy note and `Process with Kirk` button visible without scrolling (`after/flow_picker.png`, `flow_preview_kirk.png`).
2. **Processing + cancellation:** processing card showed “Processing locally / Detecting faces…” and Cancel processing; tapping Cancel returned to Preview with same photo (`after/flow_processing.png`, `flow_cancelled_preview.png`).
3. **Result:** Kirk result shown with counts `1 detected · 1 swapped · 0 rejected`, Save result + Share result visible (`after/flow_result_kirk.png`).
4. **Share:** Share result opened Android share sheet with image preview/thumbnail and available targets; Back returned to result (`after/flow_share_chooser.png`, `flow_share_back_result.png`).
5. **Change effect after result:** selected late effect Listo from the grid; stale result disappeared and app returned to Preview with `Process with Listo` (`after/flow_preview_listo.png`).
6. **Process late effect + save:** processed Listo, got result `960 × 1200 · listo` and saved to `Pictures/Kirkify/kirkify-result-…jpg`; Save status `Saved` and path displayed (`after/flow_result_listo.png`, `flow_result_listo_saved.png`).
7. **About/back:** About opened from header, scrolled through version/privacy/what-works/credits, back works (`default_about_*.png`, JVM/instrumented navigation tests).
8. **Final beta APK smoke:** installed final beta APK (`e956eef4…`) with all 13 private resources and no test images, cleared data, launched, confirmed selected casting card `ON SET` and effects `Kirk/Beast/Tamames`; selected the pushed authorized target and processed Kirk to result in 3 polls (`after/final_beta_home_top.png`, `final_beta_home_mid.png`, `final_beta_result_kirk.png`).
9. **All 13 effects:** full final instrumented run `OK (33 tests)` re-executed `Phase56ExtendedQaInstrumentedTest` and `Phase55AllEffectsInstrumentedTest` against the final validation APK (all-13 availability; 117 extended target runs + edits/cancellation/export assertions across all 13 effects); UI JVM/instrumented tests confirm all 13 effects selectable/functional; no model/embedding/inference files changed.

No visual clipping/overlap or unusable controls were observed in the inspected after screenshots. The initial landscape capture exposed a real duplicate-safe-inset bug (content offset/width below two-pane threshold); it was fixed in source, rebuilt, and re-captured in `landscape_home.png`/`landscape_font130_home.png`.

---

## E. Accessibility verification

- **Semantics/labels:** effect tiles use selectable `Role.RadioButton` with `contentDescription` “<name>, effect N of 13” and `stateDescription` Selected/Not selected/PENDING RESOURCES; selected card exposes status/name/ID; About/Home headlines and About sections use `heading()` semantics; gallery/camera/about/back controls have content descriptions; preview/result images have descriptive content descriptions and loading/failure states; buttons carry visible text labels. UI hierarchy dump of final beta confirmed `About Kirkify`, `Kirk, effect 1 of 13`, `Beast, effect 2 of 13`, `Tamames, effect 3 of 13`, `ON SET` and result counts; saved at `logs/final_beta_a11y_dump.txt`.
- **TalkBack:** enabled `com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService` on the emulator (`touchExplorationEnabled=true`, service bound with feedback types spoken/haptic/audible) and launched the app; TalkBack bound to the app client and emitted utterances from the app labels — log shows `text:"Kirkify"` and `text:"About Kirkify"` (with accessibility focus/haptic metadata). The emulator's TTS engine was not initialized (`TTS is not ready`), so live spoken audio was not ear-verified; semantics and traversal evidence is recorded in `logs/accessibility_talkback_verify.txt`. TalkBack was disabled again after the check.
- **Touch targets:** About icon 48dp, About back 48dp, Choose a photo minimum 58dp, Gallery/Camera source cards minimum 64dp, Process/Save/Share minimum 54dp, effect tiles min 128dp, preview/result text actions (Choose another/Cancel processing/Try again) explicit `sizeIn(minHeight=48dp)`; JVM Compose assertions cover 48dp minimums for about/choose and 1.5 font-scale reachability; instrumented Phase 58 test clicks share/save and selects all 13 effects at 1.5 scale.
- **Large font:** verified at font scale 1.3 and 1.5 on emulator (`font130_*`, `font150_*`) and in JVM/instrumented tests, with capped display, 2-row meta pills, 2-column tiles, stacked sources and flexible heights.
- **Contrast (WCAG relative luminance):** core palette ratios: Cream/Ink 16.26:1, CreamDim/Ink 10.38:1, Sand/Ink 6.54:1, Sand/InkRaised 6.18:1, Lime/Ink 15.07:1, Coral/Ink 7.27:1, Ink/Cream 16.26:1, Ink/Lime 15.07:1. Fixed small-text alpha failures: CTA footnote and source hints now `Ink` 70% over Cream = **6.82:1** (was 3.73/4.11); selected tile ID `Ink` 68% over Lime = **6.16:1** (was 4.42); unavailable tiles use `CreamDim` text and readable pending badge at 82% alpha (effective ≥4.55:1 / 6.94:1).
- **Motion/privacy:** no new motion system; existing short tile press/selection/crossfade animations unchanged; no analytics/ads/network permission added.

---

## F. Tests, builds and regression evidence

### JVM + lint (final source)
- `./gradlew :app:testDebugUnitTest :app:lintDebug --rerun-tasks`: **BUILD SUCCESSFUL**; **177 tests / 23 suites / 0 failures / 0 skipped**; lint **0 errors / 8 warnings**.
- Final warning list: newer `core-ktx` 1.20.0 available (new informational), newer ONNX Runtime 1.32.0 available (pinned intentionally), `local_result_counts` plural candidate, ChromeOS x86_64 ABI warning (intentional release arm64-only), four `UsableSpace` suggestions in model stores/repository (unchanged legacy warnings). The previous unused `photo_preview_eyebrow` warning was fixed by using the string in the preview header.
- Logs: `~/models/kirkify/experiments/phase5.8/logs/final_jvm_lint_rerun_pass.log` (passing rerun) and supporting logs.

### Instrumented (final validation build)
- `adb shell am instrument -w -r com.ghostalex07.kirkify.debug.test/androidx.test.runner.AndroidJUnitRunner` on KVM API 36 x86_64 in airplane mode: **`OK (33 tests)`**, Time **295**; log `logs/instrumented_phase58_final.log`, logcat `logs/instrumented_phase58_final_logcat.txt`.
- New `Phase58UiInstrumentedTest` passed; 4 JUnit-assumption skips in fixture-only tests remain expected in private validation builds; all Phase 56 extended model/effect tests passed.

### Weight-free builds (CI style, no private bundle)
- Clean weight-free `assembleDebug`, `assembleRelease`, `assembleDebugAndroidTest` passed; hashes (final build outputs):
  - debug: `fafefbb68ae2309dda3e634c559ccbe5b20c1b3cba936acbf6b0a62c56013e23`
  - release unsigned: `2002e545ff3218216f0194925c48c8cfaab249b19e80c3cdb39918987c7568a9`
  - androidTest: `6a4f921b0c595f33dac7bdceb7232988daeb8eadd8f94f05a6e6c32fa59eb162`
- Weight-free debug/release/androidTest contain no model weights/private bundle/test images; CI remains weight-free.

### Regression check
- No changes to `core/inference`, `core/face`, `core/processing`, `domain/processing`, `data/processing` inference classes beyond the new share helper (`AndroidResultSharer.kt`), or private bundles.
- No new Gradle dependencies; no model/embedding/SCRFD/GHOST inference changes; no backend/network code or permissions.
- Existing 171 JVM tests and 32 instrumented tests preserved and passing; all 13 effects remain enabled in the all-effects beta bundle and were validated by the rerun extended suite.
- Resource cleanup paths unchanged: camera/temp prepared/result temp deletion, cancellation, orphan cleanup, FileProvider camera path preserved; share uses read-only grant on existing result file and does not copy or upload it.

---

## G. New private APK and artifact hashes

| Artifact | Path (all private/outside Git) | Size / SHA-256 / verification |
|---|---|---|
| **Phase 5.8 beta APK** | `~/models/kirkify/experiments/phase5.8/apk/kirkify-all-effects-beta-phase5.8-debug.apk` | **409,752,407 B**; SHA-256 **`e956eef4c54ee4515eeca5dd5041189c0c8a1a0bd76679f2aedee26c78a5e6d5`**; package `com.ghostalex07.kirkify.debug`, versionName `0.1.0` / versionCode `1`; minSdk 26 / target 37 / compileSdk 37; ABIs `arm64-v8a` + `x86_64`; V2 debug-signed, cert SHA-256 `a3fa2b3d11f7569a07de83539e08748c20699f583f1bd147e8fccf2b5162f3c2` (same debug key as reference); only permission `com.ghostalex07.kirkify.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (no INTERNET/CAMERA/storage); FileProvider `com.ghostalex07.kirkify.debug.fileprovider` non-exported with temporary grants; embedded 5 private bundle assets: manifest SHA `823ebe9cee2adc0b7baa429dc839054f95cc5a722c18049f10cc40052a7a6848`, effect manifest SHA `73afa0684ca25d469f16516c241e9f93d0d78710a5671897995a1a156418f42f`, embeddings SHA `557b1c1523d89dae4605a9f810c801a954122c1cb6a7e41e235f407e464f24e9`, GHOST/SCRFD models; **0 test assets**; share strings present.
| Validation app APK | `~/models/kirkify/experiments/phase5.8/apk/validation-app-debug.apk` | 412,462,442 B; SHA-256 `aacc0196f8ea8d807963faf553108fa3c8fb84213b90804c869440a137843d2d` |
| Validation test APK | `~/models/kirkify/experiments/phase5.8/apk/validation-androidTest.apk` | 1,206,499 B; SHA-256 `0c1959ec6bc4096c3d2f0c1e1d3212865c6db4c5ccebb434c0614593f88b2ee6` |
| Weight-free androidTest copy | `~/models/kirkify/experiments/phase5.8/apk/weightfree-androidTest.apk` | 1,205,594 B; SHA-256 `6a4f921b0c595f33dac7bdceb7232988daeb8eadd8f94f05a6e6c32fa59eb162` |
| Reference Phase 5.5 APK | `~/models/kirkify/experiments/phase5.5/apk/kirkify-all-effects-beta-phase5.5-debug.apk` | 409,663,341 B; SHA-256 `724fe626a6d9b798dd092ca021dad905ca83d6c09c98751cf31618d16f4613e7` — **untouched** |
| Phase 5.5 beta/validation bundles | `~/models/kirkify/phase5.5-all-effects-beta-bundle`, `~/models/kirkify/phase5.5-all-effects-validation-bundle` | Preserved unchanged; no additions to bundle, Git or CI |
| Verification/log evidence | `~/models/kirkify/experiments/phase5.8/logs/apk_final_verification.txt`, `phase58_apk_hashes.txt`, `offline_evidence.txt`, `accessibility_talkback_verify.txt`, `instrumented_phase58_final.log`, `final_jvm_lint_rerun_pass.log`, `final_weightfree_builds.log` | Private outside Git |

No APK or private assets were published; no private resources were added to the public repository.

---

## H. Screenshot and evidence index (private paths)

- **Before (reference Phase 5.5 APK):** `~/models/kirkify/experiments/phase5.8/qa/before/`
  - `default_home_top.png`, `default_home_mid1.png`, `default_home_mid2.png`, `default_home_mid3.png`, `default_home_bottom.png`
  - `default_about_top.png`, `default_about_mid.png`
  - `small320_home_top.png`, `small320_home_mid.png`, `std411_home_top.png`, `tablet600_home_top.png`, `tablet600_home_mid.png`, `landscape_home.png`, `font150_home_top.png`, `font150_home_mid.png`, `default_preview.png`, `default_result.png`, `picker_with_target.png`, `picker_with_target2.png`
- **After (Phase 5.8 validation/current layout + final beta smoke):** `~/models/kirkify/experiments/phase5.8/qa/after/`
  - Home/layout: `default_home_top.png`, `default_home_mid1.png`, `default_home_mid2.png`, `default_home_mid3.png`, `default_home_bottom.png`, `small320_home_top.png`, `small320_home_mid.png`, `small320_home_mid2.png`, `std411_home_top.png`, `tablet600_home_top.png`, `tablet600_home_mid.png`, `tablet840_home_top.png`, `tablet840_home_mid.png`, `landscape_home.png`, `landscape_font130_home.png`, `landscape_debug_scroll.png`
  - Font scale: `font130_home_top.png`, `font130_home_mid.png`, `font150_home_top.png`, `font150_home_mid.png`
  - Flows: `flow_picker.png`, `flow_preview_kirk.png`, `flow_processing.png`, `flow_cancelled_preview.png`, `flow_result_kirk.png`, `flow_share_chooser.png`, `flow_share_back_result.png`, `flow_preview_listo.png`, `flow_result_listo.png`, `flow_result_listo_saved.png`
  - About: `default_about_top.png`, `default_about_mid.png`, `default_about_mid2.png`, `default_about_bottom.png`
  - Final beta APK smoke: `final_beta_home_top.png`, `final_beta_home_mid.png`, `final_beta_result_kirk.png`
- **Logs:** `~/models/kirkify/experiments/phase5.8/logs/` (full list in section G; includes offline airplane mode evidence, APK cert/bundle verification, TalkBack verification, final JVM/lint/instrumented/build logs, hashes).
- All screenshots/logs/APKs are private on the host, chmod 600 where applicable, outside Git.

---

## I. Remaining limitations / honest notes

- **Physical POCO F7 Pro:** not attached/available; no physical install, performance, thermal, camera/gallery or share validation was claimed or invented. User-reported earlier Phase 5.3.3 app+GHOST result remains user-reported only.
- **Emulator TTS:** TalkBack service was bound and generated app-label utterances, but the emulator TTS engine was not initialized, so audible spoken output was not ear-verified; semantics/labels and traversal were verified via Compose tests and accessibility/UI hierarchy logs.
- **Share receipt:** the Android share chooser and `ACTION_SEND` contract/grant were verified by JUnit Robolectric test and on-emulator share sheet preview; actual delivery into a third-party target (e.g. Messages/Drive upload) was not performed and remains a manual check. Sharing is available for the current in-session result while its private result file exists; saved results in `Pictures/Kirkify` can be shared from the gallery.
- **Local processing behavior/quality:** GHOST 256/SCRFD pipeline, embeddings, all 13 effect resources, quality caveats and per-effect visual findings are unchanged from Phase 5.5/5.6; no inference improvement was attempted in this UX phase.
- **Form factors:** phone/tablet AVD sizes and orientations were emulated; foldables, ChromeOS, physical landscape cutouts beyond the emulator's cutout spec, and RTL locales were not separately tested. Existing English copy only.
- **No Phase 5.9 started; no further private publication or backend work performed.**

---

## J. Manual POCO F7 Pro checklist (physical validation pending)

1. Install the new private APK from `~/models/kirkify/experiments/phase5.8/apk/kirkify-all-effects-beta-phase5.8-debug.apk` over adb; verify package/version `0.1.0 (1)`, no INTERNET/CAMERA/storage permission in app info, and that old Phase 5.5 APK remains available for rollback.
2. Enable airplane mode (or confirm no network on device); launch app; confirm warm studio identity, `01 — Start with a photo` near the top, `ON SET / Kirk` selected, and all 13 castings visible/selectable after scrolling.
3. Tap `Choose a photo` / Gallery: pick a real photo; confirm preview metadata, `Process with Kirk`, no upload/network; repeat with Camera capture (rotated/portrait and landscape), confirm temp capture cleanup and permission-free capture.
4. Select Kirk, process; observe stage progress; run a second processing and tap Cancel processing mid-run; confirm return to Preview with no crash/stale result.
5. Re-process; confirm result preview/counts/warnings; tap `Share result` and verify share sheet opens with a temporary image preview; choose a local target and verify receipt (do not upload private photos to cloud unless intended).
6. Save result; verify `Pictures/Kirkify/kirkify-result-<id>.jpg` appears in Photos and opens; confirm no duplicate/temp files.
7. After a completed result, tap another late effect (e.g. Listo); confirm stale result disappears, app returns to Preview with `Process with Listo`, and processing produces a new Listo result; confirm Save resets status.
8. Rotate portrait/landscape (including display cutout side) and repeat preview/result; verify two-pane/scroll behavior, no clipped buttons, text or image, and safe-area spacing.
9. Set display font size to large (≈1.3/1.5), repeat home/preview/result/About; verify no clipped labels, controls remain reachable, effect names readable, and CTA/source cards stack gracefully.
10. Enable TalkBack; swipe through header/About, CTA, photo sources, effect tiles/selected state, preview/process/cancel/save/share/result and About sections; verify spoken labels/roles/state and that double-tap activation works. Confirm play/pause not applicable.
11. Record startup/processing latency, memory/PSS, device temperature/battery behavior, any ANR/crash/camera/gallery quirk and share-target receipt in a private Phase 5.8 follow-up note; attach device model/build and screenshots outside Git.
12. Confirm offline/no-network operation throughout (no backend/network permission or traffic), no private assets committed to Git, and stop before starting Phase 5.9.
