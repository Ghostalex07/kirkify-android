# ADR-0001: Single app module with manual dependency injection

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

Phase 1 needs a native foundation without inventing Phase 2–5 behaviour. The
project has one screen pair, one ViewModel, a catalog and a config object. Gradle
multi-module setups and Hilt add compiler plugins, generated code and build time
that only pay off with many modules or a deep dependency graph.

## Decision

Use one `:app` module with feature-oriented packages (`presentation/casting`,
`presentation/about`, `domain`, `core`, `data`). Use a small manual
`AppContainer` created by `KirkifyApplication` and constructor/ViewModel
injection. Do not add Hilt, KSP, Room, WorkManager or a storage layer.

If Phase 2 creates several repositories, they are added to `AppContainer` as
interfaces. If the graph later grows beyond a handful of collaborators, revisit
Hilt in a dedicated ADR rather than adding it speculatively.

## Consequences

- Fast clean builds, no annotation processing, no generated DI graph.
- Obvious construction and easy test doubles.
- Manual wiring must stay disciplined; the container is the only place that
  knows concrete implementations.
