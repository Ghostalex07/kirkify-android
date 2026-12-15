# ADR-0011: Simulated backend tests with MockWebServer

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

Phase 2 adds HTTP behaviour that must be verified without a running Python
worker, a hosted backend or network access. The client must be tested for
multipart shape, status mapping, timeouts, refused connections, cancellation
and malformed responses.

## Decision

- Use `mockwebserver3-junit4` 5.5.1 in JVM unit tests; each test starts and
  closes its own server and constructs a real repository with a real OkHttp
  client. No production dependency on MockWebServer.
- Pure mapper tests cover every verified status and response shape without a
  socket.
- Cancellation is tested with a delayed response (`headersDelay`): the test
  cancels the coroutine, asserts completion within a timeout and lets the test
  verify the call was canceled. The delay is small enough for CI and never
  depends on wall-clock sleeps in production code.
- Network-security XML is asserted in Robolectric for the merged debug config;
  the release APK is inspected after assembly with `aapt2 xmltree`.
- No test requires the real web repository, emulator or Fly.io.

## Consequences

- CI runs the whole HTTP suite in seconds on the JVM.
- MockWebServer verifies what the client sends and how it reacts, not whether
  the real Express service behaves as audited; contract drift must be caught by
  updating the audit and tests together.
- Device/TLS behaviour and real network changes remain outside this suite.
