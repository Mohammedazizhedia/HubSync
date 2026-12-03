# HubSync — Changelog

> **BFB.AI · Built For Benefits, by AI**

## 1.0.2 (build 329) — 2026-12-03

- Prevent the clipboard listener and polling fallback from queueing the same in-flight snapshot twice.
- Keep rapid clipboard snapshots serialized through the capture queue, including the polling fallback path.
- Add section-specific settings reset controls while preserving history and paired-device data.
- Preserve the existing six muted shelf presets, idle opacity control, settings categories/search, and add-to-existing-group workflow from the 328 source baseline.
- Remove the duplicate BFB.txt copy and the nested old source archive from the delivery ZIP.
- Preserve applicationId, existing preference keys, release signing configuration, and GitHub Actions secret names.

Verification: source archive and metadata checks completed. A local Android compile could not start because Gradle 8.9 is not cached and services.gradle.org could not be resolved. No APK is included; release build and device testing remain pending.

## 1.0.1 (build 328) — 2026-12-02

- Preserve queued clipboard snapshots so rapid copy events are not all resolved against the latest clipboard value.
- Keep QR pairing generation and provide a direct Pair device entry from the shelf menu.
- Reorganize the shelf overflow menu into History, Pairing, Groups, Content management, Privacy & Security, and Diagnostics.
- Update the shelf preview while appearance sliders are being adjusted.
- Add BFB.AI brand signatures to the splash, shelf footer, and documentation.
- Use descriptive APK filenames containing app name, version, build number, and build type.

