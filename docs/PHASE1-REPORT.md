# Phase 1 report — native Android foundation

**Date:** 2026-12-15
**Version:** 0.1.0 (versionCode 1)
**Package:** `com.ghostalex07.kirkify` (debug: `.debug` suffix)
**Verdict:** PASS for the Phase 1 scope. Photo selection, upload and processing
are intentionally absent and are not claimed to work.

## What was built

A single-module Kotlin/Compose app with a warm dark studio identity:

- **Home / Casting** — all 13 official effects in catalog order
  (`kirk`, `beast`, `tamames`, `speed`, `willyrex`, `netanyahu`, `vegeta777`,
  `vinicius`, `yamal`, `rosalia`, `elonmusk`, `rubius`, `listo`) as a visual
  contact sheet with a clear selected state, a selected-effect card, a primary
  “Choose a photo” action, and Gallery/Camera actions.
- **Truthful deferred actions** — every photo action shows
  “Photo selection arrives in a later phase. Nothing was uploaded.” No progress,
  result or fake image is produced. A remote-processing notice is visible.
- **About / Privacy** — app identity, version, credit lines, Bricolage OFL
  notice, asset-rights statement, permission/backup/privacy statements, and the
  parsed backend status (unconfigured in release).
- **Navigation Compose** — Home ↔ About, toolbar back, system back, no duplicate
  destinations on repeated taps.
- **Design system** — dark-only Material 3 theme on `#0f0d0a`, cream/sand
  surfaces, lime and coral accents, Bricolage Grotesque display type, procedural
  abstract face marks, subtle entrance motion, edge-to-edge with insets.
- **Launcher/splash** — adaptive icon with foreground, background and
  monochrome layers, legacy PNG densities, Android 12+ splash.
- **State model** — `Idle`, `PreparingImage`, `Preview`, `Uploading`,
  `Processing`, `Result`, `Error`, `Offline`, `BackendUnavailable`. Only `Idle`
  is reachable: the ViewModel exposes no transition that could fake progress.
- **Config** — typed `ServerConfig` with development/production separation.
  Release ships `SERVER_BASE_URL=""` (unconfigured); debug uses
  `http://10.0.2.2:3000/` only. No Fly.io files, URLs, tokens or dependencies.

## Toolchain (verified 2026-12-15)

| Item | Version |
|---|---|
| JDK | OpenJDK 21.0.13.1 |
| Gradle wrapper | 9.9.4 (SHA-256 pinned) |
| Android Gradle Plugin | 9.5.3 |
| Kotlin / Compose compiler plugin | 2.5.0 |
| Compose BOM | 2026.12.00 (UI 1.13.1, Material 3 1.5.0) |
| Navigation Compose | 2.10.2 |
| compileSdk / targetSdk / minSdk | 37.2 / 37 / 26 |
| Build tools | 37.0.0 |

## Verification performed

All commands run from the repository root on 2026-12-15.

```text
./gradlew :app:testDebugUnitTest
  BUILD SUCCESSFUL — 39 tests, 0 failures:
    ServerConfigTest              8
    EffectCatalogTest             6
    CastingViewModelTest          6
    AboutScreenTest               5
    CastingScreenTest             7
    NavigationTest                3
    AppManifestTest               4

./gradlew :app:lintDebug
  BUILD SUCCESSFUL — lint report: "No issues found."

./gradlew :app:assembleDebug :app:assembleRelease
  BUILD SUCCESSFUL
  app/build/outputs/apk/debug/app-debug.apk             14,468,670 bytes
  app/build/outputs/apk/release/app-release-unsigned.apk 1,445,093 bytes

./gradlew :app:connectedDebugAndroidTest
  BUILD SUCCESSFUL — 2 tests, 0 failures on emulator API 36 (Android 16)
```

APK inspection with `aapt2`/`apksigner`:

- release: `com.ghostalex07.kirkify`, versionCode 1, versionName 0.1.0,
  minSdk 26, targetSdk 37, label “Kirkify”;
- declared permissions: `INTERNET` plus AndroidX's internal
  `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` — no camera, storage, location,
  microphone, contacts or notifications;
- `allowBackup=false`, backup/data-extraction rules exclude app data;
- release network security config: `cleartextTrafficPermitted=false`, system
  trust anchors only; debug overlay allows cleartext for loopback hosts only;
- release APK rejects installation because it is **unsigned** (`apksigner
  verify` fails as expected); debug APK is signed with the Android debug key;
- no model weights, no audio, no third-party portraits in the APK.

A local emulator smoke run (API 36, Pixel 7) installed the debug APK, launched
Home, opened About, returned with both toolbar and system back, and showed the
deferred-photo snackbar. Screenshots were reviewed for layout, clipping and
contrast.

## Tests added

- `EffectCatalogTest` — exact 13 IDs/order/labels, uniqueness, unknown rejection.
- `ServerConfigTest` — HTTPS policy, loopback-only debug cleartext, URL
  normalization, fail-closed environment parsing.
- `CastingViewModelTest` — initial `Idle`, all 13 selections canonicalised,
  deferred actions emit events and never change state.
- `AboutScreenTest` — identity/version, honest unconfigured backend copy,
  privacy and credits content.
- `CastingScreenTest` — all 13 tiles, selection semantics, primary CTA callback,
  photo actions, touch targets, remote-processing notice.
- `NavigationTest` — Home → About, toolbar back, system back, snackbar.
- `AppManifestTest` — version/label, permission set, backup flag, adaptive icon.
- `AppSmokeTest` (device) — launch, navigation round trip, deferred message.

Compose UI tests run on Robolectric with native graphics, so CI needs no
emulator. Lint is enforced in CI. The device smoke test is local-only.

## CI

`.github/workflows/ci.yml` runs on push/PR to `main` and manual dispatch:
checkout, Gradle wrapper validation, Temurin JDK 21, Android SDK platform 37.2
and build-tools 37.0.0, Gradle validation, unit tests, lint, debug assembly,
unsigned release assembly, and upload of the debug APK artifact (14 days).
Permissions are read-only; there are no deploy steps, secrets or backend
providers.

## Deliberate limitations

- No picker, camera, image preparation, upload, progress, cancel, result, save
  or share. These are Phase 2–5.
- No backend is contacted. There is no production URL, and release is
  unconfigured until one is supplied at build time.
- Release is unsigned. Signing belongs to the owner in Phase 7; no key exists
  in the repository.
- No analytics, ads, crash reporting, accounts or third-party SDKs.
- No tablet-specific layout beyond responsive sizing; no landscape-specific
  composition. Phase 6 can evaluate.
- No instrumented tests in CI (no emulator), no performance/macrobenchmark
  suite, no screenshot/golden tests yet.
- Effect tiles are original abstract artwork, not licensed portraits. If better
  licensed artwork appears, only `FaceMark` changes.

## Phase 2 entry points

`UploadRepository`, `PhotoPreparer`, `ProcessingState`, `ResultId`,
`AppContainer` and `ServerConfig` already mark the boundaries. Phase 2 should
add transport in `data/remote` behind `UploadRepository`, keep DTOs out of
`domain`, and wire the base URL through the typed config without committing a
production host.
