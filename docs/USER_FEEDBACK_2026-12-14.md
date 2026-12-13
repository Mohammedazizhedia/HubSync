# HubSync — User feedback and acceptance plan (2026-12-14)

This document records the user's latest hands-on feedback. These are requested changes, not claims that the implementation is already complete.

## P0 — Preserve and repair clipboard/sync behavior

1. **Consecutive code-block copy:** fix rapid sequential copying of code blocks so every distinct copy is captured in FIFO order, without replacing earlier clipboard snapshots or creating false duplicates.
   - Acceptance: copy 5 distinct code blocks rapidly; all 5 appear once, in order, on the originating device and sync to the paired device.
2. **Legacy history synchronization:** identify why items created in older app versions are not being synchronized while new items are.
   - Acceptance: define a safe one-time/backfill policy; synchronize eligible legacy records without duplicating records already present or re-sending deleted/private content. Preserve original timestamps, item IDs, groups, and attachments where supported.
3. **Device identity labels:** show the connected peer's user-facing device name in the paired-device area and on received entries where appropriate.
   - Acceptance: both peers show stable, understandable device names; unknown/renamed devices have a safe fallback and do not rely on a transient IP address.
4. **Shared source group:** add a dedicated built-in group named **Shared** / **مشاركة** for received/shared entries. Keep it distinct from user-created groups and preserve source-device attribution.
5. **Per-device colors:** assign a stable, distinguishable color to each paired device and use it consistently for device labels/received-item markers. Maintain accessible contrast and avoid color as the only source indicator.

## P1 — Shelf menu, notes, and diagnostics

### Default overflow-menu order
1. Group & multiselect
2. Cleanup and undo
3. History & shelf
4. Close shelf
5. Private mode
6. Pair device
7. Setting

- Remove **App status & diagnostic** from the overflow menu.
- Relocate diagnostics into the appropriate in-app Settings / Help / About section without losing diagnostic capabilities.
- Add drag-and-drop menu reordering and persist the user's order. A reset action restores the exact default order above.

### Quick note
- Add a lightweight editable Note surface accessible from the first or second overflow-menu position.
- Show the Note entry/panel above the group list, alongside group names.
- Preserve note text across app restarts; define clear, private local-storage behavior and do not sync it unless the user explicitly enables that behavior.

## P1 — Pairing screen and clipboard import feedback

1. **Pair device theme:** pairing screen must follow the app's active light/dark theme and system/theme override consistently; no forced dark surface in light mode.
2. **QR caption:** move explanatory text/caption below the QR image; keep the QR itself clear and scannable.
3. **Import Pack from Clipboard:** replace repeated per-item warnings such as `/image hubsync : ignored sensitive or not text` with a single concise summary per import operation. Keep filtering/security behavior intact and provide an expandable details view only when useful.

## P2 — Floating shelf collapsed and drag affordances

1. Redesign the closed shelf when docked beside the screen edge so it looks intentional, compact, and consistent with the open shelf.
2. When centered/collapsed, do not show an awkward narrow vertical grip; use a professional near-square tile.
3. The closed tile should use the same visual language as the small floating shelf shown during drag-and-drop, with a concise label such as **Drag or view**.
4. The active drop target should use a near-square shape, a thin line icon matching the border color, and the label **Drag here**.
5. Preserve existing edge docking, drag/drop targets, accessibility, and touch behavior. Do not let the affordance consume excessive screen area.

## Cross-cutting constraints

- Start from the latest branch head and inspect existing implementations before editing; do not reintroduce already-fixed behavior.
- Keep existing app ID, user data, clipboard ordering, privacy filtering, group membership, undo, and sync security invariants.
- Distinguish source-level changes from executed tests, CI builds, and physical-device validation.
- Implement in isolated batches: (A) clipboard + legacy sync diagnosis, (B) device attribution + Shared grouping, (C) menu + notes + diagnostics, (D) pairing/import polish, (E) shelf visual redesign.
- Each batch must include regression tests and an updated implementation status. No phase is complete until its acceptance criteria are verified.
