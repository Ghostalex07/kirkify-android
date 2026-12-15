# ADR-0014: Photo flow state, concurrency and temporary-file lifecycle

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

Photo selection crosses Activity results, asynchronous decoding/encoding and
Activity recreation/process death. The UI must show initial, awaiting picker,
cancelled, selection error, preparing, preview and preparation error states; a
new selection must never be overwritten by an older preparation; temp files
must not leak or outlive their use.

## Decision

- `CastingViewModel` owns the flow with the existing `ProcessingState` for
  preparation/preview/preparation error and a small UI-only `PhotoPickerState`
  (`Idle`, `Awaiting(source)`, `Cancelled(source)`, `Failed(source, error)`).
  `ProcessingState.Preview` now carries `PreparedPhoto` (path, dimensions,
  draft metadata); `ProcessingState.Error` carries the typed
  `PhotoPreparationError` beside the generic message/retryable fields.
- `CastingEffect` one-shot channel tells Compose to launch the gallery or
  camera contract; Compose calls back `onGalleryResult(uri?)`,
  `onCameraResult(success)` or `on*LaunchFailed`. The ViewModel performs no
  Android Activity calls and holds no Context for UI.
- Every accepted selection increments a generation counter, cancels the
  previous `viewModelScope` job, discards the previous prepared file and starts
  one `PhotoPreparer.prepare` call. Results from an older generation are
  discarded (including deleting a late prepared file). Cancellation is
  rethrown, never mapped to an error; a late camera capture is deleted in the
  job's `finally`.
- Gallery cancel and camera cancel keep an existing preview and show a
  cancellation status; cancelling the picker with no photo leaves `Idle`.
- **Temporary storage:** prepared JPEGs live in `cacheDir/prepared/` with a
  `prepared_<uuid>` prefix; camera captures live in
  `cacheDir/camera_captures/capture_<uuid>.jpg`. Both are app-private. The
  preparer deletes temp/partial files in `finally`; ViewModel deletes old
  prepared files on replacement and `onCleared`; camera captures are deleted on
  cancel/error/after preparation. On ViewModel creation, `cleanupOrphans()`
  removes leftover prepared files and `cleanupAbandoned()` removes camera
  captures older than one hour.
- **Lifecycle:** configuration changes keep the ViewModel and active
  preparation. On process death, no bitmap/path is stored in SavedStateHandle,
  Bundle or disk state: the recreated ViewModel starts at `Idle` (user
  reselects) and cleans orphaned prepared files. A late Activity result with
  no live pending camera target is ignored and marked cancelled; it never
  pretends a file exists.
- **Privacy:** no source filename, path, URI, image bytes or EXIF is logged.
  Prepared files are always stripped JPEGs; no external/shared storage is used
  and no media scan occurs.

## Consequences

- No large state in Bundle/SavedStateHandle; process death degrades to a
  coherent "choose a photo again" flow.
- Rotation during picker/camera/preparation is safe; the ActivityResultRegistry
  re-delivers results to the recreated composition while the ViewModel survives.
- A capture file orphaned by a crash may remain until the next ViewModel
  creation after one hour; this is bounded and documented.
- Result upload/progress/cancel UI remains Phase 4; the preview and prepared
  file are ready seams for it.
