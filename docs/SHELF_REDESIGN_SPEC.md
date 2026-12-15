## 2026-12-15 — Group header and phone card refinements

- Group header order reserves the flexible text slot for the group name; count metadata is compact and file indication is reduced to a small glyph.
- The group selector has a wider allocation in the shelf top bar.
- Phone actions use equal-width, single-line pills to prevent labels such as Copy from wrapping. Egyptian phone numbers are normalized before dialing and WhatsApp launch.
- The shelf's quick-note card opens the latest note as a read-only card on tap; long-press opens that note in the editor. The approved shelf visual treatment is retained.

## 2026-12-15 — Synchronized per-card names

- Initial text/image sync carries an opaque stable identity derived from origin device, original timestamp, content kind, and SHA-256 payload digest.
- Both peers persist the same origin identity with the card. Rename and clear use a separate encrypted name-only event; clipboard content is never retransmitted.
- Receiver persists name revisions before acknowledging. Older revisions cannot overwrite newer ones. Legacy cards without a shared identity remain local until a new content sync establishes one.
- Added protocol validation and snapshot round-trip regression tests. Exact-head CI and bidirectional device acceptance remain pending.

# HubSync Floating Shelf — Approved Redesign Specification

**Approval:** user approved this design and requested execution on 2026-12-14.
**Scope owner:** Floating Shelf presentation, controls, menu customization, and drag/drop affordances.
**Implementation status at approval:** specification approved; implementation not yet verified.

## Product invariants

- Preserve application ID `com.bfbai.superhub`, signing identity, user data, existing preference keys unless a reviewed migration is required, clipboard capture, History, groups, privacy filtering, and sync behavior.
- Do not change the shelf's default position or introduce automatic relocation to screen center.
- The closed shelf remains draggable. A tap opens it.
- The shelf's own small handle icon is distinct from the Android launcher/app icon. Restore the previously approved first shelf-handle design; do not change launcher artwork as part of this task.
- Preserve existing group-note behavior and the standalone My Notes feature as separate workflows.

## Three presentation states

### 1. Closed and edge-docked
- Render a compact, polished side grip/tile attached to the selected screen edge.
- Show the approved shelf-handle icon and item count clearly.
- Keep a comfortable touch target and discoverable open action without a long, visually heavy bar.
- Retain existing edge anchoring, position persistence, and drag behavior.

### 2. Closed and free-positioned away from screen edges
- When the user has manually dragged the closed shelf away from the edge, render a compact near-square floating tile instead of the current long thin rectangle.
- Include the shelf-handle icon, item count, and concise tap-to-open cue such as **Drag or view**.
- Match the visual language of the compact floating drag/drop affordance.
- Keep the tile draggable and tappable.
- Do not move it automatically to the center or change the user's saved/default position. Shape follows its current position; position does not follow shape.

### 3. Open workspace
- Present a legible, organized shelf workspace with groups, device attribution, and content actions.
- Provide a quick-note surface above the group list where specified, without merging standalone notes into group notes or clipboard History.
- Keep controls aligned and sized consistently; preserve phone/tablet adaptability and RTL/LTR.

## Header controls and menu

- Header control order: **Groups dropdown → My Notes (pencil) → Settings → Close (X)**.
- Remove Settings and Close Shelf from the overflow menu; they remain accessible through the header.
- Groups opens the existing group/multi-select workflow.
- My Notes opens the standalone notes workflow. Existing per-group notes remain independent.
- Move App status & diagnostics out of the overflow menu into the appropriate in-app diagnostics/status section.
- Use the approved default overflow actions and order:
  1. Group & multiselect
  2. Cleanup and undo
  3. History & shelf
  4. Private mode
  5. Pair device
- Reduce menu width and tighten row padding while preserving readable labels, RTL, touch targets, and accessibility.

## Configurable menu and workspace

Provide Settings controls for:
- Master visibility of the overflow menu, with an alternate recovery path through the persistent Settings header control.
- Independent visibility of optional menu actions.
- Persistent drag-and-drop action ordering and Reset to defaults.
- Search visibility and search behavior.
- Header-control visibility where hiding a control cannot remove an essential recovery route.
- Menu width/density and shelf closed/open appearance controls where supported.

Essential actions and recovery paths must not become unreachable. Reset restores default order and visibility only; it must not modify notes, groups, clipboard history, or user data.

## Drag and drop

- Make the external **Drag here** target a compact near-square surface with a thin outline and a matching linear icon in the border/accent color.
- Keep the label centered and readable; show clear entered/accepted/rejected states.
- Preserve a generous hit target and all existing MIME validation and privacy checks.
- Menu reorder drag/drop must show a drag handle, insertion position, and persist the new order across process restart.
- Do not claim menu reorder is functional until interaction and persistence tests pass.

## Acceptance gates

1. Edge-docked closed state remains at the user's chosen edge and has the refined grip/icon/count.
2. Free-position closed state becomes near-square only when away from edges; it does not change the stored/default position.
3. Tap opens the shelf; drag changes position; position survives restart and mode transitions.
4. Open state, quick note, groups, standalone My Notes, and device labels render correctly without changing their data ownership.
5. Header order and actions match the specification; Settings and Close are absent from the overflow menu.
6. Overflow menu uses the five approved default actions, is narrower, and supports persistent reorder, independent visibility, master visibility, search toggle, and Reset.
7. Diagnostics are reachable inside the app, not the overflow menu.
8. Drag here target has the approved near-square visual treatment and retains privacy/MIME validation.
9. Automated tests and exact-head Debug/Release CI pass; physical phone/tablet checks are recorded separately.
10. No regression to app identity, signing, user data, clipboard capture, History, privacy, groups, or synchronization.

## Deferred evidence / open reference

The prior first shelf-handle artwork is not embedded in this specification. Implementation must identify and reuse the exact existing/approved shelf icon from repository history or assets; it must not substitute the launcher icon or invent a different mark. If the original asset cannot be located, record that specific blocker rather than silently choosing a replacement.

## Implementation checkpoint — 2026-12-14

Source changes are now present on `fix/privacy-disclosure-sync-v1`:
- Closed shelf now uses the existing shelf-specific `ic_tile_shelf` vector (not the launcher icon), item count, and a compact label. The free-position closed state uses a configurable near-square size; edge-docked state retains its narrow grip dimensions.
- Drag release preserves the tile center while switching between edge and free-position geometry. The existing saved position and snap flags remain the source of placement; no automatic centering was added.
- Header now has Groups, My Notes, Settings, and Close controls. Settings and Close were removed from the overflow menu; App status/diagnostics was removed from the menu and is already available under Settings → Troubleshooting.
- Overflow menu now has the five approved actions, persistent order/visibility APIs, master visibility, search visibility, configurable width, and a long-press drag reorder editor in Settings.
- Added keyboard focus handling for menu search, a configurable square external Drag here target and linear vector icon, and a quick-note card above the shelf content backed by the separate PersonalNotesRepository.
- Added unit tests for default menu order, normalization, duplicate/unknown IDs, and preserving hidden action order.

**Verification boundary:** provider-native reads confirm these files exist on the branch. No Gradle build, unit-test run, GitHub Actions run, APK, or physical-device validation has yet been confirmed for this source batch. The original first shelf icon is represented by the existing shelf-specific `ic_tile_shelf` asset; visual confirmation on the device remains open.

### Additional source checkpoint

- Extracted closed-shelf geometry into `ShelfClosedGeometryPolicy`; the policy now explicitly distinguishes hidden, edge-docked, and free-position closed states.
- Added unit cases for edge dimensions, free-position square dimensions, opt-out behavior, and hidden touch sliver.
- The quick-note card is a preview/entry point to standalone My Notes, not a separate group note store.

### Edge-grip sizing decision

The default edge-docked grip is now compact (38 × 82 dp), rather than the previous narrow 24 × 150 dp strip. Existing custom dimensions are preserved. Only the untouched legacy defaults (24 × 150 dp) are migrated, and the saved tile center is adjusted to avoid an apparent position jump. The free-position square remains independently configurable.

### Interaction refinement

- The quick-note card opens the standalone My Notes editor directly in new-note mode; the header pencil opens the notes list.
- Menu reorder items retain stable composition identity while moving so a reorder gesture is not cancelled by row re-indexing.



## Drag-reorder hardening — 2026-12-14

- Centralized menu reordering in `ShelfMenuOrderPolicy.move(order, id, delta)`; the Settings drag gesture now delegates to the same deterministic policy used by tests.
- Added regression coverage for upward/downward movement, top/bottom clamping, unknown IDs, and preservation of all menu actions (including hidden actions).
- This removes duplicated inline list-mutation logic and gives the drag interaction a testable reorder contract.
- Status: source and tests committed; hosted CI execution is pending. This does not prove physical touch interaction or process-restart persistence on a device.


## 3D floating-card appearance — 2026-12-14

- Floating shelf cards use a restrained elevation/shadow, subtle outline, and softly increased corner radius. The treatment applies to the free-position closed tile, quick-note card, individual item/image cards, and group containers.
- Settings → Shelf exposes a master enable/disable switch, elevation depth (0–20 dp), and extra corner rounding (0–12 dp). Values are persisted through the existing ShelfSettings registry and participate in the normal settings reset behavior.
- The visual treatment must preserve compact layout, text contrast, existing touch targets, card spacing, and phone/tablet responsiveness. Avoid heavy shadows or exaggerated perspective that reduce readability.
- Acceptance: compare light/dark themes on phone and tablet; verify disabled mode removes elevation, changed values survive app restart, and shelf gestures/drag targets remain unaffected.


## User-approved unified shelf layout and visual controls — 2026-12-15

The user approved consolidating the current Groups list and current Shelf content list into one unified content area, with one toolbar only. Do not add a second persistent group-navigation strip.

### Single toolbar
- Keep one compact toolbar containing the standalone My Notes shortcut, Settings, a Groups dropdown, overflow (three dots), and Close.
- The Groups dropdown is the only persistent group-navigation control. It lists the user's existing group names and provides direct navigation, including an All choice; support search/filtering when group count grows.
- The content area below is one unified list/workspace presenting existing groups and their contained items with expandable/collapsible group sections. Do not maintain separate Groups and Items lists.
- Do not add a second horizontal row of group names.
- Keep display filtering/view choices (All, Text, Images, Links where supported by the existing content model) compact without adding another permanent toolbar row or bloating the overflow menu.
- Preserve existing group names, ordering, membership, item identity, and data ownership. This is a presentation/navigation consolidation, not a data migration.

### Overflow menu length
- Reorganize overflow actions into concise functional sections or nested submenus rather than appending every new action as a flat row.
- Avoid duplicate entries for My Notes, Settings, group navigation, or Close when those actions already have dedicated toolbar controls.
- Keep essential actions reachable; settings visibility controls must retain a recovery route.

### Settings Studio — independent visibility and appearance
Every new or changed visual control must be configurable in Settings, including:
- Independent show/hide for My Notes, Settings, Groups dropdown, overflow, and Close controls, with safe fallback/recovery paths for essential actions.
- Independent visibility of supported content filters/view modes and search.
- Unified list density, group expansion defaults, and group dropdown search behavior.
- Per-surface 3D enable/disable for the floating shelf tile, group cards, item cards, image cards, and quick-note card, plus a global 3D master switch.
- 3D depth/elevation and corner rounding controls; preserve existing depth and rounding ranges unless a reviewed design change is needed.
- Per-surface reset and global reset to defaults. Hiding or resetting presentation controls must never delete, move, or alter user data.
- Preview/apply/cancel behavior for visual changes where practical; do not persist a preview until Apply.

### Pairing QR and theme acceptance
- QR code must remain unobstructed: reserve a clean scan area/quiet zone, keep all explanatory text outside and below the QR, and do not place labels, icons, or overlays on top of the code.
- Pairing screen must use the app's effective theme (explicit Light/Dark/System preference), not blindly follow the device theme when the user has selected an app-level override. Background, surfaces, text, icons, and instructions must have readable contrast in both modes.
- QR readability and scan-safe contrast are non-disableable functional requirements.

### 3D card acceptance
- Visible 3D treatment applies to the floating shelf and individual group cards (and supported item/image cards), with restrained elevation/shadow and rounded surfaces.
- User can disable the treatment globally or independently per supported surface, adjust depth and corner rounding, and restore defaults.
- Validate clipping, contrast, touch targets, drag gestures, and performance in both themes and on phone/tablet. Compilation alone does not prove visible 3D acceptance.

### Status
- User approval of this scope is confirmed on 2026-12-15.
- The current source repair batch passed CI run 593 at commit 3c33e5d49bd9ab82fced79c226b73d56a51dfd3f; this validates the current repair source only, not this newly approved unified-toolbar implementation.
- QR decoding and physical-device confirmation of the four visual blockers remain open. Unified-toolbar implementation has not yet been started or verified.

## Per-card custom names — approved 2026-12-15

- Every individual shelf item/card (including image cards) can have its own user-defined display name, independent of its content, source app, and containing group.
- Provide a clear per-card rename action in the card controls. Editing or clearing the custom name must not alter clipboard content, timestamps, group membership, pin state, paste state, or sync payloads.
- The custom name is optional. When absent, preserve the current card presentation unchanged.
- Add a dedicated Settings control: **Show/allow card naming**. When disabled, hide the rename action and name-entry UI; preserve all names already saved so enabling it restores them.
- Keep naming preference separate from card visibility and group naming. Do not rename groups when renaming an individual card.
- Persistence must use a stable, collision-resistant item identity and remain local-only unless a separate sync requirement is explicitly approved. Never derive a display name from clipboard secrets automatically.
- Acceptance: name two different cards independently; edit and clear a name; restart the app and confirm persistence; disable/enable naming and confirm saved names remain; verify image cards; confirm clipboard content and existing sync/history behavior are unchanged.
- Implementation and automated validation are pending; this section records approved scope, not a completed feature.

## Implementation checkpoint — per-card naming and menu ordering (2026-12-15)

- Source now includes optional ShelfItem.customName, local history snapshot persistence, and backward-compatible null defaults for old records.
- Text and image cards display a saved name and provide a per-card save/edit/clear action when cardNamingEnabled is enabled in Settings. Disabling the setting hides the action but preserves names.
- The existing overflow menu action list remains drag-reorderable in Settings; a reset control now restores Groups & multiselect → Cleanup & undo → History & shelf → Private mode → Pair device.
- Automated snapshot regression coverage has been added. Exact-head CI run 630 is pending; this is not yet marked build-validated or physically accepted.
- Acceptance gate: independently name multiple cards, edit and clear, restart persistence, disable/enable retention, image-card coverage, and drag/reset menu order on phone/tablet. Confirm no change to clipboard content, grouping, or sync behavior.
