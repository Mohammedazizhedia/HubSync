## 2026-12-16 — Accessibility service status repair

- User confirmed the service is enabled in Android Accessibility settings, despite HubSync showing `Service Off`.
- Source diagnosis: `SettingsActivity` used only `ClipboardAccessibilityService.instance != null`; this is a connection/lifecycle signal, not the OS enabled-service setting.
- Fix committed on `fix/privacy-disclosure-sync-v1`: query Android's enabled Accessibility service list by exact `ComponentName`, distinguish connected/enabled-waiting/off, and make singleton cleanup identity-safe on unbind/destroy.
- CI/device checks remain pending. Keep PR #1 Draft/unmerged; never uninstall or clear data.

## 2026-12-15 — CI launcher-icon assertion repair

- Run 685 (`49642034871`) built Debug, compiled instrumentation tests, built signed Release, and verified the pinned release certificate. It failed only in the following metadata assertion.
- `aapt dump badging` emitted package `com.bfbai.superhub`, label `HubSync`, version `1.0.4+685`, but the workflow searched for a nonexistent `application-icon` record. The manifest explicitly sets `android:icon` and `android:roundIcon` to `@mipmap/ic_hubsync`.
- Updated the workflow to validate the actual `application:` record's non-empty `icon` field. Commit: `e2a7c7d6dec5e3a5e7c0957cf2636eaaa2337126`.
- Run 685 stopped before unit tests and artifact upload. Next action: rerun on exact current head, inspect unit tests and artifacts, then perform device install/update verification. Do not claim APK delivery before artifact confirmation.

## 2026-12-15 — Maven Central rate-limit repair

- Run 684 (`49640419903`) on `dc7dc28446c0922d65553ca643f70f92536b4a35` failed during `:androidApp:assembleDebug`; logs show repeated HTTP 429 responses from `repo.maven.apache.org` for unrelated transitive dependencies. The Compose BOM change was not the cause of this run's failure.
- Commit `beda1a0a3786ab06d194e249776c3a92865cc07b` adds `https://maven-central.storage-download.googleapis.com/maven2/` before Maven Central in both `pluginManagement` and `dependencyResolutionManagement`, retaining existing repositories as fallback.
- Next: run the workflow on this branch and verify exact `head_sha`. No successful build/APK is claimed until then.

## 2026-12-15 — Compose test dependency repair

- Branch: `fix/privacy-disclosure-sync-v1`; fix commit: `d8fc7b324da848db4ee09193f2a89d42f727c72b`.
- `androidx.compose.ui:ui-test-junit4` was declared without a version because the Compose BOM was only attached to `implementation`. The BOM is now also attached to `androidTestImplementation`.
- Next: run HubSync Build and Test on this exact branch head. Confirm the run `head_sha` before accepting results or artifacts. `assembleDebugAndroidTest` compiles tests; it does not execute them. No APK or test pass is claimed yet.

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

# HubSync — Handover

**Date:** 2026-12-14  
**Branch:** `fix/privacy-disclosure-sync-v1`  
**PR:** https://github.com/Mohammedazizhedia/HubSync/pull/1 (Draft, unmerged)

## Start here
- Canonical project state: `PROJECT_STATE.md`.
- Approved shelf requirements: `docs/SHELF_REDESIGN_SPEC.md`.
- Current plan: `ROADMAP.md`.
- Implementation status: `IMPLEMENTATION_STATUS.md`.
- Decisions: `docs/DECISIONS.md`.
- Release evidence: `docs/RELEASE_HISTORY.md`.

## Last completed source batch
Latest shelf source/test commit: `366cbc42a2d18a8065d2fd71af7aff740025bd84`.

Implemented in source:
- Compact 38 × 82 dp edge grip; near-square free-position closed tile; user position remains authoritative.
- Safe migration only for untouched old grip defaults; custom sizing is preserved and saved center adjusted.
- Shelf-specific `ic_tile_shelf` icon, count, and free-position cue; distinct from launcher icon.
- Groups, My Notes, Settings, Close X header controls.
- Five-action menu order, compact configurable width, search, master visibility, per-action visibility, persistent order, header toggles, reset.
- Long-press drag reorder editor.
- Quick-note card backed by standalone My Notes storage.
- Configurable square Drag here target with linear icon.
- Tests authored for menu order normalization and four closed geometry cases.

## Documentation and continuity
- Added/updated `PROJECT_STATE.md`, `VERSION`, `BUILD_NUMBER`, `ROADMAP.md`, `CHANGELOG.md`, `IMPLEMENTATION_STATUS.md`, `docs/SHELF_REDESIGN_SPEC.md`, `docs/USER_FEEDBACK_2026-12-14.md`, `docs/DECISIONS.md`, `docs/RELEASE_HISTORY.md`, and this handover.
- Current app version remains 1.0.4 / build 331. No version bump or new APK is claimed.

## CI / verification
- Last fully verified baseline remains commit `1608fa527f3c7de55bf31de505a8a84d2dcbb888`, run `49321131383` passed.
- Run `49366202539` on intermediate commit `21fa49c0b4bfb8efc10bb831b4498c2a835e0a42` was cancelled before runner assignment.
- Run `49367163902` (run 525) was pending on commit `b206d9d95e6586cd0007e24ee28bf1680e00d2f0`; no jobs were assigned at last check.
- No Gradle build, unit-test execution, exact-current-head CI completion, APK, or physical-device acceptance is confirmed for the shelf changes.
- A local clone/build could not be performed in this execution environment because GitHub network access from the container was unavailable.

## Next actions — do not repeat completed source work
1. Check whether run `49367163902` acquired a runner; if it did, inspect job steps/logs and results.
2. Trigger/obtain Debug, signed Release, and Unit Tests for the exact current PR head.
3. Fix compile/test issues only; do not rewrite completed source paths without evidence.
4. Device-check edge grip, center square, open state, icon, header controls, menu search keyboard, drag reorder persistence/reset, quick note, and Drag here on phone and tablet.
5. Update status and release history with verified outcomes only.

## Safety
- Never uninstall or clear app data.
- Preserve `com.bfbai.superhub`, signing identity, preference keys, user notes, History, groups, clipboard privacy, and sync identity.
- Never expose clipboard payloads in logs, commits, or tests.
- Keep PR Draft until exact-head CI and device acceptance pass.

## Follow-up source increment — 2026-12-14

- Latest source commit: `c31058c2425094bfa0bf65f204be284cf7a6bd30`.
- Menu reorder rows now use stable Compose identity keyed by action ID so drag movement does not cancel the active gesture.
- Tapping the quick-note card launches NotesActivity directly into new-note mode; the header pencil still opens the normal notes list.
- CI run `49367163902` is running against earlier code checkpoint `b206d9d95e6586cd0007e24ee28bf1680e00d2f0`: Debug succeeded, signed Release is in progress, Unit Tests are pending. Re-run on the exact latest head after this increment.

## CI result update

Run `49367163902` (run 525) completed successfully at `b206d9d95e6586cd0007e24ee28bf1680e00d2f0`: Debug, signed Release, Unit Tests, XML validation, artifact naming, and uploads passed. Artifacts:
- Debug `16797809151`, SHA-256 `2c81fc843fdcb96f365a0a9f1631dc2b2850c78dbb61e49860e59213dcc645e1`.
- Release `16797248026`, SHA-256 `2688c40859db9257c9dae985ac0b95f43fa804d4a0b6952b1e6b8bba94312b24`.

This run predates the later source refinements (`a17193e`, `63143e6`, `c31058c`). Do not treat it as verification of the latest head; obtain another exact-head run.

## Exact-head CI result

Workflow `49368100804` (run 539) passed at exact HEAD `008d8617bf8937ebcedb8ad157ca278b6a7a6461`. Debug, persistent-signed Release, Unit Tests, Android resource XML validation, artifact naming, and uploads succeeded.
- Release artifact `16798804237`, SHA-256 `d4f02a044d6dadcb300d8ea7555f3a1c43ece23481ce7d7efe9e2428773c85ac`.
- Debug artifact `16796409185`, SHA-256 `432f92540aac9688ed3b5f1c6e4902fc0182bbb8dfe6cf03e8d9d36c5ed994f0`.

Next gate is physical-device acceptance on phone/tablet. Do not merge or claim visual completion until the user has verified the actual shelf states and interactions.



## Notes visual/formatting increment — 2026-12-15

- Source commit: `f997ef7b5b9155baf2286fae609b8ef1cced77d7` on `fix/privacy-disclosure-sync-v1`.
- Notes editor now has separate rounded elevated title, formatting-toolbar, and body cards; stored note cards use matching rounded elevation and formatted previews.
- Toolbar supports bold, italic, underline, bullet lines, and four text colors using inline markers in the existing body field. Existing plain text remains backward-compatible; no data migration performed.
- Run 557 (`49392396166`) succeeded for Debug, signed Release, Unit Tests, XML validation, and artifact uploads at source `f48e323`; it predates this Notes commit. Do not use those APKs as a test of the Notes changes.
- No build was started after `f997ef7`. Next: review formatting behavior and tests, update remaining continuity docs, then trigger exact-head CI. Device acceptance remains pending. PR #1 stays Draft/unmerged.

## Latest CI closure — 2026-12-15

- Fixed the Notes compile blocker by removing the invalid explicit Compose `weight` import in commit `1b86018d5c5c44e790e9b4c1f63fe144b3633549`.
- Run `49429865980` (run 577) passed all workflow steps: XML validation, Debug APK, persistent-signed Release APK, JVM unit-test task, artifact naming, and both uploads.
- Debug artifact `16827569278`; Release artifact `16828841301`. Download both from https://github.com/Mohammedazizhedia/HubSync/actions/runs/49429865980
- PR #1 head is now `cb8d9ac7b4c369a4b9b25dec608be5614b8efebf`; the only commit after tested source `1b86018` edits PROJECT_STATE.md, so app source matches the tested commit.
- Build evidence is not physical-device acceptance. Next gate: install/launch the signed Release APK as an update over the existing installation (never uninstall/clear data), then review Notes formatting, shelf states, drag/drop, and pairing on the target phone/tablet. Keep PR Draft until acceptance.

## 2026-12-15 — Visual acceptance repair checkpoint

User-reported blockers from the installed Release APK: wrong launcher icon, QR text interfering with scanning, invisible Floating Shelf 3D effect, and Pairing screen ignoring the app day/night appearance.

Source changes on `fix/privacy-disclosure-sync-v1`:
- Launcher adaptive icon now uses the first shelf glyph as its foreground and monochrome artwork.
- Pairing QR is isolated in a white padded scan area; instructions are moved below the QR.
- Shelf list/scroll no longer clips card shadows; floating card depth now uses elevation plus Z translation and explicit shadow colors.
- PairingActivity root paints `MaterialTheme.colorScheme.background` from AppRoot.

Commits: `f1b79fdf`, `b1c960ae`, `cf19e9a8`, `002d9113`, `4cd0fcc8`, `b430027d`, `40af5b01`.

Not yet validated: CI, APK build, unit tests, QR decoding, or physical-device appearance. Do not claim completion until all automated checks pass and the user confirms the four device-level outcomes. Keep PR #1 Draft/unmerged; preserve app data and signing identity.

### CI correction — 2026-12-15

Run 587 failed compiling `SyncUi.kt:559`: missing import for `Modifier.fillMaxSize()` in the QR white scan-area container. Added `androidx.compose.foundation.layout.fillMaxSize` (commit `5c990a3d`).

Follow-up 3D hardening commit `33c6aada` removes `root.clipToOutline` from the overlay host (which could clip child shadows), sets root child clipping off, and applies the shared depth helper to the quick-note card. Run 590 was triggered before this last source change, so a fresh run on latest branch head is required. No APK from this repair batch is approved for installation yet.


## 2026-12-15 — Current checkpoint and approved next scope

### Verified repair CI
- Run 49478566516 (run 593) passed all workflow steps at source commit 3c33e5d49bd9ab82fced79c226b73d56a51dfd3f: XML validation, Debug, persistent-signed Release, JVM unit tests, artifact naming, and uploads.
- Release artifact 16851825345; Debug artifact 16851635239. Download page: https://github.com/Mohammedazizhedia/HubSync/actions/runs/49478566516
- This is automated CI evidence only. QR decode and physical-device confirmation of launcher icon, QR scan, 3D card visibility, and Pairing day/night theme remain pending.

### User-approved unified Floating Shelf scope — 2026-12-15
- One toolbar only: My Notes, Settings, searchable Groups dropdown, overflow, Close. Existing group names live in the dropdown; no second horizontal group-name strip.
- Merge the existing Groups list and Shelf content list into one expandable/collapsible content area. Preserve data, membership, ordering, item identity, and sync behavior.
- Keep supported All/Text/Images/Links filters compact without adding a permanent second row. Reorganize overflow into concise functional sections rather than a long flat list.
- Add independent Settings controls for toolbar actions, filters/search, and 3D surfaces; provide global/per-surface 3D enablement, depth, corner radius, reset, and preview/apply/cancel where practical.
- Pairing QR must remain unobstructed with instructions below/outside. Pairing screen follows the effective app Light/Dark/System preference.
- This unified layout is approved but not yet implemented. Start from the latest verified checkpoint; do not redo the completed repair batch. Keep PR #1 Draft/unmerged until device acceptance. Never uninstall or clear data.

### 2026-12-15 — Per-card naming and menu ordering continuation
- Latest source batch adds local-only custom names to text/image Shelf cards, including save/edit/clear and Settings toggle cardNamingEnabled.
- Existing atomic history snapshot stores names; old snapshots remain compatible. Name updates match the existing item identity (text + timestamp) and do not change clipboard content or group membership.
- Menu action order remains drag-reorderable in Settings; a visible reset button restores the approved sequence Groups & multiselect → Cleanup & undo → History & shelf → Private mode → Pair device.
- Added snapshot regression test for custom-name round-trip and legacy records.
- Exact-head run 630 (49509741301) is pending. Poll it before further source changes; inspect failures rather than blind reruns. PR #1 remains Draft/unmerged. Device acceptance is still required.


## 2026-12-15 — Direct Shelf group rename restoration

- Source commit: `f8b97f9d4c13d36e3bd549c83b49adf6fd64a56a`.
- The Shelf group-card Rename action now launches `GroupNameActivity` directly, restoring the prior in-shelf editing flow.
- Settings → Groups remains intact as an alternate management entry point. Both flows use `HistoryRepository.setGroupName`; no data model or storage migration was made.
- Exact-head CI and physical-device verification remain pending. PR #1 remains Draft/unmerged.


## 2026-12-15 — Clipboard test compile repair

- Run 657 (`49548408419`) on `80a32f08` built Debug and signed Release successfully and passed release certificate continuity verification, but failed at `:androidApp:compileDebugUnitTestKotlin` because `assertTrue` was unresolved in `ClipboardCaptureQueuePolicyTest.kt`.
- Added the missing `org.junit.Assert.assertTrue` import in commit `c12cc7a3ff0517eeae78ba3d58336d61e2c581ef`. This is test-only; no production code was altered.
- Await exact-head CI for the import repair. Do not treat the prior APKs as verified for this latest source head; physical-device acceptance remains open. PR #1 stays Draft/unmerged.


## 2026-12-15 — Original Shelf launcher mark

- Source commits: `5abc1b74160383048dc7d8ed650c45f6936d1a89` (one-time saved-preference migration) and `c94ca5cf63d05f9a7e0d9c8538c33cc4486fb109` (apply saved alias state at app startup).
- Existing installations migrate their app icon preference to `shelf` once. The existing `ic_shelf_launcher_fg.xml` is reused; no artwork dependency added.
- Startup applies the saved choice to launcher aliases. Future manual choices remain supported after the one-time migration.
- No uninstall, app-data clear, or history/storage migration is involved.
- CI and physical-device launcher rendering remain pending; do not claim the icon is verified on-device until the user confirms the update-install and launcher refresh.


## 2026-12-15 — APK identity and versioning checkpoint

- Exact PR head `51a57eb33a82830676b17fd86adfd1cb85809ba8` passed GitHub Actions run 662: Debug APK, persistent-signed Release APK, certificate continuity, resource XML validation, and JVM unit tests.
- Retrieved Release APK SHA-256: `d6b61d0715f55251ee40063126de5f33df45c6066e8bf4b567d94eaa66815a33`; containing artifact ZIP SHA-256: `1f371982555e6570a7867b4a5c0c330ff77c97626a462df9345c9946dc9283d9`.
- The launcher manifest already referenced the HubSync adaptive icon. This batch also sets the same resource as `roundIcon` and restores the cyan vertical accent in the launcher glyph. Since `minSdk=26`, adaptive icon resources cover the supported Android baseline; no pre-26 raster fallback is required.
- The CI workflow now derives a unique `versionCode` from each new GitHub Actions run and appends it to the base version name (for example, `1.0.4+663`). Debug and signed Release builds receive the same assigned version. The workflow also checks package ID, label, version, and embedded application-icon metadata inside each APK.
- Source changes are not yet validated by a new CI run. The previously retrieved APK has not been installed on the user's device; file-manager icon rendering remains device/file-manager dependent.


## 2026-12-15 — Settings and 3D review handoff

- Latest source head: `47e4bad9ed13affd4a638b85af6c225bb94bb5fb`.
- Commits `9ce870f801e6416aa5401cabacab884b6776baa1` and `47e4bad9ed13affd4a638b85af6c225bb94bb5fb` repair closed-tile live 3D refresh, Quick Note tap-to-edit, and missing color pickers.
- Read-back from GitHub confirms the edits. Exact-head CI runs query currently returns no run; do not treat any earlier APK as built from this head.
- Settings model: global 3D master controls item/image cards; shelf tile and groups have separate switches; depth and extra corner radius are shared numeric controls.
- Notes keyboard source configuration includes `adjustResize`, `imePadding`, and vertical scrolling. Cursor visibility and save-control visibility with the keyboard open still require device testing.
- Current local persistence review: `hubsync_personal_notes.json` and `hubsync_history.json` use AtomicFile/Gson in app-private storage but are plaintext. Do not claim at-rest encryption; design a non-destructive migration with validation and rollback.
- PR #1 is still Draft/unmerged; GitHub compare reports 805 commits ahead, 17 behind, `mergeable=false`. No merge/rebase performed.
- Next gate: obtain exact-head CI (Debug + signed Release + JVM tests + hygiene/XML + artifact identity), then test Settings persistence/3D and Notes keyboard on physical devices. Only then accept an APK for user installation.

- Follow-up source-level audit mapped all 77 registered Settings keys. One additional missing UI control, `cardGradientEndAlpha`, was exposed as a slider in Appearance. `autoCloseSec` and `otpTtlSec` map to ShelfStyle; group timing and manual idle settings map to ShelfBehavior.
- Latest code commit: `d46e2645ced54272ec97b5874f0683e85d3b2dd8`. Exact-head CI remains pending.


- Context7 was consulted for current Compose Foundation/AndroidX bring-into-view APIs. Notes editor already has `imePadding` and vertical scrolling; do not add requester/focus hooks without reproducing a visibility issue on device.
- Latest main CI success is run #679 at `339d9518c63ea351dbeaf1a0917934c0fd1b8d78`; it is not evidence for this feature branch. No CI run exists for latest reviewed source head. Workflow is active, but the available GitHub connection has no workflow-dispatch/write action.
- PR #1 compare is now diverged, 17 commits behind main, mergeable=false (ahead count changes as branch commits are appended). Do not merge or rebase as part of this review.

 
## Handover checkpoint — 2026-12-15 settings import repair

Current branch: `fix/privacy-disclosure-sync-v1`
Current head: `49755b32e364a38183e5171b7e68928d1e0d4717`

The settings import defect is repaired at source level. `ShelfSettings.importJson()` now validates the full payload before applying any registered setting or privacy policy. Four Android instrumentation tests cover valid import and non-mutation on malformed/unsupported input.

Important: these tests have not yet been executed, and there is no CI run or APK for the current head. The GitHub connection available here exposes workflow reads and artifact downloads but no workflow-dispatch action. Run the active HubSync Build and Test workflow manually or by a normal PR update, then verify the run's exact `head_sha` before using any artifact.

PR #1 remains Draft/unmerged. Latest compare: 826 commits ahead, 17 behind main, `mergeable=false`. Do not merge/rebase without a separate integration plan. Next: exact-head CI, fix failures, fresh Debug APK, then on-device update/import checks. Preserve app data.

 
## Latest handover — 2026-12-15

- Branch: `fix/privacy-disclosure-sync-v1`
- Current head: `8636363e2b292a0675be039743070c9cda6d8212`
- Settings import now validates the entire JSON payload before mutation. Five Android instrumentation tests cover malformed late fields, invalid types/choices, valid import, and unsupported schema versions.
- CI workflow includes `:androidApp:assembleDebugAndroidTest` to compile instrumentation tests. It does not execute them; an emulator/device run remains required.
- No workflow run/check status or APK is associated with this exact head. The connected GitHub integration provides workflow read operations but no dispatch operation. Use the active workflow page to run the branch manually: https://github.com/Mohammedazizhedia/HubSync/actions/workflows/hubsync-ci.yml
- PR #1 remains Draft/open, diverged 833 ahead / 17 behind main, `mergeable=false`. Do not merge or rebase yet.
- Next: exact-head CI, fix any compile/test failures, execute instrumentation tests, verify fresh Debug APK identity, then update-install and test on the device without clearing data.


## Handover update — CI failure 686 corrected

- Branch: `fix/privacy-disclosure-sync-v1`
- Fix commit: `73bbcdfd10f91ee3e59f465b894c86e7addb7cd4`
- Run 686: Debug APK, Android-test APK compilation, signed Release APK, and release certificate continuity all passed. The final identity-check step failed because it scanned the instrumentation-test APK along with app APKs.
- Workflow now validates only APKs under `androidApp/build/outputs/apk/debug` and `androidApp/build/outputs/apk/release`; it still checks package, version, HubSync label, and non-empty launcher icon metadata.
- A fresh exact-head workflow run is required. Failed run 686 produced no approved artifacts; do not install or distribute from it.
- Workflow page: https://github.com/Mohammedazizhedia/HubSync/actions/workflows/hubsync-ci.yml
- PR #1 remains Draft/unmerged; do not merge/rebase.



## Handover — Floating Shelf usability correction, 2026-12-15

- Current branch: fix/privacy-disclosure-sync-v1; latest shelf UI commits: 124d5fd039a37471ab48cfb233ec1cafab75f416 and 25c1a5e9692e49b85c3a79e697535c91a30c9a8f.
- Header width is rebalanced; the group/filter control is compact; category labels, metadata, group notes, and closed-tile count are single-line/ellipsized.
- Repeated display names are suffixed for clarity without editing stored group names or group IDs.
- A visible open-state drag handle now shares the shelf's existing drag listener. Verify it physically because the open scroll/list children previously intercepted most touch gestures before the root listener could receive them.
- Device logs: capture succeeds (got=true, Saved from App); repeated handle taps start repeated captures. LAN publishes intermittently time out and later receive ACKs. This indicates intermittent peer transport/retry, not a demonstrated Context7 issue or confirmed loss.
- No exact-head workflow run was returned for the latest commit; no APK is approved from these commits yet. Run the HubSync Build and Test workflow from the Actions page, then install the Debug APK as an update without clearing data.
- PR #1 remains Draft/unmerged; do not merge/rebase before CI and physical-device acceptance.

## Latest root-cause repair — 2026-12-15

- The previous open-state grip change was incomplete: the `View` was never attached to `root`, and `applyVisual()` reset it to `GONE` on every mode refresh. Corrected both defects in `f4506f8bb1186c7ae8b0a104cc349c16a6aae7d9` by adding the grip as a root child and deriving visibility from `mode == OPEN`. This is source-level only; test on device.
- The “Add to group” selector used a separate raw-name mapping, so repeated names remained indistinguishable there even though cards/navigation had suffixes. It now uses the same display-only name map in `c05fbc050551ef6b9a02c1988a4a819b0a0f7be6`.
- Latest source head at this handover: `c05fbc050551ef6b9a02c1988a4a819b0a0f7be6`. No workflow run is associated with this head; do not distribute older APKs as containing these fixes.
- The reported “All / Links” visual string is not currently composed as a visible open-header label in source: it is only stored in a button accessibility description; the category bar is hidden in OPEN mode. Verify APK/source identity and obtain exact UI evidence before changing more labels.
- Context7 is documentation retrieval only and cannot cause or repair Android runtime touch, layout, socket, or label behavior.

## CI handover — 2026-12-15

- The workflow push trigger now includes `fix/privacy-disclosure-sync-v1` in addition to `main` (commit `d3778b9`).
- Run #688 (`49660809963`) is the exact-head candidate for the shelf fixes. At the time of this handover, the Debug APK build step was still in progress and no artifacts had been published.
- Run #687 succeeded on older source SHA `86e4ed9`; do not use it to validate the grip and duplicate-group selector fixes.
- If #688 succeeds, verify the release certificate and application identity, then distribute the Debug artifact for device testing only. Never uninstall or clear data; preserve the package ID and signing continuity.
