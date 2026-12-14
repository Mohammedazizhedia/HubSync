# HubSync — Project State

**Last updated:** 2026-12-14  
**Repository:** https://github.com/Mohammedazizhedia/HubSync  
**Active branch:** `fix/privacy-disclosure-sync-v1`  
**Pull request:** https://github.com/Mohammedazizhedia/HubSync/pull/1 (Draft, not merged)

## Identity and version
- Android application ID: `com.bfbai.superhub` — preserve.
- Version: `1.0.4` (from `gradle.properties`).
- Build number / versionCode: `331` (from `gradle.properties`).
- Signing identity, local data, preference keys, clipboard history, note storage, and sync identity must remain stable.

## Latest verified baseline
- Commit: `1608fa527f3c7de55bf31de505a8a84d2dcbb888`.
- Workflow run: `49321131383` — Debug, signed Release, Unit Tests, XML validation, artifact naming/upload passed at that exact commit.
- Release artifact: `16773576484`, SHA-256 `f0169aa109d2f3f8d7826180593e759f57944e31b027f45dcdc3187d65bacd02`.
- Debug artifact: `16772386665`, SHA-256 `5d85b9a75045c0512f0b58f955c115e45b0ba5030fd508179a3257e0e31a0aa7`.
- This is a verified baseline only; it predates the current Floating Shelf source changes.

## Current work — Floating Shelf redesign
- User approved the visual direction on 2026-12-14.
- Canonical specification: `docs/SHELF_REDESIGN_SPEC.md`.
- Latest source/test checkpoint: `366cbc42a2d18a8065d2fd71af7aff740025bd84`.
- Latest docs checkpoint at state-file creation: `b206d9d95e6586cd0007e24ee28bf1680e00d2f0`.
- Source includes compact edge grip, near-square free-position closed tile, open header controls, configurable/searchable/reorderable overflow menu, quick-note entry, and square Drag here target.
- Added unit tests for menu-order normalization and closed-state geometry.
- **Not verified:** no Gradle build, executed tests, exact-current-head CI, APK, or physical-device validation for this work.

## Non-negotiable constraints
- Do not change application ID, signing identity, or existing user data.
- Never uninstall or clear app data.
- Do not log, upload, or commit private clipboard content.
- Do not change existing clipboard, History, groups, group notes, standalone My Notes, privacy, or sync behavior except where explicitly specified.
- Distinguish shelf-handle icon from launcher/app icon.
- Do not claim build, test, or device success without exact evidence.

## Next bounded action
1. Obtain a runner for the latest-head GitHub Actions run.
2. Run Debug, signed Release, and Unit Tests at the exact current head; fix any failures.
3. Validate shelf geometry, header/menu behavior, reorder persistence, search keyboard, quick note, and Drag here on phone/tablet.
4. Update this state, handover, roadmap, changelog, and release history only with verified results.

## Shelf follow-up checkpoint — 2026-12-14

- Latest source commit: `c31058c2425094bfa0bf65f204be284cf7a6bd30`.
- Stabilized Compose row identity during long-press menu reordering so moving an item does not recreate/cancel its active pointer-input node.
- Quick-note card now opens the standalone My Notes editor directly in new-note mode; the header pencil still opens the notes list.
- Workflow `49367163902` on earlier code checkpoint `b206d9d95e6586cd0007e24ee28bf1680e00d2f0`: Debug passed; signed Release is in progress; Unit Tests are pending. This is not yet an exact-current-head result.

### CI verification update

- Run `49367163902` (run 525) completed successfully at commit `b206d9d95e6586cd0007e24ee28bf1680e00d2f0`.
- Debug APK, signed Release APK, Unit Tests, XML validation, artifact naming, and artifact uploads all passed at that checkpoint.
- Debug artifact `16797809151`, SHA-256 `2c81fc843fdcb96f365a0a9f1631dc2b2850c78dbb61e49860e59213dcc645e1`.
- Release artifact `16797248026`, SHA-256 `2688c40859db9257c9dae985ac0b95f43fa804d4a0b6952b1e6b8bba94312b24`.
- This run predates source refinements `a17193e`, `63143e6`, and `c31058c`; the exact latest head still needs its own run.

## Exact-head CI verification — 2026-12-14

- Workflow run `49368100804` (run 539) passed at exact branch HEAD `008d8617bf8937ebcedb8ad157ca278b6a7a6461`.
- Completed successfully: Android SDK setup, resource XML validation, Debug APK, persistent-signed Release APK, Unit Tests, artifact naming, and both uploads.
- Release artifact ID `16798804237`; SHA-256 `d4f02a044d6dadcb300d8ea7555f3a1c43ece23481ce7d7efe9e2428773c85ac`.
- Debug artifact ID `16796409185`; SHA-256 `432f92540aac9688ed3b5f1c6e4902fc0182bbb8dfe6cf03e8d9d36c5ed994f0`.
- This verifies the exact source head in CI. Physical-device UX acceptance remains open; PR stays Draft/unmerged pending device checks.

