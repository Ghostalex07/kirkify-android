# ADR-0013: Central local photo preparation pipeline

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

Phase 3 must turn arbitrary gallery/camera content URIs into a backend-compatible
file without running network code: correctly oriented, no private EXIF, bounded
memory, HEIC/HEIF conversion where possible, and strictly ≤ 10 MiB (the verified
backend limit). The original web frontend converts HEIC client-side and caps
images around 3000 px, and the Python worker rejects files over its limits.
Android needs a central, testable implementation independent of Compose.

## Decision

Implement `AndroidPhotoPreparer` in `data/photo` behind the pure
`domain/photo/PhotoPreparer` interface. It runs on an injected IO dispatcher,
checks coroutine cancellation between stages and compression attempts, and
returns typed `PhotoPreparationOutcome` values.

- **Format detection:** sniff bytes (JPEG, PNG, WebP, ISO-BMFF `ftyp` HEIC/HEIF
  brands; AVIF is rejected as unsupported) instead of trusting MIME alone.
- **Decode:** `BitmapFactory` bounds first (`inJustDecodeBounds`), reject
  impossible/unsafe dimensions (`maxSourcePixels = 250,000,000`,
  `maxSourceSidePx = 32,000` → `ImageDimensionsTooLarge`), then decode with a
  power-of-two `inSampleSize` targeting the output size. `OutOfMemoryError` is
  mapped to `ImageDimensionsTooLarge`; bitmaps and streams are released in
  `finally`.
- **EXIF orientation:** read with AndroidX `ExifInterface` 1.4.2 (supports
  JPEG/PNG/WebP and HEIF more reliably than the platform class). Apply all eight
  orientation modes physically with a `Matrix`; strip all metadata by encoding a
  fresh JPEG. Tests cover rotations and mirror modes and assert GPS/make and
  orientation tags are absent.
- **Resize policy:** default longest side **2560 px**; never upscale; preserve
  aspect ratio; round dimensions with a minimum of 1 px. Rationale: enough
  facial detail for a backend whose output side is capped around 3000 px,
  bounded memory decode, and far below the backend's 30 MP pixel limit. Smaller
  photos pass through at native resolution.
- **Output format:** always JPEG, quality ladder `90, 85, 80, 75, 70, 65, 60`.
  JPEG matches photos, is accepted by the verified backend, is smaller than PNG
  and strips EXIF. Transparent PNG/WebP/HEIC content is composited onto white
  before JPEG encoding. Preserving PNG/WebP was rejected: it would require
  separate metadata/orientation handling, produce larger uploads and still need
  re-encoding for rotated JPEG sources.
- **HEIC/HEIF:** Android's platform decoder can decode HEIC only on API 28+
  and only when the device's decoder supports the variant. Detection returns
  `HeicConversionFailed` on API < 28 or when decode fails, never silently sends
  HEIC to the backend. The real-device test on API 36 converts a small HEIC
  fixture to JPEG; Robolectric's native decoder may or may not support it and
  the JVM test accepts the typed failure path there. No large HEIC dependency
  (libheif) is bundled; that is a documented device limitation for API 26–27.
- **10 MiB limit:** check the actual encoded file length, not estimates. Try the
  quality ladder; if still too large, scale the longest side down by 0.8 (never
  below `minSidePx = 1024`, max 8 rounds), retry the ladder, and re-check the
  final file before renaming. If impossible, delete temp and return
  `CannotFitSizeLimit`. `ImageDimensionsTooLarge` (source pixels) and
  `CannotFitSizeLimit` (final byte limit) are distinct typed errors.
- **Typed errors:** `SourceUnavailable`, `EmptyImage`, `UnsupportedFormat`,
  `InvalidImage`, `ImageDimensionsTooLarge`, `HeicConversionFailed`,
  `CannotFitSizeLimit`, `StorageError`. `CancellationException` is rethrown.
  No raw path, URI, filename or exception text is logged or surfaced.
- **Preview decoding:** `PhotoPreviewDecoder` decodes the prepared file on
  `Dispatchers.Default` with bounds/sampling and scales to at most 1280 px for
  display; Compose disposes/recycles the bitmap when the path changes.

Evaluated and rejected: Coil (unnecessary for one app-private file and a manual
bitmap recycle policy), CameraX image pipeline (see ADR-0012), ImageDecoder
(API 28+ only; dual implementation not justified for this scope), keeping
original bytes/format, fixed single quality (less predictable size), and
unbounded decode (OOM risk).

## Consequences

- The same pipeline works for gallery and camera outputs and is unit-testable
  without a real backend or emulator.
- HEIC on API 26–27 fails with a clear typed message; users can convert to JPEG.
- Re-encoding loses the original file and metadata intentionally; the app only
  keeps the prepared copy in app-private cache.
- Output size/aspect/resolution behaviour is deterministic and covered by tests.
