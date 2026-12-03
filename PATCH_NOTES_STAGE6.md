# HubSync Stage 6 — clipboard queue hardening and build 329

## Implemented

- Added tracking for the snapshot currently being processed by the serialized clipboard queue.
- Duplicate detection now checks the active request as well as queued requests. This closes a race where the clipboard listener and 1.5-second polling fallback could enqueue the same snapshot before the active request updated `lastClipTs`.
- Snapshot equality checks payload as well as timestamp, so two different payloads sharing a millisecond timestamp are not treated as the same queued snapshot.
- Kept callback-edge snapshots and polling snapshots inside the same queue; neither path processes a captured snapshot outside the serialized request flow.
- Added per-section reset actions for Appearance, Shelf, Capture, Groups, Privacy, and Tools. Resetting a section leaves history and paired devices untouched; Sync intentionally has no reset shortcut to avoid silently deleting pairings.
- Set delivery metadata to version 1.0.2 / build 329.
- Removed the duplicate `BFB.txt` and nested historical ZIP from the delivery source tree.

## Preserved

- `applicationId = com.bfbai.superhub`.
- Existing preference names and stored data model.
- Release signing configuration and GitHub Actions secret names.
- Existing history, group, sync, and pairing data structures.

## Verification

- ZIP integrity and source-tree checks: passed after packaging.
- Android/Gradle compile: not completed. Gradle 8.9 is not cached in this environment and the wrapper failed resolving `services.gradle.org` (`UnknownHostException`).
- APK: not produced.
- Rapid-copy tests on the target device: still required; Android can coalesce clipboard callbacks and access to the clipboard is OS/app dependent.
- Security audit and multi-device regression test: still pending.

This source package is not an installable APK. Do not uninstall the installed app or clear its data. An in-place release update must use the exact same signing certificate as the installed build.
