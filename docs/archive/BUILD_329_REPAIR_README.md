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
