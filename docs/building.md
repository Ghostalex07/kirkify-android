# Building and running

## Toolchain

Verified on 2026-12-15:

| Tool | Version |
|---|---|
| JDK (runtime) | OpenJDK 21.0.13.1 |
| Gradle wrapper | 9.9.4 |
| Android Gradle Plugin | 9.5.3 |
| Kotlin / KGP | 2.5.0 (AGP built-in Kotlin) |
| Compose compiler plugin | 2.5.0 |
| compileSdk | 37.2 (minor API level 2) |
| targetSdk | 37 |
| minSdk | 26 |
| Build tools | 37.0.0 |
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

The suite includes JVM unit tests, ViewModel tests, a Robolectric manifest test,
Compose UI tests for Home/About and Navigation Compose tests. Compose UI tests run
on the JVM with Robolectric native graphics; no emulator is required for CI.

A small device smoke test (`AppSmokeTest`) checks launch, Home → About → back
and the deferred photo message. CI has no emulator, so it is local-only:

```bash
./gradlew :app:connectedDebugAndroidTest   # requires a running emulator/device
```

Manual launch:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.ghostalex07.kirkify.debug/com.ghostalex07.kirkify.MainActivity
```

## Release signing

There is no keystore in this repository and none was created for Phase 1.
`assembleRelease` produces `app-release-unsigned.apk`; it cannot be installed
until signed. This is deliberate: committing a signing key would be a security
defect.

The owner must generate a key outside the repo and provide credentials through
environment variables or an untracked `keystore.properties` before Phase 7:

```bash
keytool -genkeypair -v -keystore ~/secure/kirkify-release.jks \
  -alias kirkify -keyalg RSA -keysize 4096 -validity 10000
```

Then add a `signingConfigs.release` block that reads the untracked properties.
Never commit the `.jks`, passwords, `keystore.properties` or CI signing secrets.

## Backend configuration

The typed config lives in `app/build.gradle.kts`:

```kotlin
buildConfigField("String", "SERVER_ENVIRONMENT", "\"production\"")
buildConfigField("String", "SERVER_BASE_URL", "\"\"")
```

Release ships unconfigured on purpose. A later phase will read an HTTPS base URL
from an untracked Gradle property or CI secret, for example
`providers.gradleProperty("kirkifyServerUrl")`, and pass it to the release
`buildConfigField`. The value must pass `ServerConfig` validation (HTTPS, no
query/fragment). Nothing in this repository points at a hosting provider.

The debug build points at `http://10.0.2.2:3000/`, the Android emulator's alias
for the host machine. Cleartext is allowed in debug only for loopback hosts.

## CI

`.github/workflows/ci.yml` runs on pushes to `main`, pull requests and manual
dispatch:

1. checkout, Gradle wrapper validation;
2. Temurin JDK 21 and Android SDK 37.2/build-tools 37.0.0;
3. `./gradlew --version`, `./gradlew projects`;
4. unit tests, lint, debug assembly, unsigned release assembly;
5. upload `kirkify-debug-apk` artifact (14-day retention).

There are no deployment steps, secrets or hosted-backend dependencies.
