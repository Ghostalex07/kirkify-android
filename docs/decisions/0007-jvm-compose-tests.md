# ADR-0007: JVM-first UI tests with Robolectric

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

Phase 1 needs real Compose UI and navigation coverage. The build environment has
an Android SDK and emulator image, but CI runners are slower and flaky when
booting emulators, and Phase 1 has no device-specific behaviour.

## Decision

- Run Compose UI tests on the JVM with Robolectric 4.18.1, native graphics and
  SDK 36, using `createComposeRule` and `createAndroidComposeRule`.
- Cover the 13-tile contact sheet, selection semantics, CTA callbacks, minimum
  touch targets, About copy/credits, Home → About navigation, back button,
  system back and the truthful snackbar.
- Add a Robolectric manifest test for version, label, permissions, backup flag and
  adaptive icon.
- Keep `androidTest` dependencies configured for future device tests but do not
  claim instrumented tests were run.

## Consequences

- CI needs no KVM/emulator and finishes in minutes.
- Robolectric does not replace device testing for picker, camera, gesture,
  TalkBack or OEM behaviour; those remain Phase 3/6 tasks.
- Compose test APIs are the stable JUnit4 rule; the v2 rule migration is a
  follow-up when its synchronization model is evaluated.
