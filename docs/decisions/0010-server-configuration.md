# ADR-0010: Provider-neutral server configuration

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

The production backend is not chosen. The original web deployment used a
suspended Fly.io app; the Android project must have no Fly.io dependency,
tooling, token or URL. An absent production URL must not block building or
testing, and the UI must state honestly that the server is not configured.

## Decision

`ServerConfig` is a pure, typed object parsed once from `BuildConfig` and
validated before any repository can issue a request.

- Environments: `DEVELOPMENT`, `TESTING`, `PRODUCTION`. Unknown raw values fail
  closed to `PRODUCTION`.
- Endpoint states: `Configured(baseUrl)`, `Unconfigured(reason)`, `Invalid(reason)`.
- Debug build: `SERVER_ENVIRONMENT="development"` and
  `SERVER_BASE_URL="http://10.0.2.2:3000/"` (emulator loopback to the developer
  host only).
- Release build: `SERVER_ENVIRONMENT="production"` and `SERVER_BASE_URL=""` by
  default, yielding `Unconfigured`. No production host is committed.
- Release can be pointed at an independent backend at build time with
  `-PkirkifyServerUrl=https://...`; the Gradle property is optional and is not a
  secret. `ServerConfig` validates it again at runtime.
- Production rejects any cleartext HTTP URL. Non-production allows HTTP only
  for `localhost`, `127.0.0.1`, `::1` and `10.0.2.2`.
- URLs with embedded credentials, query strings or fragments are rejected.
  Host names are lower-cased; the base path always ends in `/`.
- `AppContainer` supplies `UnconfiguredUploadRepository` /
  `UnconfiguredBackendStatusRepository` when no valid endpoint exists, so
  callers get `ServerNotConfigured` / `NotConfigured` instead of a crash or an
  invented host.
- The About screen displays the parsed endpoint state, including the explicit
  "Not configured in this build" message and the build environment.

Debug cleartext is additionally bounded by
`app/src/debug/res/xml/network_security_config.xml` (localhost, 127.0.0.1,
10.0.2.2). Release uses the main config: `cleartextTrafficPermitted="false"` and
system trust anchors only.

## Consequences

- Builds and tests pass with no backend URL; the unconfigured state is covered
  by unit tests and is visible in About.
- Configuring an independent backend is a build-time input plus an HTTPS URL;
  no hosting-provider files or credentials enter the repository.
- IMAGE loading of results in a later phase must use the same validated origin.
