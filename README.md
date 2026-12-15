# Kirkify for Android

Kirkify for Android is a native Android app built with Kotlin, Jetpack Compose
and Material 3. It presents 13 original effects in a warm dark studio interface
and is architected for integration with an independent Kirkify backend: remote
processing is planned, and the project is being delivered in phases.

**Status: Phase 2 — backend communication layer (0.1.0).** Phase 1 delivered
the effect catalog, selection, navigation, About/Privacy screen, theming and
build pipeline. Phase 2 adds a production HTTP layer (OkHttp, typed DTOs,
mappers, repositories, error model, timeouts and cancellation tests) ready for
an independent backend. The UI still cannot pick or upload a photo — that is
Phase 3/4 work — so this build does not fake a result, and the About screen
states when no server is configured.

## What works today

- All 13 official effects (`kirk`, `beast`, `tamames`, `speed`, `willyrex`,
  `netanyahu`, `vegeta777`, `vinicius`, `yamal`, `rosalia`, `elonmusk`,
  `rubius`, `listo`) in a visual contact sheet, with clear selection and
  accessible radio semantics.
- Home/Casting and About/Privacy with Navigation Compose, back handling and the
  honest "not configured" backend status.
- Custom Material 3 theme, Bricolage Grotesque typography, adaptive + monochrome
  launcher icon, Android 12+ splash, edge-to-edge layout.
- Truthful deferred photo actions: tapping Gallery, Camera or “Choose a photo”
  explains that photo selection arrives in a later phase. Nothing is uploaded.
- Phase 2 HTTP layer against the verified web contract: multipart
  `POST /api/upload` (`image`, optional `effect`), `GET /healthz`, typed
  kotlinx.serialization DTOs, domain mappers, mapped errors, configured
  timeouts, cancellation and debug-only safe logging. See
  [docs/architecture.md](docs/architecture.md) and
  [docs/backend-contract.md](docs/backend-contract.md).
- 84 JVM tests (including MockWebServer HTTP tests, mapper tests, manifest and
  network-security tests, Robolectric Compose UI tests and navigation), lint
  clean, debug and unsigned release builds passing locally.

## Not in this phase

Photo picker, camera, URI handling, HEIC conversion/downscaling, upload UI and
progress, cancellation UI, results, save/share, caching, accounts and
analytics. See `docs/PHASE2-REPORT.md` for the Phase 2 boundary.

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

- [docs/architecture.md](docs/architecture.md) — structure, HTTP layer, state model, seams
- [docs/backend-contract.md](docs/backend-contract.md) — verified backend contract vs proposals
- [docs/building.md](docs/building.md) — build, test, install, CI, signing
- [docs/PHASE2-REPORT.md](docs/PHASE2-REPORT.md) — Phase 2 work and verification
- [docs/PHASE1-REPORT.md](docs/PHASE1-REPORT.md) — Phase 1 foundation report (unchanged)
- [docs/decisions/](docs/decisions/) — ADRs for the main choices
- [docs/PHASE0-REPORT.md](docs/PHASE0-REPORT.md) — original audit (unchanged)

## Backend

Processing is planned to run remotely on an independent HTTPS backend. This
repository contains no hosting-provider configuration, no deployment tokens and
**no Fly.io dependency, URL or tooling**. Release builds deliberately ship with
an empty base URL, which the typed `ServerConfig` reports as unconfigured until
an independent backend is supplied at build time with
`-PkirkifyServerUrl=https://...`. The app cannot send photos while unconfigured.

## Credits and asset rights

- Typeface: [Bricolage Grotesque](https://github.com/google/fonts/tree/main/ofl/bricolagegrotesque)
  by Mathieu Triay, SIL Open Font License 1.1. The license ships at
  `app/src/main/assets/licenses/OFL-BricolageGrotesque.txt`.
- Framework: Kotlin, Jetpack Compose, AndroidX and Material 3 (Apache 2.0).
- HTTP/JSON: OkHttp and Okio (Apache 2.0), kotlinx.serialization (Apache 2.0);
  MockWebServer is test-only (Apache 2.0). See [NOTICE.md](NOTICE.md).
- Effect tile artwork is original typographic/geometric artwork created for this
  project. No third-party portraits, source-face photos, model weights or audio
  are bundled.
- The original Kirkify web project is MIT licensed, © 2025 Dylan Oonk. This repo
  reuses only the effect identifiers and product vocabulary, not its image assets.

Kirkify is an unofficial fan project. Effect labels name public figures for
identification only and do not imply endorsement.
