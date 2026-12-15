# Architecture

Kirkify is a single-module Android app. The module is intentionally small; the
internal packages are separated so Phase 2 can add transport and photo work
without turning the UI into a junk drawer.

## Runtime shape

```text
MainActivity
  └─ KirkifyTheme
      └─ KirkifyApp (Navigation Compose)
          ├─ CastingRoute ── CastingViewModel ── EffectCatalog
          │     └─ CastingScreen (contact sheet, selected card, CTA)
          └─ AboutRoute ── ServerConfig (typed, from BuildConfig)
```

- `MainActivity` installs the Android 12+ splash, enables edge-to-edge and hosts
  Compose. There is no XML view layer.
- `KirkifyApplication` lazily creates `AppContainer`, the manual dependency
  container.
- Navigation uses two string routes (`home`, `about`) in one `NavHost`. About
  pops back to Home; system back is handled by Navigation Compose.
- State is a `StateFlow<CastingUiState>` exposed by `CastingViewModel` and
  collected with `collectAsStateWithLifecycle`. One-shot notices use a buffered
  `Channel`, so they survive configuration changes without replaying forever.

## Package map

```text
com.ghostalex07.kirkify
├─ core/
│  ├─ designsystem/   Color, Type, Theme, StudioBackground, custom Canvas glyphs
│  ├─ server/         ServerEnvironment, ServerEndpoint, ServerConfig validation
│  └─ di/             AppContainer (manual DI)
├─ domain/
│  ├─ model/          Effect, EffectCatalog, PhotoDraft, ResultId, ProcessingState
│  ├─ photo/          PhotoPreparer seam (no implementation in Phase 1)
│  └─ repository/     UploadRepository, UploadOutcome, UploadErrorCode seams
├─ data/              reserved for Phase 2 transport (empty in Phase 1)
└─ presentation/
   ├─ casting/        CastingScreen, CastingRoute, CastingViewModel
   ├─ about/          AboutRoute (privacy, credits, backend status)
   └─ navigation/     KirkifyApp + route constants
```

`data/` is deliberately empty: adding an interface-only repository there would
imply a transport choice (OkHttp vs. Ktor) before Phase 2 makes it. The domain
interfaces already fix the boundary.

## Effect catalog

`EffectCatalog.all` is the single source of truth for IDs, order and labels:

```text
kirk, beast, tamames, speed, willyrex, netanyahu, vegeta777,
vinicius, yamal, rosalia, elonmusk, rubius, listo
```

The order and IDs mirror the web backend contract and are covered by a test.
Labels may be human-friendly (`Lamine Yamal`, `Rosalía`, `Elon Musk`,
`El Rubius`); IDs must never drift. `CastingViewModel` canonicalises selections
through `EffectCatalog.find`, so a forged label cannot reach a future upload.

Tile artwork is generated in Compose by `FaceMark`: an abstract arch, eyes and
mouth, varied deterministically by catalog index. It is not a portrait and does
not reuse web thumbnails. See `docs/decisions/0002-effect-artwork-and-assets.md`.

## UI state model

`ProcessingState` defines every state the product will need:

| State | Phase 1 reachable | Purpose |
|---|---|---|
| `Idle` | yes | Catalog browsing, no photo selected |
| `PreparingImage` | no | Decode/transcode/downscale |
| `Preview` | no | Photo chosen, ready to upload |
| `Uploading` | no | Multipart upload with progress |
| `Processing` | no | Server-side face swap in flight |
| `Result` | no | Opaque result handle for a cached image |
| `Error` | no | Mapped failure with retryability |
| `Offline` | no | No network |
| `BackendUnavailable` | no | 503/warming/unconfigured backend |

Phase 1 has no setter for `processingState`, so no UI path can fake progress or a
result. Tests assert that every action leaves the state at `Idle`.

## Server configuration

`ServerConfig` is parsed once from `BuildConfig`:

| Build | `SERVER_ENVIRONMENT` | `SERVER_BASE_URL` |
|---|---|---|
| debug | `development` | `http://10.0.2.2:3000/` (emulator loopback only) |
| release | `production` | `""` — unconfigured |

Rules enforced by `ServerConfig.parseEndpoint`:

- absolute HTTP(S) URL, host required, no query/fragment;
- production rejects cleartext HTTP;
- development allows cleartext only for `localhost`, `127.0.0.1`, `::1` and
  `10.0.2.2`;
- unknown environment values fail closed to production;
- the normalized base URL always ends with `/`.

The release URL is intentionally absent. An independent backend is supplied at
build time later (for example with a Gradle property or CI secret) and no
production host is invented or committed. The About screen displays the parsed
status honestly.

## Security and privacy posture

- Manifest requests `INTERNET` plus AndroidX's auto-generated
  `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; no storage, camera, location,
  microphone, contacts or notification permission.
- Release network security config permits no cleartext and trusts only system CAs.
  Debug overlays cleartext for loopback hosts only.
- `allowBackup="false"` plus backup/data-extraction rules exclude all app files.
- No analytics, ads, crash reporting, accounts or third-party SDKs.
- No photo data exists in this phase; future temp files must stay in app-private
  cache and be deleted in `finally` blocks (already a project convention).
- The app never logs file paths, content URIs, image bytes or result URLs.

## Seams for later phases

| Seam | Location | Phase |
|---|---|---|
| Upload request/response | `domain/repository/UploadRepository.kt` | 2 |
| Photo decode/HEIC/downscale | `domain/photo/PhotoPreparer.kt` | 3 |
| Picker/camera UI | Gallery/Camera actions (deferred) | 3 |
| State transitions/progress/cancel | `ProcessingState` + ViewModel | 4 |
| Result cache/save/share | `ResultId` / future repository | 5 |
| Backend URL | `BuildConfig` + `ServerConfig` | before networking |

Phase 2 should add an OkHttp implementation in `data/remote`, DTOs in
`data/remote/dto`, and wire it through `AppContainer`. It must not expose
transport types to `domain` or `presentation`.

## Testing layers

| Layer | Tests |
|---|---|
| Domain | catalog order/IDs/uniqueness/labels; unknown ID rejection |
| Config | HTTPS policy, loopback-only cleartext, normalization, fail-closed env |
| ViewModel | initial state, all 13 selections, canonicalisation, deferred actions |
| Manifest | version/label, permissions, backup flag, adaptive icon |
| Compose UI | all tiles, selection semantics, CTA callbacks, touch targets, About copy |
| Navigation | Home → About via button, back button, system back, snackbar |
| Device smoke (local) | launch, Home → About → back, deferred photo message |

Compose tests run on Robolectric (JVM) with native graphics, so CI needs no
emulator. Instrumented device tests remain a Phase 6/7 task.
