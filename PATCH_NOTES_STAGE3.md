# HubSync Stage 3 – Shelf and Group Workflow

## Changes in this stage

- Removed the visible vertical grip from the collapsed shelf. The shelf root remains the drag/touch surface; this is a visual removal, not a change to the shelf's data or gesture model.
- Added an **Add to existing group** action to multi-select mode.
- Added `HistoryRepository.addToGroup(...)` to assign selected existing items to a chosen group while preserving item identity and repository normalization.
- Existing groups are discovered from current history items and shown in the shelf action menu. The action reports success and exits selection mode.

## Existing capabilities confirmed in the supplied source

- Multi-select mode and select-all.
- Create a group from selected items and rename it.
- Remove selected items from groups.
- Pinning support (`isPinned`) and pinned-aware cleanup.
- History search and item grouping metadata.
- Undo support for deletions.
- Settings export/import through JSON.
- Shelf live preview and style settings.
- Clipboard capture queue with bounded pending requests and snapshot-first capture.

## Still requiring implementation / verification

- Full six-template shelf theme catalog with live preview and per-device template persistence.
- Reorganized settings navigation with search and category landing pages.
- Expanded smart search filters, favorites semantics, activity log UI, recycle bin persistence, and data backup/restore workflow.
- Clipboard consecutive-copy regression test against the user's Claude Code copy flow.
- Real two-device synchronization test.

## Validation

A local Kotlin compile was attempted with `./gradlew :androidApp:compileDebugKotlin`. It could not start because the environment could not resolve `services.gradle.org` (network DNS unavailable). This is not a successful build. Run the repository's GitHub Actions workflow to obtain the authoritative compile/test result before installing an APK.
