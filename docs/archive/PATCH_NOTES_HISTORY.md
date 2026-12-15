# HubSync — Historical Patch Notes

These notes are preserved for provenance only. Their implementation and validation statements describe the historical point at which each patch was authored; they are not current project status.


---

# Archived source: PATCH_NOTES_SOURCE_ATTRIBUTION.md

# HubSync – Corrected clipboard source attribution patch

## Scope
This patch is intentionally limited to `ClipboardAccessibilityService.kt`. It does not change the app ID, stored data formats, sync protocol, or user settings.

## Changes
- Keeps `ClipDescription.timestamp` in the `System.currentTimeMillis()` time base, as specified by the Android API.
- Converts `AccessibilityEvent.eventTime` (uptime-based) to wall-clock time before comparing it with clipboard timestamps.
- Records the timestamp of the actual copy/selection event instead of using the later callback time where available.
- Removes the fallback to `lastRealApp`, which could attribute a new clip to an unrelated previous app.
- Rejects stale foreground history older than 10 seconds rather than silently assigning an old source.
- Refreshes the timestamp when consecutive accessibility events come from the same foreground package.
- Uses the clip timestamp in the clipboard-change listener instead of callback arrival time.
- Does not select an arbitrary inactive application window when no active application window is available.

## Validation performed
- Static source review of all source-attribution call sites.
- Confirmed the timestamp contract against Android's `ClipDescription.getTimestamp()` API reference.
- Confirmed that the patch does not modify applicationId, persistence files, encryption formats, or sync formats.

## Not validated
- Gradle/Kotlin compilation could not run in this environment because `services.gradle.org` was unreachable while Gradle 8.9 was being downloaded.
- No physical-device testing has been performed. Rapid-copy behavior, source attribution, and InstaPay compatibility still require Android device tests.

## Important
This is a corrected source-attribution patch, not a complete HubSync upgrade and not a release APK. The previously supplied `HubSync-first-pass-source-fix.zip` should not be used; this archive supersedes it.


---

# Archived source: PATCH_NOTES_STAGE1.md

# HubSync – Stage 1 patch notes

## Files changed
- `androidApp/src/main/java/com/bfbai/superhub/service/ClipboardAccessibilityService.kt`
- `androidApp/src/main/java/com/bfbai/superhub/service/ShelfController.kt`

## Clipboard source attribution
- Keeps `ClipDescription.timestamp` in the `System.currentTimeMillis()` time base, as specified by Android.
- Converts `AccessibilityEvent.eventTime` from uptime-based time to wall-clock time before comparisons.
- Uses copy and text-selection event times as the source-event timestamp.
- Uses the clipboard's own timestamp in clipboard-change and pre-capture privacy checks when available.
- Removes the stale `lastRealApp` fallback, which could attribute a clip to an unrelated previous app.
- Limits foreground-history attribution to a recent 10-second window.
- Refreshes timestamps for repeated events from the same app and avoids selecting an arbitrary inactive window.

## Floating shelf
- Adds All, Text, Links, Codes, Images, and Pinned filters to the expanded shelf.
- Shows a count on every filter chip.
- Persists the last selected filter in the existing `hubsync_style` preferences file using a new, non-conflicting key: `shelf_category_filter`.
- Keeps History's existing category semantics: Text includes all non-image text, including links and codes.
- Hides category chips during multi-select mode so selection actions cannot accidentally target a filtered/hidden subset.
- Fixes OTP code text contrast by using the active theme's text color instead of the orange category color.

## Compatibility and data safety
- Does not change `applicationId` (`com.bfbai.superhub`).
- Does not change history JSON format, image storage format, pairing format, sync protocol, or existing preference keys.
- Does not delete or migrate user data.

## Validation performed
- Static checks confirmed the time-base conversion and source-attribution paths.
- Static checks confirmed the shelf filter keys and category logic are present.
- Reviewed category definitions against `HistoryActivity.kt`.

## Not validated
- Gradle compilation could not run because Gradle 8.9 could not be downloaded: `services.gradle.org` was unreachable in this environment.
- No physical-device test has been performed.
- InstaPay compatibility, rapid-copy race behavior, and visual layout across device sizes still require device testing.

## Supersedes
Do not use the earlier `HubSync-first-pass-source-fix.zip`. Its timestamp assumption was incorrect. This Stage 1 archive uses Android's documented timestamp time bases.


---

# Archived source: PATCH_NOTES_STAGE2.md

# HubSync – Stage 2 integration notes

## Base and preserved work
- Based on the complete `HubSync-main.zip` project supplied by the user.
- Preserves the existing Stage 1 source-attribution changes, shelf category filters, selected-filter preference, and OTP text-contrast correction.
- Integrates the two-file preliminary patch without replacing the complete project.

## Changes integrated in this working copy
- `ClipboardAccessibilityService.kt`
  - Replaces the single replaceable pending capture request with a bounded FIFO queue (maximum 64 pending requests).
  - Tracks a bounded history of copy-trigger events and selects the nearest trigger by clipboard timestamp instead of relying on only the latest trigger.
  - Combines multiple text-bearing `ClipData` items rather than reading only item zero.
  - Avoids dropping different text solely because two clipboard updates share the same millisecond timestamp.
- `ShelfController.kt`
  - Applies `PrivacyPolicy.allowsCapture()` to external drag-and-drop input.
  - Uses the checked source package consistently for dragged text and images.
  - Combines multiple text-bearing `ClipData` items during focused clipboard capture.
- `ShareReceiverActivity.kt`
  - Applies the same privacy policy to shared text and images before saving.
- `SyncManager.kt`
  - Refuses to store a newly generated pairing secret as plaintext when Android Keystore encryption fails.
  - Keeps legacy plaintext secrets available for use and attempts migration; it removes the legacy value only after encrypted storage succeeds.
- `SyncUi.kt`
  - Renders a QR image for the existing pairing code using the ZXing dependency already present in the project.
  - Keeps the text pairing code and copy flow as a fallback.
- `.github/workflows/hubsync-ci.yml`
  - Adds optional persistent Release APK signing through GitHub Secrets.
  - Keeps Debug APK as a test artifact and labels it as unsuitable for update installs.
- `AndroidManifest.xml`
  - Corrects a misleading comment: encrypted sync transport does not mean local history and images are encrypted at rest.
- `gradle.properties`
  - Increments version to 1.0.1 / versionCode 327.

## Important limitations
- The FIFO queue preserves request order, but it cannot reconstruct older clipboard contents if Android denies clipboard reads until after focus is obtained and the clipboard has already changed. Device testing is required; a true per-copy immutable snapshot is not guaranteed by this queue alone.
- Clipboard capture still requires testing across Claude, Facebook, Chrome, WhatsApp, and apps that restrict clipboard access (including banking apps such as InstaPay).
- QR generation is present in this working copy; camera-based QR scanning is not implemented.
- Local History JSON and image files are still not encrypted at rest. No migration to encrypted local storage has been implemented.
- Biometric/PIN app lock and user-imported fonts are not implemented.
- No APK build or unit tests have passed in this environment. Gradle 8.9 download failed because `services.gradle.org` could not be resolved (`UnknownHostException`).
- No physical Android device test has been performed.

## Compatibility
- `applicationId` remains `com.bfbai.superhub`.
- Existing History JSON, image paths, preferences, and pairing-code format are unchanged.
- The persistent Release signing workflow requires the user to configure these GitHub Actions secrets:
  - `ANDROID_KEYSTORE_BASE64`
  - `ANDROID_KEYSTORE_PASSWORD`
  - `ANDROID_KEY_ALIAS`
  - `ANDROID_KEY_PASSWORD`
- The same keystore and alias must be retained for every future update. Never commit the keystore or passwords to the repository.


---

# Archived source: PATCH_NOTES_STAGE3.md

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


---

# Archived source: PATCH_NOTES_STAGE5.md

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


---

# Archived source: PATCH_NOTES_STAGE6.md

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


---

# Archived source: PATCH_NOTES_STAGE7.md

# HubSync Stage 7 — Visual controls and capture reliability

- Added independent `openOpacity` and `idleOpacity` settings; both persist and are exported/imported with the existing settings registry.
- Applied open opacity to OPEN/PEEK/DROP shelf states and idle opacity to BAR state.
- Made the panel opacity slider update both solid and gradient panel colors.
- Added a closed-shelf sample to the settings preview and enlarged the expanded preview.
- Implemented a genuinely light `day` preset and light settings background.
- Increased settings helper text readability and removed a duplicate language label.
- Reordered the three-dot menu, added icon-like glyphs, and moved Settings to the last position.
- Increased the sequential clipboard FIFO queue capacity from 64 to 256.

Build target: 1.0.4 (331).


---

# Archived source: BUILD_329_REPAIR_README.md

# HubSync build 329 repository repair

## What was wrong
The public `main` branch was still carrying an older `gradle.properties` version when inspected. Uploading a ZIP file to GitHub does not replace the checked-out project files by itself; the extraction/import workflow must run and commit the source into the repository root before the build workflow runs.

## Apply the repair
1. Upload this archive (`HubSync-329-Repository-Repair.zip`) to the root of the GitHub repository.
2. In **Actions**, run **Extract HubSync Project**. It now recognizes this archive name, verifies that the source is exactly `1.0.2 / 329`, imports it, and commits the project files.
3. Wait for that workflow to finish successfully. Confirm `gradle.properties` in the repository root says `superhub.versionName=1.0.2` and `superhub.versionCode=329`.
4. Run **HubSync Build and Test** on `main`.
5. The build log must show `Building source version: 1.0.2 (versionCode 329)`. The workflow checks the version inside each generated APK and fails rather than uploading a mislabeled or old APK.

## Install safety
Use only the Release APK when persistent release signing is configured with the same keystore as the currently installed app. The Debug APK is for testing and is not a safe in-place update for a release-signed installation. Do not uninstall the app or clear its data.

This archive is source code, not an APK. A successful APK build is not claimed until GitHub Actions completes.
