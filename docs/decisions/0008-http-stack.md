# ADR-0008: OkHttp 5 + kotlinx.serialization for the HTTP layer

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

Phase 2 needs one multipart upload call and one health probe against an
independent Kirkify backend. The layer must support coroutine cancellation,
large request bodies (up to 10 MiB), strict timeouts, safe debug diagnostics and
deterministic JVM tests without a real server. The backend contract may grow
later, but Phase 2 must not speculate about endpoints that do not exist.

Options evaluated against official Maven Central metadata and project docs on
2026-12-15:

| Option | Version | Notes |
|---|---|---|
| OkHttp + kotlinx.serialization | OkHttp 5.5.1, serialization 1.13.0 | Small dependency set; first-class Android HTTP client; MockWebServer ships from the same project; manual request construction; explicit cancellation bridge |
| Retrofit | 3.0.0 | Built on OkHttp; adds a dynamic proxy and converter layer for a single endpoint; reflection/interface overhead without benefit at this size; Retrofit 3 permits OkHttp 5, but still needs a serialization converter |
| Ktor Client | 3.6.2 | Coroutine-native and multiplatform, but on Android it would use an OkHttp/CIO engine plus core/plugins; larger graph and plugin model than two calls justify |

## Decision

Use **OkHttp 5.5.1** directly with **kotlinx.serialization JSON 1.13.0** and no
Retrofit or Ktor client.

- `core/network/HttpClientFactory` creates one shared `OkHttpClient` in
  `AppContainer` (connection pool and dispatcher reused across calls).
- Timeouts: connect 10 s, write 30 s, read 75 s, call 90 s. The backend's worker
  timeout is 30 s and its HTTP server timeout is 60 s, so the client must
  outlive 60 s to receive the backend's 504 rather than aborting first.
- Retries and redirects are disabled: the upload is not idempotent, and a
  redirect must never re-send the photo to another origin.
- An interceptor adds `User-Agent: Kirkify-Android/<version>`; API calls add
  `Accept: application/json` and `X-Request-Id`. The backend already honours
  `X-Request-Id` matching `^[A-Za-z0-9._-]{8,128}$` and echoes it.
- A debug-only logging interceptor records method, path, status, duration and
  request ID. It never records headers, bodies, filenames, query strings or
  exception messages. Release builds use `HttpLogger.None`.
- `Call.awaitResponse()` bridges OkHttp's async callback to
  `suspendCancellableCoroutine`; cancellation calls `Call.cancel()`, closing the
  socket. `CancellationException` is rethrown, never mapped to a UI error.
- `KirkifyApi` handles exactly `POST api/upload` and `GET healthz`; DTOs are
  `internal` and decoded with `ignoreUnknownKeys = true`. Response bodies are
  read through `peekBody(64 KiB)` so a compromised server cannot stream an
  unbounded error page into memory.
- Tests use `mockwebserver3-junit4` 5.5.1 from the same OkHttp version.

## Consequences

- One HTTP stack, one serialization stack; no reflection-based API interfaces.
- `data/remote` must keep transport types out of `domain` and `presentation`.
- Adding many endpoints later is still straightforward with explicit request
  builders; if the API surface grows past a handful of endpoints, revisit
  Retrofit in a new ADR rather than adding it pre-emptively.
- OkHttp's Android platform probes `android.util.Log`; plain JVM unit tests set
  `unitTests.isReturnDefaultValues = true` so those probes do not throw.
