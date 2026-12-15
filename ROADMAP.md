# HubSync Closed Execution Roadmap

Baseline: 1.0.4 (build 331) · Android applicationId `com.bfbai.superhub`
Status date: 2026-12-15

## Gate 0 — Re-establish a reproducible build (CLOSED)
- [x] GitHub Actions run on current `main` revision: [49555654902](https://github.com/Mohammedazizhedia/HubSync/actions/runs/49555654902).
- [x] Verify `:androidApp:assembleDebug`.
- [x] Verify `:androidApp:assembleRelease` with persistent signing configuration.
- [x] Verify `:androidApp:testDebugUnitTest`.
- [x] Inspect Debug and Release artifacts and signing steps.
- [x] Exact-head CI for Draft PR #1: [49551910232](https://github.com/Mohammedazizhedia/HubSync/actions/runs/49551910232), including release certificate continuity check.
 
Exit condition met: CI builds and unit tests pass, artifacts exist, and signing configuration was exercised. Physical-device validation remains separate.

## Gate 0A — Standalone My Notes and Floating Shelf acceptance (CURRENT)
- [x] Dedicated My Notes screen/editor and local repository are present on `fix/privacy-disclosure-sync-v1`.
- [x] Requested note formatting, autosave, keyboard-aware layout, RTL/LTR, saved-note preview, search, delete/undo, and explicit sharing paths are present in source.
- [x] Exact-head Debug, persistent-signed Release, certificate continuity, and unit-test workflow passed for PR #1.
- [ ] Verify on phone/tablet: create a note, type and leave without pressing Save, reopen and confirm no loss.
- [ ] Verify title/body cards, formatting controls, color, H1/H2, lists/checklist/quote after save and reopen.
- [ ] Verify Arabic RTL and English LTR, keyboard scrolling, and layout with keyboard open.
- [ ] Verify shelf quick-note tap opens the note card/editor as specified; long-press opens editing; header pencil opens the notes list.
- [ ] Verify delete/undo, search, and explicit note share; confirm notes never enter clipboard History.
- [ ] Review PR #1 diff and device evidence before changing Draft status or merging.

Exit condition: user acceptance on a real phone/tablet and PR integration decision. Do not claim visual/device acceptance from CI.

## Gate 1 — Compatibility and data safety
- [ ] Audit persistence paths and define an encrypted-at-rest migration for History JSON and image files.
- [ ] Preserve existing records and provide rollback-safe migration.
- [ ] Audit Android Keystore secret migration and failure behavior.
- [ ] Verify existing pairing format and old installation compatibility.

Exit condition: migration tests pass and existing user data remains readable.

## Gate 2 — Pairing and capture reliability
- [ ] Implement camera-based QR scanning with manual-code fallback.
- [ ] Test rapid clipboard capture and source attribution on real devices.
- [ ] Test privacy exclusions and restricted apps, including InstaPay.
- [ ] Verify share, drag-and-drop, and overlay-unavailable capture paths.

Exit condition: documented device test matrix passes without data loss.

## Gate 3 — App security and personalization
- [ ] Implement optional biometric/PIN app lock, disabled by default.
- [ ] Implement custom font import with validation and safe fallback.
- [ ] Review permissions, privacy disclosures, and accessibility.

Exit condition: security and UI tests pass; no secrets or private content leak.

## Gate 4 — Release readiness
- [ ] Confirm the original persistent signing key and repository secret configuration without exposing values.
- [ ] Build and verify a signed Release APK using the same signing identity.
- [ ] Validate update installation over the existing app without uninstalling or clearing data.
- [ ] Publish release notes and verified artifact links.

Exit condition: signed update installs successfully and user data is preserved.

## Rules
- One gate at a time; do not repeat a gate after its evidence is recorded.
- Parallelize independent audits/tests only when they do not modify the same files or state.
- Never change applicationId, signing identity, pairing format, or user-data schema without a migration plan and approval.
- Every execution batch updates PROJECT_STATE.md, ROADMAP.md, CHANGELOG.md, and docs/HANDOVER.md. Update VERSION and BUILD_NUMBER only when an actual app build/version change is made.
