# HubSync Changelog

## 1.0.4 (build 331) — 2026-12-03
- Added independent open and closed shelf opacity controls with live preview, including gradient panel colors.
- Reworked the shelf menu hierarchy, added visual glyphs, and moved Settings to the final item.
- Added a dedicated light palette instead of reusing the dark Professional preset.
- Enlarged settings helper text and improved shelf preview proportions; preview now shows open and closed states.
- Increased the FIFO clipboard capture queue capacity to handle longer rapid-copy bursts.
- Preserve captured text in history if the shelf overlay is temporarily unavailable.


> **BFB.AI · Built For Benefits, by AI**

## 1.0.3 (build 330) — 2026-12-03
- Fixed consecutive clipboard capture deduplication when Android reuses clipboard timestamps.
- Improved multi-select hit targets, visible selection count, and item accessibility.
- Reorganized the shelf overflow menu into concise, actionable destinations.
- Fixed QR pairing code layout so long codes wrap below the QR image.

## 1.0.2 (build 329) — 2026-12-03

- Increment Android version metadata for this update.
- Includes the Stage 5 corrective source changes documented below.

## 1.0.1 (build 328) — 2026-12-02

- Preserve queued clipboard snapshots so rapid copy events are not all resolved against the latest clipboard value.
- Keep QR pairing generation and provide a direct Pair device entry from the shelf menu.
- Reorganize the shelf overflow menu into History, Pairing, Groups, Content management, Privacy & Security, and Diagnostics.
- Update the shelf preview while appearance sliders are being adjusted.
- Add BFB.AI brand signatures to the splash, shelf footer, and documentation.
- Use descriptive APK filenames containing app name, version, build number, and build type.


## Repository continuity update — 2026-12-15
- Added verified project state, a closed execution roadmap, architecture decisions, release history, and handover documentation.
- Recorded Gate 0 as current: obtain a fresh CI build/test result before advancing feature work.
- No application source, applicationId, signing identity, or version metadata was changed.

## Brand decision — 2026-12-15
- Approved the supplied HubSync logo as the default launcher icon. The existing `ic_hubsync` adaptive icon and enabled `AliasShelf` already match the reference.
- Retained the other launcher icon alternatives for user selection; no alternate icon was removed.
- No app version/build increment: this is an approval/status record, not a new APK.
