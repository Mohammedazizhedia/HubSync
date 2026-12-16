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


## Additional shelf navigation and personalization requirements — 2026-12-14

### Search inside the open shelf and menu visibility controls
- Add an optional search field inside the **open shelf workspace**, not inside the overflow/menu list. It searches shelf content (saved text, notes, groups, and supported item metadata/content) and filters the visible shelf results without changing or moving the menu actions.
- The search field can be independently shown or hidden from the shelf/settings customization controls.
- Add a dedicated menu-configuration screen in Settings that controls visibility of every menu action and persists those choices. Search is not a menu action and is not controlled by the menu's per-action visibility list.
- Allow the entire overflow menu to be shown or hidden from Settings. Hiding the menu must not remove access to essential actions; provide a clear alternate Settings entry point and preserve accessibility/back navigation.
- Keep the default action order from the section above for first run and Reset. Hidden actions retain their saved relative order when shown again.
- Drag-and-drop reorder remains available for visible actions, and the selected order persists across restarts.

### Three explicit shelf presentation states
1. **Edge-docked closed state:** compact, refined grip/tile beside the screen edge; easy to discover and tap without obstructing content.
2. **Free-position closed state:** when the user moves the closed shelf toward the middle of the screen, render a balanced near-square floating tile rather than a long thin rectangle. It must clearly communicate tap-to-open and remain draggable.
3. **Open state:** the full organized shelf workspace. Opening/closing transitions must preserve the current shelf position and avoid jumps.

### Drag/drop refinement
- Use a visually coherent, near-square drop target with a thin outline and a matching linear icon.
- Keep the **Drag here** label legible and centered, with clear active/hover/accepted/rejected states.
- Maintain a generous hit target while keeping the visual footprint compact; do not weaken existing drop validation or privacy filters.

### Acceptance additions
- Search can be independently toggled; hidden search is absent from the menu and does not leave a dead gap.
- Every menu action can be independently shown/hidden; whole-menu visibility is persistent and recoverable through Settings.
- Reordering, visibility preferences, and reset survive process restart and do not alter action permissions or underlying functionality.
- Verify edge-docked, centered-closed, and open states at phone and tablet sizes, including drag/drop, touch target, accessibility, and screen-edge insets.


### Essential actions and recoverable customization — 2026-12-14
- Menu customization must distinguish **essential/core actions** from optional actions. Essential actions must remain available and must not be hideable when hiding them would block a necessary workflow or recovery path.
- Settings must always remain reachable, even when the entire overflow menu is hidden. Provide a clear alternate Settings entry point in the shelf or another persistent app surface.
- Optional menu actions may be independently shown/hidden and reordered. Hidden actions retain their saved relative order.
- Provide **Reset to defaults** for visibility and ordering. Reset restores the canonical default menu order and default visibility without deleting notes, shelf content, groups, or other user data.
- Make the essential/optional distinction clear in the customization UI so users understand why some actions cannot be hidden.
- Acceptance: with the overflow menu hidden and optional actions disabled, Settings and all essential recovery/navigation paths remain reachable; reset restores defaults without data loss.

### Overflow menu dismissal defect — 2026-12-14
- **Observed defect:** after opening the overflow menu/list, it does not close when expected.
- **Required behavior:** the menu must be dismissible reliably through the standard dismissal paths supported by the UI (outside tap, Back, and choosing an action where appropriate). It must not remain stuck open or block interaction with the shelf.
- **Acceptance:** open the menu, dismiss it using each supported path, reopen it, and verify the menu state remains responsive across repeated cycles on phone and tablet. Confirm action execution still works and dismissal does not accidentally trigger an underlying shelf action.
- Track this under **Batch C — Menu + notes**. This is a reported defect, not yet diagnosed or fixed.


## Build 331 acceptance failures reported by user — 2026-12-14

The user installed/tested Release build 331 and reported these items are still not delivered:

1. **Standalone general notes are not discoverable/present in the expected shelf workflow.** The NotesActivity exists and is reachable from Settings, but this does not satisfy the expected convenient entry in the Floating Shelf. Add an obvious standalone Notes entry at the first/second overflow-menu position and a note surface above the group list. Keep these personal notes independent of group notes and clipboard History; preserve local privacy and explicit-only sharing.
2. **Overflow menu ordering/customization is not applied as requested.** Implement the canonical default order already specified in this document, plus drag-and-drop reordering, persistent order, visibility controls, and exact Reset-to-default behavior. Do not remove essential recovery/navigation actions.
3. **Launcher icon appearance is unchanged.** Current manifest points to the existing `@mipmap/ic_hubsync` launcher icon and alternate aliases; changing the selectable icon option list alone is not an artwork update. Replace/update the actual launcher artwork only against the previously approved HubSync/BFB.AI icon direction; do not substitute Azkar artwork or alter package identity.
4. **Rapid consecutive clipboard copies still lose items.** Treat this as a P0 data-loss defect. Re-audit the entire event-to-snapshot path, not just queue capacity. A FIFO queue cannot recover intermediate clipboard values if multiple callbacks read the newest system clipboard value, or if accessibility click handling waits a fixed delay before reading. Capture immutable snapshots as close as possible to each copy event, correlate each trigger with its own clipboard change, preserve FIFO order, and never silently drop on queue saturation. Keep privacy filtering and source attribution intact.

### Acceptance gate for the next corrective release
- Standalone notes are reachable from the shelf without navigating through a group or Settings; existing group notes remain unchanged.
- Menu first-run and Reset order exactly match the canonical list above; user reorder/visibility survives process restart.
- Installed launcher icon visibly changes to the approved artwork on supported launchers; package ID and signing identity remain unchanged.
- A rapid burst of at least 5 distinct code blocks copied within sub-second intervals is captured exactly once each, in original order, with correct source attribution where available; repeat with app switching and paired-device sync. No accepted request is silently discarded. Automated deterministic tests and physical-device burst evidence are required.
- Build 331 is not considered acceptance evidence for these four items.

## Approved Floating Shelf redesign — 2026-12-14

The user approved the complete three-state shelf redesign and requested implementation. The detailed canonical specification is `docs/SHELF_REDESIGN_SPEC.md`.

Final clarifications:
- Do not change the shelf's default position or auto-move it to the screen center.
- A closed shelf docked to an edge uses a refined compact side grip.
- A closed shelf manually positioned away from the edges changes shape to a near-square floating tile; its position remains user-controlled and persistent.
- The open shelf remains the full workspace.
- Header order is Groups dropdown, My Notes pencil, Settings, Close X. Settings and Close are removed from the overflow menu.
- The overflow menu defaults to Group & multiselect, Cleanup and undo, History & shelf, Private mode, Pair device. It is narrower and configurable.
- Restore the first approved icon for the shelf handle itself, not the external launcher icon. Locate the exact earlier shelf asset/reference before changing it.
- The Drag here target becomes a near-square outlined surface with a matching linear icon; retain MIME and privacy validation.
- The user approved the visual direction; code implementation and verification are still open until supported by source/tests/CI/device evidence.

### Track F — first source implementation checkpoint (2026-12-14)

Source changes authored on `fix/privacy-disclosure-sync-v1`:
- Added the compact edge grip and near-square free-position closed tile with shelf-specific icon, count, and tap/drag cue. Geometry follows the user's manually chosen position; it does not auto-center the shelf.
- Added Groups, My Notes, Settings, and X controls to the open header; removed Settings, Close, and Diagnostics from overflow actions.
- Replaced overflow actions with the approved five-action default order and narrowed the menu.
- Added persistent menu order/visibility/master visibility/search visibility, header control visibility, width, and reset settings. Added long-press drag reorder UI.
- Added menu search with keyboard-focus support.
- Added configurable square Drag here target and a matching linear vector icon, preserving existing drag MIME/privacy validation.
- Added a quick-note preview/entry card above shelf content, backed by standalone My Notes storage and separate from group notes/clipboard History.
- Added JVM tests for menu order normalization.

**Not verified yet:** Gradle compilation, unit-test execution, exact-head GitHub Actions, visual comparison of the restored first handle icon, live drag/reorder interaction, preference persistence across process restart, and physical phone/tablet behavior.

