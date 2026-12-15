# Building and running

## Toolchain

Verified on 2026-12-15:

| Tool | Version |
|---|---|
| JDK (runtime) | OpenJDK 21.0.13.1 |
| Gradle wrapper | 9.9.4 |
| Android Gradle Plugin | 9.5.3 |
| Kotlin / KGP | 2.5.0 (AGP built-in Kotlin) |
| Kotlin serialization plugin | 2.5.0 |
| Compose compiler plugin | 2.5.0 |
| compileSdk | 37.2 (minor API level 2) |
| targetSdk | 37 |
| minSdk | 26 |
| Build tools | 37.0.0 |
| OkHttp | 5.5.1 |
| kotlinx.serialization JSON | 1.13.0 |
| AndroidX ExifInterface | 1.4.2 |
| MockWebServer (`mockwebserver3-junit4`) | 5.5.1 (test only) |
| Robolectric | 4.18.1 (test only) |
| Android SDK | `/home/vaca/Android/Sdk` (override with `ANDROID_HOME`) |

Java/Kotlin bytecode targets 17; Gradle runs on JDK 21. No global Gradle is
required.

## SDK setup

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" \
  "platforms;android-37.2" "build-tools;37.0.0" "platform-tools"
```

Create an untracked `local.properties` if the SDK is not found automatically:

```properties
sdk.dir=/home/vaca/Android/Sdk
```

`local.properties` is git-ignored and must never be committed.

## Build

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

Outputs:

```text
app/build/outputs/apk/debug/app-debug.apk                    # debug-signed
app/build/outputs/apk/release/app-release-unsigned.apk       # unsigned
```

The debug variant uses application ID `com.ghostalex07.kirkify.debug` so it can
sit next to a future signed release. Both variants keep versionName `0.1.0` and
versionCode `1`.

## Test and lint

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

The JVM suite needs no emulator, device or backend server. It covers:

- domain catalog/state tests and ViewModel tests (gallery/camera launch,
  cancellation, typed errors, older-preparation race, camera target deletion);
- `ServerConfig` validation (HTTPS, loopback-only cleartext, credentials/query/
  fragment rejection, environments, normalization);
- DTO/mapper tests for verified success, error and health JSON, malformed
  responses and every mapped HTTP status;
- MockWebServer repository tests for multipart format, headers, 415/422/429/503
  mapping, malformed bodies, timeouts, refused connections, coroutine
  cancellation, unconfigured builds and local size/MIME/effect guards;
- PhotoPreparer tests (Robolectric native graphics): JPEG/PNG/WebP, alpha
  flattening, corrupt/empty/unsupported, inaccessible URI, all EXIF orientations
  + GPS stripping, 2560 px downscale without upscaling, aspect ratio, dimension
  caps, tight byte-budget compression ladder, impossible 10 MiB limit,
  self-generated HEIC fixture, cancellation and temp/orphan cleanup;
- Photo integration tests: FileProvider content URI end-to-end through
  ContentResolver, missing content URI, abandoned camera cleanup, delete outside
  cache refusal; preview decoder bounded decode tests;
- Robolectric manifest (FileProvider flags), launcher icon and debug
  network-security-config tests;
- Robolectric Compose UI tests for 13 effects, preparing/preview/Phase-4
  placeholder, awaiting/cancelled/error states, Home/About and navigation.

Compose tests run on the JVM with Robolectric native graphics. The release
network-security XML is a release-only resource and is verified by inspecting
the assembled release APK (see below), not by the debug unit test.

### Device/emulator tests

`androidTest` contains an app smoke test and real-device Phase 3 checks:
HEIC→JPEG through the real ContentResolver/FileProvider, JPEG capture round
trip, and camera/photo-picker intent resolution. CI has no emulator, so these
are local-only:

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
"$ANDROID_HOME/emulator/emulator" -avd <avd-name> -no-window -no-audio   -no-snapshot -gpu swiftshader_indirect &
adb wait-for-device
./gradlew :app:connectedDebugAndroidTest
```

Verified on the local API 36 (`appium_api36`) emulator: 5 device tests pass.
The real gallery picker and system camera flow were also exercised manually on
that emulator (pick a pushed photo, take a camera picture, preview, cancel
picker keeping preview); see `docs/PHASE3-REPORT.md`. HEIC conversion requires
API 28+ platform decoder support; API 26–27 returns a typed error.

Manual launch:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.ghostalex07.kirkify.debug/com.ghostalex07.kirkify.MainActivity
```

## Release signing

There is no keystore in this repository and none was created for Phase 1/2.
`assembleRelease` produces `app-release-unsigned.apk`; it cannot be installed
until signed. This is deliberate: committing a signing key would be a security
defect.

The owner must generate a key outside the repo and provide credentials through
environment variables or an untracked `keystore.properties` before release
signing is enabled:

```bash
keytool -genkeypair -v -keystore ~/secure/kirkify-release.jks \
  -alias kirkify -keyalg RSA -keysize 4096 -validity 10000
```

Then add a `signingConfigs.release` block that reads the untracked properties.
Never commit the `.jks`, passwords, `keystore.properties` or CI signing secrets.

## Photo pipeline behavior

- Inputs: JPEG, PNG, WebP, HEIC/HEIF (API 28+ where platform decoder supports
  it). Output: metadata-stripped JPEG, max side 2560 px, transparent areas on
  white, ≤ 10 MiB actual file size.
- The photo flow is local only and **never calls the network** in this phase.
  The Phase 2 HTTP repositories remain unwired from presentation; no
  `POST /api/upload` exists in the UI. See `docs/backend-contract.md`.
- Temp files live only under app-private `cacheDir/prepared/` and
  `cacheDir/camera_captures/`; camera capture uses a non-exported FileProvider
  (`${applicationId}.fileprovider`) with a cache-path grant.

## Backend configuration

`ServerConfig` is typed and provider-neutral. Build-time values in
`app/build.gradle.kts`:

```kotlin
// debug
buildConfigField("String", "SERVER_ENVIRONMENT", "\"development\"")
buildConfigField("String", "SERVER_BASE_URL", "\"http://10.0.2.2:3000/\"")

// release
buildConfigField("String", "SERVER_ENVIRONMENT", "\"production\"")
buildConfigField("String", "SERVER_BASE_URL", releaseServerUrlLiteral)
```

Release ships **unconfigured** by default (`kirkifyServerUrl` is absent, so
`SERVER_BASE_URL=""`). No production host is committed and no absence of a URL
blocks building or tests. To connect an independent HTTPS backend at build
time without editing tracked files:

```bash
./gradlew :app:assembleRelease -PkirkifyServerUrl=https://api.example.invalid/
```

The value is not a secret, but it is still validated again at runtime by
`ServerConfig`; production requires HTTPS and rejects credentials, query
strings and fragments. An invalid value is reported as "Configuration rejected"
in About rather than crashing. Never put tokens or API keys in `BuildConfig` or
Gradle properties; the app does not have authentication credentials.

The debug build points at `http://10.0.2.2:3000/`, the Android emulator's alias
for a server on the developer machine. From a physical device use `adb reverse`
or an HTTPS deployment instead of editing the default. There is no Fly.io
configuration, URL, token or tooling in this repository.

### Calling a local backend

Phase 2 implements the HTTP layer and repository tests but **does not wire
photo selection or uploads into the UI** (Phase 3/4). To try it manually at the
repository-test level, run the MockWebServer suite; no Python worker or ML
models are needed:

```bash
./gradlew :app:testDebugUnitTest --tests '*HttpUploadRepositoryTest*'
```

If the original Express service is run separately on the host at port 3000, the
debug emulator build is configured for it, but Phase 2's UI still truthfully
reports that photo selection is coming later. The verified contract (multipart
`image`, optional `effect`, `outputPath`, status mapping) is in
[docs/backend-contract.md](docs/backend-contract.md).

### Network policy

- Release: `cleartextTrafficPermitted="false"`, system trust anchors only.
- Debug overlay: cleartext allowed only for `localhost`, `127.0.0.1` and
  `10.0.2.2`; every other host still requires HTTPS.
- HTTP client: connect 10 s, write 30 s, read 75 s, call 90 s; redirects and
  automatic retries disabled; no cookies or authentication; response reads
  capped at 64 KiB.
- Debug logging prints only method, path, status, duration and request ID; it
  never logs headers, bodies, filenames or exception text. Release has no HTTP
  logging.

Inspect the release APK after building:

```bash
"$ANDROID_HOME/build-tools/37.0.0/aapt2" dump resources \
  app/build/outputs/apk/release/app-release-unsigned.apk | grep -A2 network_security_config
# then dump the listed res/<id>.xml with `aapt2 dump xmltree --file ...`
```

## CI

`.github/workflows/ci.yml` runs on pushes to `main`, pull requests and manual
dispatch:

1. checkout, Gradle wrapper validation;
2. Temurin JDK 21 and Android SDK 37.2/build-tools 37.0.0;
3. `./gradlew --version`, `./gradlew projects`;
4. unit tests (including MockWebServer HTTP tests), lint, debug assembly,
   unsigned release assembly;
5. upload `kirkify-debug-apk` artifact (14-day retention).

There are no deployment steps, secrets, hosting-provider dependencies or real
backend calls in CI.
