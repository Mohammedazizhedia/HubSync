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



## User-approved card content presentation addendum — 2026-12-18

### Visual direction boundary
The proposed matte-black arch/canopy with a gold edge was explicitly rejected by the user. It is not an approved design element. Keep the existing HubSync visual identity and refine spacing, hierarchy, shape consistency, readability and responsive behavior only. Do not invent a new header silhouette, palette or ornament.

### Item and group content lists
- Each entry in a card's content/action list is rendered as a separate compact tile/card, not a bare bullet row.
- Use a recognizable type-specific icon/mark: WhatsApp for WhatsApp, web/link for URLs, image for images, document for files, envelope for email, phone for phone actions. Prefer existing project assets and preserve licensing/brand-asset constraints.
- Keep icon, label/preview and action affordance aligned consistently. Do not let the icon replace a readable label where ambiguity is possible.
- Every tile and its contents remain clipped within the parent card/list bounds. Expanded content must not draw outside the card; use internal scrolling where content exceeds available height.
- Long URLs and mixed-direction text must remain inside their tile, use safe bidi handling and ellipsis/wrapping; tapping the tile performs the existing open action.
- Mirror the complete layout correctly for RTL/LTR, including icon/text order and action placement, without reversing direction-sensitive glyphs or URL/code content.
- Preserve existing item/group behavior and all current gestures/actions. These are presentation-only requirements.

### Acceptance additions
Verify WhatsApp, URL, image, file, email and phone tiles; multiple tiles in one card; expanded list clipping; long URL containment; Arabic/English/mixed-direction content; narrow phone and tablet widths; touch targets and existing actions. No overflow, clipping of essential controls, overlap or layout escape is acceptable.


## Clarification — content icons, not a new menu

Type icons/marks belong immediately beside their corresponding content entries within the existing item/group card. Do not add a separate icon menu or replace the group-management overflow popup with a nested menu of tiles. Preserve existing card tap behavior, group-management commands, and strict parent-card containment. Use existing project assets for recognizable brand marks (especially WhatsApp) where available; do not approximate a brand logo with an unrelated generic glyph.


## Implementation note — inline type actions

The current source adds Call and WhatsApp actions beside phone values, Open link beside URLs, and Email beside email values within the existing item-card content row. This does not create a new menu or remove existing menu callbacks. The implementation remains pending exact-head CI and visual/device verification.


Collapsed group previews must use the same adjacent type-mark principle as expanded item cards. The preview row follows the active locale direction while phone, URL and email values retain LTR text direction.

Phone previews use a neutral telephone type mark. The WhatsApp brand mark is reserved for the explicit WhatsApp action, not used as a generic phone-type marker.


## Header and group title implementation details

Keep the existing header silhouette and visual identity. Controls follow locale direction in the order Groups, My Notes, Settings, Close, then overflow; each has a minimum 40dp target and an accessible description. Group titles remain a single line with ellipsis, and the group header follows locale leading/trailing alignment.


## Experimental header trial — 2026-12-18

**Status: EXPERIMENTAL — awaiting user review; not approved/final.** The recent header/group-header changes are a reversible trial only: control order/placement, relative padding, minimum 40dp hit targets, accessibility descriptions, locale-aware direction/alignment, and one-line title ellipsis. Keep the trial isolated from unrelated shelf behavior. If the user rejects the result or device review exposes layout/interaction problems, revert this header trial without undoing unrelated work. Do not treat this section as approval of a new header design. The black arch/canopy proposal remains explicitly rejected.
