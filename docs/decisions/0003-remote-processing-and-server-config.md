# ADR-0003: Remote processing and a typed, provider-neutral server config

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

Face swapping requires InsightFace/ONNX models and a Python worker. Porting that
to Android is out of scope for Phases 1–7. The only previously configured host
was a suspended Fly.io app; the brief forbids any Fly.io dependency and forbids
inventing a production URL.

## Decision

- Keep processing remote. The APK bundles no models and performs no image work.
- Define `ServerConfig` / `ServerEndpoint` in `core/server` with a validated
  environment (`DEVELOPMENT`, `PRODUCTION`) and base URL.
- Release builds ship `SERVER_BASE_URL=""`, which parses to
  `Unconfigured`. Debug may use `http://10.0.2.2:3000/` (emulator loopback).
- Production rejects cleartext; development allows it only for loopback hosts.
- Do not add fly.toml, deployment scripts, `FLY_API_TOKEN`, Fly URLs or a Fly
  Gradle dependency. GitHub Actions contains no deploy step or secrets.
- Future hosting is independent: an HTTPS base URL will be supplied at build
  time and read through the same typed config.

## Consequences

- The app can be built and reviewed without a live backend, and the About screen
  says so honestly.
- No production host is baked into history.
- Phase 2 must add the actual transport behind `UploadRepository`; Phase 1 only
  fixes the contract and failure vocabulary.
