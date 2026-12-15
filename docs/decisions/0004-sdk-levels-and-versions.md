# ADR-0004: SDK levels, versions and JVM toolchain

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

As of 2026-12-15 the latest stable AndroidX/Compose releases require API 37.1+.
AGP 9.5 supports up to API 37. The build machine has JDK 21 and no JDK 17.

## Decision

- **minSdk 26** (Android 8.0): adaptive icons, Java 8+ APIs without legacy
  branches, native multidex, and a very small remaining device gap in 2026.
  Legacy PNG mipmaps are still generated for older launchers.
- **compileSdk 37.2** via the expanded `compileSdk { version = release(37) {
  minorApiLevel = 2 } }` syntax, required by Compose 1.13.1/AndroidX 1.19.
- **targetSdk 37**, the current stable behavior contract.
- **AGP 9.5.3**, **Gradle 9.9.4**, **Kotlin 2.5.0** through AGP's built-in Kotlin
  (the Compose plugin version aligns KGP to 2.5.0).
- **JDK 21 toolchain** for the build; Java/Kotlin bytecode targets **17** for
  Android compatibility.
- **Compose BOM 2026.12.00** (Compose UI 1.13.1, Material 3 1.5.0).

Versions were checked against Google Maven, Maven Central, the Gradle release
feed and Android's AGP compatibility table, not invented.

## Consequences

- Modern APIs without maintaining two storage/photo code paths.
- CI must install platform 37.2 and build-tools 37.0.0 explicitly.
- AGP 9's built-in Kotlin means the `org.jetbrains.kotlin.android` plugin must
  not be applied; adding it would fail configuration.
