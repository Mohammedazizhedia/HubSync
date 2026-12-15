> **ARCHIVED — DO NOT USE AS CURRENT INSTRUCTIONS.** This guide describes the retired ZIP-import workflow and obsolete secret names. The project is already maintained directly in this repository. Use the root README and current CI workflow.

# HubSync — repository and update setup

## Project identity and compatibility
- Visible app name: HubSync.
- Android `namespace` and `applicationId` intentionally remain `com.bfbai.superhub`.
- Existing History JSON, image paths, preference keys, and pairing-code format are retained by this integration.
- Do not change the application ID or the persistent signing key after the first stable Release installation.

## Importing this source into the GitHub repository
1. Keep the repository's existing `.github/workflows` directory.
2. Upload the provided `HubSync-New-Repository.zip` file to the repository root.
3. Run **Actions → Extract HubSync Project → Run workflow**.
4. Wait for the extraction workflow to commit the source update.
5. Run **Actions → HubSync Build & Test** and inspect the build and unit-test results.

The extraction workflow deliberately preserves `.github/` from the repository and excludes build outputs, local SDK configuration, and keystore files.

## Persistent signing for installable updates
Debug APKs are test artifacts only. GitHub-hosted runners may create a different debug signing key on each run, so a Debug APK may not install over a previous Debug build.

Before installing the first stable Release APK, configure these repository Actions secrets:
- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

The same keystore file, password, and alias must be retained for every future Release. Store a secure backup of the keystore outside GitHub. Never commit the keystore or passwords to the repository. If these secrets are absent, the workflow intentionally skips Release APK creation and uploads only a Debug test APK.

After secrets are configured, download **HubSync-Release-APK** for the initial clean installation. Future Release APKs signed by the same key and with a higher `versionCode` should install as updates without clearing app data.

## Current implementation status
The current integration includes the Stage 1 baseline and the changes documented in `PATCH_NOTES_STAGE2.md`. It is not a completed implementation of the entire roadmap:
- Local History JSON and image files are not encrypted at rest.
- QR generation is implemented; camera QR scanning is not.
- Biometric/PIN app lock and custom font import are not implemented.
- Rapid-copy behavior and source attribution require physical-device testing, including Claude, Facebook, Chrome, WhatsApp, and apps that restrict clipboard access such as InstaPay.
- The local environment could not download Gradle 8.9, so no successful build or test result is claimed.

## Data safety
Do not uninstall the currently installed app until you have confirmed whether it contains data you need. A clean install can erase the app's private data. The first Release installation is intended to establish the persistent signing identity for later updates.

## Important: update the CI workflow once

The project import workflow deliberately excludes `.github/` so GitHub's workflow-token permission restriction does not block source import. After importing the source, replace the repository file `.github/workflows/hubsync-ci.yml` with the matching file from this package. The updated workflow reads the existing repository secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`, and publishes clearly named Debug and persistent-signed Release APK artifacts.

Do not upload the keystore or secret values into the repository. Keep them only in GitHub Actions Secrets.
