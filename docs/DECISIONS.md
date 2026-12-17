# HubSync — Decisions

## 2026-12-14 — Floating Shelf redesign approved

- Closed shelf presentation is position-sensitive, not position-changing:
  - Edge-docked: compact 38 × 82 dp grip.
  - Free-position away from left/right edges: configurable near-square tile.
  - Open: organized workspace.
- Do not auto-center the shelf or overwrite the user's chosen position.
- Migrate only the exact untouched legacy grip defaults (24 × 150 dp); preserve custom dimensions and adjust saved coordinates to preserve the visual center.
- Header controls are Groups dropdown → My Notes → Settings → Close X. Settings and Close are not overflow actions.
- Overflow defaults to Group & multiselect → Cleanup and undo → History & shelf → Private mode → Pair device.
- Menu order, action visibility, master visibility, search visibility, width, and optional header controls are user-configurable. Settings remains visible as the recovery route.
- Diagnostics belongs in Settings → Troubleshooting, not in the overflow menu.
- Quick-note entry is backed by standalone PersonalNotesRepository; it must remain separate from per-group notes and clipboard History.
- Drag here uses a square target and linear icon; existing MIME validation and privacy checks remain intact.
- Shelf-handle icon is distinct from launcher artwork. Reuse the shelf-specific `ic_tile_shelf` vector; visual match to the first approved design remains pending device confirmation.
- No change to app ID, signing identity, data ownership, clipboard behavior, or sync protocol.

## 2026-12-17 — CI candidate and release boundary

- A successful exact-head CI run is necessary but not sufficient for release acceptance. Build 332 artifacts remain candidates until Android instrumentation and required physical-device checks pass.
- Preserve application ID, persistent signing key, and existing user data. Do not increment version/build or replace the release signing identity as part of the current HUBSYNC2 safety work.
- Keep PR #4 draft; no merge to `main` without explicit user approval.
- HUBSYNC2 peers remain untrusted until the responder's signed final ACK is durably stored with the confirmed peer and the initiator verifies that exact ACK before promotion.

