# HubSync Project State

Last verified: 2026-12-15
Repository: https://github.com/Mohammedazizhedia/HubSync
Branch: main
Current app version: 1.0.4
Current Android versionCode: 331
Android applicationId: com.bfbai.superhub (compatibility-sensitive; do not change without approval)

## Verified build baseline
- Android modules: `:androidApp` and `:shared`.
- Main revision `c6cc2f3ab99d141fcda468b7ad3eba8a79aa6436` passed GitHub Actions run [49555654902](https://github.com/Mohammedazizhedia/HubSync/actions/runs/49555654902).
- Verified steps: Debug APK build, persistent-signed Release APK build, `:androidApp:testDebugUnitTest`, and upload of both APK artifacts.
- Artifacts: `HubSync-v1.0.4-build331-debug` and `HubSync-v1.0.4-build331-release`; both are present and unexpired.
- Release signing setup and certificate listing step succeeded. This confirms CI signing configuration was usable; it does not by itself prove update installation on the user's device.
- Gate 0 (reproducible CI build, unit tests, artifacts/signing inspection) is CLOSED. No physical-device validation is implied.

## Approved launcher icon
- User-approved default: navy rounded-square HubSync mark with three horizontal light bars and a cyan vertical accent, matching the supplied reference image.
- The manifest already points the application icon to `@mipmap/ic_hubsync`; `AliasShelf` is enabled and also uses `@mipmap/ic_hubsync`.
- Existing alternate launcher choices (Hub, Aurora, Clip aliases) are retained. This was an approval of an existing icon, not a new icon implementation or resource change.

## Standalone My Notes — current source location
- Implementation is on branch `fix/privacy-disclosure-sync-v1`, tracked by Draft PR [#1](https://github.com/Mohammedazizhedia/HubSync/pull/1); it is not part of `main` yet.
- The branch contains `NotesActivity.kt`, `PersonalNotesRepository.kt`, a dedicated typed note-transfer protocol, shelf entry points, and focused policy/protocol tests.
- Requested editor behaviors present in source: separate elevated title/body cards; compact formatting controls (bold, italic, underline, H1/H2, bullets, numbered list, checklist, quote, four inline colors); 550ms autosave; save again on exit; keyboard-aware scrolling; automatic content direction for Arabic RTL / English LTR; saved-note preview cards; search, delete/undo, and explicit note sharing.
- Branch head `51a57eb33a82830676b17fd86adfd1cb85809ba8` passed exact-head GitHub Actions run [49551910232](https://github.com/Mohammedazizhedia/HubSync/actions/runs/49551910232), including Debug, persistent-signed Release, certificate continuity verification, unit tests, and artifact uploads.
- PR #1 remains Draft and unmerged. Physical-device acceptance is still required for editor layout, formatting round-trip, autosave/reopen, keyboard behavior, RTL/LTR, and shelf tap/long-press entry points. Do not merge or call the feature fully accepted until this is completed.

## Confirmed limitations / outstanding work
- Local clipboard History JSON and image files are not encrypted at rest.
- QR code generation exists; camera QR scanning is not implemented.
- Biometric/PIN app lock and custom font import are not implemented.
- Clipboard capture and source attribution need physical-device verification, including apps that restrict clipboard access (especially InstaPay).
- Signed Release update installation must be checked against the installed app without uninstalling or clearing data.
- Preserve the persistent signing key and `applicationId`; never expose, copy, or alter secret values.

## Current execution gate
1. Complete physical-device acceptance for standalone My Notes and the Floating Shelf changes in Draft PR #1.
2. Review the PR diff and acceptance evidence, then decide whether to mark it ready and merge.
3. Continue with Gate 1 data-safety work only after the feature branch is integrated or explicitly deferred.

## Safety constraints
- Preserve user data, pairing compatibility, History JSON/image paths, preferences, and the applicationId.
- Never uninstall an existing installation or clear app data during validation.
- Never commit keystores, passwords, tokens, or other secrets.
- Update PROJECT_STATE.md, ROADMAP.md, CHANGELOG.md, and docs/HANDOVER.md after each meaningful execution batch. Update VERSION and BUILD_NUMBER only when app version/build actually changes.
