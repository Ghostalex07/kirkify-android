# ADR-0002: Effect artwork, typography and asset rights

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

The web product has 13 effect thumbnails built from third-party source-face
photos, plus four audio tracks whose README flags YouTube-sourced rights. The
Phase 0 audit recommends not bundling those assets without verified rights.
The Android UI still needs a distinctive, legible way to show all 13 effects.

## Decision

- Bundle **no** third-party portraits, source-face photos, model weights or audio.
- Render each effect as an original abstract `FaceMark` (arch, eyes, mouth)
  generated in Compose from catalog index, paired with the official ID and a
  human label. This is functional typographic/monogram artwork, not a likeness.
- Use **Bricolage Grotesque** (Google Fonts, SIL OFL 1.1) with static instances
  for display and text. The OFL text ships in
  `app/src/main/assets/licenses/OFL-BricolageGrotesque.txt`.
- Use Kotlin, Compose, AndroidX and Material 3 under Apache 2.0.
- Keep effect IDs and names as product vocabulary; do not imply endorsement by
  named public figures.

## Consequences

- The APK is legally safer and much smaller than shipping web photo/audio assets.
- Visual identity comes from typography, color and layout rather than stolen
  imagery, and stays consistent on every density.
- If licensed portraits are obtained later, replacing `FaceMark` is a local
  presentation change; IDs and contracts do not move.
