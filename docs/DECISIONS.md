## 2026-12-15 — UX decisions

- Group naming and renaming initiated from the shelf now open the editor inside Settings; Settings also lists existing groups for direct rename.
- Group display prioritizes the group name over counters and auxiliary badges.
- Phone lookup is a digit-fragment search with Arabic-digit conversion and Egyptian local/international normalization. The WhatsApp target is always normalized to the international form for Egyptian local numbers.
- Clipboard duplicate suppression is time-bounded to the duplicate-callback window, not permanent for an unchanged timestamp/payload. A 400ms polling fallback is used for ROMs that omit change callbacks.
- Per-device acceptance and exact-head CI remain release gates.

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
