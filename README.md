# Kirkify for Android

Native Android studio for putting one of thirteen Kirkify castings on a photo.
Kotlin, Jetpack Compose and Material 3, built around a warm dark studio identity
rather than a default Material app.

**Status: Phase 1 — foundation (0.1.0).** The casting catalog, selection,
navigation, About/Privacy screen, theming and build pipeline are real. Photo
selection, upload and processing are intentionally **not implemented yet**, so
this build cannot produce a result and does not pretend to.

## What works today

- All 13 official effects (`kirk`, `beast`, `tamames`, `speed`, `willyrex`,
  `netanyahu`, `vegeta777`, `vinicius`, `yamal`, `rosalia`, `elonmusk`,
  `rubius`, `listo`) in a visual contact sheet.
- Clear selected state, selected-effect card, accessible radio semantics.
- Home/Casting and About/Privacy with working Navigation Compose and back handling.
- Custom Material 3 theme, Bricolage Grotesque typography, adaptive + monochrome
  launcher icon, Android 12+ splash, edge-to-edge layout.
- Truthful deferred actions: tapping Gallery, Camera or “Choose a photo” explains
  that photo selection arrives in a later phase. Nothing is uploaded.
- Unit, ViewModel, manifest, navigation and Robolectric Compose UI tests; lint and
  debug/release builds pass locally.

## Not in this phase

Photo picker, camera, HEIC conversion, upload transport, progress, results,
save/share, caching, accounts and analytics. See `docs/PHASE1-REPORT.md`.

## Requirements

- JDK 21 (Gradle runs on 21; bytecode targets Java 17)
- Android SDK platform 37.2 and build-tools 37.0.0
- No global Gradle installation: the wrapper pins Gradle 9.9.4

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
Full instructions, backend configuration and signing notes live in
[docs/building.md](docs/building.md).

## Documentation

- [docs/architecture.md](docs/architecture.md) — structure, state model, seams
- [docs/building.md](docs/building.md) — build, test, install, CI, signing
- [docs/PHASE1-REPORT.md](docs/PHASE1-REPORT.md) — what was done and verified
- [docs/decisions/](docs/decisions/) — ADRs for the main choices
- [docs/PHASE0-REPORT.md](docs/PHASE0-REPORT.md) — original audit (unchanged)

## Backend

Processing will run on an independent HTTPS backend. This repository contains no
hosting provider configuration, no deployment tokens and **no Fly.io dependency**.
Release builds deliberately ship with an empty base URL, which the typed
`ServerConfig` reports as unconfigured until a URL is supplied at build time.

## Credits and asset rights

- Typeface: [Bricolage Grotesque](https://github.com/google/fonts/tree/main/ofl/bricolagegrotesque)
  by Mathieu Triay, SIL Open Font License 1.1. The license ships at
  `app/src/main/assets/licenses/OFL-BricolageGrotesque.txt`.
- Framework: Kotlin, Jetpack Compose, AndroidX and Material 3 (Apache 2.0).
- Effect tile artwork is original typographic/geometric artwork created for this
  project. No third-party portraits, source-face photos, model weights or audio
  are bundled.
- The original Kirkify web project is MIT licensed, © 2025 Dylan Oonk. This repo
  reuses only the effect identifiers and product vocabulary, not its image assets.

Kirkify is an unofficial fan project. Effect labels name public figures for
identification only and do not imply endorsement.
