# Legacy History Sync — Safety Design

Date: 2026-12-14

## Current implementation

- History storage now writes a versioned envelope containing `schemaVersion`, `items`, and opaque deletion `tombstones`.
- The reader remains backward-compatible with the previous bare JSON array. Rows read from that legacy array keep `captureEligible = null`; they are not silently upgraded to trusted captures.
- New clipboard text and image captures are marked `captureEligible = true` only after the existing source-app privacy check succeeds.
- Remote rows are marked `captureEligible = false` and remain excluded from outbound auto-sync.
- Outbound auto-sync requires all of: capture-time eligibility is true, the row is not remote, sync is active, and Private Mode is off.
- Deletion tombstones are SHA-256 identities derived from item timestamp and content/image identity. The tombstone value does not contain clipboard text. Undo removes the corresponding tombstone; an expired deletion retains it.
- Startup filters tombstoned rows before publishing history and avoids deleting an image file if another retained row still references that path.

## Legacy rows and backfill

- `captureEligible = null` means the app cannot prove which privacy rules applied when the row was captured. Such rows stay local and are never auto-sent.
- The repository exposes `legacyBackfillCandidates()` as the source for a future review screen. This is not yet a user-facing backfill workflow and does not send anything.
- A future backfill must require explicit per-item user selection and confirmation. It must preserve original timestamps, groups, item identity, and image attachments; deduplicate by stable item identity; and exclude all durable tombstones.
- Records deleted before this version cannot be reconstructed as tombstones from the old bounded in-memory dismissed-text/image lists. Therefore the implementation must not claim historical deletion completeness or automatically replay old rows.
- No legacy backfill is enabled in this batch.

## Validation

- Added JVM tests for legacy-array migration, versioned-envelope round trip, opaque/stable tombstone identity, and auto-sync eligibility gates.
- The current source head is `cd677bea27a49b17a48b70ac904cd69ff2cd69c5`. CI is pending for the newest source batch; earlier CI attempts exposed compile errors that were corrected in subsequent commits. Do not claim this batch passed until its current run finishes.
- Physical phone/tablet tests are deferred per user instruction and remain recorded in `ROADMAP.md` for a later session.

## Next steps

1. Complete CI for the current source head and fix any reported failures.
2. Add repository-level tests for tombstone persistence across delete/undo/restart and image-path sharing.
3. Build a review-and-select backfill UI plus an explicit one-time outbound path; do not route selected legacy rows through the ordinary new-capture watcher.
4. Revisit the deferred physical-device checklist before declaring Batch A fully verified.
