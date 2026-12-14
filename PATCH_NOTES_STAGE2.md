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
