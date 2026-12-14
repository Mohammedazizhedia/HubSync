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
