# Phase 0 — Android Audit & Engineering Plan

**Project:** Kirkify.me (current web brand: Facemix) → Android app name **Kirkify**
**Original repository:** [Ghostalex07/kirkify.me](https://github.com/Ghostalex07/kirkify.me)
**Android repository:** [Ghostalex07/kirkify-android](https://github.com/Ghostalex07/kirkify-android)
**Target package:** `com.ghostalex07.kirkify`
**Phase:** 0 — audit and planning only; no Android implementation
**Date:** 2026-12-15

**Evidence labels:** **[V]** verified from repository inspection or recorded test output; **[H]** hypothesis; **[R]** recommendation; **[D]** pending decision.

## 1. Executive summary

- **[V]** The product is a Node.js/Express 5 server (`server.js`, `src/`) serving a vanilla HTML/CSS/JS frontend (`public/`) and one processing endpoint, `POST /api/upload`. It supervises a persistent Python 3.11 worker (`kirkifier.py`) using InsightFace (`buffalo_l`), `inswapper_128.onnx`, OpenCV and Pillow.
- **[V]** It supports 13 effects: `kirk`, `beast`, `tamames`, `speed`, `willyrex`, `netanyahu`, `vegeta777`, `vinicius`, `yamal`, `rosalia`, `elonmusk`, `rubius`, `listo`.
- **[V]** There is no authentication or account system. Results are protected by unguessable UUID filenames and deleted after approximately one hour.
- **[V]** The frontend has no build step, framework, Web Workers, WebAssembly, WebGL, camera API, or service worker. It supports gallery file picking, client-side HEIC→JPEG conversion, preview, an effect deck, before/after comparison, URL sharing and anchor-based download.
- **[V]** The backend accepts JPEG/PNG/WebP only. HEIC is converted only in the browser; a native Android client must transcode HEIC/HEIF to JPEG before upload.
- **[V]** The product has naming drift: package/README/UI say Facemix, Docker uses `kirkify.me`, Fly uses `facemix-studio`, the page says “8 faces on set” while 13 effects exist, and the brief requests **Kirkify**.
- **[V]** The Fly.io app `facemix-studio` is reported suspended (no payment card). The repository cannot provide a working APK flow without a live backend; hosting is an open decision.
- **[R]** Recommended architecture: **native Android client in Kotlin + Jetpack Compose**, keeping the existing Express/Python backend as the processing service. Do not port InsightFace to Android during Phases 1–7.
- **[R]** A plain WebView wrapper is rejected: it would still need native file chooser, camera, storage, share, download, permissions and HEVC/HEIF work, and would not deliver the requested Android-native experience.
- **[R]** Estimated effort for Phases 1–7: **19–33 engineer-days** (roughly 4–7 weeks for one engineer), excluding backend hosting/ops and legal review.

## 2. Repository state and detected stack

| Area | Finding |
|---|---|
| Branch / commit | `main` at `b0eba76df9042b8adf60354ac1fd3e9a444d7ac6` **[V]** |
| Visibility | Public as of 2026-12-15, changed from private on the owner’s instruction. The original tree was not modified. **[V]** |
| Node | `engines.node >=20`; `.nvmrc` 24; CI/Docker use Node 24 **[V]** |
| Runtime npm deps | `express ^5.3.0`, `multer ^2.5.0` **[V]** |
| Dev npm deps | `eslint ^9.39.5`, `@eslint/js ^9.39.5`, `globals ^15.15.0` **[V]** |
| Python | 3.11; pinned requirements **[V]** |
| Python packages | numpy 1.26.4, opencv-python-headless 4.11.0.86, onnxruntime 1.19.2, onnx 1.23.2, insightface 0.7.3, scipy 1.17.1, albumentations 2.0.8, Pillow 10.4.0 **[V]** |
| Models | `buffalo_l` detector/recognizer; `inswapper_128.onnx`; downloaded at image build time, inswapper SHA pinned **[V]** |
| Frontend | Vanilla HTML/CSS/JS; self-hosted Bricolage font; no bundler **[V]** |
| Effects | 13 effect directories / 27 source JPEGs / 13 thumbnails **[V]** |
| Audio | `bg.mp3` + 3 tracks in `public/audio/`; README notes YouTube-sourced rights caveat **[V]** |
| Tests | `node:test` suite; latest recorded project run: **79/79 pass**, lint and Python compile pass. Not re-run during this Phase 0 read-only audit. **[V/R]** |
| Android code | None in the original repository **[V]** |
| Android toolchain observed | Java 21.0.13.1, Android SDK at `/home/vaca/Android/Sdk`, `adb`, `sdkmanager`, Node 24.18, `npx`; no `gradle` on PATH, so use a Gradle wrapper or Capacitor-generated wrapper. No emulator/device audit was performed. **[V]** |

### Repository map

```text
kirkify.me-main/
├─ server.js                 # config, engine, Express, cleanup, signals
├─ src/
│  ├─ app.js                 # Express app factory
│  ├─ config.js              # env parsing/validation
│  ├─ engine.js              # persistent Python child, JSON-lines protocol
│  ├─ errors.js              # AppError + central error handler
│  ├─ maintenance.js         # temp/output retention cleanup
│  ├─ upload-gate.js         # readiness and concurrency gate
│  ├─ routes/{health,upload}.js
│  ├─ middleware/{security,upload,rate-limit,request-context}.js
│  └─ lib/{image-type,filename}.js
├─ kirkifier.py              # InsightFace worker
├─ public/                   # index, privacy, 404, 500, script, style, effects, audio
├─ kirks/ … vinicius/, listo/ # source face images for 13 effects
├─ test/                     # node:test suite + fake engine
├─ Dockerfile, docker-compose.yml, fly.toml
└─ .github/workflows/{ci.yml,fly-deploy.yml}
```

**Architectural drift:** the effect catalog is duplicated in HTML cards, hidden select, JS `EFFECTS`/labels, Express allow-list and prefix mapping, Python loaders/dispatch, source directories and thumbnails. Adding an effect requires touching all layers. **Error responses** are human-message-only (`{success:false,error}`); there is no machine-readable `code`. **Timeout settings** are inconsistent: browser 45 s, Node request 60 s, worker default 30 s, Fly env 60 s.

## 3. Current architecture

```mermaid
flowchart LR
  B[Browser: public/ vanilla JS] -->|POST /api/upload multipart image + effect| E[Express 5]
  E --> MW[security + request context]
  MW --> RL[in-memory rate limiter]
  RL --> GATE[upload gate]
  GATE --> MUL[multer disk temp]
  MUL --> R[src/routes/upload.js]
  R -->|JSON line stdin| EN[KirkEngine]
  EN -->|spawn/supervise| PY[kirkifier.py]
  PY --> DET[buffalo_l]
  PY --> SWAP[inswapper_128.onnx + source faces]
  PY --> OUT[(uploads/output)]
  EN -->|JSON line stdout| R
  R -->|outputPath| B
  B -->|GET /uploads/output/...| E
  CLEAN[maintenance every 10 min] --> TEMP
  CLEAN --> OUT
```

- Express is the composition root boundary: `server.js` starts the app, engine and cleanup; `src/app.js` is testable without listening.
- The Python worker handles one job at a time. Startup handshake is `{"status":"ready"}`; success is `{"status":"ok","request_id":"..."}`; failures return `{"error":"CODE","request_id":"..."}`.
- `server.js` restarts the worker with bounded exponential backoff; the engine keeps a timed-out job’s pending slot until a hard grace, then kills an unresponsive worker.
- Rate limiting and upload gates are in-memory per Node process. They do not survive restarts and are not shared across replicas.

## 4. Complete image-processing flow

1. **Select** — hidden `<input type="file">` opened by the dropzone; `accept` includes JPEG, PNG, WebP, HEIC, HEIF and extensions. Desktop drag/drop also exists.
2. **Client validation** — MIME/extension, non-empty, ≤10 MB.
3. **HEIC conversion** — `new Image()` + canvas, longest side ≤3000 px, JPEG quality 0.92; converted file rechecked against 10 MB.
4. **Preview** — object URL, filename and size.
5. **Upload** — `FormData` with `image` and `effect`, `POST /api/upload`, `Accept: application/json`, `AbortController`, 45 s timeout.
6. **Server gates** — security headers, request ID, rate limit (10/min per IP, IPv6 /64), upload gate (engine ready, pending <4, active uploads <8, per-IP active <2), multer limits.
7. **Route validation** — magic-byte JPEG/PNG/WebP, effect allow-list, output prefix, `outputPath = uploads/output/<prefix>_<uuid>.jpg`.
8. **Worker** — JSON line with request ID, target path, output path, effect; UUID and path-confinement validation; effect-specific source faces.
9. **Image limits** — header pixel check (`MAX_IMAGE_PIXELS`, default 30M), decode, downscale to `MAX_OUTPUT_SIDE` (default 3000), detect up to `MAX_FACES` (default 10).
10. **Swap** — one random source face for the effect is applied to every detected face with `paste_back=True`; output JPEG is written.
11. **Response** — `{success:true, outputPath, originalName}`.
12. **Cleanup** — temp deleted in `finally`; failed outputs deleted; timeout outputs have a 60 s grace; maintenance removes temp/output older than one hour every 10 min.
13. **Result UI** — validates `outputPath`, before/after slider, download link/name, share URL, reswap/new-image.
14. **Share/download** — anchor `download` for the result; `navigator.share({url})` or clipboard fallback. The image file itself is not shared.

## 5. Internal and external dependencies

- **Node runtime:** Express 5, multer 2, `node:test`, `node:fs`, `node:crypto`, `node:child_process`, `node:readline`. No database.
- **Python runtime:** InsightFace, ONNX Runtime CPU, OpenCV headless, Pillow, NumPy, SciPy, Albumentations, ONNX.
- **Model artifacts:** `buffalo_l` under `INSIGHTFACE_HOME`; `inswapper_128.onnx`; build-time download and SHA verification.
- **Docker:** multi-stage build, non-root `node`, read-only root, uploads volume, 4 GB memory limit, pids limit 256, dropped capabilities.
- **Hosting:** Fly config (`facemix-studio`, `lhr`, 4 GB / 2 shared CPUs, `min_machines_running = 0`, HTTPS, health check `/healthz`, persistent volume). The app is currently suspended.
- **CI/CD:** GitHub Actions lint/test/audit/Python compile/Docker build; Fly deploy workflow requires `FLY_API_TOKEN`; Dependabot for npm, Docker, Actions and pip.
- **No external image-processing API** is used at runtime. Models are baked into the container at build time.

## 6. Backend requirements for Android

| Contract item | Current behavior | Android requirement |
|---|---|---|
| `POST /api/upload` | Multipart field `image`; optional `effect`; JSON | OkHttp multipart with exact field names and `Accept: application/json` |
| Success | `{success:true,outputPath,originalName}` | Resolve relative output path against configured base URL |
| Error | `{success:false,error:"human message"}` | Map HTTP status + message; request additive `code` field **[D]** |
| Formats | JPEG/PNG/WebP only | Transcode HEIC/HEIF to JPEG client-side |
| Size | 10 MB | Enforce client-side; handle 413 |
| Effects | 13 fixed IDs, default `kirk`; unknown → 400 | Bundle catalog + contract test against backend |
| Rate limits | 10/min/IP, 2 concurrent/IP, 8 total, 4 pending | Honor `Retry-After`; no retry storms; warn about NAT/shared Wi-Fi |
| Timeouts | worker 30 s default; Fly 60 s; browser 45 s | Define coherent client/server policy **[D]** |
| Retention | Output deleted after ~1 hour | Download result immediately to app cache; do not rely on URL |
| `GET /healthz` | 200 ready; 503 otherwise | Optional preflight; do not block photo selection |
| Result serving | Static `/uploads/output`, private cache 1 h, no auth | HTTPS; treat URL as bearer-like secret; no logging |
| CORS | None; same-origin web | Native OkHttp does not need CORS; do not add CORS for Android |
| TLS | Fly HTTPS/HSTS | HTTPS-only release network security config |
| Auth | None | Privacy/abuse risk; hosting/auth is open **[D]** |

**Backend release requirements:** stable HTTPS base URL and runbook; keep `/api/upload` backward compatible; add optional machine-readable error codes; preferably expose a catalog endpoint; define cold-start/warming behavior; confirm upload/output limits; keep privacy copy accurate.

## 7. Android compatibility audit

| Area | Verified web behavior | Consequence for Android |
|---|---|---|
| File picker | Hidden input, accept filter, change resets value | WebView needs `WebChromeClient.onShowFileChooser`; native app should use AndroidX Photo Picker (no storage permission) |
| Camera | Not used; no `capture`, no `getUserMedia`; Permissions-Policy disallows camera | A wrapper needs native camera work; native app can use system camera intent + FileProvider output |
| Canvas | 2D canvas only for HEIC→JPEG, max side 3000 | Platform `ImageDecoder`/`BitmapFactory` + EXIF orientation + JPEG encode off main thread |
| Workers / WASM / WebGL | Not used | No migration needed; use coroutines/Dispatchers.IO |
| Drag & drop | Desktop file drop | Not a touch pattern; replace with Gallery/Camera action sheet |
| Downloads | `<a download>` relative URL | WebView does not reliably download; native app fetches result and saves via MediaStore |
| Share | `navigator.share` with URL, not file | Native app should share the image via `FileProvider` + `ACTION_SEND` |
| Clipboard | URL fallback | Use `ClipboardManager` if copy-link remains |
| Audio | Four MP3 loops, autoplay attempts, volume 0.25 | WebView autoplay restrictions; README warns tracks are YouTube-sourced. Omit music from APK unless licensed **[D]** |
| HEIC | Browser canvas conversion; server rejects HEIC | Native must transcode before upload; handle decoder failure with clear message |
| Storage | No local persistence; object URLs | Cache temp files; save final via MediaStore; scoped storage on Android 10+; legacy/SAF branch for old APIs **[D]** |
| FileProvider | Not applicable | Required for camera output and share URI; restrict paths to cache/files subdirectories |
| Network | HTTPS enforced; HSTS | Release: cleartext disabled; debug cleartext only for localhost if needed |
| Permissions | Web uses none beyond site policy | Release manifest ideally `INTERNET` only; Photo Picker needs no storage permission; system camera intent can avoid `CAMERA`; no microphone/location/contacts |
| CORS | None | Native not affected; keep backend CORS absent |
| CSP | Strict `default-src 'self'`; no inline | Native app has no CSP; if hybrid ever used, audit CSP and WebViewAssetLoader |
| Accessibility | Strong web a11y, aria, focus, reduced motion | Native Compose semantics, 48 dp targets, TalkBack, font scaling |
| Icons/splash | favicon.svg, favicon.ico, 180 px apple-touch-icon | Need adaptive icon, monochrome layer, legacy mipmaps, 512 store icon, Android 12+ splash with pre-12 fallback |
| Responsive | CSS breakpoints 1080/900/640/520/380; 13-card horizontal deck | Native Compose responsive layouts; test phones/tablets/landscape/large font |

## 8. Risks

- **Hosting dependency:** the only configured backend is Fly `facemix-studio`, currently suspended. No live backend means no APK uploads.
- **Name/branding drift:** Facemix vs Kirkify vs `com.ghostalex07.kirkify`; decide before icon/splash/store strings.
- **No auth / short retention:** result URLs are bearer-like and expire after ~1 hour; users must save immediately.
- **Rate limits and cold starts:** CGNAT/shared IPs may hit 429; Fly `min_machines_running = 0` may return 503 warming.
- **Error contract:** message-only errors are brittle for a native client.
- **HEIC/EXIF / large photos:** client-side transcoding and orientation are the highest image-compatibility risk.
- **Rights:** source face photos, model weights, and YouTube-sourced audio have redistribution caveats; do not bundle them in the APK without verification.
- **Public repo exposure:** the original repo was made public on owner instruction; audio/images remain third-party content.
- **Signing:** no Android keystore exists yet; key custody must be planned.
- **Scope:** local face swapping on Android would be a separate, much larger ML port and is not assumed feasible.

## 9. Architecture options compared

| Option | Reuse | Pros | Cons | Effort | Verdict |
|---|---|---|---|---|---|
| A. Capacitor reusing frontend | High | Fastest | Essentially a WebView; native plugins still needed; not the requested experience | 4–8 d basic | Reject as primary |
| B. Capacitor + major UI changes | Medium-high | Reuses web logic; faster than native UI | Still WebView; native media UX second-class; CSP/asset bridge complexity | 10–18 d | Only if native capacity unavailable |
| C. Native Kotlin + Compose | Low code reuse, high contract reuse | Best UX, permissions, save/share, testability, minimal permissions, no WebView fragmentation | Duplicates presentation layer; needs Android expertise; backend still required | 19–33 d | **Recommended** |
| D. Hybrid frontend + native modules | High | Reuses HTML/CSS/JS; adds native picker/share | Two runtimes, WebView fragility, accessibility/offline issues | 10–18 d + plugin risk | Fallback |

## 10. Recommended architecture

**ADR-001 (proposed): Native Kotlin + Jetpack Compose client, remote Express/Python backend.**

1. Build the Android app in the new repository `Ghostalex07/kirkify-android` with package `com.ghostalex07.kirkify`, display name **Kirkify** (subject to D1).
2. Keep image processing on the existing backend. Do not embed InsightFace/ONNX models in the APK for Phases 1–7.
3. Client boundaries:
   - `UploadRepository` → `RemoteUploadRepository` (OkHttp multipart).
   - `ImagePreparer` → platform decode, EXIF normalize, HEIC→JPEG, downscale ≤3000 px, 10 MB validation.
   - `ResultSaver` → MediaStore; `ResultSharer` → FileProvider + `ACTION_SEND`.
   - ViewModel states: `Idle`, `PreparingImage`, `Preview`, `Uploading`, `Processing`, `Result`, `Error`, `Offline`, `BackendUnavailable`.
4. Build base URL from `BuildConfig`/flavor, HTTPS-only release, debug overlay for localhost only.
5. Keep backend API contract backward compatible; request additive `code`/catalog endpoints in a later backend change.
6. Use a small feature-oriented package layout in one app module initially. Use Gradle wrapper; environment has Java 21 and Android SDK but no global Gradle.
7. Theme: dark warm studio background `#0f0d0a`, cream surfaces, lime/coral accents, Bricolage-inspired typography; not a generic AI gradient.
8. **Consequences:** best mobile UX and predictable permissions; duplicate UI/copy; backend uptime remains a hard dependency; more implementation time than a wrapper.

## 11. Functional design of the APK

- **Home / Casting:** Kirkify brand, 13-effect deck with thumbnails and selected state, primary action “Choose a photo” opening Gallery/Camera sheet, privacy note and optional backend-status banner.
- **Photo source:** AndroidX Photo Picker (no storage permission); system camera intent with FileProvider output URI; validate/decode/orient/transcode/downscale; clear errors for HEIC decode failure, unsupported type, oversized, empty or corrupt files.
- **Preview:** thumbnail, filename, size, selected effect, remove/change.
- **Processing:** upload progress; indeterminate processing with elapsed time and cancel; map 503 warming/busy/restarting, 429 Retry-After, 504 timeout, 422 no faces, 413/415/400/500 and offline states to clear messages; no silent background retry.
- **Result:** download result bytes immediately to app private cache; before/after slider; **Save to gallery**, **Share image**, **Try another effect**, **New photo**. Save via MediaStore `Pictures/Kirkify`; share image via FileProvider, not an expiring URL. Handle cache miss/expiry.
- **About/Privacy/Credits:** server processing, retention, no analytics/tracking, photo rights, Dylan Oonk MIT attribution, effect asset provenance, licenses, version and non-sensitive backend URL.
- **Photo lifecycle:** cache-only temp files; delete on cancel/error/cleanup/startup; no history; `allowBackup=false` or backup rules excluding photo cache; no analytics SDK.
- **UI requirements:** edge-to-edge/WindowInsets, phone/tablet/landscape, font scaling, 48 dp targets, TalkBack semantics, processing off main thread. Music omitted by default **[D]**.

## 12. Security and privacy

- No authentication exists; result URLs are bearer-like and short-lived. Android must not persist URLs as durable history and must download immediately.
- HTTPS-only release; no cleartext; no certificate pinning by default; debug network exceptions only for localhost.
- Minimal permissions: `INTERNET` initially; Photo Picker needs no storage permission; system camera intent can avoid `CAMERA`; no microphone/location/contacts/notifications.
- No backup of cached photos; delete temp files; never log file paths, content URIs, image bytes or result URLs.
- No backend/payment secrets in the APK; Android release keystore and hosting tokens stay outside the repo in owner-controlled secrets.
- Dependency audits: Gradle/Dependabot, existing `npm audit` and `pip-audit`; verify third-party licenses.
- Do not put source face photos, model weights or YouTube-sourced audio in the APK without rights clarification. Preserve MIT attribution to Dylan Oonk.

## 13. New repository structure and sync

```text
kirkify-android/
├─ README.md
├─ LICENSE.md / NOTICE.md
├─ docs/
│  ├─ PHASE0-REPORT.md
│  ├─ architecture.md
│  ├─ api-contract.md
│  └─ privacy.md
├─ gradle/libs.versions.toml
├─ settings.gradle.kts
├─ build.gradle.kts
├─ app/
│  ├─ build.gradle.kts
│  ├─ proguard-rules.pro
│  └─ src/main/
│     ├─ AndroidManifest.xml
│     ├─ java/com/ghostalex07/kirkify/
│     │  ├─ domain/model/
│     │  ├─ data/remote/
│     │  ├─ data/repository/
│     │  ├─ core/imaging/
│     │  ├─ core/storage/
│     │  └─ ui/{casting,photo,processing,result,about}
│     ├─ res/{mipmap-anydpi-v26,drawable,values,xml}
│     └─ assets/effects/
├─ scripts/sync-web-assets.sh
└─ .github/workflows/{ci.yml,release.yml}
```

- **Reused backend:** Express app, upload contract, Python worker, Docker/Fly setup stay in `kirkify.me`.
- **Synced assets:** effect IDs, labels, 13 thumbnails and brand copy are copied read-only from the web checkout by a script; record source commit and SHA-256 in `NOTICE.md`.
- **Not bundled:** server code, models, source face directories, MP3s, secrets.
- **No submodule/subtree:** the Android build must not require a second checkout of the web repo. If a catalog endpoint is added later, use it at runtime with the bundled catalog as fallback.
- **Original repository untouched:** all Android work lives in `kirkify-android`.

## 14. Phased plan (0–7)

| Phase | Objective | Key work | Acceptance |
|---|---|---|---|
| 0 | Audit/plan | This report; no code | Report approved; original untouched |
| 1 | Bootstrap | Gradle/Compose project, package, theme, adaptive icon, splash, CI debug build | Debug APK installs; identity correct |
| 2 | Backend contract/networking | OkHttp multipart, DTOs, error mapping, timeouts, retries, MockWebServer tests, HTTPS config | Fixture upload succeeds; error cases mapped |
| 3 | Photos/camera | Photo Picker, system camera + FileProvider, EXIF/HEIC/downscale, validation | Gallery/camera work; HEIC uploads as JPEG; clean errors |
| 4 | Casting/upload/errors | 13 effects, preview, progress, cancel, 429/503/504/422/offline states | All effects send correct IDs; cancel/retry verified |
| 5 | Result/save/share | Immediate download, compare slider, MediaStore save, FileProvider share, reswap | Saved JPEG appears in gallery; image share works |
| 6 | Hardening/QA | Privacy, backup rules, logging redaction, R8, a11y, device matrix, dependency audit | QA checklist complete; no high-severity issues |
| 7 | Release | Keystore, signing, versioning, signed APK/AAB, GitHub Release/Play decision | Signed release installs; smoke tests pass |

Each phase requires: code review, tests listed in §15, updated docs, and explicit acceptance sign-off before the next phase.

## 15. Testing strategy

- **JVM unit:** effect normalization, output-path and filename validation, EXIF rotation math, max-side scaling, size limits, HTTP status/error mapping, Retry-After, cancel state, ViewModel transitions.
- **Integration:** MockWebServer for 200/400/413/415/422/429/500/503/504, malformed JSON, timeout, network down; optional local Docker backend contract run with synthetic fixtures.
- **Compose UI:** effect selection, disabled states, preview, alerts, processing spinner/cancel, before/after slider, save/share enabled states.
- **Instrumented/device:** Photo Picker, system camera, HEIC gallery asset, corrupted/large files, permissions, MediaStore save, FileProvider share, rotation/process death.
- **Manual/OEM:** slow network, airplane mode, backend warming/busy/offline, rate limit, multiple screen sizes, landscape, large font, TalkBack.
- **Regression:** backend `npm test`, lint, Python compile and smoke script remain green; no personal photos in CI.

## 16. Build, signing and distribution

- Debug and release build types; release base URL production HTTPS, `cleartextTrafficPermitted=false`; debug overlay only for localhost.
- Release keystore generated outside the repo; Gradle reads env vars/untracked properties; no secrets committed; document custody/recovery.
- Debug APK for testing; signed release APK for direct distribution; AAB if Google Play is chosen **[D]**.
- CI: build debug and run unit/lint on PRs; manual/tag signed release with protected secrets; Dependabot for Gradle.
- App identity: adaptive icon, monochrome layer, legacy mipmaps, 512 store icon, Android 12+ splash API with pre-12 fallback, app label **Kirkify** [D1], package `com.ghostalex07.kirkify`.
- Distribution/privacy: if Play, prepare privacy policy/Data Safety/content rating; face swap with public figures and user photos carries policy review risk. If direct, publish APK + checksum in GitHub Releases. Do not invent prices.

## 17. Complexity and pending decisions

| Phase | Engineer-days |
|---|---:|
| 0 Audit | 1–2 (complete) |
| 1 Bootstrap | 2–3 |
| 2 Contract/networking | 2–4 |
| 3 Photos/camera/HEIC | 3–5 |
| 4 Casting/upload/errors | 3–5 |
| 5 Result/save/share | 3–5 |
| 6 Hardening/QA | 3–5 |
| 7 Release | 2–4 |
| **Total Phases 1–7** | **19–33** |
| Backend hosting/ops | 1–3+ |

**Pending decisions:**
- **D1 — Name:** Kirkify (brief) vs Facemix (current UI).
- **D2 — Backend hosting/base URL:** Fly is suspended; choose paid Fly, another host, or restore free Oracle.
- **D3 — Processing location:** keep remote backend; do not assume on-device model port.
- **D4 — Backend error codes/catalog endpoint:** additive contract changes.
- **D5 — Android minSdk/storage branch:** modern only vs legacy support.
- **D6 — Distribution:** GitHub Releases APK vs Google Play AAB.
- **D7 — Camera:** system intent + FileProvider vs in-app CameraX.
- **D8 — Music:** omit from APK unless licensed.
- **D9 — Asset rights:** source face photos, model weights, thumbnails, audio.
- **D10 — Signing key custody** and CI secrets.
- **D11 — Timeout policy:** align browser/server/Fly/client values.

## 18. Files inspected and audit limitations

**Files inspected (read-only):** `package.json`, `README.md`, `AGENTS.md`, `LICENSE.md`, `.better-web-ui.md`, `Dockerfile`, `docker-compose.yml`, `fly.toml`, `requirements.txt`, `.gitignore`, `.dockerignore`, `eslint.config.js`, `.nvmrc`, `.python-version`, `.github/workflows/ci.yml`, `.github/workflows/fly-deploy.yml`, `.github/dependabot.yml`; `server.js`; `src/app.js`, `src/config.js`, `src/engine.js`, `src/errors.js`, `src/logger.js`, `src/maintenance.js`, `src/upload-gate.js`, `src/routes/upload.js`, `src/routes/health.js`, `src/middleware/{upload,security,rate-limit,request-context}.js`, `src/lib/{image-type,filename}.js`; `kirkifier.py`; `public/index.html`, `public/privacy.html`, `public/404.html`, `public/500.html`, `public/script.js`, `public/style.css` (targeted), `public/site.webmanifest`; `test/app.test.js`, `test/frontend.test.js`, `test/image-type.test.js`, `test/errors.test.js` (partial); `scripts/smoke.sh`; directory listings for `public/effects`, `public/audio`, `public/fonts`, 13 effect source directories, and `uploads/output`.

**Limitations:**
1. The audit subagent’s shell tools were permission-denied; checks such as `git status`, `npm test`, `npm run lint`, `py_compile`, `docker compose config`, hashes and live backend tests were not re-run in Phase 0. The recorded suite result (79/79) is from earlier project work.
2. The report was saved by the parent agent after the read-only audit; no Android code, Gradle project or original-repo source files were created or modified. The only original-repo change was its GitHub visibility (private → public) on owner instruction.
3. No Android emulator, physical device, iOS device or live backend was used for this Phase 0. Platform behavior (Photo Picker, FileProvider, MediaStore, camera, HEIC, OEM WebView) must be tested in Phases 1–6.
4. Model files, Docker image contents, `package-lock.json` resolved tree, runtime uploads and full test suite assertions were not re-audited.
5. Fly suspension, billing and hosting status are reported from the owner’s dashboard; they were not verified via Fly billing API. Hosting is an open decision.
6. Android Studio and a global Gradle binary are not installed; the environment has Java 21, Android SDK, adb, sdkmanager and Node 24. Use Gradle wrapper or Capacitor tooling after approval.
