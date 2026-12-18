# HubSync — Handover

**Date:** 2026-12-16  
**Active branch:** `rebuild/stable-c31058-feedback`  
**Latest commit:** `3b78d03e0e62d6fd1918ca66fadc0257240a9a42`  
**Main:** untouched; do not merge without explicit approval.

## Start here
- Current state: `PROJECT_STATE.md`.
- Closed phases and next work: `ROADMAP.md`.
- Change record: `CHANGELOG.md`.
- Release history: `docs/RELEASE_HISTORY.md`.

## Latest verified build
- GitHub Actions run 756: https://github.com/Mohammedazizhedia/HubSync/actions/runs/49849830213
- Exact head: `3b78d03e0e62d6fd1918ca66fadc0257240a9a42`.
- Debug APK, persistent-signed Release APK, Unit Tests, XML validation and artifact uploads all succeeded.
- Release artifact: `HubSync-v1.0.4-build332-release`, ID `17024501201`.
- Debug artifact: `HubSync-v1.0.4-build332-debug`, ID `17023053623`.
- Signing certificate fingerprint matches the previously established persistent key.
- Download via the run's Artifacts section; use Release for normal installation/update, Debug only for test purposes.

## Latest implementation checkpoint
- Card-type overflow menu; text card now shows Add name and long-press opens naming dialog.
- Compact, stronger 3D naming popup.
- Group header order is RTL: title far right, count far left; progress below and no duplicate footer.
- Group surface toggles expansion while child card actions remain usable.
- Layered 3D styling strengthened for groups and cards.

## Acceptance still required on device
1. Confirm group title/count placement on the target tablet.
2. Confirm group toggles when tapping its empty/background/header area.
3. Check every relevant card menu action (Paste next, Open, WhatsApp/Call, Email, image share, Copy as applicable).
4. Confirm Add name long-press opens a compact dialog with no excessive blank space.
5. Judge actual 3D depth/contrast and check clipping/RTL.
6. Report only concrete mismatches; fix on this branch and rerun exact-head CI.

## Release and safety boundaries
- V1 Stable remains rollback; V2 remains last delivered baseline; run 756 is the latest cumulative candidate.
- Preserve application ID `com.bfbai.superhub`, persistent signing key and user data.
- Never claim device validation before it occurs.
- Keep `main` untouched pending explicit approval.

## 2026-12-17 — Active HUBSYNC2 safety branch

**Active branch:** `fix/sync-reconciliation-theme-2026-12-17`  
**Exact-head CI candidate:** `c6f1f7f836fcf5a51d5e901189711662a0ac046e`  
**Draft PR:** https://github.com/Mohammedazizhedia/HubSync/pull/4 (do not merge)

- Exact-head Actions run `50075059198` passed XML validation, Debug, persistent-signed Release, JVM Unit Tests, and both artifact uploads.
- Release artifact ID `17127650405`; Debug artifact ID `17125724997`. Release signing fingerprint matches the established persistent key.
- This is not device validation. Android instrumentation and physical two-device LAN/Relay pairing remain open.
- Immediate implementation gate: authenticated versioned trust state repository with confirmed/pending/outbox namespaces and crash-safe HSTRUST1 migration. Do not wire HUBSYNC2 transport until durable mutual confirmation works.
- Preserve HUBSYNC1 behavior, application ID, signing key, and `main`. No APK delivery or merge has been approved.



## 2026-12-17 — HUBSYNC2 mutual trust follow-up

**Active branch:** `fix/atomic-mutual-trust-store-2026-12-17`  
**Latest docs/source head:** `4e7370b77fe5d10b5f4ab4e264a1436e21f1d12e`  
**Draft PR #5:** mutual-trust persistence/coordinator; keep Draft. PR #4 and PR #1 also remain Draft.

### Verified
- Release build succeeded for PR #5 source.
- PR #5 contains authenticated AtomicFile mutual-trust state, restart-recoverable transcripts, exact signed responder ACK persistence/retry, initiator promotion only after ACK verification, and signed ACK-delivery receipt validation before exact-ACK removal.
- Refreshed security audit: `docs/HUBSYNC2_SOURCE_GAP_AUDIT_2026-12-17.md`.
- Refreshed protocol/epoch design checkpoint: `docs/HUBSYNC2_MUTUAL_TRUST_AND_REPLAY_EPOCH_DESIGN_2026-12-17.md`.

### Not verified / blockers
- Android instrumentation job was cancelled before emulator setup completed. A targeted retry is in progress; do not claim test pass.
- HMAC replay journal has no rollback-resistant freshness anchor; old valid snapshot restoration is not prevented.
- UI and SyncManager remain HUBSYNC1-only; HUBSYNC2 is not active for pairing or transport.
- Explicit HUBSYNC1 identity migration and physical two-device acceptance remain open.
- ACK receipt validation exists, but bounded expiry/retention policy remains open.

### Continue in this order
1. Confirm targeted Android instrumentation result.
2. Review a defensible rollback-resistant epoch/recovery design before implementation.
3. Integrate a separate HUBSYNC2 QR/manual pairing journey with fingerprint review.
4. Integrate canonical identity and mutually confirmed trust into LAN and Relay; preserve HUBSYNC1.
5. Define explicit legacy pairing migration/coexistence and complete two-device acceptance.

Do not merge, release, deliver an APK, change application ID/signing key, or claim device verification without explicit approval/evidence.

## 2026-12-18 — Current HUBSYNC2 continuation point

**Active branch:** `fix/atomic-mutual-trust-store-2026-12-17`  
**PR #5 head:** `62dc24fe0d50b9980c4214086f43c655929981f1`  
**CI run:** https://github.com/Mohammedazizhedia/HubSync/actions/runs/50142848511

- Debug + persistent-signed Release build, resource XML validation, and JVM Unit Tests passed.
- Instrumentation retry job `154862211750` is currently in progress at Android SDK setup. API 34 emulator installation and tests have not started; previous attempt was cancelled before tests. Do not call this a pass.
- Six commits after source checkpoint `c7d6f9e8832a6558997167d83b7b722ccda6851c` are documentation-only; the source tested by CI is unchanged.
- Re-audit confirms the visible QR/manual pairing screen and SyncManager remain HUBSYNC1. HUBSYNC2 trust coordinator and persistence are not yet wired to transport.
- Do not rebuild the existing atomic trust repository, coordinator, signed ACK, receipt, or replay journal.
- Next safe order: finish instrumentation; agree a real anti-rollback witness/recovery strategy (offline fully privileged rollback cannot be ruled out by HMAC); implement bounded ACK expiry/retention with migration/tests; then isolated HUBSYNC2 UI and full LAN/Relay canonical identity integration; then explicit legacy pairing coexistence and two-device acceptance.
- Preserve HUBSYNC1, application ID, signing key, and user data. PR #4/#5 remain Draft. No merge, APK delivery, release, or device-validation claim.


## 2026-12-18 — Shelf header/card/group work queued after source audit

- **Active branch:** `fix/atomic-mutual-trust-store-2026-12-17`
- **PR #5:** Draft; do not merge.
- **Visual baseline:** `docs/SHELF_REDESIGN_SPEC.md` and the approved 2026-12-14 user feedback.
- **Roadmap:** the new P4 visual-closure section in `ROADMAP.md` defines the three sequential implementation passes and acceptance gates.

### Source audit (not implementation)
- `ShelfController.kt` open header is still a plain horizontal HubSync title/count row with Groups, Notes, Settings, Close and overflow controls; its hierarchy/spacing pass remains open. No new arch/canopy, palette or ornament is approved.
- Item-card header is currently kind/status chip plus pin/delete/overflow actions; approved distinct card-header hierarchy remains open.
- Group header currently combines a two-line title, optional code-file chip, chevron, pin/menu/delete, count chip, separate progress line and optional two-line note. This remains visually crowded.
- Unnamed groups share the generic localized fallback "مجموعة"/"Group"; do not replace it with unstable generated Group 1/2 numbering.
- "All"/"Links" are legitimate category-filter chips in `buildCategoryBar`; separately trace and remove only the stray card/group/footer artifacts reported by the user.

### Execution order
1. Header redesign, preserving Groups → My Notes → Settings → Close and existing actions.
2. Item-card header hierarchy, preserving all existing card interactions.
3. Group-card compact redesign: one-line title, compact count/progress, one action cluster, one-line optional note; no duplicate footer.
4. Regression tests, exact-head CI, emulator screenshot/layout review at phone and tablet widths. Physical target-device review is still separate.

### Latest CI evidence for prior visual patch
- Source changes: settings preview height commit `5b231d0772a02d8d96d847bd759f1880303d1774`; preset contrast/gradient commit `7ca6b667319e54f272e4c6696f7178227fe72086`.
- Push build job in run `50215031428`: Debug and persistent-signed Release build + JVM unit tests completed successfully.
- Android instrumentation job `154868583193` failed in emulator-runner setup/teardown: emulator booted, but adb returned exit code 224 / "Broken pipe" while setting system screen timeout. The log contains no Gradle `:androidApp:connectedDebugAndroidTest` execution or test report. This is an infrastructure/setup failure, not a test assertion result; instrumentation remains unverified.
- Subsequent documentation-only roadmap commit: `60d415cc5234c9c64832dcd0e3507dc73b5f7703`.

Do not claim the header/card/group visual work is implemented. Do not merge, issue an APK, alter app identity/signing, or change group/clipboard data behavior.


## 2026-12-18 — Corrected shelf visual authority and card-list requirements

- User rejected the suggested matte-black arch/canopy with gold edge. Treat it as an unapproved assistant suggestion; do not implement it.
- Keep HubSync's existing approved visual identity. Improve hierarchy, alignment, density and responsive layout without inventing a new header silhouette, palette or ornament.
- User additionally requires every entry in item/group card lists to use a recognizable type-specific icon/mark (WhatsApp, web/link, image, file, email, phone, etc.) and its own compact sub-card/tile.
- Inner tiles, expanded lists and long URLs must stay strictly within the parent card/list frame; use internal scrolling and safe ellipsis/wrapping. No URL or action label may escape the open list boundary.
- RTL/LTR mirroring applies to outer cards and inner tiles, while preserving direction-sensitive URL/code text and glyph semantics.
- ROADMAP.md P4 and docs/SHELF_REDESIGN_SPEC.md now contain this correction/addendum. Latest documentation commits: `f7b0a3c83f72aceca7791908f29a6e8d42a4f9ca` and `49613fe4e8097f48d35d05dac2657bc751adfe14`.
- Next implementation step: inspect the existing item/group content-list construction and available icon assets before changing UI code. Do not guess which action/list the user meant if source structure does not map unambiguously; preserve all current behaviors. Then implement the contained icon-tile treatment and responsive RTL/LTR tests.
- PR #5 remains Draft. No merge, APK, release, package ID or signing-key change.

### Source-level pinpoint — group-card action list
- `buildGroup()` contains an overflow `PopupMenu` for group-management commands (Paste next, Group note, Ungroup) plus type-derived shortcuts. Do not treat that popup as the user's requested content list, and do not replace it with another nested menu or menu-of-cards.
- The requested visual change is attached to the actual content entries rendered in the card: show the recognizable type icon beside each item's own value/preview. Keep the existing item tap behavior and keep every entry within the parent card bounds. First inspect available project icon assets and the item-type rendering path (`buildItem()` / `previewLine()`); preserve all current group-management callbacks.
- The outer group card currently clips to its outline, but that alone is not proof the popup/list is contained; the replacement must be attached to and measured within the card's available bounds.


## 2026-12-18 — Clarification: icons belong beside content entries

- The user clarified that icons should sit directly beside their corresponding item/value inside the existing card content. Do not create a separate icon menu, nested popup, or extra action-list surface.
- Keep the card content itself as the interaction surface already defined by the existing behavior. Add only the appropriate type mark beside each entry (WhatsApp, web/link, email, phone, file, image, etc.), using existing project assets where available.
- This supersedes the earlier mistaken handover wording that proposed replacing the group overflow `PopupMenu` with a new bounded action surface. The popup's management actions remain intact unless a separate requirement explicitly changes them.


## 2026-12-18 — Inline card actions implementation checkpoint

- **Active branch:** `fix/atomic-mutual-trust-store-2026-12-17` (PR #5 remains Draft).
- Added in-card direct actions beside detected content values in `ShelfController.buildItem()`: Call + WhatsApp for phone values, Open link for URLs, and Email for email values. The WhatsApp action uses a dedicated vector drawable and localized accessibility description.
- These actions are part of the existing content row, not a new popup/menu/card collection. Existing card click, selection, long-press drag, swipe, and existing overflow callbacks are retained.
- Source commits: `7acf01e8669b428f8bfcf05f9b094ad84a3e00d6`, `de835852f66f262155cbb8f29581816694cc307e`, `48627f51acae4c8906a17c4fcd5d79a2962c08fa`.
- **Not yet verified:** exact-head build, JVM tests, resource XML validation, Android instrumentation, RTL/LTR layout, long URL clipping, and physical device review. Do not mark P4 complete or issue an APK.

### Follow-up — collapsed group previews

- Collapsed group preview rows now show a type mark beside each preview: WhatsApp for phone values, link/email marks for those detected types, image mark for images, and a neutral mark for ordinary text/OTP.
- Preview row direction follows locale; phone/link/email values are explicitly LTR. Latest source commit: `0783f64abd31e3a43d7071123a86ed7c71bd0ce3`.
- No exact-head workflow run is currently available for this source commit. Build, tests, emulator screenshots and physical-device checks remain open.

- Preview refinement: collapsed phone entries now use a telephone type glyph rather than implying WhatsApp is the content type; the WhatsApp brand mark remains an explicit action on the full phone card. Latest source commit: `1d7a2ead0e57070f472f811d07ab7abe9e6aaa65`.

### Exact-head CI attempt — 2026-12-18

- Workflow run `50220164457` was associated with source commit `1d7a2ead0e57070f472f811d07ab7abe9e6aaa65`; both Android build and instrumentation jobs ended as **cancelled** before producing validation results.
- A targeted job rerun was attempted, but GitHub returned HTTP 403 indicating the workflow run was already running. No successful build/test result is claimed. Re-trigger CI from GitHub Actions/PR after the run queue clears, then review the exact resulting head SHA.


## 2026-12-18 — Header and group-title source refinement

- Shelf header remains the existing visual component; no new canopy/arch, palette, or ornament was introduced.
- Header now follows the active locale, keeps Groups → My Notes → Settings → Close → overflow order, uses relative padding, and gives all five controls a 40dp minimum touch target plus accessibility descriptions.
- Group header title is now one line with ellipsis; title/count leading/trailing alignment follows locale rather than forcing RTL in English.
- Source commits: `49370af24e3e53406190fbb0515963d93921da18` and `d391f8ea02c2b1d2cd594f5d45d05ac5da0fed43`.
- Build, tests and device screenshots are still pending; no UI acceptance is claimed.


## 2026-12-18 — Explicit experimental status: header batch

The latest shelf-header and group-header source refinements are **EXPERIMENTAL** and are not user-approved design decisions. Treat the following as one reversible trial batch: header control order/placement, relative padding, 40dp minimum control targets, accessibility labels, locale-aware header direction/alignment, and one-line group-title ellipsis. Retain the prior behavior as the rollback reference. If review on phone/tablet shows clipping, awkward spacing, poor hierarchy, or interaction regressions, revert this batch only; do not rewrite unrelated card, group, clipboard, or sync work. No approval is implied by committing or documenting the experiment.


## 2026-12-18 — CI compile failure and correction

Run `50220329963` failed at `:androidApp:compileDebugKotlin`: `ShelfController.kt` had an unresolved app `R` reference and unsupported `minWidth` / `minHeight` properties on the WhatsApp action view. Resource XML validation passed; Release build and JVM tests were skipped; instrumentation was cancelled. Corrected in source commit `0d5e8289a371572cfb47932e2fcc723bad54a77c` by importing `com.bfbai.superhub.R` and using `setMinimumWidth` / `setMinimumHeight`. Exact-commit CI remains pending; no APK or test pass is claimed. Header changes remain experimental and reversible.


## 2026-12-18 — Shelf rollback and preset contrast repair

- Reverted the experimental inline Call / WhatsApp / Open link / Email actions from content cards. Cards again render the original content block; existing tap, paste, selection, long-press drag, swipe, pin, delete, and overflow behavior remains unchanged.
- Restored the prior collapsed-group preview treatment and original group-header behavior: phone preview uses the existing WhatsApp mark; row direction follows the original layout; group title returns to two lines and RTL ordering. Reverted the experimental top-header direction/order/touch-target batch to its previous arrangement. No group storage or grouping logic was changed.
- Fixed preset-derived settings palette foregrounds by resolving text, secondary text, accent, on-accent, and danger colors against the rendered background/card surfaces using WCAG contrast calculations. This is palette-level only; it does not redesign cards or groups.
- Added `PresetPaletteContrastTest` to exercise all seven dark presets plus day mode on an Android emulator (text/secondary text ≥ 4.5:1, accent ≥ 3:1, on-accent ≥ 4.5:1).
- Bumped test build to versionCode/build 333; package ID and persistent signing configuration unchanged.
- Exact-head workflow is queued/running after these changes. Do not hand out an APK until Debug + Release + JVM + Android instrumentation results are all checked for the final head SHA.


## 2026-12-18 — Header continuation checkpoint

- Re-read `docs/SHELF_REDESIGN_SPEC.md` and the active `ShelfController.kt` before changing code.
- Confirmed the rejected matte-black arch/canopy with gold edge is not in the source and is not approved.
- On the active PR #5 branch, corrected the header's child insertion order so the approved controls are grouped in this sequence: Groups → My Notes → Settings → Close, with overflow after them as a separate control.
- Source commit: `d593f1c76209f372e5fc9cb0cad006a34b03c8d9`.
- Prior exact-head PR workflow at `32da0c91ac0741fc7935a6fb5fb1bfae9f2760b4` passed Android Debug + persistent-signed Release, JVM Unit Tests, XML validation, and API 34 Android instrumentation. This prior pass does not validate the new source commit.
- Exact-head CI for `d593f1c76209f372e5fc9cb0cad006a34b03c8d9` is pending/not yet visible. Do not claim it passed.
- Header order correction only; no new silhouette, palette, ornament, or header redesign. Phone/tablet visual review remains open. PR #5 stays Draft; no merge, APK handoff, release, app ID, or signing-key changes.
