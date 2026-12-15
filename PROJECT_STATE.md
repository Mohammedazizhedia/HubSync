# HubSync Project State

Last verified: 2026-12-15
Repository: https://github.com/Mohammedazizhedia/HubSync
Branch: main
Current app version: 1.0.4
Current Android versionCode: 331
Android applicationId: com.bfbai.superhub (compatibility-sensitive; do not change without approval)

## Verified baseline
- The repository contains the Android project modules `:androidApp` and `:shared`.
- Stage 1 baseline and Stage 2 integration are present; Stage 7 visual/capture changes are included in version 1.0.4 (build 331).
- The latest source import commit is `7a71a8e4ccb477457ba724b4c1782f2f4ea1953d`.
- The CI workflow exists at `.github/workflows/hubsync-ci.yml`; it builds Debug, conditionally builds signed Release, runs `:androidApp:testDebugUnitTest`, and uploads APK artifacts.
- No successful build, unit-test, or physical-device validation is verified in the current project record. The prior setup notes report Gradle 8.9 download failure due to network resolution.

## Approved launcher icon
- User-approved default: navy rounded-square HubSync mark with three horizontal light bars and a cyan vertical accent, matching the supplied reference image.
- The manifest already points the application icon to `@mipmap/ic_hubsync`; `AliasShelf` is enabled and also uses `@mipmap/ic_hubsync`.
- Existing alternate launcher choices (Hub, Aurora, Clip aliases) are retained. The approved mark is the default; alternatives remain selectable.
- This approval required no resource or manifest change because the current default resources already depict the approved mark. Build/device appearance remains pending Gate 0 validation.

## Confirmed limitations / outstanding work
- Local History JSON and image files are not encrypted at rest.
- QR code generation exists; camera QR scanning is not implemented.
- Biometric/PIN app lock and custom font import are not implemented.
- Clipboard capture and source attribution need physical-device verification, including apps that restrict clipboard access (especially InstaPay).
- The persistent signing key must be preserved. Never generate a replacement key or change applicationId without explicit approval.
- Signing secret names differ between documentation and workflow: setup notes mention `ANDROID_KEYSTORE_*`, while the current workflow and Gradle config read `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`. Do not expose, copy, or alter secret values. Confirm configuration only through workflow outcomes.

## Latest documentation batch
- Added `ROADMAP.md`, `docs/DECISIONS.md`, `docs/HANDOVER.md`, `docs/RELEASE_HISTORY.md`, `VERSION`, and `BUILD_NUMBER`.
- Updated `CHANGELOG.md` with this continuity batch.
- Latest documentation commit before the icon approval: `0ceda809d3d446db3da3e35d1e392fa2e1e0fd30`.
- Workflow-run lookup still needs confirmation on the latest revision; no build/test success is claimed.

## Current execution gate
1. Obtain a fresh GitHub Actions run for this exact source revision.
2. Inspect build and unit-test results and fix only demonstrated failures.
3. Confirm artifact creation and signing mode; do not treat Debug as an update-install APK.
4. Resume the feature roadmap only after the baseline build/test gate is green.

## Safety constraints
- Preserve user data, pairing compatibility, History JSON/image paths, preferences, and the applicationId.
- Never uninstall an existing installation as part of validation.
- Never commit keystores, passwords, tokens, or other secrets.
- Update this file, ROADMAP.md, CHANGELOG.md, VERSION, BUILD_NUMBER, docs/DECISIONS.md, docs/RELEASE_HISTORY.md, and docs/HANDOVER.md at the end of each meaningful execution batch.
