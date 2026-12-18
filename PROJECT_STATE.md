# HubSync — Project State

**Last updated:** 2026-12-17 13:02 EET  
**Repository:** https://github.com/Mohammedazizhedia/HubSync  
**Active branch:** `fix/sync-reconciliation-theme-2026-12-17`  
**Main branch:** untouched; no merge authorized.

## Identity and release checkpoints
- Application ID: `com.bfbai.superhub` — preserve.
- Current app version/build: `1.0.4 / 332`.
- Signing certificate SHA-256: `14:E5:C1:6F:81:0D:51:0B:51:34:00:DC:F2:7F:92:71:FB:55:90:AE:CE:57:8E:27:EE:1C:D5:4C:A2:9C:6A:34` — matches the established persistent signing identity.
- V1 Stable rollback: run `49368100804`, commit `008d8617bf8937ebcedb8ad157ca278b6a7a6461`.
- V2 last delivered: run `49847162889`, commit `10866f4941484cf4a8cdc1b7134e870f1c2f2fde`.
- Last successful cumulative candidate: run **756** `49849830213`, exact HEAD `3b78d03e0e62d6fd1918ca66fadc0257240a9a42`.
- Newer docs-only source head before this batch: `0ffd26fedbf2e98ed3a4e36cae9a55e6c36b7e31`; run 760 `49857373063` built Debug/Release successfully but unit-test dependency resolution failed because Maven Central returned the JUnit/Hamcrest JARs as unavailable (not a Kotlin compile/test assertion failure).
- Release artifact: `HubSync-v1.0.4-build332-release`, artifact ID `17024501201`, ZIP SHA-256 `f590e09a5b2fdf1ef4833dc1a49171558898e2b6655764c8ede1add4a8e8c4ac`.
- Debug artifact: `HubSync-v1.0.4-build332-debug`, artifact ID `17023053623`.
- Run 756 exact-head Debug, signed Release, Unit Tests, XML validation, APK naming and artifact uploads all passed.
- CI evidence: https://github.com/Mohammedazizhedia/HubSync/actions/runs/49849830213

## Active approved feedback batch — 2026-12-17

- Branch: `fix/sync-reconciliation-theme-2026-12-17`.
- Base: `0ffd26fedbf2e98ed3a4e36cae9a55e6c36b7e31`; tracking commits: `203d50da4097b8eb13daf35798455f7bef1b7afa`, `5fe7de0efc6af62a5c282b4263993e8baa34f1e0`.
- Scope and acceptance gates: `docs/FEEDBACK_BATCH_2026-12-17.md`.
- Priority order: (1) initial history union/backfill with privacy selection and tombstones, (2) image delivery and visible retry states, (3) QR pairing feedback/trust, (4) initial shelf theme resolution, (5) Settings preview/runtime parity audit and redesign, (6) defer card/group interaction redesign until core behavior passes.
- User clarified the shelf must start light when the app is in Day mode and must follow theme changes without a second toggle; also requested a professional Settings shelf preview and verification that every exposed setting reaches the live shelf.
- First source change: `6401728` adds explicit QR scanner result handling for successful HubSync codes, unrelated QR codes, cancellation, missing camera permission, and unreadable results. This is source-level feedback handling only; camera launch, real QR recognition, and end-to-end pairing remain unverified on devices.
- Preview inspection confirmed it is already placed outside the vertically scrolling settings content, so it remains fixed beneath the Settings header while the controls scroll below. The preview was previously a simplified mock and did not resolve text colors against the translucent/gradient panel and card surfaces. Commit `96cb914` updates preview text and labels using the same composited-surface contrast policy as the live shelf (4.5:1 normal text, 3:1 labels/icons). This improves the preview only; it does not yet provide a separate draft/Apply/Cancel workflow.
- User specifically asked to retain the ready-made Appearance presets while correcting contrast over translucent/light backgrounds. The updated acceptance criteria are in `docs/FEEDBACK_BATCH_2026-12-17.md`; preset-by-preset device verification and staged apply/cancel are still pending.
- No APK, physical-device verification, release, or merge is claimed. V1 and V2 release checkpoints remain unchanged.

## Latest implemented feedback
- Cards use the organized group-like treatment and a card-type-specific overflow menu.
- Text card label is replaced by `Add name` / `إضافة اسم`; long-press opens the naming dialog.
- Naming dialog compacted and given a stronger layered 3D surface.
- Group header: title at far right, item count at far left; progress row remains below; old footer count removed.
- Group background/header/progress/note surfaces toggle expansion; child card interactions remain separate.
- Card and group surfaces have stronger layered gradients, strokes, elevation and translationZ.
- Latest commit `3b78d03` explicitly restores RTL header order.

## Verification boundary
- Hosted CI/build/tests passed at exact HEAD.
- Release signing fingerprint matches the established persistent key.
- **Not yet device-verified:** actual 3D appearance, tablet layout/order, naming-dialog fit, group tap target, and every card-menu action. User must install and visually/behaviorally validate.
- Build success does not mean user acceptance or physical-device verification.

## Non-negotiable constraints
- Preserve app ID, signing identity, user data, preference keys, History, groups, notes, clipboard privacy and sync identity.
- Never log or commit private clipboard contents.
- Never uninstall or clear app data as a routine validation step.
- Keep V1 Stable immutable as rollback.
- Do not merge to `main` without explicit approval.
- Do not claim device verification without user evidence.

## Next bounded phase
1. User installs the Release artifact from run 756 and checks the corrected header, card menus, Add name dialog, group tap behavior and visible 3D styling.
2. Collect only concrete failures; fix them on this branch with focused tests.
3. Run exact-head CI after fixes.
4. Update release history and propose merge only after user acceptance.


## QR and Sync closure audit — 2026-12-17

Latest source inspection confirms the following; this is an implementation audit, not a device test:

- QR pairing uses the compatible `HUBSYNC1:` payload. The first device creates and persists a 32-byte secret, enables sync and restarts transports; the second scans or manually enters the code, validates it, persists it through Keystore, enables sync and restarts transports. The scanner now reports recognized HubSync payloads, unrelated QR, cancellation, camera permission denial and unreadable scans. **Still unverified:** camera activity launch, successful optical scan, two-sided pairing, relay reachability and message exchange on real devices.
- Live history sync intentionally baselines all entries present when the watcher starts. It only auto-sends new captures that passed capture-time privacy checks. This explains why pre-existing device histories do not converge just by pairing.
- The legacy backfill ledger and durable outbox acknowledgement hook exist, but source inspection found no user-facing selection/review flow and no public enqueue path that actually emits selected legacy rows. The ledger is therefore scaffolding, not a completed backfill feature.
- `HistoryRepository.addRemoteTextAndAwait` and `addImageAndAwait` create ordinary remote entries; they do not preserve the original legacy timestamp/group/pin metadata. A safe legacy merge needs a dedicated import path with stable identity, original metadata, tombstone precedence and durable idempotency.
- Image auto-sync currently drops files above 4 MiB with a diagnostic log and no user-visible failure state. There is no visible per-image pending/transferring/received/failed/retry surface. Incoming images are durably inserted before acknowledgement, but the complete user-observable delivery/retry contract is not closed.

### Remaining hard closure gates
1. Implement selected legacy-history reconciliation: exchange peer manifests, identify missing stable identities, show explicit per-item selection and counts, preserve timestamp/group/pin/source/image metadata, apply tombstones, and make retries idempotent. No blanket auto-upload.
2. Add visible image transfer states and a retryable size/transport policy; never silently skip unsupported/oversize files.
3. Complete QR two-device validation and a real text/image sync round trip; confirm both sides show paired/connected state and failures are actionable.
4. Add deterministic tests for the import/union/tombstone/idempotency and image status paths, then run exact-HEAD CI.
5. Only after those gates pass, prepare a clean review PR. Keep `main` untouched until explicit approval.


## Image sync size policy — 2026-12-17

- User approved a configurable maximum image size in Sync settings, with a conservative default and explicit opt-in for larger images.
- Requirement documented in `docs/IMAGE_SYNC_SIZE_POLICY.md`; roadmap gate added to `ROADMAP.md`.
- Planned presets: 4 MiB Light, 5 MiB recommended default after chunk-transfer verification, 10 MiB, and 25 MiB large mode.
- **Not implemented yet:** current sender/receiver still enforce 4 MiB; no larger limit is exposed as functional. Do not raise the limit before bounded chunk streaming, durable resume, SHA-256 verification, receiver enforcement, visible failure/retry states, and automated/device tests are complete.
- Resource safeguards required: one bounded image worker initially, disk-backed chunk assembly, no whole-image RAM buffering, text sync unaffected, and stale partial-transfer cleanup.


## Multi-image batch requirement — 2026-12-17

User clarified that selecting multiple images (including batches of 20) must create one batch job, not 20 parallel sends. The queue is sequential (one active image transfer initially). The size limit applies per image, not to the aggregate batch size. Before sending the first item, preflight the entire selection; if any image exceeds the configured cap, pause the whole batch and show the exact files/sizes with an explicit one-time batch allowance or persistent setting change. Never silently omit an image or send only the smaller subset. Persist order/progress, resume after process/network interruption, retry without duplicates, and report completed/pending/confirmed-skipped items. See `docs/IMAGE_SYNC_SIZE_POLICY.md`.

**Status:** requirement documented only; no batch queue, preflight UI, sequential worker, or chunk transfer is claimed implemented yet.


### Image batch transport source audit — 2026-12-17

- Confirmed in active source: watcher starts one image coroutine per eligible item; `sendImage` uses whole-file `readBytes()`; files above 4 MiB are only logged and skipped.
- `dispatch()` is fire-and-forget: durable outbox enqueue and Relay publication run asynchronously. A mutex around the file read alone would not enforce “wait for confirmed delivery, then send next”.
- The current receiver handles a single complete image envelope; there is no chunk assembly/resume protocol or durable per-image receipt state for a multi-image batch.
- The batch requirement and implementation sequence are now recorded in `docs/IMAGE_SYNC_SIZE_POLICY.md`.
- **Implementation status remains OPEN:** no larger size cap exposed, no sequential acknowledged batch queue, no preflight UI, and no chunked transfer claimed. Existing 4 MiB ceiling remains unchanged. No build, device test, or merge is claimed for this audit.


### Multi-image entry-point trace — 2026-12-17

- Confirmed actual entry point: `ShareReceiverActivity`, registered for `ACTION_SEND` and `ACTION_SEND_MULTIPLE` image shares in `AndroidManifest.xml`.
- `ACTION_SEND_MULTIPLE` currently extracts the URI list but starts one raw thread per URI; each completion calls fire-and-forget `HistoryRepository.addImage`. This is neither ordered batch intake nor whole-batch preflight.
- The history watcher starts an independent image coroutine per eligible item. The 4 MiB skip and whole-file `readBytes()` remain in `SyncManager.sendImage`.
- `ImageStore.saveFromUri` does use bounded 64 KiB copying into app-private storage, with a separate 50 MiB import ceiling. This does not remove the sync-side 4 MiB ceiling.
- Existing transport primitives are more capable than the first audit summary: durable encrypted outbox exists; LAN sender supports recipient ACK; Relay has an authenticated receipt topic/poller and marks outbox messages delivered on a matching receipt. Nevertheless, `dispatch()` is asynchronous and starts LAN/Relay independently. The batch worker needs an explicit completion contract across the enabled routes before it can advance.
- **Next code boundary:** make `ShareReceiverActivity` own the whole selected batch, stage and preflight every URI, then pass the approved ordered set to a durable single-worker scheduler. Avoid the ordinary per-item watcher path for batch imports until the scheduler owns dispatch. No code implementation or device validation is claimed yet.


### Recipient ACK aggregation gate — 2026-12-17

A deeper transport audit found that current `DELIVERED` is not proof that every intended device received a message: LAN starts one sender loop per discovered peer but the first ACK can transition the shared outbox record to terminal; Relay likewise marks it delivered on the first authenticated recipient receipt. With LAN and Relay enabled, both routes run independently and no durable intended-recipient set is tracked. The batch queue therefore needs a per-batch recipient policy and durable per-recipient ACK ledger before it may advance. No code or delivery guarantee is claimed for this gate yet.


### Durable recipient delivery policy decision — 2026-12-17

- Defined the batch recipient policy in `docs/RECIPIENT_DELIVERY_LEDGER_SPEC.md`: snapshot every currently paired/trusted device when the batch is approved; use stable device IDs; deduplicate LAN and Relay receipts by recipient identity.
- A message is COMPLETE only after every recipient in that snapshot has durably acknowledged. Offline recipients remain pending; newly paired devices are not silently added. Explicit user removal/cancellation must be visible as a partial result.
- This is a specification/decision only. The current first-ACK Outbox transition remains unchanged and unsafe for multi-recipient batch advancement. No source implementation, APK, device test, release, or merge is claimed.
- Next implementation slice: add atomic recipient ledger and tests, then wire LAN peer-ID ACKs and Relay receipts before building the sequential image worker.


### Stable device identity migration gate — 2026-12-17

A further source audit found that the pairing trust roster uses 128-bit public-key-derived device IDs (32 lowercase hex chars), while current sync transport still uses random 32-bit IDs (8 lowercase hex chars). DNS-SD advertises the short ID; message IDs and Relay receipt v1 are also bound to it. The LAN peer roster therefore cannot yet be safely reconciled with `TrustedDeviceStore` recipient snapshots. Do not create the recipient ledger by mixing these namespaces. See `docs/STABLE_DEVICE_IDENTITY_MIGRATION.md`.

**Next required implementation order:** authenticated legacy-to-canonical identity bridge and versioned message/receipt compatibility; then per-peer LAN ACK identity; then durable recipient ledger; then sequential image queue. Existing queued legacy outbox records must remain parseable/retryable. No identity/wire code changed; no APK/device validation/release/merge claimed.


## 2026-12-17 — active pairing path audit

The latest source audit confirms that the currently exposed pairing workflow is still HUBSYNC1 end to end: `SyncContent` creates a shared secret through `SyncPrefs.newSecret()`, displays the `HUBSYNC1:` pairing code/QR, and the receiving device applies it through `SyncPrefs.applyPairingCode()`. The scanner accepts only HUBSYNC1. `PairingActivity` simply hosts this existing SyncContent workflow.

The HUBSYNC2 handshake, `PairingTrustEnrollmentCoordinator`, Keystore identity store, and authenticated `TrustedDeviceStore` are not called by the active UI. The coordinator explicitly documents that it is not wired to UI or transport activation. These are isolated protocol foundations, not an active trusted-pairing feature.

**Blocking decision for implementation:** preserve existing HUBSYNC1 sync without silently upgrading it. Introduce a distinct HUBSYNC2 pairing journey with mutual signed confirmation, independent fingerprint comparison, explicit approval on both devices, and durable trust before using canonical 32-character identities for recipient-specific ACKs. Legacy 8-character IDs must never be truncated, guessed, or treated as authenticated v2 identities.

No application source was changed in this checkpoint. No build, tests, APK, device verification, or merge is claimed. The detailed audit and migration gates are recorded in `docs/STABLE_DEVICE_IDENTITY_MIGRATION.md`.


## HUBSYNC2 source gap audit — 2026-12-17

- Confirmed the branch already contains HUBSYNC2 identity, handshake, Keystore, session registry, persistent replay journal, trusted roster, enrollment coordinator, and JVM/Android instrumentation tests. Historical commits verified: `65bec4d08a12499bb55215a743afc63bdea6c8f1`, `642a18ff1300f53aeb1e64d633eb4fa3725eccf4`, `5bd56cfcf841129266c5a8918d85e125c6a22ca3`.
- Current UI remains HUBSYNC1 and does not call the HUBSYNC2 coordinator or identity/trust stores.
- New source-review blockers: (1) three-message handshake has no final authenticated responder-approval acknowledgement to the initiator; local initiator roster enrollment currently precedes responder approval and must not be treated as mutual trust, (2) persistent replay journal evicts oldest IDs after 256 entries, allowing old invitation IDs to become admissible again because invitations have no authenticated expiry, (3) Android Keystore/AtomicFile tests are instrumentation tests and are not covered by JVM unit-test success, (4) canonical 32-character identity is not bridged to legacy 8-character transport identity.
- Detailed evidence and closed implementation order: `docs/HUBSYNC2_SOURCE_GAP_AUDIT_2026-12-17.md`.
- Source audit only: no app source edits, tests executed, APK, physical-device validation, release, or merge in this checkpoint.


## HUBSYNC2 replay journal hardening — 2026-12-17

- Source fix: `ceb0fe1956063e0af6a4cb52d7c1fb5a1fe88007`. The persistent HMAC-authenticated replay journal no longer evicts old session IDs at 256 entries. It rejects new session IDs at capacity, retaining all prior IDs and failing closed.
- Regression test: `a5bdfbf21c19c3ccccfb21741a651766cd556028`. Updated Android instrumentation test verifies 256 IDs remain persisted and ID 257 is rejected; prior IDs cannot be registered again.
- This intentionally creates a hard lifetime capacity of 256 invitation IDs until a separately reviewed authenticated expiry/epoch/reset mechanism is designed. No automatic journal clearing or HMAC-key rotation is allowed.
- **Verification boundary:** source/test commits confirmed; no Gradle/JVM execution, Android instrumentation, APK, physical-device validation, release, or merge claimed.


## HUBSYNC2 replay epoch and mutual-trust design — 2026-12-17

- Clarified the existing 256 limit: one app installation can currently persist at most 256 accepted HUBSYNC2 invitation IDs across all peers/roles for its lifetime. It is not a device, image, or transfer limit. At capacity, new invitations fail closed; old IDs are never evicted.
- Added `docs/HUBSYNC2_MUTUAL_TRUST_AND_REPLAY_EPOCH_DESIGN_2026-12-17.md`: signed expiring invitation, per-initiator monotonic epoch/high-water mark, bounded 256-ID replay set per identity/epoch, crash-safe epoch transition, explicit pending/mutual trust states, responder-signed approval ACK, and idempotent recovery.
- Linked the design from `docs/HUBSYNC2_SOURCE_GAP_AUDIT_2026-12-17.md` and added its closed implementation/test sequence to `ROADMAP.md`.
- **Status:** documentation/design only. Protocol-v3 code, epoch storage, coordinator changes, tests, CI, APK, physical-device validation, release, and merge remain unstarted/unverified. HUBSYNC1 and `main` remain untouched.


### HUBSYNC3 approval acknowledgement primitive — 2026-12-17

- Added `PairingApprovalAcknowledgementProtocol.kt`: a distinct `HUBSYNC3-ACK:` wire message, responder ECDSA signature, and SHA-256 binding to the exact existing signed confirmation plus both canonical device identities and the handshake challenge.
- Added `PairingApprovalAcknowledgementProtocolTest.kt` covering valid round-trip, confirmation/challenge/digest tampering, wrong responder key, malformed/non-canonical code, and oversized signatures.
- This primitive is intentionally isolated: no coordinator calls it yet; no durable ACK outbox/retry, pending/confirmed roster state, invitation expiry/epoch, or transport gate is implemented.
- **Verification:** GitHub source/test writes confirmed; tests and Android compilation have not been run. No APK/device validation/release/merge.


## HUBSYNC2 coordinator and roster inspection — 2026-12-17

- Confirmed the initiator currently persists the responder into the confirmed `TrustedDeviceStore` before the responder's independent approval. The session registry then consumes the initiator session immediately after that persistence callback.
- The roster format (`HSTRUST1`, format 1) has no Pending state. Pending approval must use a separate authenticated store/state path; do not expose pending peers through `listTrusted` or `isTrusted`, and do not silently change the existing roster format.
- The Android coordinator instrumentation test currently asserts the premature initiator trust behavior and must be rewritten to prove the initiator remains ineligible until it verifies the responder's signed ACK.
- The inspected `SyncManager.kt` still uses legacy `SyncPrefs.deviceId` for message/DNS-SD/Relay identity; no HUBSYNC2 coordinator or trusted-roster wiring was found in that file. Transport integration remains blocked behind canonical identity migration.
- Added detailed evidence and next safe implementation boundary to `docs/HUBSYNC2_SOURCE_GAP_AUDIT_2026-12-17.md`.
- **Verification:** source inspection and documentation only. No code changes, test execution, Android build, APK, device validation, release, or merge.


## HUBSYNC2 atomic trust persistence gate — 2026-12-17

- Confirmed a separate pending/ACK file beside the existing HSTRUST1 roster cannot satisfy the required atomic guarantee for responder approval + exact ACK retry.
- Design now requires a versioned authenticated repository with separate confirmed and pending/outbox namespaces; only confirmed peers are returned by `listTrusted`/`isTrusted`.
- HSTRUST1 migration must preserve existing confirmed records and fail closed on missing key/corruption. Initiator transcript promotion and responder peer+ACK persistence must each be one AtomicFile transaction.
- Detailed API, transitions, bounds, migration, and crash/retry acceptance tests are in section F of `docs/HUBSYNC2_MUTUAL_TRUST_AND_REPLAY_EPOCH_DESIGN_2026-12-17.md`.
- **Verification:** design/documentation only; no source edits, tests, build, APK, device validation, release, or merge.


## HUBSYNC2 production roster consumer enumeration — 2026-12-17

- Re-scanned the complete Android Kotlin/Java source/test path set at branch HEAD `48f4ecaa0241d8b796abcb638abe07ec8633782a` (35 paths). Within production Android code, `TrustedDeviceStore` is consumed only by `PairingTrustEnrollmentCoordinator`; no additional roster consumers were found.
- Confirmed current public-to-package API boundary: `approvePeer`, `listTrusted`, `isTrusted`, `revokePeer`. Keep the confirmed-only semantics of `listTrusted`/`isTrusted` intact during migration.
- Coordinator still prematurely persists initiator-side trust; responder approval has no durable exact-ACK outbox; isolated ACK primitive is not wired. Existing coordinator Android test still asserts the unsafe early-trust behavior.
- Next: implement and test the single authenticated HSTRUST1-compatible state repository before coordinator rewiring. Inspection only; no source edits/tests/build/APK/device validation/release/merge.


## HUBSYNC2 fail-closed trust gate — 2026-12-17

- Branch: `fix/sync-reconciliation-theme-2026-12-17`.
- Safety correction: `a47070305a425a0dafe5aab886217f54f0a76329` changes the coordinator so initiator fingerprint approval may produce the signed confirmation but does not persist the responder as trusted or consume the initiator session. Responder-side approval is also blocked from writing the confirmed roster until the final signed ACK and atomic durable ACK-outbox contract are integrated.
- Regression expectations: `41ae448f52ffad3c157293f936e8199c33ed0195` (JVM) and `359d69e4a8ae07e6e06e20df3bf692d104b26280` (Android instrumentation) assert that the three-message handshake alone enrolls neither peer.
- Replay fixture correction: `becac15386d0185d8a472d277cfb1c9de561e4e7` removes test-only eviction and checks fail-closed capacity at 256 IDs.
- **Important:** this is a protective gate, not completion of mutual pairing. The authenticated pending/confirmed/outbox repository, HSTRUST1 migration, durable ACK retry, initiator ACK verification/promotion, invitation expiry/epoch, UI/transport wiring and device validation remain open.
- CI workflow currently listens to pushes only on `main` and `rebuild/**`; this `fix/**` branch does not trigger push CI. No workflow run or test execution is claimed. Open a draft PR to `main` only to trigger PR validation; do not merge without approval.
- No APK, release, main merge, package ID change or signing-key change.

## 2026-12-17 — Exact-head CI recovery: Build 332 candidate

- Fixed the Kotlin compilation error in `SettingsActivity.kt` by restoring the local alpha-byte compositing helper used by the shelf preview. Commit: `c6f1f7f836fcf5a51d5e901189711662a0ac046e`.
- Exact-head GitHub Actions run `50075059198` completed successfully: 36 Android/resource XML files validated; Debug APK and persistent-signed Release APK built; `:androidApp:testDebugUnitTest` passed; both artifacts uploaded.
- Release artifact `HubSync-v1.0.4-build332-release` (ID `17127650405`, SHA-256 `31ace8cdaf914fad37164de4e6d2f5d510e2cfdac06cec6faf63f569cc8ff0cb`); Debug artifact `HubSync-v1.0.4-build332-debug` (ID `17125724997`, SHA-256 `562bd66bbc1db06f6e659303508b5cc0fa194c29e13dfe6e858685f902f2daf9`).
- Release certificate fingerprint verified against the established persistent key: `14:E5:C1:6F:81:0D:51:0B:51:34:00:DC:F2:7F:92:71:FB:55:90:AE:CE:57:8E:27:EE:1C:D5:4C:A2:9C:6A:34`.
- Build remains version `1.0.4`, build `332`; no version increment. Artifacts are CI candidates, not device-validated release deliverables. Android instrumentation and physical two-device validation remain open.
- PR #4 remains draft and unmerged. `main`, package ID, and signing identity remain unchanged.



## HUBSYNC2 mutual-trust checkpoint — 2026-12-17 (late evening EET)

- Active security branch: `fix/atomic-mutual-trust-store-2026-12-17`; current docs/source head at handover: `4e7370b77fe5d10b5f4ab4e264a1436e21f1d12e`. PR #5 remains Draft; PR #4 and PR #1 remain Draft; main is untouched.
- PR #5 Release build succeeded. Android Keystore/AtomicFile instrumentation job was cancelled before emulator setup completed; a targeted retry is now queued/in progress. No Android instrumentation pass is claimed.
- Updated `docs/HUBSYNC2_SOURCE_GAP_AUDIT_2026-12-17.md` and `docs/HUBSYNC2_MUTUAL_TRUST_AND_REPLAY_EPOCH_DESIGN_2026-12-17.md` against the PR #5 source. These are the current security handover documents.
- Verified PR #5 contains authenticated atomic mutual-trust state, pending transcript recovery, exact signed responder ACK persistence/retry, and signed ACK-delivery receipt validation before exact-ACK removal.
- Replay journal remains no-eviction and HMAC-authenticated, but HMAC does not prevent restoring an older valid file. No rollback-resistant epoch/high-water anchor exists.
- Active pairing UI and `SyncManager` remain HUBSYNC1-only. Legacy backfill ledger is for explicitly selected history/content items, not HUBSYNC1 pairing identity migration.
- Remaining order: (1) pass exact-source Android instrumentation; (2) design/review rollback-resistant replay epoch; (3) integrate HUBSYNC2 pairing UI; (4) integrate canonical identity and mutual trust into LAN/Relay; (5) explicit legacy pairing coexistence/migration; (6) two-device acceptance.
- No merge, release, APK handoff, package-ID change, signing-key change, or physical-device validation is claimed.

## 2026-12-18 — HUBSYNC2 verification and remaining gates

- PR #5 head observed: `62dc24fe0d50b9980c4214086f43c655929981f1`. The six commits after source checkpoint `c7d6f9e8832a6558997167d83b7b722ccda6851c` are documentation-only; GitHub compare confirms no application source changed after the CI-tested source.
- Workflow run `50142848511`: Android Release/Debug build, resource validation, and `:androidApp:testDebugUnitTest` passed. Instrumentation retry job `154862211750` is currently in progress during Android SDK setup; emulator installation and instrumentation have not started. The prior retry was cancelled before Gradle/tests. No instrumentation pass is claimed.
- Re-audited current source: `SyncUi.kt` QR/manual entry and `SyncManager.kt` still use HUBSYNC1; no HUBSYNC2 pairing/transport path is enabled. Existing coordinator/repository/ACK receipt primitives are present; do not rebuild them.
- Remaining blockers are unchanged: defensible anti-rollback freshness anchor/recovery, bounded ACK outbox expiry/retention, isolated HUBSYNC2 UI and end-to-end LAN/Relay identity integration, explicit HUBSYNC1 identity migration/coexistence, and physical two-device acceptance.
- Anti-rollback constraint: Keystore HMAC + AtomicFile cannot detect restoration of an older valid snapshot. No software-only offline counter is claimed. Any future design must explicitly choose a trusted external witness/online authority or a user-confirmed re-pair/recovery policy and document offline limitations before code changes.
- PR #4/#5 remain Draft. No merge, APK delivery, release, package ID change, or signing-key change.
