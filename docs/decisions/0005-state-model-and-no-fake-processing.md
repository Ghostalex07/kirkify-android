# ADR-0005: Full state model, no simulated processing

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

The final product needs Idle, PreparingImage, Preview, Uploading, Processing,
Result, Error, Offline and BackendUnavailable states. Phase 1 has no picker or
backend, and the brief forbids faking results or progress.

## Decision

- Define all nine states in `domain/model/ProcessingState.kt` now.
- Expose only `Idle` in Phase 1; the ViewModel has no transition that changes the
  state. Photo actions emit a one-shot event that the UI renders as a snackbar:
  “Photo selection arrives in a later phase. Nothing was uploaded.”
- Use a `Channel` (not a replaying `StateFlow`) for transient notices so rotation
  does not re-show stale messages.
- Keep `ResultId` opaque; no output URL or fake image is invented.
- Cover the invariant with tests over all 13 effects and all photo actions.

## Consequences

- Phase 2–5 can add transitions without changing the screen API.
- Reviewers can verify that no path fakes a result.
- The UI's deferred actions are honest rather than disabled and mysterious.
