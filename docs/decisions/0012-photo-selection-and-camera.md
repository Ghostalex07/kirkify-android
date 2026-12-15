# ADR-0012: System photo picker and system camera capture

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

Phase 3 needs gallery selection and camera capture with the smallest permission
surface and a simple, maintainable implementation for minSdk 26. Candidates:

- Gallery: `ActivityResultContracts.PickVisualMedia` (modern Android photo
  picker with automatic fallback on older devices) vs `ACTION_OPEN_DOCUMENT` /
  `GetContent` vs broad storage permissions. Broad storage permissions are
  unacceptable for a privacy-first app and are unnecessary on modern Android.
- Camera: system camera intent (`ActivityResultContracts.TakePicture` writing
  to an app-private `FileProvider` URI) vs CameraX (custom in-app preview,
  lens selection, analysis/processing pipeline, `CAMERA` permission, lifecycle
  management and a substantial dependency).

## Decision

**Gallery:** use `ActivityResultContracts.PickVisualMedia` with
`PickVisualMediaRequest(ImageOnly)`. On API 33+ (and devices with the
backported picker) this is the platform photo picker; the AndroidX contract
falls back to a document picker on older devices. No storage permission is
declared. Results are content URIs read only through `ContentResolver`; no file
paths are assumed.

**Camera:** use `ActivityResultContracts.TakePicture` with a FileProvider URI
pointing at `cacheDir/camera_captures/capture_<uuid>.jpg`. The camera app owns
the capture UI and writes only to that temporary grant; the app never requests
`CAMERA` (and therefore does not need to request it at runtime) and never
writes to shared storage or triggers a media scan. A `<queries>` entry for
`android.media.action.IMAGE_CAPTURE` makes the intent resolvable on Android 11+
for diagnostics and graceful failure handling.

CameraX is rejected for this flow: it would add a large dependency, a custom
camera UI, lens/session lifecycle code and the `CAMERA` runtime permission,
while Phase 3 only needs a single still photo through a native, familiar
camera experience. It is also easy to revisit behind `CameraCaptureStore` if a
later phase needs in-app framing or direct camera APIs.

## Consequences

- No new runtime permissions; manifest still declares only `INTERNET`.
- Pick/camera cancellation returns null/false; capture files are deleted
  immediately on cancel/error and after preparation; abandoned files from
  process death are removed by age on the next ViewModel creation.
- A device without a camera activity reports a typed camera-unavailable error;
  a picker launch failure reports a typed picker-unavailable error.
- The camera app controls compression/orientation of its output; the
  PhotoPreparer normalizes whatever it writes. Behaviour can vary slightly by
  OEM camera app, which is acceptable and covered by the typed preparation
  pipeline.
- `FileProvider` is non-exported, grants temporary URI permission only, and
  exposes only the `camera_captures/` cache subdirectory (`res/xml/file_paths.xml`).
