# ADR-0006: Security posture and unsigned release

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

Phase 1 must ship a buildable release without committing secrets. No Android
keystore exists. The app will eventually receive user photos, so permissions,
backup and cleartext policy must be correct from the start.

## Decision

- Manifest requests `INTERNET` only. Photo Picker/camera intents will avoid
  storage/camera permissions in later phases.
- `allowBackup="false"` plus backup and data-extraction rules excluding all app
  files. No photo cache exists yet.
- Release network security config: cleartext denied, system trust anchors only.
  Debug overlays a cleartext exception for `localhost`, `127.0.0.1` and
  `10.0.2.2` only.
- No analytics, ad SDK, crash reporter, account system or third-party network
  library in this phase.
- Release is **unsigned**. No keystore, password, `keystore.properties` or
  signing secret is created or committed. Signing is deferred to Phase 7 with
  owner-controlled key custody.
- CI has read-only permissions and no deployment secrets.

## Consequences

- `assembleRelease` succeeds and produces `app-release-unsigned.apk`; it is not
  installable until signed. This is a documented limitation, not a failure.
- The debug APK is signed with the standard debug key for local testing.
- Play App Signing, key rotation and backup of the release key remain owner
  decisions for Phase 7.
