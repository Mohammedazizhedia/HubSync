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
