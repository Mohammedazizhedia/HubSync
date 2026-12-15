## 2026-12-16 — Accessibility service state detection repair

- User confirmed HubSync's Accessibility service is enabled in Android settings, while the app still displayed Service Off.
- Root cause: SettingsActivity inferred the entire service state only from the process-local `ClipboardAccessibilityService.instance` singleton. That reports connection, not Android's enabled-services configuration, so enabled-but-not-yet-connected (or process recreation) was misreported as disabled.
- Settings now queries `AccessibilityManager.getEnabledAccessibilityServiceList()` for the exact HubSync `ComponentName` and displays three distinct states: connected, enabled/waiting to connect, and not enabled. The Accessibility shortcut emphasis follows the actual enabled state.
- `onUnbind` and `onDestroy` clear the singleton only when it still points to that service instance, preventing stale connection state and avoiding an older instance clearing a newer one.
- No clipboard/history/group/preferences data, package identity, signing configuration, or version was changed. CI and device verification are pending; do not distribute a new APK until exact-head CI passes.

## Latest CI result — 2026-12-15

- Run 685 (`49642034871`) on `345574f917957329c6601ddd60f265f97a2b0685`: Debug APK build, instrumentation-test compilation, signed Release APK build, and pinned certificate verification all succeeded.
- Failure isolated to the workflow's icon assertion: it searched for `application-icon`, which is not an `aapt dump badging` record. APK output did include correct package `com.bfbai.superhub`, label `HubSync`, version `1.0.4+685`, build 685.
- Fixed assertion to check the actual `application:` record for a non-empty icon field. Commit `e2a7c7d6dec5e3a5e7c0957cf2636eaaa2337126`.
- Run 685 stopped before unit tests and artifact upload. Exact-head rerun is pending; no APK artifact or green CI is claimed.

## Latest CI diagnosis — 2026-12-15

- Run 684 (`49640419903`) failed during `:androidApp:assembleDebug` dependency resolution: Maven Central responded HTTP 429 (Too Many Requests) for many unrelated transitive dependencies. This was infrastructure throttling, not a Kotlin/Compose source error.
- Commit `beda1a0a3786ab06d194e249776c3a92865cc07b` adds Google's Maven Central mirror before Maven Central in both plugin and project repositories. Exact-head validation remains pending.

## Latest CI blocker repair — 2026-12-15

- Commit `d8fc7b324da848db4ee09193f2a89d42f727c72b` adds the Compose BOM to `androidTestImplementation`; the test dependency previously had no resolved version.
- Exact-head workflow validation is pending. No successful build, instrumentation execution, or APK is claimed from this commit.

## Validation checkpoint — 2026-12-15

- Run 642 (`cae3e0a`) completed Debug and signed Release APK build steps successfully, then failed one unit test: `HistorySearchPolicyTest.partialPhoneSearchMatchesEgyptianLocalAndInternationalForms` (the abbreviated `00210…` prefix case).
- Fixed the abbreviated Egyptian prefix in `PhoneSearchPolicy.localEgyptian`; added centralized dial/WhatsApp normalization and regression tests for local, international and abbreviated forms.
- Run 648 (`ea87ad9`) is still in progress at `Build signed Release APK`; no failure has been reported, but the job is unusually long-running.
- Run 654 targets the current documentation head `496098c1c7` and is pending behind the earlier run. Exact-head CI is not yet green.
- Keep PR #1 Draft/unmerged. Physical-device validation remains required for group rename, partial phone lookup/WhatsApp, note autosave/keyboard/formatting/view-edit gestures, and rapid sequential clipboard capture.

## 2026-12-15 — Group, phone, notes and clipboard UX batch

- Group naming is now launched through Settings; a group-name management list is available there. Group headers prioritize the group name, compress the count metadata, and the group selector has more width.
- Phone history search supports partial digit fragments, Arabic-Indic digits, and Egyptian local/international forms including the abbreviated `00210…` prefix. Phone cards expose call, WhatsApp and copy actions; action pills stay on one line and WhatsApp links convert Egyptian local numbers to international format.
- Standalone notes autosave drafts after a short typing pause and when leaving the editor. The editor resizes and scrolls with the keyboard, chooses text direction from Arabic/English content, and offers compact formatting controls (bold, italic, underline, H1/H2, bullets, numbering, checklist, quote and colors).
- Tapping the quick-note card in the shelf opens a read-only note card; long-press opens the editor. Existing notes and their local storage format are retained.
- Clipboard repeat suppression is limited to the short duplicate-callback window; the fallback polling cadence was tightened to reduce missed sequential copies. No clipboard payloads were added to diagnostics.
- Exact-head CI and physical-device acceptance are still pending; PR #1 remains Draft and unmerged.

## 2026-12-15 — Synchronized per-card names

- Initial text/image sync carries an opaque stable identity derived from origin device, original timestamp, content kind, and SHA-256 payload digest.
- Both peers persist the same origin identity with the card. Rename and clear use a separate encrypted name-only event; clipboard content is never retransmitted.
- Receiver persists name revisions before acknowledging. Older revisions cannot overwrite newer ones. Legacy cards without a shared identity remain local until a new content sync establishes one.
- Added protocol validation and snapshot round-trip regression tests. Exact-head CI and bidirectional device acceptance remain pending.

# HubSync — Project State

**Last updated:** 2026-12-14  
**Repository:** https://github.com/Mohammedazizhedia/HubSync  
**Active branch:** `fix/privacy-disclosure-sync-v1`  
**Pull request:** #1 — Draft, open, unmerged  
**Branch source:** unchanged since the validated shelf implementation; documentation commits are tracked by PR #1.

## Identity and preservation constraints

- Android application ID: `com.bfbai.superhub`.
- Version/build: `1.0.4 / 331`.
- Preserve the persistent signing identity, existing user data, preference keys, History/image paths, note storage, clipboard identity, and sync identity.
- Never uninstall the app, clear app data, or log/commit clipboard contents, pairing secrets, or keystore material.
- Shelf-handle artwork is distinct from the Android launcher icon.

## Current verified source baseline

- Shelf implementation source commit: `c31058c2425094bfa0bf65f204be284cf7a6bd30`.
- Exact source validation: GitHub Actions run `49368100804` (run 539) passed at source commit `008d8617bf8937ebcedb8ad157ca278b6a7a6461`; the comparison from `c31058c` to `008d8617` contains documentation-only changes.
- Passed: Android resource XML validation, Debug APK, persistent-signed Release APK, JVM Unit Tests, artifact naming, and artifact uploads.
- Release artifact: `16798804237`, SHA-256 `d4f02a044d6dadcb300d8ea7555f3a1c43ece23481ce7d7efe9e2428773c85ac`.
- Debug artifact: `16796409185`, SHA-256 `432f92540aac9688ed3b5f1c6e4902fc0182bbb8dfe6cf03e8d9d36c5ed994f0`.
- Artifacts are test/acceptance candidates, not evidence of successful physical-device UX.

## Floating Shelf — approved implementation checkpoint

Canonical specification: `docs/SHELF_REDESIGN_SPEC.md`.

Implemented in source:
- Three states: compact edge-docked closed grip; near-square free-position closed tile; open workspace. The shape follows the user's manually selected position; no automatic centering.
- Open header controls: Groups → My Notes → Settings → Close X. Settings and Close are absent from the overflow menu; Settings remains an always-available recovery route.
- Default overflow order: Group & multiselect → Cleanup and undo → History & shelf → Private mode → Pair device.
- Persistent menu ordering, per-action visibility, master visibility, search visibility, header-control visibility, menu width, square closed-tile sizing, square Drag here sizing, and reset controls.
- Quick-note card opens a new standalone My Notes editor; header pencil opens the notes list. Group notes, standalone notes, and clipboard History remain separate.
- Stable Compose row identity was added to support long-press drag reordering.
- Diagnostics are available in Settings → Troubleshooting.
- Source files and tests are tracked in PR #1.

## Acceptance still open

- Physical phone/tablet validation: edge grip, free-position square, open workspace, original shelf glyph, header controls, menu/search, drag reorder persistence, quick note, and external Drag here behavior.
- User has deferred hands-on device acceptance to a later session; do not block source-level work solely on device access and do not claim device acceptance.
- The original first-approved shelf glyph still requires visual confirmation against the earlier reference; do not substitute the launcher icon.
- Additional user-feedback batches remain open in `ROADMAP.md`, including rapid clipboard burst reproduction, safe legacy-history backfill, device attribution/Shared group, import warning aggregation, and pairing theme/QR polish.

## Latest bounded change — menu drag reorder

- Commit `573bbd3306054534f2ef676162581836a268ef42` centralizes reordering in `ShelfMenuOrderPolicy.move(order, id, delta)`; SettingsActivity now uses this pure policy for long-press drag movement.
- Added tests for upward/downward movement, boundary clamping, unknown IDs, and retaining all actions (including hidden actions).
- Updated `docs/SHELF_REDESIGN_SPEC.md`, `IMPLEMENTATION_STATUS.md`, and `ROADMAP.md` with the exact scope and acceptance gates.
- GitHub Actions run `49391216738` (run 551) is now queued/pending for settled PR head `56a1dee20ca68d1fe45e8e3bd11a2dfd40beda87`; no test/build success is claimed for this change yet. Earlier run `49391037236` was cancelled during concurrent branch updates.

## Latest validation result


### CI failure and compile correction — 2026-12-14
- Run `49391216738` reached Android compilation and failed at `SettingsActivity.kt:704` because `ShelfMenuOrderPolicy` was referenced without importing it from `com.bfbai.superhub.service`.
- Added the missing import in commit `da2468ce6ddad5cf17d629be4189c890ea055ccc`.
- XML validation and Android SDK/JDK setup passed in the failed run; Debug compilation failed, so Release, Unit Tests, and artifact upload were skipped.
- A fresh CI run on the corrected exact head has not yet been observed. Do not mark this batch green until that run passes.

## Next bounded action
Obtain a fresh GitHub Actions run on corrected head `da2468ce6ddad5cf17d629be4189c890ea055ccc`; inspect compiler/test output. If green, continue source audits and retain physical-device acceptance as an explicit gate.

## 2026-12-14 — Notes and floating shelf 3D appearance increment

- Added separate rounded elevated cards for the standalone note title, formatting toolbar, and note body; saved notes now use elevated rounded cards with a subtle outline.
- Added lightweight selection formatting controls: bold, italic, underline, bullet list, and four restrained text-color choices. Formatting is retained in the note body using bounded inline markers; saved note model/storage schema remains unchanged.
- Added configurable floating-shelf depth appearance: master 3D toggle, elevation depth, and extra corner rounding. Applied to closed floating tile, quick-note card, item cards, image cards, and group cards; settings are persisted through ShelfSettings.
- Added controls under Settings → Shelf. Existing app identity, note storage file, group-note separation, clipboard history, and sync protocol were not intentionally changed.
- Source commits: `f997ef7`, `5fb688e`, `38e5dbb`, `3244e3e`, `1db7c81`, `60e29b7`, `bd3bc4e`, `f888314`, `6c00c41`.
- **Validation status:** source integration is in progress; no build/test/device result is claimed for this increment. The earlier CI run 557 validated only the older source SHA `f48e323` and does not cover these changes.
- **Next gate:** complete source/import/API audit and documentation, then run exact-head Debug + Release + Unit Tests. After CI, verify note editing/formatting/save/search/share and shelf rendering/settings on physical phone/tablet before PR merge.


## Standalone Notes visual/formatting increment — 2026-12-15

- Source commit: `f997ef7b5b9155baf2286fae609b8ef1cced77d7`.
- Notes editor now separates title, quick-format toolbar, and body into rounded elevated cards using the active Material theme; stored-note cards retain rounded elevation and render supported inline formatting in previews.
- Added lightweight selection formatting: bold, italic, underline, bullet lines, and four text colors. Formatting is stored as backward-compatible inline markers in the existing body string; existing plain-text notes remain readable and unchanged.
- CI run `49392396166` (run 557) passed Debug, signed Release, Unit Tests, XML validation, and both APK artifact uploads on earlier source `f48e32397516e021410aee630a581f25d94e27d5`. It does NOT validate the Notes increment at `f997ef7`.
- No build has been started for the Notes increment. Next gate: finish source/spec review and update continuity docs, then run exact-head CI; physical device review remains separate.


## Latest Notes compile correction — 2026-12-15

- Exact PR-head CI run `49429390205` (run 576) failed at `:androidApp:compileDebugKotlin` in `NotesActivity.kt:26`: the explicit import of `androidx.compose.foundation.layout.weight` attempted to access an internal Compose symbol. Resource XML validation passed; Debug compilation failed, so Release, unit tests, and artifact uploads were skipped.
- Corrected in commit `1b86018d5c5c44e790e9b4c1f63fe144b3633549` by removing only that invalid import; no note UI or persistence behavior was changed.
- New exact-head CI after this correction is required. No APK is available from run 576; do not distribute older artifacts as validation of this code.
- Current PR remains Draft/open/unmerged. Physical-device acceptance remains outstanding.


## Latest validation closure — 2026-12-15

- Compile correction commit: `1b86018d5c5c44e790e9b4c1f63fe144b3633549`.
- GitHub Actions run `49429865980` (run 577) completed successfully on that source: XML validation, Debug APK, persistent-signed Release APK, `:androidApp:testDebugUnitTest`, artifact naming, and uploads all passed.
- Debug artifact ID `16827569278`; Release artifact ID `16828841301`. Artifact ZIP digests are recorded in `docs/RELEASE_HISTORY.md`.
- Current PR head `cb8d9ac7b4c369a4b9b25dec608be5614b8efebf` differs from the tested source only by a documentation-only PROJECT_STATE update. Application source therefore matches the CI-tested commit.
- CI closure is complete. Physical phone/tablet acceptance remains open; PR #1 stays Draft/unmerged. Do not claim that the app has been installed or launched on the user's device.

## 2026-12-15 — User-reported visual acceptance blockers and source fixes

The user tested the Release APK and reported four blocking defects. These are tracked as acceptance failures until retested:

- **Launcher icon:** the default `ic_hubsync` adaptive icon now uses the first Floating Shelf glyph (`ic_tile_shelf` artwork) as both foreground and monochrome artwork. Existing `AliasShelf` and application icon references remain unchanged.
- **Pairing QR:** QR now renders inside a white padded square scan target; instructions render below it, with the copyable pairing token kept separate.
- **Floating Shelf 3D:** fixed child/list clipping that could hide card elevation shadows; centralized card depth to apply elevation, Z translation, and shadow colors.
- **Pairing theme:** PairingActivity now paints the root using `MaterialTheme.colorScheme.background` supplied by AppRoot, instead of leaving the window theme background visible behind text.

Commits: `f1b79fdf` (QR), `b1c960ae` (3D), `cf19e9a8` (Pairing theme), `002d9113` + `4cd0fcc8` + `b430027d` + `40af5b01` (launcher glyph artwork/adaptive icon).

**Status:** source changes committed to `fix/privacy-disclosure-sync-v1`; CI/build/test/QR decode verification and physical-device acceptance are still pending. Do not reuse the previous APK. PR #1 remains Draft and unmerged. Preserve existing data and never uninstall or clear app data.

### Build correction and follow-up (2026-12-15)

- Run 587 failed at `SyncUi.kt:559` because the QR container used `Modifier.fillMaxSize()` without importing `androidx.compose.foundation.layout.fillMaxSize`.
- Fixed by adding the missing import (commit `5c990a3d`).
- Further strengthened 3D rendering: the overlay root no longer clips descendants to its rounded outline, and the quick-note card now uses the same elevation/Z-depth helper (commit `33c6aada`).
- Run 590 was triggered at commit `5c990a3d`; it does not include the later root-clipping correction. A new CI run against the latest source is still required before producing an APK.


## 2026-12-15 — Approved unified Floating Shelf workspace

User approved a single-toolbar layout that merges the existing Groups list and Shelf content list into one unified expandable/collapsible content area. The only persistent toolbar contains My Notes, Settings, a Groups dropdown, overflow, and Close. Existing group names are selected from that dropdown (including All and searchable navigation); no second horizontal group-name bar is to be added. Existing group/item data, membership, order, identity, and sync semantics must remain unchanged.

Display filters such as All, Text, Images, and Links (only where supported) must stay compact and must not create a second permanent toolbar row. The overflow menu must be reorganized into concise functional sections rather than becoming a long flat list. New toolbar actions, filters, search, and supported 3D surfaces must have independent Settings visibility controls with safe recovery paths. 3D controls include a global master and per-surface switches, depth, corner rounding, and reset. Preview/apply/cancel is preferred for appearance changes.

Pairing requirements remain explicit: no text or overlay may cover the QR scan area; explanatory text stays outside/below the code. PairingActivity must follow the app's effective Light/Dark/System setting, including explicit app overrides. The Floating Shelf and group/item cards need visibly testable 3D depth that can be disabled or adjusted independently.

**Status:** approved scope only; unified-toolbar implementation has not started. Existing QR/theme/3D/launcher repair source passed CI run 593 at 3c33e5d49bd9ab82fced79c226b73d56a51dfd3f; physical confirmation and QR decoding remain open. PR #1 remains Draft/unmerged.


## 2026-12-15 — Pre-closure audit and repository cleanup checkpoint

- Mandatory P6 audit: `docs/PRE_RELEASE_AUDIT.md`; Arabic user guide draft: `docs/USER_GUIDE_AR.md`.
- CI run `49500011495` passed on PR snapshot `777edcbdc3b8c02265eda4a0baa28c9ce37f15ea`, including Debug, persistent-signed Release, JVM unit tests, XML validation, and both artifacts. It includes Keystore identity fix `ba637832`; subsequent commits in this branch are documentation/repository organization only.
- Release artifact `16860450222`; Debug artifact `16858988689`. Extracted Release APK SHA-256: `baa3ce43529238c1563943f5510f64ae4e45d3c038936220f6619cd1917f7ff7`.
- Release signer SHA-256: `14:E5:C1:6F:81:0D:51:0B:51:34:00:DC:F2:7F:92:71:FB:55:90:AE:CE:57:8E:27:EE:1C:D5:4C:A2:9C:6A:34`; matches the prior CI Release artifact. v1/JAR signature verified. v2/v3 and installed-app signer comparison remain open.
- Repository cleanup: retire stale ZIP importer, remove stale BFB.txt, archive historical patch/build notes, consolidate design/privacy docs, and rewrite security status to separate implemented controls from planned work.
- Device acceptance, two-device sync, at-rest encryption/migration, and final signature/update checks remain open.

## 2026-12-15 — Per-card naming + menu order controls (source committed; CI pending)

- Added optional customName to each ShelfItem; names are stored in the existing atomic local history snapshot. Legacy rows decode with no custom name.
- Text and image cards display the custom name when present. Their action row has a Name card action when Settings → Menu & shelf header → Allow naming individual cards is enabled.
- Rename supports save, edit, and clear; name length is capped at 48 characters. The setting defaults on. Turning it off hides the naming action without deleting stored names.
- Custom names are local display metadata; clipboard payload, group name/membership, timestamps, pin/paste state and item identity are unchanged. No sync payload field was added.
- Existing menu drag-reorder editor remains in Settings and now has a visible Restore default menu order action. Default order: Groups & multiselect → Cleanup & undo → History & shelf → Private mode → Pair device. Hidden actions retain their positions.
- Source commits: 8e2976b2, b8010dcf, f760ad49, f050580b, c3da27b3, ca6a2afc, cd7ab4b8.
- Regression test added for custom-name snapshot round-trip and legacy-null behavior. Exact-head CI run 49509741301 (run 630) is pending; no build/test success is claimed yet. Physical UI acceptance remains open.


## 2026-12-15 — Direct group rename restored

- Shelf group-card **Rename** now opens `GroupNameActivity` directly again. The redirect through Settings was removed.
- Settings → Groups remains available for managing group names; both entry points share the existing repository rename operation.
- Source commit: `f8b97f9d4c13d36e3bd549c83b49adf6fd64a56a`.
- Validation: source-path change confirmed in GitHub; exact-head CI and physical-device acceptance are pending. No APK/device success is claimed.


## 2026-12-15 — CI test compile repair

- Exact-head run 657 at `80a32f08` successfully built Debug and signed Release APKs and verified release certificate continuity; JVM unit tests failed to compile due to a missing `assertTrue` import in `ClipboardCaptureQueuePolicyTest.kt`.
- Fixed only the test import in `c12cc7a3ff0517eeae78ba3d58336d61e2c581ef`. No production source changed in this repair.
- Next gate: rerun exact-head CI, then review any actual test failures. Shelf group rename remains direct from the Shelf; Settings management remains available. Device acceptance is still pending.


## 2026-12-15 — Original Shelf launcher icon restored

- Added one-time migration key `shelfLauncherMarkRestoredV1`; existing installs migrate their saved app icon preference to `shelf` once.
- `SettingsActivity.onCreate` now applies the saved icon preference to launcher aliases after settings initialization, so the Shelf mark is actually activated after the update while later user icon selections remain intact.
- Reuses existing adaptive asset `ic_shelf_launcher_fg.xml`; no new icon artwork or external dependency was introduced.
- Commits: `5abc1b74160383048dc7d8ed650c45f6936d1a89`, `c94ca5cf63d05f9a7e0d9c8538c33cc4486fb109`.
- CI and device launcher verification remain pending. No app data is cleared.


## 2026-12-15 — APK identity and versioning checkpoint

- Exact PR head `51a57eb33a82830676b17fd86adfd1cb85809ba8` passed GitHub Actions run 662: Debug APK, persistent-signed Release APK, certificate continuity, resource XML validation, and JVM unit tests.
- Retrieved Release APK SHA-256: `d6b61d0715f55251ee40063126de5f33df45c6066e8bf4b567d94eaa66815a33`; containing artifact ZIP SHA-256: `1f371982555e6570a7867b4a5c0c330ff77c97626a462df9345c9946dc9283d9`.
- The launcher manifest already referenced the HubSync adaptive icon. This batch also sets the same resource as `roundIcon` and restores the cyan vertical accent in the launcher glyph. Since `minSdk=26`, adaptive icon resources cover the supported Android baseline; no pre-26 raster fallback is required.
- The CI workflow now derives a unique `versionCode` from each new GitHub Actions run and appends it to the base version name (for example, `1.0.4+663`). Debug and signed Release builds receive the same assigned version. The workflow also checks package ID, label, version, and embedded application-icon metadata inside each APK.
- Source changes are not yet validated by a new CI run. The previously retrieved APK has not been installed on the user's device; file-manager icon rendering remains device/file-manager dependent.


## 2026-12-15 — Settings and Floating Shelf review repair

- Reviewed the current Settings key registry against the visible controls and Shelf consumers. Added visible color pickers for panel border, source metadata, neutral text cards, and image cards; these keys were registered and consumed but had no Settings UI controls.
- Fixed live closed-tile refresh: changing 3D shelf enablement, depth, corner rounding, fill, or border now rebuilds the closed tile background and reapplies elevation/outline without requiring service restart.
- Preserved separate 3D controls: global master, closed shelf tile, and group cards; item/image cards continue to follow the global master. Depth and corner increment remain shared controls.
- Quick Note surface tap now opens the editor directly. Header pencil continues to open the full My Notes list.
- Source commits: `9ce870f801e6416aa5401cabacab884b6776baa1` and `47e4bad9ed13affd4a638b85af6c225bb94bb5fb`.
- Source read-back confirmed both edits. No exact-head CI run is currently returned for `47e4bad9ed13affd4a638b85af6c225bb94bb5fb`; build, JVM tests, APK artifacts, and physical-device checks remain unverified.
- Notes and clipboard History remain stored as app-private JSON via AtomicFile, not encrypted at rest. Encryption migration is still open and must preserve legacy data with verified rollback.
- PR #1 remains Draft/unmerged and GitHub currently reports it as diverged (diverged, 17 commits behind main) with mergeable=false. Do not merge or retarget without a separately reviewed integration plan.

- Follow-up audit mapped all 77 registered Settings keys. The remaining unexposed control, `cardGradientEndAlpha`, is now available as a slider in Appearance. The other keys map to UI controls and their ShelfStyle/ShelfBehavior consumers.
- Follow-up source commit: `d46e2645ced54272ec97b5874f0683e85d3b2dd8`; exact-head validation remains pending.


- CI cross-check: the latest successful main-branch run found is #679 on `339d9518c63ea351dbeaf1a0917934c0fd1b8d78`; it is not this feature branch. No workflow run is associated with latest reviewed source head. The CI workflow in main is active and includes workflow_dispatch, but the available GitHub connection exposes read-only workflow endpoints; no dispatch action is available here.
- Context7 documentation review completed for Compose Foundation relocation/IME visibility and AndroidX BringIntoViewRequester. Notes editor already uses `imePadding` plus vertical scrolling; no extra focus/scroll code was added without device evidence.
- Latest compare against main: diverged, 17 commits behind main, mergeable=false (ahead count changes as branch commits are appended). This replaces the earlier 805-ahead count.


## 2026-12-15 — Review continuation and exact-head build gate

- Latest inspected PR head before this checkpoint: `c164a62deaba6d479babec908235cb6a335fcd85`; PR #1 is Draft/open, diverged from `main` (821 ahead, 17 behind), and `mergeable=false`. No merge, rebase, or retarget was performed.
- GitHub Actions run #662 succeeded at source SHA `51a57eb33a82830676b17fd86adfd1cb85809ba8`, including Debug APK, persistent-signed Release APK, certificate continuity, resource XML validation, and JVM unit tests. It is an earlier source SHA, not the latest inspected head; do not treat its APK as containing later Settings changes.
- Source read-back confirms the 3D master is enforced inside `applyCardDepth`, with the shelf-tile and group switches independent; Quick Note tap opens its editor while the toolbar pencil opens the full Notes list.
- The 77-key Settings audit now has visible controls for all registered settings. Standard setters persist through SharedPreferences; slider previews persist on release. This remains source-level evidence, not proof of restart/live behavior on physical devices.
- New review finding: `ShelfSettings.importJson()` mutates registered settings while parsing each field, before validating the entire payload. A malformed later field can return failure after earlier values have already changed in memory. Add transactional validation/apply and regression tests before declaring import robust.
- The CI workflow is active and runs on pull-request updates to `main`; the connected GitHub tools do not expose workflow-dispatch. The GitHub API checkpoint commit did not create a workflow run (no check-runs exist for its SHA), so exact-head CI remains blocked until a normal user-originated push or manual workflow dispatch. Verify the resulting run's exact `head_sha` before using its APK.
- Still open: physical-device checks (settings persistence, independent 3D combinations, Quick Note, keyboard/IME), transactional import repair, at-rest encryption migration for Notes/History, and safe PR integration. No user data has been cleared.

 
## 2026-12-15 — Transactional Settings import repair

- Fixed `ShelfSettings.importJson()`: it now validates the schema, every supplied registered setting, icon/preset identifiers, and nested privacy fields before mutating live settings. Malformed or unsupported payloads return `false` without partially applying earlier values.
- Added four Android instrumentation regression tests: malformed late privacy mode, wrong setting type, valid import, and unsupported schema version. Test source is committed; instrumentation execution and APK build are still pending.
- Source commits: `1a57888b5635abed91442a66a9e94857fa750ca1`, `b5285c23060fbeb53fdcb7c45242927acfb7a2ab`, `49755b32e364a38183e5171b7e68928d1e0d4717`.
- Latest branch head: `49755b32e364a38183e5171b7e68928d1e0d4717`. No workflow run/check-runs are associated with this exact head; no APK has been built from it. The available GitHub connection has no workflow-dispatch action.
- PR #1 remains Draft/unmerged and diverged from main: 826 ahead, 17 behind, `mergeable=false`. No merge/rebase performed.
- Next gate: run exact-head CI (including compilation/execution of the new instrumentation tests), resolve any build/test failures, then build and verify a fresh Debug APK. Physical-device acceptance remains open.

 
## 2026-12-15 — Settings import validation hardening (latest)

- Finalized staged import validation: the full payload is parsed before mutation; registered values must have the expected JSON types; numeric values must be finite; icon/preset identifiers and font/behavior choices must be supported; privacy mode, package arrays (maximum 500 entries), and auto-wipe period are validated.
- Added five Android instrumentation regression tests, including invalid late privacy values, wrong types, invalid behavior choice, valid import, and unsupported schema version. Tests are committed but not yet executed.
- CI now includes `assembleDebugAndroidTest` so the instrumentation test APK is compiled during a manual/PR workflow run. This compiles tests but does not execute them on an emulator.
- Latest branch head: `8636363e2b292a0675be039743070c9cda6d8212`. GitHub returned no workflow run or status checks for this exact head; no APK has been produced from it.
- PR #1 remains Draft/open, diverged from main (833 ahead, 17 behind), `mergeable=false`. No merge/rebase performed.
- Next gate: trigger exact-head CI, confirm Debug/Release build and instrumentation-test compilation, run tests on device/emulator, then verify a fresh Debug APK before install testing.


## 2026-12-15 — CI APK identity-check correction

- Run 686 built Debug and signed Release successfully; release certificate continuity passed. The only failure was the APK identity/icon verification step.
- Root cause: the verification `find` scanned the entire APK output tree, including the instrumentation-test APK, which is not the installable HubSync application.
- Workflow corrected to inspect only `androidApp/build/outputs/apk/debug` and `androidApp/build/outputs/apk/release`, while preserving package, version, label, and launcher-icon checks. Instrumentation APKs are excluded.
- Fix commit: `73bbcdfd10f91ee3e59f465b894c86e7addb7cd4`. Exact-head CI rerun is still required; no APK artifact is approved from failed run 686.

## 2026-12-15 — Root-cause repair after shelf feedback

- Confirmed the open-shelf drag grip was not actually usable: it had no parent attachment, and `applyVisual()` unconditionally set it to `GONE` after `setMode(OPEN)` made it visible. Fixed by attaching a dedicated 42×4 dp hit target above the toolbar and making visibility follow the open state. Source commit: `f4506f8bb1186c7ae8b0a104cc349c16a6aae7d9`.
- Confirmed one remaining duplicate-name path: “Add to group” selection listed raw names, unlike the main navigation/cards. It now reuses display-only disambiguated labels by group ID; persisted names, IDs, and membership are unchanged. Source commit: `c05fbc050551ef6b9a02c1988a4a819b0a0f7be6`.
- Both fixes are source-committed and read-back verification is pending. No exact-head CI run exists yet; no APK is approved. Physical-device drag acceptance remains open.
- The visible “All / Links” text reported by the user is not present as a visible combined header in the current source: the selected group/view pair is currently assigned to the Groups button’s `contentDescription`, while the category bar is hidden in the open view. Treat the installed APK/source revision as a possible mismatch until the exact build is tested; do not assume the current source reproduces that exact string.
- Context7 is unrelated to these runtime UI defects. The grip failure is a local view hierarchy/visibility bug; duplicate labels are a separate display-path inconsistency.

## 2026-12-15 — Feature-branch CI enablement

- Added the active feature branch `fix/privacy-disclosure-sync-v1` to the HubSync CI `push` trigger so exact-branch validation can start automatically.
- Trigger commit: `d3778b9319667a953aa0dfab7a2ef2f1f9aef139`.
- Exact-head workflow run #688 (`49660809963`) was observed running against that SHA. Debug build was in progress at handover; no APK artifact is approved until the workflow completes successfully and artifacts are checked.
- Run #687 passed but targets older source SHA `86e4ed9`; its APKs do not contain the latest shelf drag/group-selector repairs.
