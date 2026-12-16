# HubSync Stage 5 – corrective pass

This stage corrects issues identified in the Stage 4 source review. It is a source update, not a verified APK.

## Changes

- Reworked all six shelf presets toward muted, low-opacity glass surfaces. Card fills now use low alpha values; strokes are subtle and colors are desaturated.
- Every preset explicitly resets inherited card gradient, per-kind tint, rotating text colors, and panel gradient flags so switching presets cannot leak old vivid effects.
- Added a safe preference migration for the known Stage 4 Frost/Professional near-opaque defaults. It only lowers the old high-opacity preset defaults and disables inherited tint/gradient effects in that specific legacy case.
- Settings now has horizontal category navigation (All, General, Appearance, Shelf, Capture, Groups, Privacy, Sync, Tools), a search field, and a shorter shelf preview area.
- Clipboard change callbacks now snapshot the clipboard at the callback edge and enqueue that immutable snapshot through the serialized capture queue instead of directly processing it outside the queue.
- Periodic clipboard polling also submits snapshots through the same queue. Duplicate queued snapshots are ignored, and queue activity is logged without recording clipboard contents.
- Kept the package ID and existing preference names/data model intact.

## Verification status

- ZIP integrity: verified after packaging.
- Kotlin syntax scan: no parser-level `expecting` / unexpected-token diagnostics from the local compiler invocation.
- Full Android/Gradle compile: NOT verified. The Gradle wrapper could not download Gradle 8.9 because `services.gradle.org` was unreachable (`UnknownHostException`).
- Real-device clipboard sequence test: NOT performed. Android may coalesce clipboard callbacks and access restrictions vary by app/OS; the source changes improve ordering and snapshot handling but cannot be claimed to guarantee every rapid copy until tested on the target device.
- Visual device test and multi-device sync test: NOT performed.
- No APK was produced.

## Important

Do not uninstall the installed app or clear app data. A release APK must be signed with the same existing signing key to update the installed app in place.
