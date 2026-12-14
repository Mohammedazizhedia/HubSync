# HubSync Stage 6 — Build 330

## Implemented in source
- Clipboard capture deduplication now compares payloads instead of dropping every snapshot that reuses the previous Android clipboard timestamp. Different text payloads with equal timestamps remain queued and are processed in order.
- Multi-select checkbox has an explicit click target; item cards expose selection accessibility text; selection count now reads Selected: N / المحدد: N. Existing Group, Add to group, Ungroup, Delete, and Select All actions are retained.
- Shelf overflow menu no longer displays non-actionable section headings. It now presents direct actions for History & search, QR pairing, Groups & multi-select, Cleanup & undo, Private mode, Privacy/Security/Settings, App status & diagnostics, and Close shelf.
- Pairing code is split into readable chunks and displayed in a contained, wrapped code panel below the QR image.
- Version advanced from build 329 to 330 (1.0.3). Package/application ID and release-signing environment variable names are unchanged.

## Preserved
- Existing six visual presets: Ocean Glass, Graphite, Aurora, Frost, Emerald, Professional, plus Classic compatibility.
- Existing data, storage paths, app ID, sync/pairing formats, and signing secret names.

## Validation
- ZIP integrity and source structure are checked during packaging.
- Kotlin delimiter balance and workflow YAML syntax are checked.
- Full Gradle compile/unit test could not run in this environment because Gradle 8.9 distribution download failed with DNS `UnknownHostException: services.gradle.org`. GitHub Actions must perform the authoritative compile/test.
