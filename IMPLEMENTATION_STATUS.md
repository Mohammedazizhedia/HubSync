# HubSync implementation status — build 329 source

## Implemented in the current source tree

- Multi-select actions: create a group, add selected items to an existing group, ungroup, and delete.
- Shelf grip line hidden while preserving the existing drag interaction.
- Collapsed shelf idle opacity control; shelf returns to full visibility when opened or interacted with.
- Six muted shelf presets: Ocean Glass, Graphite, Aurora, Frost, Emerald, and Professional.
- Preset switching resets inherited tint/gradient/text-color flags to prevent one preset leaking into another.
- Settings category navigation and search, with a smaller persistent preview.
- Per-section reset actions for Appearance, Shelf, Capture, Groups, Privacy, and Tools; sync pairing data is deliberately excluded from one-tap resets.
- Clipboard snapshots captured at callback edge and passed through a serialized queue; polling fallback also uses the queue.
- Build 329 additionally tracks the active snapshot to prevent duplicate enqueue from listener/poll overlap.

## Existing functionality retained

- History search, pinning, cleanup controls, undo for deletion, grouping, and JSON settings export/import.
- Existing pairing/sync implementation and application data formats.

## Not verified / remaining work

- Full Android compile and signed APK generation.
- Real-device rapid-copy sequence test (especially Claude Code fast-copy bursts), image/text mixed sequence test, and OS-version coverage.
- Visual regression on the user's tablet and other screen sizes.
- End-to-end multi-device sync and pairing regression.
- Full security audit; encryption, pairing authorization, local network exposure, and sensitive clipboard storage need dedicated review.

## Compatibility safeguards

- Keep `applicationId` and existing preference/file keys unchanged.
- Keep the existing release signing configuration and GitHub Actions secret names.
- Never uninstall the installed app or clear app data to apply an update. A release APK must be signed with the same certificate as the installed app.
