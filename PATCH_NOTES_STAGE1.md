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
