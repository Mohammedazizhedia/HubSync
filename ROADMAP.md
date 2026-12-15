# HubSync Closed Execution Roadmap

Baseline: 1.0.4 (build 331) · Android applicationId `com.bfbai.superhub`
Status date: 2026-12-15

## Gate 0 — Re-establish a reproducible build (CURRENT)
- [ ] Obtain a GitHub Actions run on the current `main` revision.
- [ ] Verify `:androidApp:assembleDebug`.
- [ ] Verify `:androidApp:testDebugUnitTest`.
- [ ] Inspect artifacts and signing mode.
- [ ] Fix only reproducible failures; do not proceed on assumptions.

Exit condition: build and unit tests pass, and the generated Debug artifact is present. Release signing is a separate gate.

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
- Every execution batch updates PROJECT_STATE.md, CHANGELOG.md, and HANDOVER.md. Update VERSION and BUILD_NUMBER only when an actual app build/version change is made.
