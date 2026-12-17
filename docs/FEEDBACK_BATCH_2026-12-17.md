# HubSync — Sync and Theme Reliability Batch

**Date:** 2026-12-17  
**Branch:** `fix/sync-reconciliation-theme-2026-12-17`  
**Base commit:** `0ffd26fedbf2e98ed3a4e36cae9a55e6c36b7e31`  
**Status:** Approved for implementation; no release or merge authorized.

## Scope and order

### P0 — Correct initial shelf/history reconciliation
- Exchange item manifests between paired devices and calculate the missing-item union by stable identity.
- Preserve original timestamps, group membership, pin state, source metadata, and image attachments.
- Deduplicate shared items; honor deletion tombstones; make transfer idempotent and resumable.
- Keep privacy-unknown legacy rows local until the user explicitly selects and confirms them. Never silently upload the entire old clipboard history.
- Show a review summary before transfer and a completion/failure summary afterward.

**Acceptance:** if device A has 10 unique records and device B has 16 unique records with no overlap, both converge to the 26-record union; overlapping records are not duplicated. Repeating sync changes nothing. Deleted records do not resurrect.

### P0 — Make image synchronization observable and reliable
- Keep the image preference honored and report oversize/unsupported images visibly instead of silently skipping them.
- Review transport limits for LAN and Relay; support bounded chunking or a safe size policy where appropriate.
- Track each image as queued, transferring, received, failed, or retryable.
- Include selected legacy image attachments in the explicit backfill flow and preserve safe local paths.

**Acceptance:** a supported image appears on the peer with matching content identity; retries do not duplicate it; failures are visible and retryable.

### P0 — Repair QR pairing feedback and trust flow
- Preserve the current HUBSYNC1 compatibility path while surfacing scan cancellation, camera permission denial, malformed QR, and unsupported payload states.
- Make the roles explicit: one device displays; the other scans. Provide manual entry fallback.
- Do not enable HUBSYNC2 until its fingerprint confirmation, independent approval, replay protection, and two-device tests are complete.

**Acceptance:** the user always receives a clear result from scanning; successful pairing is confirmed on both devices; invalid/cancelled scans do not appear to hang.

### P1 — Fix shelf theme initialization
- The shelf shown from Settings must resolve its initial palette from the app's current theme before the first render.
- Day mode must appear light on first install/first launch without requiring the user to toggle themes twice.
- Theme changes must refresh the visible shelf immediately and persist across process restart.
- Preserve explicitly customized colors where the existing preference model allows it; do not apply a destructive blanket reset.

**Acceptance:** fresh install in Day mode opens a light shelf; Dark/Day/System changes update the shelf immediately; restart preserves the selected mode; custom shelf settings are not unexpectedly erased.

### P1 — Settings shelf preview and configuration parity
- Keep the shelf preview in a fixed, non-scrolling region below the Settings header. Search, category filters, and all settings content scroll beneath it; the preview must never move upward with the settings list.
- The preview is a decision surface: users must see the visual result before accepting/persisting the final change. Keep draft/preview state separate from committed preferences; provide explicit Apply and Cancel/Revert behavior for changes that would otherwise become permanent.
- Preview must represent the real shelf's panel/card/handle colors, transparency, gradient, typography, borders, sizing, and visual preset. It must not show private clipboard content.
- Apply the same contrast calculation to the preview and live shelf. Resolve text, metadata, icons, and type labels against the *composited rendered surfaces*, including panel transparency and both ends of panel/card gradients. Maintain WCAG AA 4.5:1 for normal text and at least 3:1 for large text/meaningful icons where feasible.
- Keep the existing ready-made Appearance presets and improve contrast rather than removing the preset collection. Test each preset against transparent and light backgrounds, including the Day preset.
- Preserve existing preference keys and customized values during migration or redesign.

**Acceptance:** preview remains stationary while the settings list scrolls; edits appear in preview without prematurely committing them; Apply persists and updates the live shelf; Cancel restores the last committed values; restart retains committed values; every exposed setting has a documented runtime consumer and deterministic verification step.
### Deferred — card/group interaction redesign
- Full redesign of card/group headers, count/icon chips, Paste count, and contextual action-card menus remains after sync, QR, theme, and settings-to-runtime parity are stable.

## Verification gates
- Add deterministic unit tests for identity union, duplicate handling, tombstone precedence, metadata preservation, image transfer bounds/retry, and theme resolution.
- Run the repository CI on the exact final commit: Debug APK, signed Release APK, unit tests, XML validation, and artifact upload.
- Device validation is required on both paired devices for union sync, images, QR pairing, and first-launch light theme.
- Do not mark a gate complete from source changes or hosted CI alone.
- Keep the V1 Stable rollback and established signing identity unchanged. Do not merge to `main` without explicit user approval.


## Source audit notes (2026-12-17)

- Pairing UI and the HUBSYNC1 secret decoder are present, including camera/manual entry and scanner outcome feedback. This does not prove the camera/QR/peer handshake works on physical devices.
- Watcher startup baselines the existing history, so only new privacy-eligible captures flow through automatic sync. The existing backfill ledger has no completed selection UI or selected-item dispatch path.
- Existing remote insert methods do not retain the source item's timestamp, group, pin state or stable identity. A dedicated legacy import API is required before historical union can be considered safe.
- Outbound images larger than 4 MiB are currently skipped after a diagnostic log; the user receives no failed/retryable status. Per-item transfer states and retry UX remain unimplemented.
- Do not mark QR or Sync closed from these source inspections. Device round-trip and exact-head CI are still required.
