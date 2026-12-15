## 2026-12-16 — Accessibility service state detection

- [x] Confirm Android Accessibility is enabled on the user's device; the in-app `Service Off` indicator was therefore not sufficient evidence of a disabled service.
- [x] Replace singleton-only status inference with Android `AccessibilityManager` enabled-service detection for HubSync's exact component.
- [x] Separate `Connected`, `Enabled — waiting to connect`, and `Service is off` states.
- [x] Make lifecycle cleanup identity-safe in `onUnbind` and `onDestroy`.
- [ ] Run exact-head CI: Debug, signed Release, unit tests, and artifact verification.
- [ ] Verify on the user's device that status changes correctly across app/process restart and service reconnect.

**Closure rule:** source change is complete only after CI passes; device-state behavior remains pending until the user confirms it. No uninstall, data clear, or package/signing change.

## CI launcher-icon assertion repair — 2026-12-15

- [x] Confirm Debug APK build succeeds.
- [x] Confirm instrumentation-test APK compilation succeeds (execution still pending).
- [x] Confirm signed Release APK build and pinned certificate continuity succeed.
- [x] Correct the `aapt dump badging` icon assertion to inspect the `application:` record (`e2a7c7d6dec5e3a5e7c0957cf2636eaaa2337126`).
- [ ] Rerun CI on the exact updated branch head; confirm unit tests and artifact upload.
- [ ] Install and verify the resulting APK on the target device.

## CI dependency transport recovery — 2026-12-15

- [x] Diagnose run 684: Maven Central HTTP 429 throttling during dependency resolution.
- [x] Add Google-hosted Maven Central mirror before Maven Central (`beda1a0a3786ab06d194e249776c3a92865cc07b`).
- [ ] Run CI on the latest exact branch head and confirm dependency resolution succeeds.
- [ ] Continue to instrumentation-test compilation/execution and APK verification only after the build passes.

## CI dependency repair — 2026-12-15

- [x] Add Compose BOM to the Android instrumentation-test dependency configuration (`d8fc7b324da848db4ee09193f2a89d42f727c72b`).
- [ ] Run CI on this exact branch head; resolve any subsequent failures.
- [ ] Execute instrumentation tests on an emulator/device; compilation alone is not execution.
- [ ] Build and verify a fresh Debug APK from the validated head.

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

# HubSync — Product Completion Roadmap

**Source of truth:** this roadmap tracks functional completion, safety, reliability, privacy, and release readiness. A code commit is not a completed milestone. Each phase closes only when its acceptance gate is evidenced.

## Product completion definition

HubSync is complete for its declared Android scope when:
- Clipboard capture, attribution, queue ordering, shelf actions, History, groups, and recovery behave predictably under normal use, rapid changes, interruptions, and denied permissions.
- Local user data is protected at rest, privacy controls are understandable and consistently enforced, and migrations preserve existing user data.
- LAN/Relay synchronization is authenticated, encrypted, replay-resistant, retry-safe, and reports broker acceptance separately from recipient delivery.
- Pairing and device trust require explicit user verification and revocation controls; unfinished protocol versions remain disabled.
- Accessibility, localization, performance, and phone/tablet layouts are verified on real devices.
- A reproducible build, automated tests, signed update path, and recovery/rollback plan pass before release.

## Non-negotiable safety rules

- Preserve `applicationId`, existing preference keys, History/image paths, and the persistent signing identity unless a separately reviewed migration is approved.
- Never uninstall the installed app, clear app data, overwrite user data, or run destructive migrations as a troubleshooting shortcut.
- Never put keystores, passwords, pairing secrets, clipboard contents, or private user data in GitHub, logs, analytics, or test fixtures.
- Do not enable HUBSYNC2 or claim it is production-ready until UI approval, persistent replay handling, transport negotiation, and two-device verification are complete.
- Keep Debug artifacts labeled as test-only. Release artifacts require the same persistent signing certificate used by the installed release.
- Do not merge or distribute until build, test, privacy, and device gates pass.

## Roadmap and exit gates

### P0 — Restore trustworthy validation (IN PROGRESS)
**Goal:** make every subsequent change verifiable.

- [x] Restore hosted-runner execution: run `49158447740` successfully reached Gradle, compiled Kotlin, and built both Debug and signed Release APKs.
- [x] Confirm Gradle wrapper, Android SDK setup, Debug APK build, and unit-test task execute on GitHub Actions.
- [x] Confirm unit tests are discovered: 58 tests executed (not `NO-SOURCE`).
- [x] Correct the identity-proof purpose validator to accept `_` in `DEVICE_IDENTITY_PROOF`.
- [x] Re-run CI on corrected source commit `731cc6dc30cbf437506d847a729b37d07822bc3e`: Debug build, signed Release build, and all 58 JVM unit tests passed.
- [x] Upload and retrieve both Debug and persistent-signed Release APK artifacts from run `49160205328`.
- [ ] Complete two-physical-device LAN/Relay pairing, send/receive, reconnect, and offline recovery tests.
- [x] Preserve the original failing log and correction; the three test failures are resolved by the accepted-purpose-character fix.

**Exit gate:** runner-backed Debug/Release builds, discovered/passing unit tests, and uploaded Debug artifact are proven on the corrected source commit. The documentation-only latest head has its own queued CI run; physical two-device behavior remains P3.

### P1 — Stabilize core clipboard and History behavior
**Goal:** reliable capture and no silent data loss.

- [ ] Test direct clipboard reads, accessibility fallback, foreground attribution, queue ordering, rapid-copy bursts, image capture, and timeout/retry behavior.
- [ ] Verify text and image capture across app switches, permission denial, background/foreground transitions, process death, and storage pressure.
- [ ] Verify groups, reorder, pin, search, copy/share, delete, undo, and retention/cleanup behavior.
- [ ] Close known recovery gaps, including orphaned image handling after process death, without deleting data when History recovery is uncertain.
- [ ] Add deterministic tests for queue ordering, persistence failure, duplicate capture, and recovery.
- [~] Fix repeated polling of rejected snapshots and add timestamp-reuse regression tests; source/test changes are authored, execution and burst/device validation remain pending.

**Exit gate:** automated tests pass and physical-device scenarios show no lost/reordered captures or unrecoverable History data.

### P2 — Protect local data and enforce privacy
**Goal:** privacy by default, with transparent controls.

- [x] Inventory current local data stores and define non-destructive encryption/migration constraints in `docs/PRIVACY_DATA_INVENTORY.md` (source audit only; no encryption implementation yet).

- [ ] Design encrypted-at-rest storage for History metadata and image files using Android Keystore-backed key management and authenticated encryption.
- [ ] Build a crash-safe, resumable migration from existing plaintext data; preserve originals until verification succeeds and provide rollback/recovery.
- [ ] Define behavior for key invalidation, backup/restore, app reinstall, device migration, and low-storage interruptions.
- [ ] Add optional biometric/PIN app lock with secure fallback and no secret storage in preferences/plaintext.
- [ ] Audit Private Mode, allow-only mode, excluded apps, unknown-source behavior, Share/drag-drop entry points, and accessibility capture against one privacy policy.
- [ ] Verify sensitive clipboard data is not written to logs, crash reports, analytics, or notifications.
- [ ] Update the technical privacy disclosure to match the shipped behavior; do not present it as a legal notice.

**Exit gate:** migration tests pass from real legacy fixtures; encryption/decryption and key-loss cases are tested; privacy controls pass end-to-end checks.

### P3 — Close synchronization reliability and trust
**Goal:** safe, truthful delivery across LAN and Relay.

- [ ] Unblock and run existing outbox, cursor, bounded parsing, replay, trust-roster, and pairing tests.
- [ ] Test LAN-only, Relay-only, simultaneous LAN+Relay, duplicate events, reconnects, broker outages, peer disappearance, process death, and corrupted journals.
- [ ] Verify message identity and encrypted envelope remain stable across retries; never mark delivered on HTTP broker acceptance alone.
- [ ] Complete recipient-specific authenticated delivery receipts and correct multi-recipient state semantics before claiming per-device delivery.
- [ ] Complete human-visible fingerprint comparison, explicit approval, trust roster management, and revocation.
- [ ] Wire HUBSYNC2 only after its full pairing and transport design passes review; keep HUBSYNC1 compatibility explicit.
- [ ] Test two physical Android devices on local network and Relay, including clock skew and offline periods.

**Exit gate:** no message loss/false-delivery across fault scenarios; pairing requires independent user verification; revocation and replay tests pass; two-device evidence recorded.

### P4 — Finish everyday product workflows
**Goal:** turn the existing baseline into a coherent, complete app.

- [ ] Finish six shelf templates and live customization with preview/apply/cancel and accessible contrast.
- [ ] Finish Settings information architecture, search, clear descriptions, and consistent controls.
- [ ] Finish smart search, favorites, activity history, recoverable deletion, and backup/restore.
- [ ] Finish Sync Center with clear device state, transport state, last sync, retry status, and privacy explanation.
- [ ] Finish onboarding, permission education, keyboard shortcuts, and actionable empty/error states.
- [ ] Verify localization, screen readers, touch targets, phone/tablet layouts, and performance.

**Exit gate:** every user-facing workflow has an implemented state, an error/recovery path, and regression coverage; usability review passes on phone and tablet.

### P5 — Release readiness
**Goal:** safe installation and maintainable updates.

- [ ] Verify package identity and version/build display.
- [ ] Verify persistent release signing certificate and secure external keystore backup.
- [ ] Run clean-install and update-install tests without clearing user data.
- [ ] Run backup/restore and rollback rehearsal.
- [ ] Review permissions, exported components, network security, dependency updates, and release privacy disclosure.
- [ ] Produce signed Release APK only after all previous gates pass; verify certificate fingerprint and artifact provenance.
- [ ] Record test matrix, known limitations, release notes, and rollback instructions.

**Exit gate:** all P0–P5 gates pass, release artifact signature is verified, and the release checklist is approved.

## Current verified position — 2026-12-13

- Current working branch: `fix/privacy-disclosure-sync-v1`; PR #1 remains Draft and unmerged.
- Corrected source commit: `731cc6dc30cbf437506d847a729b37d07822bc3e`. Documentation checkpoint is later on the same branch; its CI run is queued/in progress separately.
- Successful CI run `49160205328` on the corrected source commit: Debug build succeeded, persistent-signed Release build succeeded, and all 58 JVM unit tests passed.
- The three identity-proof test failures from the previous run were fixed by allowing underscore in canonical purpose token `DEVICE_IDENTITY_PROOF`.
- Debug artifact: `HubSync-v1.0.4-build331-debug`, artifact ID `16696185225`; retrieved APK SHA-256: `96ebdd6da38850aa4202e749c8fbcf761b4dccf23bdeea7162a8ded3f1823cbc`.
- Persistent-signed Release artifact: `HubSync-v1.0.4-build331-release`, artifact ID `16695716715`; retrieved APK SHA-256: `7f219dcd6c6de67794cd6e507bd5ab77336bda26cfc9616edc7ff88e4e5f5ffe`.
- App identity/version: `com.bfbai.superhub`, version `1.0.4`, build `331`.
- No physical-device, LAN/Relay, or two-device delivery verification is established yet. The APK is ready for that test, not proof that it has passed.
- Local History JSON and image files remain plaintext at rest; P2 encryption/migration has not started. Preserve existing user data and do not replace files until encrypted migration is verified.
- HUBSYNC2 remains disconnected from UI and transport; do not treat it as enabled.
- The previous runner-allocation blocker is no longer active. Build and JVM test gates pass on the corrected source commit; two-device validation remains open.


## Execution discipline

1. Work from the latest branch head and inspect the roadmap before each batch.
2. Choose one bounded phase objective; run independent review/test preparation in parallel only when changes do not conflict.
3. Do not open a new adjacent fix loop without a reproduced defect or a failing acceptance test.
4. Update this roadmap and implementation status only with evidence-backed changes.
5. Close a phase only at its exit gate, then move to the next phase.


## New user-feedback execution track — 2026-12-14

Detailed requirements and acceptance criteria are recorded in `docs/USER_FEEDBACK_2026-12-14.md`. Execute as isolated batches in this order:

- **A — Clipboard + legacy sync:** repair rapid consecutive code-block capture; trace and fix legacy-history backfill while preventing duplicates, deleted/private-content leakage, and timestamp/ID loss.
- **B — Device attribution:** expose stable connected-device names; add the built-in Shared/مشاركة group and stable per-device color markers.
- **C — Menu + notes:** implement the exact seven-item default menu order, persistent drag/drop reordering and reset; add optional search inside the open shelf workspace (not the menu), with an independent show/hide setting; add per-action menu visibility controls and a master menu visibility setting in Settings; hidden actions retain their order; move diagnostics into the appropriate in-app section; add persistent local Note above group names.
- **D — Pairing/import polish:** follow the active app theme on Pair device; put QR instructions below the code; aggregate repetitive ignored-content import warnings without weakening filtering.
- **E — Shelf affordances:** implement three explicit states (edge-docked closed, free-position/centered closed, open); make both closed presentations compact and refined, with a near-square centered tile; preserve position across transitions; refine the near-square Drag here target with a matching linear icon, clear drop states, and accessible hit area.

**Additional acceptance gates:** search visibility, each menu action's visibility, master menu visibility, custom order, and reset must persist across process restart. The menu must remain recoverable through Settings when hidden. Validate all three shelf states and drag/drop on phone and tablet.

**Current status:** requirements captured only. No code change, test pass, build, or device verification for these new requests is claimed yet. Begin with source tracing on the latest branch head; keep existing privacy, data ownership, undo, FIFO, and sync invariants intact.


### Menu customization safety rule — 2026-12-14
- Treat menu actions as essential/core or optional. Essential actions remain available and cannot be hidden when doing so would break a required workflow or recovery path.
- Settings must remain reachable through a clear alternate entry point even when the overflow menu is globally hidden.
- Optional actions support independent visibility and persistent reordering; hidden actions retain relative order.
- Reset to defaults restores canonical visibility and order without touching shelf content, notes, groups, or user data.
- This is an acceptance requirement for Batch C, not an implemented feature. Verify the hidden-menu recovery path and essential actions before closing the batch.


### Batch A audit checkpoint — 2026-12-14 (source review only)

- [x] Reconfirm the initial-history baseline in `SyncManager.watch()` as the direct cause of old entries not being sent.
- [x] Inspect persisted History model/storage and current deletion/privacy handling before designing backfill.
- [ ] Design a conservative, explicit one-time legacy backfill. Do not automatically send legacy items lacking durable capture-time privacy/deletion provenance; provide user review/selection or leave them local.
- [ ] Add durable deletion tombstones and capture-time privacy eligibility for newly captured items before promising that future backfill excludes deleted/private content.
- [ ] Add deterministic tests for overlapping clipboard-listener and Accessibility requests, including five distinct rapid copies, identical callback duplicates, timestamp reuse, and queue saturation.
- [ ] Reproduce the reported rapid code-block-copy failure on a physical device before patching capture behavior.

**Finding:** `HistoryManager` persists `ShelfItem` snapshots without deletion tombstones or capture-time privacy provenance. `HistoryRepository` keeps only a bounded in-memory dismissed list. A blind backfill is therefore unsafe. The clipboard edge listener and delayed Accessibility path can overlap; current source review alone does not establish the precise loss/duplicate trigger.

**Status:** diagnosis checkpoint only. No implementation, tests, build, CI, or device validation completed. Continue Batch A with a testable queue seam and a reviewed backfill consent/eligibility design; do not jump to Batch B yet.

### Batch A — latest device-log checkpoint — 2026-12-14

- [x] Confirm one successful real-device Chrome copy → save → sync enqueue → LAN acknowledgement path from the Samsung log.
- [x] Confirm the same copied payload is not duplicated when the shelf is reopened.
- [x] Identify the repeated ignored-poll condition in source: a `skipped` snapshot has null text/URI, so the current poll duplicate predicate does not suppress it after a prior non-null capture even though `lastClipTs` was updated.
- [ ] Distinguish sensitive-flag, unsupported-MIME, and unusable-text rejection causes through safe reason codes; never log clipboard content.
- [ ] Add timestamp-reuse-safe suppression for repeated identical rejected snapshots.
- [ ] Add deterministic tests for five distinct rapid copies, repeated rejected snapshots, timestamp reuse, and overlapping listener/Accessibility requests.
- [ ] Reproduce the rapid code-block loss scenario before changing FIFO queue behavior.

**Evidence boundary:** the supplied log proves one successful outgoing LAN delivery acknowledgement and inbound receive activity, but not five-copy FIFO reliability or complete bidirectional two-device delivery. The repeated Samsung rejection is now explained at the polling-guard level; the exact classification reason remains unknown. No code/test/build/device change was made in this checkpoint.

### Batch C — additional menu defect — 2026-12-14
- [ ] Diagnose and fix the overflow menu/list remaining open after invocation.
- [ ] Verify supported dismissal paths: outside tap, Back, and selecting an action where applicable; ensure dismissal does not trigger an underlying shelf action.
- [ ] Repeat open/close cycles on phone and tablet and verify menu responsiveness.

**Status:** user-reported; not yet source-diagnosed or implemented. Keep this in Batch C with menu ordering, visibility, and recovery work.

### Batch A — rejected and privacy-blocked poll suppression — 2026-12-14

- [x] Distinguish sensitive-flag, unsupported-MIME, and unusable-text rejection causes through fixed safe reason codes; clipboard content is never included in diagnostics.
- [x] Suppress repeated identical rejected snapshots while allowing distinct payloads that reuse the same platform timestamp.
- [x] Suppress repeated identical source-policy-blocked snapshots in memory only; preserve privacy decisions and allow a distinct payload with a reused timestamp.
- [x] Add JVM policy tests for rejected-snapshot repeats, timestamp reuse, and privacy-blocked snapshot identity.
- [ ] Add deterministic tests for five distinct rapid copies, overlapping listener/Accessibility callbacks, active-versus-queued requests, and queue saturation.
- [ ] Reproduce the reported rapid code-block-copy loss scenario on a physical device before changing FIFO queue behavior.

Validation boundary: CI run 49183494220 passed Debug APK, persistent-signed Release APK, and the then-current JVM test suite on commit e015b4efabeab109d20d1f8a3faccc0d02399a17. The subsequent privacy-blocked-poll source/test patch is commit c011f2602bbda5f107f05d15bc0292136ab18aa4; its CI result is pending. Do not close Batch A or start Batch B until burst/overlap tests and physical reproduction are complete.

### Batch A — active/queued capture overlap policy — 2026-12-14

- [x] Add a source-level active-payload identity check so an identical listener/Accessibility callback cannot enqueue a second request while the first is still active.
- [x] Preserve distinct payloads when Android reuses a clipboard timestamp; retain FIFO ordering and the 256-request pending bound.
- [~] Add deterministic policy tests for five distinct payloads, duplicate callback overlap, active-versus-queued identity, and queue-capacity boundaries. Source/test code is committed; CI must pass, and this is not a substitute for physical-device burst verification.
- [ ] Verify five rapid real code-block copies are all saved once and in order on device; test queue saturation and app interruption.
- [ ] Close legacy-history backfill safety design and durable tombstone/capture-time provenance before enabling any historical replay.

Current source commit: c744ee29452c8a0e2f0c9f689feae3058a4284cc. Batch A remains open; do not proceed to Batch B until automated and physical-device acceptance gates are satisfied.

### Physical-device validation scheduling — 2026-12-14

- User instruction: defer all hands-on phone/tablet acceptance tests until a later session; keep them recorded as pending and do not block continued source-level work solely on device access.
- Deferred device checklist: (1) five distinct rapid code-block copies saved exactly once and in FIFO order; (2) duplicate listener/Accessibility callback overlap; (3) queue saturation and recovery; (4) source-app privacy exclusion is not bypassed; (5) pairing/sync delivery across two physical devices.
- Continue automated JVM/CI validation and safe legacy-history design now. Before declaring Batch A fully production-verified, revisit this checklist and record device model, app build, steps, and observed results. No physical-device result is implied by this scheduling note.

### Batch A — legacy history safety foundation — 2026-12-14

- [x] Add capture-time provenance to newly captured local text and image records; mark remote rows local-only.
- [x] Restrict automatic outbound sync to records with explicit capture-time approval; keep legacy/unprovenanced records local.
- [x] Introduce a versioned history envelope with backward-compatible reading of the prior JSON-array format.
- [x] Persist opaque deletion tombstones and restore them at startup; Undo removes the corresponding tombstone.
- [x] Expose legacy rows as review candidates without enabling automatic replay.
- [x] Add JVM tests for legacy migration, versioned snapshot round-trip, tombstone digest behavior, and sync eligibility.
- [ ] Add repository-level tests for delete/undo/restart tombstone persistence and shared image-path safety.
- [ ] Implement explicit user review/selection and a dedicated one-time send path for approved legacy rows; do not use the ordinary capture watcher.
- [ ] Run the previously deferred physical-device acceptance checklist when devices are available.

Safety design: `docs/LEGACY_SYNC_BACKFILL_SAFETY.md`.
Latest code commit: `cd677bea27a49b17a48b70ac904cd69ff2cd69c5`. Documentation updates are being committed now; CI for the resulting head must pass before this source batch is accepted.


## 2026-12-14 — History retention safety follow-up
- Added a pure retention policy shared by startup hydration and JVM tests.
- Startup now excludes tombstoned history rows and deletes an image file only when no retained row still references its path.
- Automatic age-based cleanup now applies the same shared-image protection and records expiry tombstones before the debounced snapshot save, preventing expired text rows from reappearing after an early crash.
- Added JVM coverage for tombstoned-row exclusion, shared-image ownership, and deletion after the last reference is removed.
- CI for the newest code revision is pending; do not mark this batch verified until the run on the current branch head succeeds.


### Batch A — repository tombstone lifecycle coverage — 2026-12-14
- [x] Encapsulate deletion tombstone mutations in a thread-safe ledger used by startup restore, deletion, Undo, and snapshot persistence.
- [x] Add snapshot-reload tests proving a deleted row remains excluded after restart and Undo restores the row while removing its tombstone.
- [x] Retain shared image files while any retained history row still references the same path; add policy tests for shared and last-reference deletion.
- [ ] Confirm the new ledger integration and tests on the latest CI run.
- [ ] Add/finish a user-facing legacy review and selection flow with a dedicated one-time send operation; keep ordinary auto-sync restricted to capture-provenanced local rows.
- [ ] Complete deterministic clipboard burst/overlap/queue saturation tests and physical-device acceptance checklist (deferred by user).

**Batch A gate:** still OPEN. Batch B must not start until the remaining legacy review/send path, automated clipboard queue tests, and deferred physical acceptance are complete. The completed tombstone and retention work is a closed subtask, not closure of Batch A.


### Batch A — CI checkpoint after FIFO test correction — 2026-12-14

- [x] Replace the queue tests' incorrect completion model: the first request is already active; each `complete()` returns only the next promoted request.
- [x] Verify five distinct requests drain in FIFO order under the production bounded queue.
- [x] Verify saturation rejects the next request without changing the order of accepted requests.
- [x] CI run `49239291657` (run 428), commit `915307b20666954f5fa19aed4cf6e6c24b4233e6`: Debug APK, persistent-signed Release APK, and all unit tests passed; artifact rename and both uploads succeeded.
- [x] Confirm artifacts: Debug `HubSync-v1.0.4-build331-debug` (ID `16729045601`); Release `HubSync-v1.0.4-build331-release` (ID `16729310112`). Both are available and not expired.
- [ ] Reproduce five rapid real code-block copies on a physical device and verify exactly-once FIFO persistence. Device validation remains deferred until user requests it.
- [ ] Review capture-token/completion ownership in service and close any remaining rejected-poll edge cases.
- [ ] Design and implement explicit, consent-based legacy-history review/backfill with durable idempotency; no automatic legacy send.

**Status:** source tests and hosted CI pass. Batch A remains OPEN: physical-device acceptance and safe explicit legacy backfill are not complete. Do not start Batch B.


## 2026-12-14 — Batch A closure decision and Batch B opened

**Batch A (source/CI scope) is CLOSED.** The latest source batch at `4f183a510c196dba40516612b8b366c5e5cabbaa` passed GitHub Actions run `49243097535` (run 436): Debug APK, persistent-signed Release APK, all Unit Tests, APK naming, and both artifact uploads succeeded. Artifacts:
- Debug `HubSync-v1.0.4-build331-debug`, ID `16730965548`, SHA-256 `b0f533a5838a874b6571475b57772c00eb6f383e7e3330b5f57cfcf52979f302`.
- Release `HubSync-v1.0.4-build331-release`, ID `16730074282`, SHA-256 `fa3531b72637a78496e821aa87d494df53c1c30002ee2f56a4c317fd979d6c49`.

Closed in this batch: rejected/privacy-blocked poll suppression; timestamp-reuse-safe identity; active/pending FIFO deduplication and bounded queue policy; history provenance; versioned history envelope; durable tombstones/Undo; retention/shared-image safety; durable backfill ledger and ACK integration; deterministic JVM queue/history/ledger policy coverage.

**Explicitly not claimed:** physical five-copy acceptance and two-device LAN/Relay acceptance (deferred by user); user-facing legacy review/selection and dedicated one-time backfill send flow (not implemented). Legacy rows remain local and are not automatically replayed. These are carried forward as separately scoped follow-up gates; they do not justify repeating the already-passing source/CI batch.

### Batch B — Device attribution (OPEN)

Objective: expose connected device identity in the UI and make received content clearly attributable.

Implementation tasks:
- Show stable, human-readable names for paired/connected devices, using existing trusted device identity metadata; do not invent names or change pairing identity.
- Add the built-in `Shared` / `مشاركة` grouping/classification for received items.
- Display a stable, distinguishable color marker per paired device; persist mapping by stable device identity, not list position or transient connection order.
- Preserve existing History IDs, timestamps, groups, attachments, privacy rules, and sync protocol compatibility.
- Provide safe fallback labels/colors for unknown or revoked peers without implying trust.

Acceptance gate:
- Unit tests for stable device-name fallback, per-device color determinism, incoming-item attribution, and Shared classification.
- CI Debug/Release + Unit Tests pass on the exact final commit.
- Physical phone/tablet verification remains deferred until requested; do not claim it.
- No Batch C work until B source/CI gate is closed.

**Progress (2026-12-14):** CI run `49244379242` passed Debug, signed Release, Unit Tests, APK naming, and both uploads on `83f087a572ce1f0354c469fe890cb6fb41d405fd`. Incoming text/image history records now retain sender ID/name; cards show Shared and a deterministic per-device hue; History has a Shared filter. Settings now lists recently seen sharing devices, latest name, item count, and opaque ID suffix. This is a recent-seen list, deliberately not labeled as live-connected.

**CI finding (run 442):** Debug compilation caught the visibility mismatch on the internal peer model and the Android `NsdServiceInfo.setAttribute(String, String)` signature mismatch. Both are corrected in the next commit. Run 440 separately hit Maven Central HTTP 429 while resolving test dependencies; it did not reach tests.

**Remaining before Batch B closure:** verify peer roster lifecycle and Shared classification tests; confirm DNS-SD TXT compatibility on the final CI build. The current list means devices advertised/discoverable on the same LAN, not an active transfer or global internet-connected roster. Relay-only peers remain represented by recent shared history. Do not infer online status from old history rows. Physical phone/tablet verification remains deferred.

**Current action:** publish a friendly device name in the existing LAN DNS-SD TXT record and expose resolved LAN peers as discoverable-on-network, while keeping recent Relay/history peers separate.

## 2026-12-14 — Batch B testable lifecycle checkpoint

- Extracted the DNS-SD peer roster into a deterministic, thread-safe `LanPeerRoster` used by `SyncManager`; discovery upserts by service name, service loss removes the corresponding peer, and both transport shutdown paths clear the roster.
- Centralized DNS-SD identity resolution: prefer a validated explicit `di` TXT ID, then fall back to the legacy service-name suffix. Friendly `dn` remains display-only.
- Centralized Shared classification and applied the same policy to the History badge and Shared filter, requiring a nonblank persisted remote device ID.
- Added JVM tests for peer add/remove/clear lifecycle, TXT-ID preference and legacy fallback, malformed-ID rejection, and Shared classification.
- Source commits: `cc588e8640d772d467d8c22c1a02a7c48b001d68`, `25128d832d15ba8de8e3e8b2e1a155daaf91cb0e`, `da61eddb60a5b2bc3956024b0f9a593ea929914b`, `10edbf07419836946970b81c6fd7827f83f94ee5`.
- **Validation pending:** the current head has not yet produced a CI run/status through the connected GitHub workflow interface. Do not count these tests as passed until the exact head passes Debug, signed Release, and Unit Tests.
- Batch B remains OPEN. LAN roster is discovery-only, not an active-transfer or global paired-device roster; physical phone/tablet testing remains deferred.


## 2026-12-14 — Batch B CLOSED; Batch C authorized

**Batch B — Device attribution: CLOSED (source + hosted CI gate).** Exact branch HEAD: `94cd33c34b32774ff6dda389b44240f71ebe0aaf`.

- GitHub Actions run `49248363405` (run 449), event `pull_request`, completed successfully on this exact SHA.
- Verified successful steps: Debug APK build; persistent-signed Release APK build; Unit Tests; artifact naming; Debug and Release artifact uploads.
- Debug artifact: `HubSync-v1.0.4-build331-debug`, ID `16733200857`, SHA-256 `a773f94006cf256f4895e5f690a6a602891f091b56f6688ecb6008635a25b14c`.
- Release artifact: `HubSync-v1.0.4-build331-release`, ID `16733101227`, SHA-256 `f9ea54f9cf8926f1b93a785442ea2bd2098312d6fd009ccfea8f51d4a5b26f80`.
- Closed implementation: incoming sender attribution; Shared badge/filter; deterministic per-device hue; separate recent-sharing and LAN-discoverable device lists; validated DNS-SD TXT device ID with legacy service-name fallback; thread-safe LAN peer roster lifecycle; centralized Shared classification; JVM lifecycle/compatibility/classification tests.
- **Not claimed:** physical phone/tablet validation, active transfer state, or a global trusted/paired roster. LAN list means discoverable on the same network only; recent history is not live connectivity.

**Batch C — History interaction polish (NEXT / OPEN):**
1. Fix overflow-menu/list dismissal behavior with an explicit state/interaction regression test.
2. Audit and complete History search behavior without changing existing six filters or item actions.
3. Review notes-related History interactions and preserve existing data semantics.

**Batch C exit gate:** focused regression tests + exact-head Debug, signed Release, and Unit Tests. No unrelated feature expansion; preserve IDs, timestamps, attachments, privacy gates, and sync protocol.


## New user request — Standalone Notes / ملاحظاتي (2026-12-14)

**Separate feature; queued after the existing approved work.** The user explicitly requested a notes experience independent of group notes. Existing group-note behavior must remain unchanged.

- [ ] Build a dedicated Notes screen and editor, reachable from a stable main-app entry point.
- [ ] Create, view, edit, save, search, and review personal notes.
- [ ] Persist notes locally and durably with stable IDs and created/modified timestamps.
- [ ] Add safe delete with Undo/recovery.
- [ ] Keep notes isolated from ShelfItem/HistoryRepository, clipboard capture, group notes, Shared classification, LAN/Relay sync, and existing backup/export paths.
- [ ] Add tests for storage round-trip, CRUD, ordering, search, delete/Undo, and restart recovery.
- [ ] Validate Arabic RTL, English LTR, theme, and accessibility.
- [ ] Exact-head CI: Debug, signed Release, Unit Tests. Physical-device validation is a separate gate.

Detailed acceptance criteria: `docs/STANDALONE_NOTES_SPEC.md`.

**Status update — implementation checkpoint (2026-12-14):**
- [x] Added an isolated `PersonalNote` model and `PersonalNotesRepository` using a dedicated AtomicFile JSON store under app-private files; no ShelfItem/HistoryRepository reuse.
- [x] Added a dedicated NotesActivity list/editor, title/body search, timestamps, delete confirmation with immediate Undo, single-note sharing, and share-all through Android Sharesheet.
- [x] Added a main Settings entry point and registered the non-exported NotesActivity.
- [x] Added JVM policy/serialization tests for case-insensitive search, stable ordering, JSON round-trip, and timestamp semantics.
- [ ] Add focused repository CRUD/failure/restart tests and verify Undo edge cases.
- [ ] Review source/API compatibility and exact-head CI: Debug, signed Release, Unit Tests, artifacts.
- [ ] Physical-device verification remains separate and unclaimed.

**Sharing boundary:** Android Sharesheet export is implemented as an explicit text/plain user action. Direct HubSync-to-HubSync note transfer is deferred because the current transport receive path is clipboard-history oriented; note payloads must not be sent through that path or appear in History. This is a separate protocol task requiring a typed message, authenticated receive/storage routing, deduplication, and delivery tests.

This is a new standalone feature track, not a replacement for existing group notes and not a reason to reopen completed work. This is a new standalone feature track, not a replacement for the existing group-note task and not a reason to reopen completed work.


### Standalone Notes — explicit device-sharing increment (2026-12-14)

- [x] Added a per-note HubSync device-share action and a dedicated bounded/versioned `note` payload.
- [x] Receiver saves a new local note through `PersonalNotesRepository`; no History, clipboard, or group-note insertion.
- [x] Reuses encrypted transport, durable outbox, LAN ACK, Relay receipt, and consumed-message deduplication.
- [x] Added payload round-trip, size, version, and timestamp validation tests.
- [ ] Exact-head CI for this increment: Debug, signed Release, Unit Tests, artifacts.
- [ ] Deeper repository CRUD/failure/restart tests and physical two-device LAN/Relay validation.

Sharing is explicit per note; automatic note sync remains disabled.


## Corrective work opened from Build 331 user verification — 2026-12-14

**Current branch HEAD at intake:** `997174dd3dea6593985718cb9fd77eb61646d4d8` (Build 331 CI succeeded, but user acceptance failed for four visible behaviors).

### P0 — Rapid clipboard burst data-loss repair (OPEN)
- Reproduce and trace each copy trigger through Accessibility events, clipboard listener, snapshot creation, queue, persistence, and sync.
- Fix the event-to-snapshot race; FIFO ordering after enqueue is insufficient if intermediate clipboard values were already overwritten before snapshotting.
- Remove silent loss at queue saturation; expose bounded backpressure/recovery diagnostics without logging clipboard contents.
- Add deterministic burst tests and physical-device test instructions/evidence.

### P1 — Shelf notes and menu completion (OPEN)
- Surface standalone **ملاحظاتي** directly from the shelf and near the top of the overflow menu; show the quick-note panel above groups as specified.
- Keep standalone notes separate from existing group notes and History.
- Implement canonical menu order, drag/drop reorder, visibility settings, and reset.

### P1 — Actual launcher artwork update (OPEN)
- Audit all launcher aliases and adaptive-icon resources.
- Apply the approved HubSync/BFB.AI artwork to the actual launcher resources, not only the icon selector metadata.
- Verify installed launcher appearance while preserving app ID and signing identity.

**Release gate:** all four user-reported failures must pass their individual acceptance tests. Build success alone does not close them.

## Corrective implementation increment — 2026-12-14 (IN PROGRESS)

Implemented in source on the corrective branch:
- Added a one-tap pencil shortcut in the shelf header that opens standalone **ملاحظاتي**, while retaining its first-position overflow-menu entry. Group notes remain separate.
- Reordered the overflow menu: My Notes, History & Search, Pair Device, Groups & Multi-select, then grouped Content Management, Privacy & Security, Status, Settings, and Close actions.
- Clipboard event-edge capture no longer performs a second delayed clipboard read after Accessibility copy/selection events. Those events now attribute the source; the clipboard-change listener is the authoritative immediate immutable snapshot path.
- Clipboard queue payload identity now includes the system clipboard timestamp, so identical text copied again at a distinct timestamp is not collapsed as a duplicate. Service queue headroom is set to `Int.MAX_VALUE` to avoid the previous finite pending-request cap under ordinary rapid bursts.
- The default launcher adaptive icon now references the existing HubSync network-mark vector (`ic_hubmark_fg`) rather than the old three-bar foreground. Package ID and alias identity are unchanged.

**Still open:** verify build/tests on the latest exact HEAD; physical-device rapid-burst verification; verify launcher artwork after installation; full drag/drop menu customization is not included in this increment. Do not mark any of those as passed without evidence.

## Approved Floating Shelf redesign — execution track (2026-12-14)

**Approval received:** the user approved the proposed visual direction and requested implementation. Canonical detailed requirements and acceptance tests: `docs/SHELF_REDESIGN_SPEC.md`.

### Track F — Floating Shelf and menu redesign (OPEN)

- [ ] Identify the exact first approved shelf-handle icon from repository assets/history; this is the in-shelf floating handle icon, not the Android launcher icon.
- [ ] Implement the three presentation states: refined edge-docked closed grip; near-square closed tile only when the user has manually positioned it away from screen edges; open workspace.
- [ ] Preserve the user's current/default position and persisted drag coordinates; do not auto-center or relocate the shelf.
- [ ] Add the near-square centered/free-position tile with icon, count, and concise "Drag or view" cue; keep it draggable and tappable.
- [ ] Implement header order: Groups dropdown, My Notes pencil, Settings, Close X. Remove Settings and Close Shelf from overflow.
- [ ] Apply the five-item default overflow order: Group & multiselect; Cleanup and undo; History & shelf; Private mode; Pair device.
- [ ] Reduce menu width/density without reducing touch target or accessibility quality.
- [ ] Add persistent menu drag/drop ordering, independent action visibility, master visibility with Settings recovery, search visibility, and Reset to defaults.
- [ ] Move App status & diagnostics into the appropriate in-app section.
- [ ] Refine the external Drag here drop surface to near-square with linear icon and clear drag states; preserve MIME and privacy validation.
- [ ] Keep quick-note surface, standalone My Notes, and existing per-group notes as distinct data/workflows.
- [ ] Add automated tests for position/state geometry, preference persistence, menu ordering/visibility/reset, and drag/drop policies.
- [ ] Run exact-head Debug, signed Release, Unit Tests, and artifact checks; then perform phone/tablet visual and interaction validation.

**Execution order:** icon/reference and geometry audit → closed/open visual states → header/menu structure → configurable persistent menu and working reorder → drop-target polish → exact-head CI → physical-device acceptance.

**Status:** approved and documented only. No code implementation or validation for Track F is claimed yet. Do not close a task on appearance-only source edits; close only after its stated acceptance evidence.

### Track F — source implementation checkpoint (2026-12-14)

**Source work authored:**
- [x] Closed edge grip and free-position near-square tile geometry; preserves the user's manually chosen position and does not auto-center.
- [x] Shelf-only icon resource `ic_tile_shelf`, item count, and free-position "Drag or view" cue; distinct from launcher artwork.
- [x] Header controls: Groups dropdown, My Notes, Settings, Close X.
- [x] Removed Settings, Close Shelf, and Diagnostics from overflow; Diagnostics already exists in Settings → Troubleshooting.
- [x] Approved five-action overflow order and compact configurable menu width.
- [x] Persistent menu order/visibility/master visibility/search visibility and header control preferences, with Reset.
- [x] Long-press drag reorder UI in Settings.
- [x] Search field inside menu, including temporary window focus to accept keyboard input.
- [x] Configurable square Drag here target and matching linear icon.
- [x] Quick-note preview/entry above shelf content, using standalone PersonalNotesRepository rather than group-note or clipboard storage.
- [x] Added menu-order policy unit tests.

**Still open / acceptance not passed:**
- [ ] Confirm the chosen `ic_tile_shelf` asset is the exact first approved shelf-handle design visually; do not confuse it with launcher artwork.
- [ ] Run Gradle compile and all JVM tests after the complete source batch.
- [ ] Obtain exact-head GitHub Actions Debug, signed Release, unit-test and artifact evidence.
- [ ] Test menu reorder, search typing, hidden-menu recovery, reset, and persistence after process restart.
- [ ] Test all three shelf states, Drag here acceptance/rejection, note access, and touch targets on phone and tablet.
- [ ] Confirm quick-note card UX and no regressions to group notes, standalone notes, History, privacy, clipboard, or sync.

**Current source checkpoint:** latest recorded code commit `3303b3be072c058d849c0c614e78a86d5ca51a9f`. The latest code has not been built or device-tested. Track F remains OPEN.

### Track F — geometry policy tests added

- [x] Extracted pure closed-state sizing policy for hidden, edge-docked, and free-position states.
- [x] Added JVM tests for edge grip dimensions, square free-position tile, disabled-square fallback, and hidden touch sliver.

Latest source checkpoint after these additions: `16a5e46e62952f570f16392f9ab37fc76f067bda`. Automated test execution and build remain unverified.

### CI blocker — 2026-12-14

Workflow run `49366202539` (run 510) on pre-final checkpoint `21fa49c0b4bfb8efc10bb831b4498c2a835e0a42` was cancelled before any job was assigned. No test/build logs or artifacts exist. The latest branch head `e60da202f81c9a5533a80542fd0e55195a74a46d` has no run associated. CI/build verification remains OPEN; do not infer pass/fail from the cancelled run.

### Compact edge grip checkpoint

- [x] Set the default edge grip to 38 × 82 dp, replacing the 24 × 150 dp long strip.
- [x] Migrate only exact untouched legacy dimensions; preserve user-customized sizes and adjust saved position to preserve the tile center.
- [x] Update geometry policy tests to the compact dimensions.

Latest source/test checkpoint: `366cbc42a2d18a8065d2fd71af7aff740025bd84`. Build and test execution remain OPEN.

### Track F — interaction refinement

- [x] Preserve stable Compose identity by action ID during drag reorder.
- [x] Open the quick-note card directly into a new standalone note editor; keep the header pencil opening the notes list.
- [ ] Re-run CI on the exact latest source head after these refinements.

Latest source commit: `c31058c2425094bfa0bf65f204be284cf7a6bd30`.

### Track F — intermediate CI checkpoint

- [x] Debug build passed at `b206d9d95e6586cd0007e24ee28bf1680e00d2f0`.
- [x] Signed Release build passed at that checkpoint.
- [x] Unit Tests passed at that checkpoint.
- [x] XML validation, artifact naming, and uploads passed.
- [ ] Re-run all CI gates on the later exact source head containing stable drag-row identity and direct quick-note creation.
- [ ] Physical-device acceptance remains open.

Run `49367163902`; Debug artifact `16797809151`; Release artifact `16797248026`. These are intermediate-checkpoint artifacts, not proof for later commits.

### Track F — exact-head CI gate

- [x] Debug APK built at exact HEAD `008d8617bf8937ebcedb8ad157ca278b6a7a6461`.
- [x] Persistent-signed Release APK built at exact HEAD.
- [x] Unit Tests passed at exact HEAD.
- [x] Android resource XML validation, artifact naming, and uploads passed.
- [ ] Physical-device acceptance on phone and tablet: edge grip, centered square, open workspace, icon, header controls, menu/search, drag reorder persistence, quick note, and Drag here.
- [ ] After device acceptance, finalize PR review/merge and release decision.

CI run: `49368100804`; Release artifact: `16798804237`; Debug artifact: `16796409185`.



### Floating Shelf — menu reorder regression hardening (2026-12-14)
- [x] Centralize drag reorder behavior in a pure policy and route the Settings drag gesture through it.
- [x] Add tests for direction, bounds, unknown IDs, and hidden-action retention.
- [ ] Run hosted Debug/Release/Unit Tests on the exact new source head.
- [ ] Verify actual long-press drag and saved order after app restart on phone/tablet.
- **Exit gate:** CI passes on the exact commit and physical interaction/persistence is accepted; do not infer device success from unit tests.


### CI failure and compile correction — 2026-12-14
- Run `49391216738` reached Android compilation and failed at `SettingsActivity.kt:704` because `ShelfMenuOrderPolicy` was referenced without importing it from `com.bfbai.superhub.service`.
- Added the missing import in commit `da2468ce6ddad5cf17d629be4189c890ea055ccc`.
- XML validation and Android SDK/JDK setup passed in the failed run; Debug compilation failed, so Release, Unit Tests, and artifact upload were skipped.
- A fresh CI run on the corrected exact head has not yet been observed. Do not mark this batch green until that run passes.

- [ ] Fresh exact-head CI after missing-import correction.


### Notes visual polish + Floating Shelf 3D cards — 2026-12-14
- [x] Split note editor into elevated title, formatting-toolbar, and body cards with restrained rounded corners.
- [x] Render saved notes as elevated rounded cards with subtle outline.
- [x] Add lightweight formatting actions: bold, italic, underline, bullets, and text colors.
- [x] Add persistent shelf 3D controls: enable/disable, elevation depth, and corner-rounding adjustment.
- [x] Apply 3D treatment to closed shelf tile, quick-note card, item/image cards, and group cards.
- [ ] Finish exact-head source/import/API audit; resolve any compile or formatting defects before building.
- [ ] Run Debug, signed Release, and JVM Unit Tests on the settled exact source head; inspect test output and artifacts.
- [ ] Verify phone/tablet visual balance, touch targets, theme contrast, text formatting round-trip, and settings persistence.
- **Exit gate:** exact-head CI green plus physical-device acceptance; PR remains Draft/unmerged until then.
- **Important:** CI run 557 at `f48e323` predates this feature and is not validation for the current source.


### P1.x — Standalone Notes visual polish and lightweight formatting (IN PROGRESS)
- [x] Separate title, formatting controls, and note body into rounded elevated editor cards using the app theme.
- [x] Retain rounded elevated cards in the saved-notes list and render supported formatting in note previews.
- [x] Add selection tools for bold, italic, underline, bullet lines, and four text colors; preserve existing plain-text note compatibility.
- [ ] Review formatting edge cases (empty selection, multiline selection, color markers, search/share output) and add focused regression coverage.
- [ ] Run Debug, signed Release, and Unit Tests on the exact post-change source head before considering the increment build-verified.
- [ ] Verify note editor/list appearance, RTL/LTR, keyboard resizing, save/reopen, and old-note compatibility on a physical phone/tablet.

**Exit gate:** exact-head CI passes, old plain-text notes survive, formatting survives save/reopen and previews, and device acceptance is recorded. Do not merge PR #1 before the existing physical acceptance gate.

## P0.4 — Close user-reported visual acceptance failures (IN PROGRESS, 2026-12-15)

**Goal:** correct the four defects observed by the user in the installed Release APK.

- [x] Restore first Floating Shelf glyph as the default launcher artwork in the `ic_hubsync` adaptive icon.
- [x] Isolate pairing QR in a white quiet-zone container and move instructions below the scan area.
- [x] Remove parent clipping that hid Floating Shelf card shadows; apply visible elevation/Z-depth treatment.
- [x] Paint PairingActivity root with the shared AppRoot Material background for day/night palette consistency.
- [x] Validate Android resource XML and build Debug + persistent-signed Release APK (CI run 593, source commit 3c33e5d49bd9ab82fced79c226b73d56a51dfd3f).
- [x] Run JVM unit tests successfully (CI run 593). QR decoding regression verification remains open.
- [ ] User confirms launcher icon, QR scan, 3D cards, and day/night Pair screen on device.

**Exit gate:** automated validation passes and user confirms all four issues are resolved on the installed app. Source edits alone do not close the phase; PR remains Draft until acceptance.

- [x] Correct missing Compose `fillMaxSize` import discovered by CI run 587 (`5c990a3d`).
- [x] Further remove overlay-root clipping of card shadows and apply shared depth treatment to quick-note card (`33c6aada`).
- [ ] Run CI against latest branch head including `33c6aada`; run 590 at `5c990a3d` is not sufficient for final acceptance.

## P4.x — User-approved unified Floating Shelf workspace (APPROVED, NOT YET IMPLEMENTED — 2026-12-15)

**Goal:** replace the separate current Groups list and current Shelf content list with one compact, configurable workspace.

- [ ] Keep exactly one toolbar: My Notes, Settings, Groups dropdown, overflow, Close; provide safe visibility controls and recovery paths.
- [ ] Put existing group names in the toolbar dropdown (including All and searchable navigation); do not add a second persistent group-name strip.
- [ ] Merge groups and their contained items into one expandable/collapsible content area without changing stored data, group membership, item identity, or sync behavior.
- [ ] Keep All / Text / Images / Links (where supported) as compact display filters without adding a second toolbar row or bloating the overflow menu.
- [ ] Reorganize overflow into concise functional sections/nested groups; avoid duplicate toolbar actions and long flat menus.
- [ ] Add independent Settings controls to show/hide toolbar actions, filters/search, and supported content surfaces with essential recovery paths.
- [ ] Add per-surface 3D toggles for shelf, groups, items/images, and quick note, plus global master, depth, corner radius, and reset controls.
- [ ] Preserve scan-safe QR quiet zone with all text below/outside the QR; Pairing screen follows effective app Light/Dark/System theme.
- [ ] Add preview/apply/cancel for appearance changes where practical; preview must not persist before Apply.
- [ ] Test long group lists, search, dropdown navigation, unified list expansion, overflow length, RTL, phone/tablet layouts, accessibility, and performance.

**Exit gate:** no duplicate navigation lists or permanent second toolbar row; all existing groups/items remain intact; settings controls persist and reset safely; pairing QR scans without obstruction; Pairing theme and 3D surfaces are visibly correct in both themes; exact-head CI and physical-device acceptance pass. This scope is approved but no implementation or device pass is claimed yet.

## 2026-12-15 — Exact repair CI result

- CI run 49478566516 (run 593) passed XML validation, Debug build, persistent-signed Release build, JVM unit tests, artifact naming, and both uploads at source commit 3c33e5d49bd9ab82fced79c226b73d56a51dfd3f.
- Release artifact ID 16851825345; Debug artifact ID 16851635239.
- This closes the automated build/test gate for the QR/theme/3D/launcher repair source. QR decode and physical-device acceptance remain open.


## P6 — Mandatory pre-closure audit, optimization, repository cleanup, and user documentation (OPEN — 2026-12-15)

This phase was explicitly added by the user and must finish **before final closure/release**. Detailed checklists and exit evidence live in [docs/PRE_RELEASE_AUDIT.md](docs/PRE_RELEASE_AUDIT.md).

- [ ] Audit every user-facing workflow end-to-end and optimize only measured/reproduced functional or performance defects.
- [ ] Review code architecture, concurrency, lifecycle, storage, error handling, security boundaries, dependency health, warnings, and regression coverage.
- [ ] Reorganize repository structure into clear canonical locations; remove only verified duplicate/obsolete copies after checking hashes, references, history, and build dependencies.
- [ ] Repair all internal links and references after moves; add repository hygiene checks for secrets, generated files, accidental APKs, and duplicate artifacts.
- [ ] Finish the professional Arabic user guide with tested instructions, real screenshots, troubleshooting, privacy limitations, and safe update steps.
- [ ] Download the current Release APK and independently verify APK signature and SHA-256; compare certificate fingerprint with the installed production app before update installation.
- [ ] Verify update installation over existing data on phone/tablet; never uninstall or clear data.
- [ ] Close all previous P0–P5 acceptance gates, including two-device LAN/Relay evidence, data encryption/migration, and physical UX acceptance.

**Entry evidence:** CI run `49485671406` succeeded on source commit `345d1b3f1827c6ecfedb0a5185b763c43166036d`: Android resource XML validation, Debug build, persistent-signed Release build, JVM Unit Tests, artifact naming, and Debug/Release uploads all passed. The signing secrets were configured (`SIGNING_CONFIGURED=true`), and the certificate inspection, signed Release build, and Release upload steps succeeded. Branch head `7729dcf8a627731627baad028d78aa9601a77c34` is a documentation-only child of that tested source checkpoint.

**Important signing boundary:** CI proves a Release artifact was built using the configured persistent keystore. It does not yet prove the downloaded APK's signer fingerprint matches the app currently installed on the user's device. That comparison and update-install test remain mandatory.

**Exit gate:** audit findings resolved or explicitly accepted; no critical/high issue remains; repository has one canonical maintained copy per asset/document; Arabic guide matches the accepted app; exact-head CI and APK signature verification pass; existing-install update and device/two-device acceptance are recorded; only then may PR #1 be approved/merged and a release declared.

## 2026-12-15 — Current Floating Shelf batch

- [x] Add per-card optional custom name for text and image cards.
- [x] Persist names in the existing local atomic history snapshot; legacy entries remain compatible.
- [x] Add Settings toggle to show/hide card naming without deleting names.
- [x] Add save, edit and clear flows; do not mutate clipboard payload or group identity.
- [x] Preserve drag-reorderable overflow menu and add a visible reset to the approved default order.
- [ ] Exact-head CI for run 630: Debug, signed Release, JVM tests, XML validation and artifacts.
- [ ] Physical acceptance: name/edit/clear two separate cards, restart persistence, toggle off/on retention, image card naming, and verify menu drag/reset on device.
- [ ] Keep PR #1 Draft/unmerged until device acceptance and outstanding release gates close.


## 2026-12-15 — Launcher identity correction

- [x] Reuse the original Shelf mark adaptive-icon artwork already in the repository.
- [x] Migrate existing installations to the Shelf app-icon choice once, without resetting unrelated preferences or user data.
- [x] Reconcile Android launcher alias state from the persisted icon choice at app startup; preserve later manual icon switching.
- [ ] Exact-head CI: Debug, signed Release, JVM tests, XML validation and artifact checks.
- [ ] Device acceptance: update-install without uninstall/clear-data; verify launcher icon changes to stacked shelves after refresh/restart and verify app opens normally. If the launcher caches the old image, test its normal refresh/restart behavior.


## 2026-12-15 — APK identity and versioning checkpoint

- Exact PR head `51a57eb33a82830676b17fd86adfd1cb85809ba8` passed GitHub Actions run 662: Debug APK, persistent-signed Release APK, certificate continuity, resource XML validation, and JVM unit tests.
- Retrieved Release APK SHA-256: `d6b61d0715f55251ee40063126de5f33df45c6066e8bf4b567d94eaa66815a33`; containing artifact ZIP SHA-256: `1f371982555e6570a7867b4a5c0c330ff77c97626a462df9345c9946dc9283d9`.
- The launcher manifest already referenced the HubSync adaptive icon. This batch also sets the same resource as `roundIcon` and restores the cyan vertical accent in the launcher glyph. Since `minSdk=26`, adaptive icon resources cover the supported Android baseline; no pre-26 raster fallback is required.
- The CI workflow now derives a unique `versionCode` from each new GitHub Actions run and appends it to the base version name (for example, `1.0.4+663`). Debug and signed Release builds receive the same assigned version. The workflow also checks package ID, label, version, and embedded application-icon metadata inside each APK.
- Source changes are not yet validated by a new CI run. The previously retrieved APK has not been installed on the user's device; file-manager icon rendering remains device/file-manager dependent.


## 2026-12-15 — Settings and 3D repair batch

- [x] Add Settings color controls for panel border, source metadata, neutral text cards, and image cards.
- [x] Refresh the closed shelf tile's background, outline, rounding, and 3D elevation immediately after style changes.
- [x] Preserve independent global / shelf-tile / group 3D switches; item and image cards remain governed by the global 3D switch.
- [x] Make quick-note card tap open its editor; keep toolbar pencil as the full My Notes list entry.
- [ ] Run exact-head CI on `47e4bad9ed13affd4a638b85af6c225bb94bb5fb`: Debug, signed Release, JVM tests, XML/hygiene checks, APK identity and artifact upload.
- [ ] Verify Settings persistence after process restart and live visual changes on phone/tablet, including independent 3D combinations.
- [ ] Verify Notes keyboard behavior with cursor near the final line and save controls visible on device; source currently has adjustResize/imePadding/vertical scrolling, but physical behavior is unverified.
- [ ] Plan safe integration for PR #1: current compare is diverged (diverged, 17 commits behind main), mergeable=false. No merge or rebase performed.
- [ ] Keep at-rest encryption and migration/rollback for History and My Notes open; current JSON files are not encrypted at rest.

- [x] Complete source-level key-to-control audit for 77 registered Settings values; expose the missing card-gradient-end opacity slider.
- [ ] Exact-head CI and on-device persistence/behavior checks remain open for `d46e2645ced54272ec97b5874f0683e85d3b2dd8`.


- [ ] CI trigger/build gate remains blocked: latest successful run #679 belongs to main SHA `339d9518c63ea351dbeaf1a0917934c0fd1b8d78`, not this branch. Current head `c6388f91b64fb5ba0e52e0226bf6064760cad17f` has no associated workflow run. The connected GitHub actions here are read-only for workflow dispatch.
- [ ] PR #1 current compare: diverged, 17 commits behind main, mergeable=false (ahead count changes as branch commits are appended); no merge/rebase.
- [x] Consult current Context7 Compose Foundation and AndroidX docs before considering any keyboard/focus code change; existing Notes editor uses IME padding and scroll.

 
## 2026-12-15 — Settings import integrity gate

- [x] Stage and validate all supplied settings and privacy values before applying any imported value.
- [x] Reject unsupported schema versions, malformed types, invalid icon/preset keys, invalid privacy mode/arrays, and unsupported auto-wipe periods without partial mutation.
- [x] Add four Android instrumentation regression tests for valid import and invalid-payload non-mutation.
- [ ] Compile and execute the instrumentation tests on CI/device; source tests are added but not yet run.
- [ ] Run exact-head Debug + signed Release CI, JVM tests, resource/hygiene checks, APK identity/signature checks; no APK from the current head exists yet.
- [ ] Install/update-test the verified Debug APK on device without uninstalling or clearing data.
- [ ] Continue physical acceptance of 3D settings, Quick Note, keyboard behavior, and shelf interactions.
- [ ] Keep PR #1 Draft/unmerged until safe integration and device acceptance; current compare is 826 ahead / 17 behind and mergeable=false.

 
## 2026-12-15 — Transactional import hardening

- [x] Validate the complete JSON payload before applying any settings or privacy preferences.
- [x] Validate JSON types, finite numeric values, supported icons/presets/font/behavior choices, privacy mode, package arrays, and auto-wipe choices.
- [x] Add five Android instrumentation regression tests for malformed and valid payloads.
- [x] Add Android instrumentation-test APK compilation to the CI workflow.
- [ ] Execute instrumentation tests on emulator or physical device; compilation alone is not test execution.
- [ ] Run exact-head CI for Debug and signed Release, JVM tests, resource/hygiene checks, and APK identity/signature verification.
- [ ] Install the verified Debug APK as an update without uninstalling or clearing app data.
- [ ] Complete physical acceptance for 3D settings, Quick Note, IME behavior, and shelf interactions.
- [ ] Keep PR #1 Draft/unmerged: current compare 833 ahead / 17 behind, mergeable=false; plan safe integration separately.


## CI verification correction — 2026-12-15

- [x] Diagnose run 686: Debug/Release builds and release signing passed; identity check failed because test APKs were included in the scan.
- [x] Restrict app identity/icon validation to Debug and Release application APK directories.
- [ ] Trigger and verify a fresh workflow run against the fix commit; do not use artifacts from failed run 686.
- [ ] After CI passes, verify artifact SHA and install/update-test on device without clearing data.



## Floating Shelf device-feedback closure batch — 2026-12-15

- [x] Fix crowded header so HubSync title retains visible width.
- [x] Replace cramped combined group/filter text with a compact group navigation control.
- [x] Enforce single-line category chips, card metadata, group notes, and closed-shelf count.
- [x] Distinguish repeated group names in navigation and group cards without mutating saved data.
- [x] Add a dedicated open-state drag handle using the existing movement gesture logic.
- [ ] Run exact-head CI and resolve any compile/test failures.
- [ ] Install the verified Debug APK as an update without uninstalling or clearing data.
- [ ] Device-test open-shelf dragging, header/title, category labels, repeated groups, and the 166-style count case.
- [ ] Diagnose LAN timeouts with peer/device/network evidence; do not treat transient timeouts as confirmed data loss.

## Floating Shelf root-cause fixes — 2026-12-15

- [x] Attach the open-state grip to the overlay root and keep it visible in OPEN mode; source fix `f4506f8`.
- [x] Apply consistent display-only duplicate-name suffixes in the “Add to group” selection menu; source fix `c05fbc0`.
- [ ] Exact-head CI for `c05fbc0` (Debug, Release signing/certificate, instrumentation APK compile, JVM tests, hygiene and APK identity).
- [ ] Physical-device acceptance: drag open shelf from grip; verify it does not steal toolbar actions; inspect “All / Links” and title against exact installed build; check long count (166) on edge and free-position tiles.
- [ ] Confirm whether the user-tested APK matches the latest source; do not infer source behavior from an older artifact.
- [ ] Investigate remaining menu/label rendering only against a screenshot or reproducible exact-head build; do not rename or rewrite user groups to mask display defects.

## CI and acceptance — 2026-12-15

- [x] Enable push-triggered CI for `fix/privacy-disclosure-sync-v1` without changing `main`.
- [ ] Complete exact-head run #688 and verify all build, instrumentation compilation, signing, identity, unit-test, and artifact steps.
- [ ] Confirm artifact hashes and preserve the installed app/data during device update testing.
- [ ] Device acceptance remains open for open-shelf dragging, title/header labels, group names, and the closed count.
