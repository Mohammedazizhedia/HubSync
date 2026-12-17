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
- Replace the two-card mock with a substantially faithful, responsive shelf preview that reflects the real panel, handle, group/card hierarchy, typography, icon treatment, spacing, gradients, borders, opacity, and selected visual preset.
- Audit every shelf-related setting exposed in Settings against its actual runtime consumer. A control is not complete merely because it saves or changes the preview; verify that the live shelf receives the value and refreshes without restarting or toggling another setting.
- Keep preview-only sample content clearly separate from real clipboard/history data; never expose private clipboard contents in the preview.
- Preserve existing preference keys and customized values during migration or redesign.

**Acceptance:** every displayed setting has a documented runtime consumer and a deterministic verification step; changing it updates the preview immediately and the live shelf at the next safe refresh; restart retains the value; no setting silently resets another.

### Deferred — card/group interaction redesign
- Full redesign of card/group headers, count/icon chips, Paste count, and contextual action-card menus remains after sync, QR, theme, and settings-to-runtime parity are stable.

## Verification gates
- Add deterministic unit tests for identity union, duplicate handling, tombstone precedence, metadata preservation, image transfer bounds/retry, and theme resolution.
- Run the repository CI on the exact final commit: Debug APK, signed Release APK, unit tests, XML validation, and artifact upload.
- Device validation is required on both paired devices for union sync, images, QR pairing, and first-launch light theme.
- Do not mark a gate complete from source changes or hosted CI alone.
- Keep the V1 Stable rollback and established signing identity unchanged. Do not merge to `main` without explicit user approval.
