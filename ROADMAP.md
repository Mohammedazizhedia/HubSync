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



## 2026-12-16 — Card/group feedback candidate (Build 332)

**Hosted CI gate: PASSED** at exact branch HEAD `3b78d03e0e62d6fd1918ca66fadc0257240a9a42`, run 756.
- [x] Card-type overflow menu and Add name long-press entry.
- [x] Compact, enhanced naming dialog.
- [x] Group title far right / item count far left in RTL header.
- [x] Progress row below header; duplicate footer count removed.
- [x] Group surface tap toggles expansion without replacing child-card actions.
- [x] Stronger layered 3D styling for cards and groups.
- [x] Exact-head Debug, signed Release, Unit Tests, XML validation and artifact uploads passed.
- [ ] Physical-device acceptance: visual depth, RTL placement, dialog fit, group tap behavior and card menu actions.
- [ ] Only after user acceptance: close this phase and request merge approval. `main` remains untouched.

Release artifact: `HubSync-v1.0.4-build332-release`, run 756, artifact ID `17024501201`.


## HubSync closure gate — QR + Sync (2026-12-17)

Status: **IN PROGRESS — NOT READY TO CLOSE**

- [x] QR pairing roles and HUBSYNC1 source path reviewed; scanner outcome messages implemented.
- [ ] Verify QR camera launch, scan, secure pairing and status on both physical devices.
- [ ] Implement peer manifest exchange and explicit legacy-history selection/reconciliation.
- [ ] Preserve stable identity, original timestamps, group/pin/source metadata and image attachments on legacy import.
- [ ] Enforce tombstone precedence and idempotent retry; prove 10 + 16 unique records converge to 26 when there is no overlap.
- [ ] Add visible image transfer progress, failure and retry states; define a safe policy for images above 4 MiB.
- [ ] Run two-device text and image round-trip tests and exact-HEAD CI.
- [ ] Prepare a clean review PR only after all gates pass; do not merge to main without explicit approval.


## Image sync size controls — approved requirement (2026-12-17)

- [ ] Add a persistent image-transfer size policy to Sync settings, separate from the master Sync images toggle.
- [ ] Default to **5 MiB per image** only after chunked transfer is implemented and verified; until then retain the existing 4 MiB transport ceiling and never raise it merely by changing a UI preference.
- [ ] Offer conservative presets: 4 MiB (Light / default-safe), 5 MiB, 10 MiB, and larger-transfer mode (25 MiB initially; higher limits only after device/performance testing). Clearly label larger mode as higher storage/network/battery use.
- [ ] The selected limit must be enforced by both sender and receiver, with a visible rejected/too-large state and retry guidance; never silently drop an image.
- [ ] Transfer must stream bounded chunks to disk, not load the whole image into RAM; use resumable durable progress, checksum verification, duplicate suppression, and cleanup of stale partial files.
- [ ] Keep text/links and clipboard capture responsive while image transfers run in a separately bounded worker with a small concurrency limit and pause/retry controls.
- [ ] Display estimated file size and transfer state; do not auto-compress or mutate the original image unless the user explicitly enables an optional compression policy.

**Acceptance gate:** automated boundary/protocol tests plus physical-device tests at each preset, low-storage behavior, process death/resume, weak network, and concurrent text capture. Measure peak memory, CPU, battery/network activity, and confirm no regressions to clipboard/shelf responsiveness.

**Current implementation boundary:** settings control and larger-size support are requirements only. The current source still enforces a 4 MiB image limit and has no verified chunked-transfer implementation. Do not expose selectable larger limits as functional until the sender, receiver, durable chunk store, and tests are complete.


### Multi-image batch behavior — added requirement (2026-12-17)

- [ ] Accept multi-select as one durable batch; size cap applies per image, not to total batch bytes.
- [ ] Preflight every selected image before the first send; show all over-limit items and block the batch until the user explicitly approves a one-time larger allowance, changes the saved cap, or cancels.
- [ ] Never silently omit over-limit files or partially send a batch without explicit user choice.
- [ ] Transfer sequentially with concurrency 1 initially; preserve selection order, per-image and overall progress, and durable resume.
- [ ] Retry the current failed item without duplicating completed images; require explicit confirmation for any skip and disclose it in the final report.
- [ ] Keep text sync, clipboard capture, and shelf interactions responsive throughout.
- [ ] Verify 3–4 image and 20 image batches, mixed sizes, restart/network interruption, retry, and text-sync concurrency.

**Detailed contract:** `docs/IMAGE_SYNC_SIZE_POLICY.md`. This is a documented requirement, not an implemented feature.


### Entry-point trace update — 2026-12-17

The image batch intake surface is confirmed: `ShareReceiverActivity` handles both `ACTION_SEND` and `ACTION_SEND_MULTIPLE`. Current multiple-share handling launches one thread per URI and adds each saved image independently; the SyncManager watcher then launches one sender coroutine per image. Therefore, the first implementation task is **batch intake and ownership at ShareReceiverActivity**, not a mutex around the transport sender.

Existing foundations to reuse carefully: app-private bounded URI copying in `ImageStore`, suspend durable insertion in `HistoryRepository.addImageAndAwait`, file-backed encrypted `DurableOutboxStore`, LAN recipient ACK, and authenticated Relay recipient receipts. `dispatch()` remains asynchronous and LAN/Relay are started independently, so a single, tested batch completion policy is still required before advancing the queue.

**Implementation order:** (1) refactor multi-share into ordered batch staging and whole-batch preflight; (2) explicit approve/one-time override/persistent cap/cancel decision; (3) durable sequential worker with recipient-confirmed completion; (4) bounded chunk protocol and receiver resume; (5) progress/retry/report UI; (6) automated + two-device tests. No feature is marked complete by this source audit.


### Recipient acknowledgement aggregation gate — 2026-12-17

Before sequential image batches can advance, transport completion must be upgraded from the current first-ACK terminal transition to a durable per-recipient policy. LAN and Relay each currently mark a shared outbox message delivered after a matching recipient response without tracking every intended paired recipient. The batch worker must snapshot intended recipients, persist each recipient's ACK/receipt idempotently, reconcile LAN and Relay identities, and advance only when the chosen delivery policy is met. This is a prerequisite for honest progress and completion reporting.


### Delivery policy decision — 2026-12-17

Recipient semantics are now fixed for the image-batch design: at batch approval, snapshot all currently paired/trusted device IDs. Require a durable ACK from every device in that snapshot before the current image can complete. Deduplicate LAN and Relay receipts by stable device ID; keep offline recipients pending across restarts; never silently shrink the target set. Explicit recipient removal is a user-confirmed partial outcome. See `docs/RECIPIENT_DELIVERY_LEDGER_SPEC.md`.

**Next closed implementation task:** atomic recipient-ledger store + deterministic tests, then integrate per-peer LAN ACK and Relay receipt aggregation. Do not implement/advance the image queue on top of the existing first-ACK terminal behavior.


### New blocking gate: canonical device identity — 2026-12-17

The trusted pairing roster currently identifies devices with a 128-bit public-key-derived ID, but the sync transport, DNS-SD advertisement, message IDs, and Relay receipt v1 still use a separate random 32-bit ID. A recipient ledger cannot safely join these identities by name/address or by truncation. The implementation sequence is therefore revised:

1. Add an authenticated, persisted legacy-to-canonical identity bridge through the verified pairing handshake.
2. Version message IDs and Relay receipts while retaining a safe parser/retry path for already queued legacy messages.
3. Carry canonical peer identity through LAN send attempts and ACK callbacks.
4. Add the durable all-recipient ledger and deterministic recovery/idempotency tests.
5. Only then implement sequential image-batch dispatch, whole-batch preflight, resumable chunking and progress UI.

Design and acceptance criteria: `docs/STABLE_DEVICE_IDENTITY_MIGRATION.md`. Do not advance the image queue until the identity bridge and recipient ACK aggregation are verified.


### P3 — additional blocking finding: active pairing is HUBSYNC1 only — 2026-12-17

Source tracing of `PairingActivity`, `SyncContent`, `SyncPrefs`, and the scanner confirms the user-facing pairing path still creates and imports `HUBSYNC1:` shared-secret codes. The scanner accepts only HUBSYNC1. The new HUBSYNC2 handshake coordinator, Keystore identity store, and authenticated trust roster are not invoked by the active UI or transport.

- [x] Trace create-code → QR/text display → scan/manual entry → secret persistence → transport restart.
- [x] Confirm HUBSYNC2 trust enrollment is not wired into the active pairing path.
- [ ] Define explicit HUBSYNC1 legacy-sync versus HUBSYNC2 authenticated-recipient compatibility behavior.
- [ ] Implement a distinct HUBSYNC2 UI flow with signed invitation/response/confirmation and independent fingerprint comparison on both devices.
- [ ] Persist mutual trust before mapping canonical identities into LAN/Relay delivery ledgers.
- [ ] Add downgrade-separation tests: HUBSYNC1 cannot satisfy HUBSYNC2 trust; HUBSYNC2 parse/verification failure never falls back to HUBSYNC1.
- [ ] Verify pairing and reconnect behavior on two physical devices.

**Gate:** do not start recipient-specific ACK aggregation or sequential image batches until the active pairing route can provide authenticated canonical peer IDs. Preserve all existing v1 pairing state and history during migration. This is source-level diagnosis only; no implementation/build/device result is claimed.


## P3 — HUBSYNC2 reuse and hardening gate — 2026-12-17

Existing HUBSYNC2 code is present and must be reused. Do not rebuild it from scratch. The active UI remains HUBSYNC1. Before wiring HUBSYNC2, close the three-message trust asymmetry (final authenticated responder approval acknowledgement or explicit pending/confirmed states), repair replay-window semantics (the current 256-ID journal evicts old IDs without authenticated invitation expiry), add downgrade-separation tests, and run Android instrumentation separately from JVM tests. Then wire the separate v2 UI, persist mutual trust, migrate to canonical transport IDs with legacy compatibility, implement per-recipient ACK aggregation, and only then begin sequential image batches.

Detailed source evidence and acceptance criteria: `docs/HUBSYNC2_SOURCE_GAP_AUDIT_2026-12-17.md`. No application source implementation or test/device validation is claimed by this documentation checkpoint.


### P3 follow-up — persistent replay journal hardening — 2026-12-17

- [x] Remove silent eviction of previously seen HUBSYNC2 session IDs. At the bounded 256-entry limit, reject new IDs and fail closed rather than reopening old invitations.
- [x] Replace the old eviction test with an Android instrumentation regression test proving the first 256 IDs remain present and the 257th is rejected.
- [ ] Design an authenticated, bounded lifetime/epoch/reset policy before the 256-invitation ceiling can be removed for production use.
- [ ] Run Android instrumentation on an emulator/device; JVM test success alone does not cover Android Keystore and AtomicFile behavior.

Source: `ceb0fe1956063e0af6a4cb52d7c1fb5a1fe88007`; test: `a5bdfbf21c19c3ccccfb21741a651766cd556028`. This closes only the replay-eviction defect; HUBSYNC2 UI, mutual-approval acknowledgement, transport identity migration, recipient ACK aggregation, and image batches remain blocked/open.


### HUBSYNC2 — replay epochs and mutual trust design — 2026-12-17

- [x] Define the current 256-entry ceiling accurately: per app installation, across accepted invitation IDs, not a device/file/transfer limit.
- [x] Specify a versioned signed invitation with authenticated expiry and monotonic per-initiator epoch.
- [x] Specify a bounded 256-ID replay set per identity/epoch, crash-safe high-water persistence, and fail-closed recovery.
- [x] Specify explicit pending versus mutually confirmed trust and responder-signed approval acknowledgement with idempotent retry.
- [ ] Review protocol-v3 transcript/domain separation, clock-skew policy, epoch transaction/crash recovery, and bounded identity admission before coding.
- [ ] Implement protocol-v3 models/codecs, durable epoch/replay store, coordinator state and acknowledgement retry.
- [ ] Update JVM + Android instrumentation tests for replay, epoch, expiry, clock rollback, lost/duplicate ACK, process death, tamper and downgrade separation.
- [ ] Run exact-head CI and Android instrumentation before wiring the distinct HUBSYNC2 UI.

Design: `docs/HUBSYNC2_MUTUAL_TRUST_AND_REPLAY_EPOCH_DESIGN_2026-12-17.md`. This is a design checkpoint only; no source implementation, tests, build, APK, device validation, release, or merge is claimed.


### HUBSYNC2 — first approval-ACK primitive — 2026-12-17

- [x] Add isolated HUBSYNC3 responder approval acknowledgement model/codec/signature primitive, bound to the exact signed confirmation digest and both canonical identities.
- [x] Add JVM regression tests for valid ACK, altered confirmation/challenge/digest, wrong responder key, malformed/non-canonical code, and oversized signature.
- [ ] Execute JVM tests and Android build; source writes alone are not verification.
- [ ] Add durable responder-side ACK storage/retry and initiator pending-to-mutual promotion; keep pending entries ineligible for transport.
- [ ] Implement signed expiring invitations, monotonic epochs and crash-safe replay-state transition.

Source: `PairingApprovalAcknowledgementProtocol.kt`; test: `PairingApprovalAcknowledgementProtocolTest.kt`. This is a cryptographic/wire primitive only; coordinator, persistence, UI, and transport are not wired.


### HUBSYNC2 — coordinator/roster audit refinement — 2026-12-17

- [x] Confirm current initiator-side premature enrollment: confirmation creation is followed by persistence in the confirmed roster before responder approval.
- [x] Confirm the current roster format has no Pending state; preserve `HSTRUST1` compatibility and keep pending records outside `listTrusted`/`isTrusted`.
- [x] Identify the Android instrumentation assertion that currently encodes the premature-trust behavior and must be replaced.
- [ ] Enumerate every roster consumer and define a separate authenticated pending + responder ACK outbox store, with crash-safe promotion and idempotent retries.
- [ ] Change the coordinator/session state so the initiator session remains recoverable until a valid responder ACK is verified.
- [ ] Only after durable mutual confirmation, expose the peer to canonical transport identity migration; HUBSYNC1 remains separate.

This is a source-inspection checkpoint only. No application code or tests were changed or executed.


### HUBSYNC2 — atomic trust state repository gate — 2026-12-17

- [x] Decide against a separate pending file: responder confirmed trust and exact retryable ACK require one atomic authenticated commit.
- [x] Specify versioned confirmed/pending/outbox namespaces and HSTRUST1 migration that preserves existing peers.
- [x] Specify initiator pending transcript persistence and promotion only after ACK verification.
- [ ] Implement bounded authenticated repository with crash-safe HSTRUST1 migration and exact ACK outbox.
- [ ] Migrate coordinator and tests to pending → mutually confirmed transitions; prove pending peers are invisible to trusted roster consumers.
- [ ] Run JVM and Android instrumentation, including migration/crash/retry tests.

Design detail: section F of `docs/HUBSYNC2_MUTUAL_TRUST_AND_REPLAY_EPOCH_DESIGN_2026-12-17.md`. No implementation or test result is claimed.


### HUBSYNC2 — production roster call-site enumeration — 2026-12-17

- [x] Scan the complete Android Kotlin/Java source/test path set at branch HEAD; `TrustedDeviceStore` has one production consumer: `PairingTrustEnrollmentCoordinator`.
- [x] Confirm the compatibility API boundary (`approvePeer`, `listTrusted`, `isTrusted`, `revokePeer`) and retain confirmed-only behavior for trust queries.
- [ ] Implement the bounded authenticated state repository with HSTRUST1-preserving migration, pending initiator transcript, and atomic responder peer + exact ACK outbox.
- [ ] Add migration, corruption, missing-key, capacity, crash, retry, and idempotency tests before changing coordinator transitions.

Source inspection only; no implementation or test result is claimed.


### HUBSYNC2 — immediate unsafe-enrollment containment — 2026-12-17

- [x] Correct the JVM replay-journal fixture: no eviction at 256; reject the next ID and preserve prior IDs.
- [x] Add JVM capacity regression coverage.
- [x] Change initiator approval so it creates/returns the signed confirmation without adding the responder to the confirmed roster or consuming the pending session.
- [x] Fail closed on responder enrollment until signed ACK creation and atomic durable peer+ACK persistence are implemented.
- [x] Rewrite JVM and Android coordinator expectations: the three-message handshake alone must leave both confirmed rosters empty.
- [ ] Run JVM unit tests and Android build/instrumentation; no CI run currently exists because push workflow excludes `fix/**`.
- [ ] Implement the authenticated versioned state repository and crash-safe HSTRUST1 migration.
- [ ] Wire responder signed ACK + exact durable outbox, retry, initiator ACK verification and atomic promotion.
- [ ] Implement signed invitation expiry/epoch and crash-safe replay transition.
- [ ] Only then connect canonical identity to transport, per-recipient durable ACK aggregation, and sequential image batches.

**Current branch HEAD at this checkpoint:** `359d69e4a8ae07e6e06e20df3bf692d104b26280`. This closes only the premature-enrollment safety gap by disabling trust promotion; it does not complete pairing or enable HUBSYNC2 transport. No tests/build/APK/device validation/release/merge is claimed.

### HUBSYNC2 — fail-closed gate exact-head CI recovery — 2026-12-17

- [x] Fix the `SettingsActivity.kt` unresolved `withAlpha` compilation error.
- [x] Validate all 36 Android/resource XML files.
- [x] Build Debug APK and persistent-signed Release APK at exact head `c6f1f7f836fcf5a51d5e901189711662a0ac046e`.
- [x] Pass `:androidApp:testDebugUnitTest` and upload both CI artifacts (run `50075059198`).
- [ ] Run Android instrumentation tests on an emulator/device; JVM CI does not cover Android Keystore/AtomicFile behavior.
- [ ] Implement authenticated versioned confirmed/pending/ACK-outbox repository and crash-safe HSTRUST1 migration.
- [ ] Wire responder ACK persistence/retry and initiator verification/promotion; then signed expiry/epoch and replay-state migration.
- [ ] Only after mutual trust is durable, connect HUBSYNC2 identity to transport, per-recipient ACK aggregation, and sequential image batches.
- [ ] Physical two-device LAN/Relay validation; keep PR #4 draft and do not merge without explicit approval.

Run: `https://github.com/Mohammedazizhedia/HubSync/actions/runs/50075059198`. Release artifact ID `17127650405`; Debug artifact ID `17125724997`. This is a CI-passing build candidate, not device acceptance or a release.



## HUBSYNC2 trust track — 2026-12-17 follow-up

Current evidence is consolidated in `docs/HUBSYNC2_SOURCE_GAP_AUDIT_2026-12-17.md` and `docs/HUBSYNC2_MUTUAL_TRUST_AND_REPLAY_EPOCH_DESIGN_2026-12-17.md` on branch `fix/atomic-mutual-trust-store-2026-12-17`.

- [x] Existing HUBSYNC2 identity, handshake codec/session registry, Keystore identity, trusted roster, and HMAC replay journal audited and reused (not rebuilt).
- [x] PR #5 adds authenticated AtomicFile mutual-trust state, durable pending transcripts, exact responder-signed ACK persistence/retry, initiator promotion only after ACK verification, and signed ACK-delivery receipt validation.
- [x] Source gap audit refreshed to distinguish implemented signed ACK receipt from still-missing expiry/retention policy.
- [ ] Exact-source Android Keystore/AtomicFile instrumentation: Release build passed; previous instrumentation attempt was cancelled during emulator setup; targeted retry is in progress. Do not mark passed yet.
- [ ] Add a rollback-resistant epoch/high-water mechanism. Current HMAC journal authenticates bytes but cannot distinguish an older valid restored snapshot. Do not clear journal or raise the fixed capacity.
- [ ] Wire a separate HUBSYNC2 UI flow; current QR/manual flow accepts HUBSYNC1 only.
- [ ] Bind HUBSYNC2 canonical identity and mutually confirmed roster to LAN discovery/session authentication and Relay addressing/receipt attribution. Existing HUBSYNC1 transport must remain intact.
- [ ] Define explicit HUBSYNC1 pairing migration/coexistence. Existing legacy content backfill ledger is not pairing identity migration.
- [ ] Complete physical two-device pairing, restart/lost-ACK/replay/revoke, LAN/Relay, and mixed-version acceptance.

**Gate:** PR #4/#5 remain Draft. No merge or release until the security, integration, CI, and device gates close. No package ID or signing-key changes.

### HUBSYNC2 trust track — 2026-12-18 verification refresh

- [x] Reconfirm PR #5 current head and compare source checkpoint: six later commits are documentation-only; CI-tested application source remains unchanged.
- [x] Re-audit current pairing UI and transport call sites: QR/manual flow and SyncManager are still HUBSYNC1; HUBSYNC2 remains isolated and not transport-enabled.
- [x] Re-run Android instrumentation job after prior cancellation.
- [ ] Complete API 34 emulator installation and run Android Keystore/AtomicFile instrumentation. Current retry job `154862211750` is in progress at Android SDK setup; no instrumentation result yet.
- [ ] Define and independently review an actual rollback-freshness anchor and recovery policy. HMAC + AtomicFile alone cannot distinguish an older valid snapshot; do not implement a fake local epoch counter or clear the replay journal.
- [ ] Implement bounded ACK outbox expiry/retention with versioned migration and crash/restart tests; retain receipt-driven exact ACK deletion.
- [ ] Only after the above security gates, implement isolated HUBSYNC2 pairing UI, then bind confirmed canonical identity to LAN/Relay and revocation/receipt attribution.
- [ ] Define explicit user-visible HUBSYNC1 pairing migration/coexistence; preserve legacy pairing and queued data.
- [ ] Complete physical two-device pairing, restart/lost-ACK/replay/revoke, LAN/Relay and mixed-version acceptance.

**Current CI evidence:** run `50142848511` build job passed Debug, persistent-signed Release, XML validation and JVM Unit Tests. Instrumentation remains pending. PR #4/#5 remain Draft; no merge or APK handoff.



## P4 — Floating Shelf visual closure: header, item card, group card — 2026-12-18

**Status: OPEN — source audit completed; implementation not yet started.** The settings preview/preset patch is separate and does not close this work.

### Confirmed current-source gaps
- Open shelf header in `ShelfController.kt` is still a plain horizontal row: HubSync title/count plus Groups, Notes, Settings, Close and overflow glyphs. Improve its hierarchy and spacing within the existing HubSync visual identity; no new silhouette, palette or ornament is approved.
- Item-card top row currently combines kind chip, pasted state, pin, delete and overflow actions. It lacks the approved distinct, visually tiered card-header treatment and spacing hierarchy.
- Group card currently combines a two-line title, chevron, optional code-file chip, pin/menu/delete actions, count chip, then a separate progress line and optional two-line note. This is crowded on narrow widths and does not yet match the compact first-approved grouping.
- Generic unnamed groups fall back to the same localized word ("مجموعة"/"Group"), so several unnamed groups can look duplicated. This must not be "fixed" by inventing unstable Group 1/2 labels.
- Category chips ("All"/"Links") are intentionally built in the category filter bar. The reported stray ALL/Links/garbled text beneath cards/groups must be traced to its actual view source; do not remove valid category filtering merely to hide a rendering artifact.

### Closed execution order and acceptance
1. **Header pass (first):** preserve the approved order Groups → My Notes → Settings → Close; retain overflow separately. Refine the current header's RTL alignment, spacing, title/count hierarchy and touch targets without introducing a new silhouette, palette or ornament. Maintain phone/tablet responsiveness and current actions; do not consume unnecessary workspace height.
2. **Item-card header pass (second):** give each card a clear title/action band with predictable RTL alignment; keep type/status metadata visually secondary; group pin/delete/more controls without overlap; keep the content preview and source/time metadata each on their own intentional single line where appropriate. All existing tap, long-press, pin, delete, paste, swipe and drag actions must remain unchanged.
3. **Group-card pass (third):** return to the first-approved compact hierarchy. One-line group title with ellipsis; one compact count/progress indicator; a restrained chevron; actions in a single non-overlapping action cluster; optional note preview one line only. Avoid a second metadata/footer line. Unnamed groups receive a neutral non-numbered fallback with a stable visual distinction; no generated Group 1/2 labels. Child cards remain independently interactive.
4. **Artifact cleanup (same visual pass):** trace and remove stray ALL/Links labels and malformed glyph/text fragments from card/group surfaces and footers while retaining the actual category filter controls. Ensure no raw IDs, debug strings, duplicated group labels or unintended footer text is rendered.
5. **Verification:** add deterministic view/policy tests for title truncation, one-line metadata, unnamed-group identity, action visibility/touch targets and child-card interaction; run exact-head Debug/Release + JVM CI; then inspect emulator screenshots/layout at compact phone and tablet widths. Physical target-device acceptance remains a separate evidence gate.

### Delivery sequencing
- The next UI implementation batch is the **header**, followed by item-card header, then group-card cleanup; these are sequential because they share layout and RTL width constraints.
- The three passes form one visual closure milestone and will be reported as complete only after exact-head CI and screenshot/layout review. No date-based promise is made before those gates; progress is tracked by these bounded passes.
- Keep PR #5 Draft. Do not merge, release, issue APK, change application ID/signing identity, or alter clipboard/group data behavior as part of the visual work.


### P4 — user correction and expanded card-content requirements — 2026-12-18

**Visual authority correction:** the user explicitly rejected the proposed black matte arch/canopy and gold edge. That treatment is NOT approved and must not be implemented. P4 is limited to improving the existing HubSync visual language and card hierarchy; do not invent a new header silhouette, palette, frame, or ornament.

**Additional item/group requirements:**
- Keep item-card content/action lists inside the card's own clipped bounds, including while expanded; no URL, label, icon, or action may paint outside the card/list frame.
- Render recognizable type-specific imagery/icons for actions and content (e.g. WhatsApp uses its WhatsApp mark; website/link uses a link/web mark; image, file, email and phone each use their matching visual). Use existing licensed/project assets where present; do not substitute a generic bullet for every type.
- Present each list entry as its own compact sub-card/tile so the overall card reads as an orderly collection, with consistent spacing, corner treatment, contrast and touch target.
- Long URLs must be constrained to the tile width and ellipsized/wrapped safely; opening happens through the tile action. Expanded lists must remain clipped/scroll within their parent card.
- Apply the same RTL/LTR and mirrored-layout rules to the outer card, inner tiles, icon/text order, action clusters and overflow handling. Test Arabic, English, mixed text, long URLs, narrow phone and tablet widths.
- Preserve all existing clipboard, group, paste, drag, swipe, pin, delete, privacy and sync behavior. UI-only change unless a separate reviewed requirement is raised.

**Closed sequence:** header hierarchy (without unapproved canopy) → item-card header and inner content tiles → group-card header and contained child/list tiles → artifact cleanup → exact-head CI and visual layout evidence. Do not mark complete from source edits alone.


### P4 implementation checkpoint — inline content actions

- [x] Add direct Call / WhatsApp actions beside detected phone values, plus Open link and Email actions beside their values in item cards.
- [x] Add a dedicated WhatsApp vector drawable from the Simple Icons project; localize its accessibility label.
- [x] Keep the action targets inside the existing clipped card content row; preserve the card's existing tap/long-press/drag behavior and all current menu callbacks.
- [ ] Exact-head Debug/Release + JVM CI and XML validation.
- [ ] Android instrumentation and compact-phone/tablet screenshot review; confirm RTL/LTR, long URLs, and action hit targets.

**Checkpoint:** source commits `7acf01e8669b428f8bfcf05f9b094ad84a3e00d6` (WhatsApp vector), `de835852f66f262155cbb8f29581816694cc307e` (inline actions), and `48627f51acae4c8906a17c4fcd5d79a2962c08fa` (localized accessibility label). This is source implementation only; no build/test/device pass is claimed yet.

- [x] Extend the same type marks to collapsed group preview rows; keep URL/phone/email values LTR while the row follows locale RTL/LTR.
- [ ] Re-run exact-head CI after the latest source changes; the earlier documentation-only workflow run was cancelled before build/tests and does not validate this source.

- [x] Keep the collapsed preview's phone glyph semantically neutral (telephone mark); the WhatsApp brand mark remains on the explicit WhatsApp action in the full item card.

- [x] Refine existing shelf header without adding a new visual silhouette: locale-aware control order (Groups, My Notes, Settings, Close, overflow), relative padding, and 40dp minimum touch targets.
- [x] Make group titles one line with ellipsis and use locale-aware leading/trailing alignment for group header content.
- [ ] Exact-head CI and visual verification remain required before P4 closure.


## 2026-12-18 — Header changes are experimental

All recent code changes that affect the shelf header or group header are **EXPERIMENTAL / NOT APPROVED** until the user reviews them on the target phone and tablet. This includes control ordering/placement, relative padding, minimum touch targets, accessibility descriptions, locale-driven direction/alignment, and the one-line group-title ellipsis behavior. Keep these changes isolated and easy to revert. If the visual or interaction result is not satisfactory, remove/revert this experimental header batch without disturbing unrelated shelf/content changes. Do not describe these header changes as approved or finalized. The existing header silhouette and visual identity remain unchanged; the rejected black arch/canopy concept remains prohibited.


### Exact-head CI failure and compile correction — 2026-12-18

- Workflow run `50220329963` failed in `:androidApp:compileDebugKotlin` at `ShelfController.kt` around lines 3161–3165: unresolved `R`, `minWidth`, and `minHeight`. XML validation had passed (37 resource XML files); signed Release build and JVM tests were skipped because Debug compilation failed. The instrumentation job was cancelled, so it provides no pass/fail evidence.
- Corrected source in commit `0d5e8289a371572cfb47932e2fcc723bad54a77c`: imported the app `R` class for the WhatsApp vector and replaced unsupported Kotlin view properties with `setMinimumWidth` / `setMinimumHeight`.
- The correction is source-only until a new workflow validates this exact commit. Do not claim build/test success or distribute an APK. Header refinements remain explicitly experimental.


### 2026-12-18 — User-requested shelf rollback and preset contrast

- [x] Remove the experimental inline action row from item cards; restore the original content layout.
- [x] Restore the previous collapsed-group preview marks and group header behavior; restore the pre-experiment shelf header layout. Grouping, storage, and existing interactions are unchanged.
- [x] Make preset-derived settings foreground colors contrast-safe against background, card, and secondary-card surfaces (WCAG targets: 4.5:1 text, 3:1 accent).
- [x] Add emulator instrumentation coverage for classic/ocean/graphite/aurora/frost/emerald/professional plus day mode.
- [ ] Exact-head CI completion and artifact verification for build 333.
- [ ] User visual confirmation on target phone/tablet; automated contrast tests do not replace device review.


## 2026-12-18 — Header order correction checkpoint

- [x] Re-read the approved shelf specification and current source before editing.
- [x] Confirmed the black arch/canopy proposal is rejected and absent from the implementation.
- [x] Corrected the open-shelf control insertion order to Groups → My Notes → Settings → Close → overflow; overflow remains a separate final control.
- [ ] Exact-head CI for source commit `d593f1c76209f372e5fc9cb0cad006a34b03c8d9`.
- [ ] Visual review at compact phone and tablet widths. This small order correction does not close the header visual pass or approve any new visual treatment.

### P4 — shelf management UX implementation checkpoint — 2026-12-18

- [x] Preserve locale-aware RTL/LTR direction in the in-frame management menu, its search field, menu rows, and naming dialog input/actions.
- [x] Convert item and group management from system PopupMenu overlays to the shelf's bounded in-frame menu surface so actions remain contained by the open shelf frame.
- [x] Expose Rename card and Rename group in their respective action menus; retain existing long-press rename affordances on the card-name/title surface and group title.
- [x] Add compact icon+label rows with 48dp minimum action height, icon tinting, two-line safe labels, and menu width capped to the shelf frame.
- [ ] Verify Android compilation, JVM tests, XML validation, and instrumentation on this exact branch head.
- [ ] Review screenshots on narrow RTL phone, LTR phone, and tablet; verify long labels/URLs, menu scrolling, and touch-target placement.

**Evidence boundary:** source changes are committed on `feat/shelf-ux-rtl-management-2026-12-18`. No CI run, emulator screenshot, or physical-device validation is claimed yet. The existing card/group long-press gestures remain intact; long-press rename is on the dedicated card title/name surface and group title to avoid stealing the card-wide long-press drag gesture.

### P4 — Mirror layout requirement — 2026-12-18

- [ ] Implement a true mirrored layout across Arabic RTL and English LTR for the shelf header, item cards, group cards, action clusters, menus, and naming dialog; changing locale must mirror spatial order/alignment, not only text gravity.
- [ ] Replace hard-coded physical LEFT/RIGHT and forced RTL placements in affected shelf surfaces with direction-aware START/END behavior where mirroring is intended.
- [ ] Preserve semantic direction for user content that must not mirror (URLs, email addresses, phone numbers, and Latin identifiers); keep those values readable LTR while their containing controls mirror.
- [ ] Verify both directions at compact phone and tablet widths, including drag handles, overflow/menu anchoring, expand/collapse, rename, and action hit targets.

**Acceptance rule:** Arabic and English layouts must be spatial mirrors of the same component hierarchy, while content semantics and interaction behavior remain unchanged. Locale-aware text alignment alone does not satisfy Mirror. This requirement is now part of the P4 UX scope; implementation and visual verification remain open.


### P4 — Mirror implementation checkpoint — 2026-12-18

- [x] Mirror the open shelf header, category strip, selection controls, undo bar, and group-header ordering from the app locale direction.
- [x] Mirror swipe-to-dismiss reveal placement and animation direction for RTL/LTR while preserving the same dismiss gesture and callback.
- [x] Mirror group containers and collapsed preview rows; keep URLs, email addresses, phone numbers, OTP values, and Latin identifiers readable LTR.
- [x] Use relative start/end padding in the mirrored shelf surfaces touched by this pass.
- [ ] Exact-head Android Debug/Release build, JVM tests, XML validation, and instrumentation.
- [ ] Screenshot review on compact RTL phone, LTR phone, and tablet; verify header/menu anchoring, card/group hierarchy, drag, expand/collapse, and action hit targets.

**Evidence boundary:** implementation commits b4d67b244819d8bef8cd7a8729839edfaf53f117 and 368562748568300b6f4a7d92cf9f0b8a8a495849 are on the PR #6 branch. This is not a verified visual or build pass. The floating-window screen gravity remains physical so saved edge docking/drag coordinates do not unexpectedly jump when locale changes; only the in-shelf layout and swipe affordance mirror.


### P4 — Mirror swipe callback compile correction — 2026-12-18

- [x] Remove a duplicate local `swipeTowardLeft` declaration in the swipe progress callback; the callback now uses the single locale-aware direction value calculated before configuring the reveal gradient and trash placement.
- [ ] Re-run exact-head Debug/Release, JVM tests, XML validation, and instrumentation.
- [ ] Complete RTL/LTR phone and tablet screenshot review.

**Evidence boundary:** correction committed as `8af1a9e23fc2576543c51e8564aec4b427a2b4f6` on PR #6. The prior workflow run was cancelled and predates this correction; no validation result is claimed for this commit.


### P4 — Prepared preset contrast correction — 2026-12-18

- [x] Raise the six dark preset panel/handle/menu opacity defaults so the intended dark surfaces remain stable over both light and dark host apps while retaining each preset's own hue and accent.
- [x] Resolve shelf, card, group, drop-state, and menu foregrounds against composited light and dark host backdrops instead of treating translucent colors as opaque RGB values.
- [x] Raise the small preset-preview card label target from 3:1 to 4.5:1.
- [x] Expand `PresetPaletteContrastTest` to check panel, card, menu, group, and secondary text across light/dark host backdrops for Classic, Ocean, Graphite, Aurora, Frost, Emerald, Professional, and Day.
- [ ] Exact-head CI and instrumentation result.
- [ ] Visual review of all six prepared presets plus Day on phone/tablet; confirm the increased opacity still matches the intended appearance.

**Evidence boundary:** source commits are on PR #6. Contrast tests are authored but not yet reported as executed; visual approval is still pending.


### P4 — Contrast surface-model refinement — 2026-12-18

- [x] Card contrast now evaluates the actual card gradient stops (highlight, fill, end fill, and lower shade) over both host extremes.
- [x] Group contrast now evaluates the same four gradient stops used by the rendered group container instead of a stale flat-fill approximation.
- [x] Instrumentation assertions now cover those rendered card/group stops in addition to panel and menu surfaces.
- [ ] CI must execute against the final PR head; the available run for the earlier contrast commit was cancelled by a later branch update, and no run is currently associated with the final head.
- [ ] Visual review remains open.

**Latest implementation commits:** `24d686c` (contrast surface calculation and preset opacity), `4453f01` (preview label target), `f66635c` (contrast tests), `07ceb48` (rendered card/group surface alignment), `101c490` (expanded rendered-stop assertions). The current branch head may include the subsequent roadmap checkpoint. No build/test success is claimed.


### P4 — Group contrast model correction — 2026-12-18

- [x] Correct group foreground resolution to composite text against the actual translucent solid group fill rendered by `buildGroup` (`0x1A` alpha), not a gradient that is not present in the UI.
- [x] Expand instrumentation coverage across seven representative group hues for every prepared preset and Day, over light and dark host backdrops.
- [ ] Exact-head CI, including Android instrumentation, must complete successfully.
- [ ] Visual review of group cards and all prepared presets remains open.

**Evidence boundary:** source commits `0b60905a7aecfece7d80865393e2f4e62a12bd8f` and `07b22f4284d389ea45e130efc747042d0a93d9d1`. Previous CI run was started before these commits and cannot validate them.


### P4 — Exact-head CI checkpoint — 2026-12-18

- [x] Exact PR-head commit `4d0e6c6e82b9daeba1357f639a6a80b93579ec08`: Android Debug build passed.
- [x] Exact PR-head commit: persistent-signed Release build passed.
- [x] Exact PR-head commit: JVM Unit Tests passed.
- [x] Exact PR-head commit: Android resource XML validation passed.
- [x] Build 333 Debug and Release artifacts uploaded by workflow run `50293449296`.
- [ ] Android API 34 instrumentation job remains in progress; do not close this gate until its final conclusion is successful.
- [ ] Visual review remains open: compact RTL phone, LTR phone, tablet; all presets plus Day.
- [ ] PR #6 remains Draft/Open; no merge or release approval implied.
