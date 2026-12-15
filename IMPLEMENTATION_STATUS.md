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

## Clipboard poll retry suppression and safe reason codes — 2026-12-14

- Fixed the confirmed poll-loop defect: a rejected snapshot has no text/URI, so the old duplicate guard retried the same timestamp every 1.5 seconds whenever a prior captured text existed.
- Added a separate in-memory rejected-snapshot timestamp marker. Repeated rejected snapshots at that timestamp are suppressed, while a distinct text payload that reuses the same platform timestamp is still eligible for the serialized capture queue.
- Classified rejected snapshots using fixed reason codes (sensitive, unsupported MIME, text unavailable, image unavailable). Diagnostics never include clipboard content or provider-supplied text.
- Added four JVM policy tests covering repeated rejected snapshots, timestamp reuse with different text, duplicate captured text, and changed timestamps.
- Validation: source/test changes authored and reviewed against the current branch. Gradle/JVM execution, CI, rapid-copy burst tests, and physical-device verification are still pending; Batch A remains open.

## Preserve Relay publication across concurrent LAN fallback — 2026-12-13

- Fixed a state-machine race: a concurrent LAN failure can reset an outbox record from IN_FLIGHT to PENDING while a Relay HTTP request that was already accepted is completing.
- PENDING now permits transition to PUBLISHED_TO_RELAY, so the confirmed broker publication is not lost from durable state and needlessly re-published after restart. This still does not mark recipient delivery; only a matching LAN ACK or authenticated Relay receipt reaches DELIVERED.
- Added a JVM policy regression assertion for the delayed Relay completion after LAN fallback.
- Source-level change and test authored; Gradle/JVM execution, CI, and device validation remain pending.

## Bounded Relay event stream lines — 2026-12-13

- Replaced unbounded `BufferedReader.readLine()` calls in both the ordinary Relay event poller and the authenticated receipt poller.
- Ordinary event lines are capped at 8,000,000 characters, covering the current 4 MiB maximum image envelope after Base64 expansion and ntfy JSON framing. Receipt events use a separate 64 KiB cap.
- Oversized lines are drained without retaining their content, then discarded so later events on the same stream can still be processed. The event cursor is not advanced for the discarded line itself.
- Added JVM tests for exact-boundary CRLF handling, oversized-line draining/following-event recovery, and unterminated final lines. Tests are authored, not executed.
- Source-level verification only; Gradle/CI/device verification remains pending.

## Strict outbox journal text decoding — 2026-12-13

- Bounded journal reads now decode UTF-8 with malformed/unmappable input set to `REPORT`; invalid byte sequences fail closed rather than being silently replaced with U+FFFD and potentially changing opaque message IDs or metadata.
- Extended the bounded-reader JVM test with malformed UTF-8 input. Tests are authored, not executed.

## Sync start idempotence — 2026-12-13

- `SyncManager.start()` now returns before replacing `outboxStore` when the manager is already running. Previously a repeated start call could swap in a fresh store instance while active transport jobs still held/used the previous instance, creating competing in-memory journal snapshots despite the shared process lock.
- Source-level review only; no concurrency instrumentation or runtime test was run.

## Outbox recovery retry safety and bounded journal parsing (2026-12-13)

- Recovery now builds and repairs a local snapshot, persists any BLOCKED repair, and only then replaces the in-memory record list. A failed recovery-journal write can be retried on the same store instance without appending duplicate records.
- Journal reads are capped at 512 KiB before JSON parsing, preventing an oversized/corrupt metadata file from causing unbounded allocation during recovery.
- Added a JVM regression test for bounded journal reads. Recovery retry staging received source-level verification; no Android store fault-injection test was run.
- Validation: source-level only; JVM tests authored but not executed. Gradle/CI/device verification pending.

## Outbox payload length corruption handling (2026-12-13)

- `readPayload` now distinguishes a completed bounded read whose byte count disagrees with the journal from transient file I/O exceptions. A length mismatch durably transitions the record to `BLOCKED`, preserving the payload file and journal reference for diagnosis instead of leaving it retryable forever or treating it as delivered.
- Transient open/read exceptions remain retryable and do not force a permanent BLOCKED state.
- Added a JVM policy regression test asserting that the mismatch transition preserves payload identity/length and never marks the message delivered.
- Validation: source-level only; test authored but not executed. Gradle/CI/device verification pending.

## Outbox journal payload ownership validation (2026-12-13)

- Recovery now rejects a journal containing two distinct message records that claim the same payload filename. Without this invariant, completing or discarding one record could delete the payload still referenced by another record.
- The journal parser fails closed before mutating the in-memory queue or running orphan cleanup, preserving payload files for diagnosis/recovery.
- Added a JVM regression test for unique payload ownership.
- Validation: source-level review only; the new test is authored but not executed. Gradle/CI/device validation remains pending.

## Bounded clipboard image import and thumbnail decoding (2026-12-13)

- ImageStore now caps imported clipboard image streams at 50 MiB, validates decoded raster dimensions even when the content provider claims an `image/*` MIME type, and rejects invalid or greater-than-100-megapixel images before retaining them.
- Temporary image filenames now use `File.createTempFile` to avoid timestamp/random-name collisions.
- Thumbnail sampling now considers the longest image dimension, preventing very wide or tall images from being decoded at full resolution when a small preview is requested.
- Added local JVM regression tests for byte-limit enforcement, image pixel bounds, and longest-edge thumbnail sampling.
- Validation: source/test review only; Gradle build and test execution remain pending due to the previously documented GitHub-hosted runner allocation failure.

## Clipboard image durability hand-off (2026-12-13)

- Fixed a queue-ordering gap in image capture: the service previously released the clipboard queue after calling the fire-and-forget `HistoryRepository.addImage()`, before the repository confirmed its history snapshot was durable.
- Image capture now awaits `addImageAndAwait()` on the worker thread and retries transient `RetryRetained` persistence outcomes up to three attempts before releasing the queue. A repository-owned retained image is not deleted when durability remains unconfirmed.
- The capture completion callback now reports failure when durable persistence cannot be confirmed, allowing the existing direct-capture retry path to run.
- Validation: source-level review only. No Gradle build, automated test, CI runner, or device verification is claimed.

## Trusted-device key snapshot validation (2026-12-13)

- Closed a mutable-input time-of-check/time-of-use gap in TrustedDeviceStore.approvePeer: it now copies caller-owned public-key bytes immediately and validates, compares, and persists that same immutable-for-the-call snapshot.
- Added AndroidJUnit4 coverage that mutates the caller's original key array after approval and verifies the authenticated stored key and trust check remain unchanged.
- Validation: source-level review only; instrumentation test is authored but not executed. Gradle/CI/device validation remains pending.

## Trusted-device roster same-process concurrency guard (2026-12-13)

- Applied the same cross-instance review to the authenticated trust roster: per-object synchronization did not serialize multiple TrustedDeviceStore instances sharing the same AtomicFile.
- Added a shared process-wide lock around roster reads, approvals, revocations, and trust checks so concurrent approvals cannot silently overwrite one another.
- Added AndroidJUnit4 coverage that approves 16 distinct peer identities concurrently through two store instances and verifies the complete roster after reload.
- Validation: source/test review only; instrumentation test is authored but not executed. The guard covers this app process, not independent processes. Gradle/CI/device validation remains pending.

## HUBSYNC2 replay journal same-process concurrency guard (2026-12-13)

- Review found that method-level synchronization was scoped to each journal instance. Two coordinators using separate instances against the same AtomicFile could interleave read-modify-write operations and lose a reserved session ID.
- Replaced instance-only locking with a shared process-wide lock around journal reads and writes, serializing all journal instances in this app process while preserving fail-closed parsing and the 256-ID rolling bound.
- Added AndroidJUnit4 coverage that concurrently reserves distinct IDs through two journal instances and verifies that every successful reservation remains persisted.
- Validation: source and test changes reviewed; instrumentation test is authored but not executed. This is an in-process guard, not a cross-process file-locking guarantee. Gradle/CI/device validation remains pending.

## 2026-12-13 — Floating Shelf category filter usability
- Increased the category strip from 42dp to 48dp to accommodate more reliable 40dp filter-chip touch targets.
- Added 56dp minimum chip width, centered labels, localized content descriptions with category counts/selected state, and focusability.
- Preserved all six category keys, persisted selection, filter predicates, and existing render/scroll behavior.
- Validation: source-level review only. The latest GitHub Actions run (#291) failed before exposing any job steps or logs; no Gradle/build/test result is available.

## 2026-12-13 — Floating Shelf action accessibility and touch targets
- Increased the minimum touch target for item and group pin/unpin and delete controls to 40dp, while centering the glyphs for more consistent alignment.
- Added localized content descriptions and keyboard/screen-reader focusability for these four action controls.
- Existing click handlers and repository operations are unchanged; grouping, pinning, deletion, drag/drop, and paste flows were not rewritten.
- Validation: source-level review only. No successful Gradle build, automated test, or physical-device interaction test is claimed.

## 2026-12-13 — History screen usability pass
- Tightened the History screen's horizontal gutters, card padding, search field height, and list spacing to expose more saved content on phone and tablet displays without changing item ordering or actions.
- Added a live visible-results/total-items indicator beneath the existing quick filters; search, six filter modes, pinning, copy/share, delete, and clear-history behavior remain on their existing code paths.
- Validation: source-level patch review only. Gradle compilation, automated tests, and device rendering have not been run; the known GitHub Actions runner-allocation failure remains unresolved.

## Replay registry state semantics correction (2026-12-13)

- Corrected the distinction between an ID recorded durably as "seen" and an in-memory session that has actually been completed, cancelled, or expired.
- A successfully registered invitation is now pending, not reported as consumed; the durable journal still prevents that invitation from being re-registered after process restart.
- Validate the registry clock before writing the journal so an invalid clock does not burn a session ID without creating pending state.
- Added a regression assertion for the pending-versus-consumed distinction. Execution remains pending.

## Android replay journal instrumentation coverage (2026-12-13)

- Added AndroidJUnit4 instrumentation coverage for the real `AndroidPairingSessionReplayJournal` implementation, not only the in-memory registry fake.
- Covered persistence across journal instances, duplicate rejection, malformed IDs, corrupted authenticated envelope fail-closed behavior, missing Android Keystore integrity key fail-closed behavior, and retention of exactly the newest 256 IDs.
- Test source is at `androidApp/src/androidTest/java/com/bfbai/superhub/sync/AndroidPairingSessionReplayJournalTest.kt`.
- Validation: tests are authored but have not been executed on an emulator or physical Android device. No compile/test pass is claimed.

## HUBSYNC2 persistent replay protection (2026-12-13)

- Added an Android-Keystore HMAC-SHA-256 authenticated replay journal stored through `AtomicFile` under `noBackupFilesDir`; it stores a bounded rolling window of 256 session IDs.
- The registry restores the journal at construction and persists each invitation/session ID before accepting it for either initiator or responder. Replayed IDs are rejected after process restart.
- Missing/corrupt/unverifiable journal data, unavailable Keystore keys, thrown journal errors, and failed writes fail closed: that registry instance will not register new sessions.
- Added a production coordinator constructor that creates the registry with `AndroidPairingSessionReplayJournal` and uses `TrustedDeviceStore.approvePeer`.
- Added JVM regression cases for restart replay rejection and journal read/write failures. These tests are authored but have not been executed.
- Scope/limits: the journal is a rolling 256-ID window, not permanent global replay memory. Pending handshake state is still intentionally discarded at process death, so users must restart a fresh pairing after restart. The new production constructor is not yet called by a pairing UI/runtime entry point; HUBSYNC2 remains inactive and HUBSYNC1 unchanged.
- Validation: source-level review only. No successful Gradle compile, JVM test run, Android instrumentation test, or two-device validation is confirmed.

### HUBSYNC2 enrollment safety tightening (2026-12-13)

- Added a production constructor that accepts `TrustedDeviceStore` directly and routes enrollment through its authenticated `approvePeer` method.
- Both initiator and responder session-completion APIs now require the actual signed confirmation and independently verify it before running the trust-persistence callback and consuming the session.
- Added an explicit coordinator cancellation method for user-aborted pending sessions.
- Updated registry tests to complete only with a valid signed confirmation.
- Validation remains source-level only; CI jobs still fail before exposing any runner steps, so no compiler/test outcome is available.

## HUBSYNC2 mutual fingerprint-gated trust enrollment (2026-12-13)

- Added `PairingTrustEnrollmentCoordinator` to orchestrate the existing invitation → response → confirmation primitives without activating any transport.
- Initiator and responder each receive a verified peer identity for review, and each side must supply the exact full fingerprint that the user independently compared over a trusted out-of-band channel.
- The initiator cannot persist the responder until the responder signature is verified and the initiator fingerprint approval is supplied. The responder cannot persist the initiator until the signed confirmation is verified and the responder fingerprint approval is supplied.
- Both paths reject fingerprint mismatch, wrong local initiator identity, invalid/expired sessions, and trust-store persistence failure.
- The registry now executes trust persistence while holding the session transition lock and consumes the session only when persistence succeeds, preventing a session-expiry race from leaving an unpaired trust record.
- Added JVM tests for both-side approval, mismatches, persistence failures/retry, wrong local identity, and altered confirmation.
- Not wired to UI, TrustedDeviceStore instance, or transport activation. Callers must provide `TrustedDeviceStore::approvePeer` and must only pass a fingerprint after an actual independent human comparison.
- Validation remains source-level only; Gradle/JVM tests and two-device tests have not run.

# HubSync implementation status

Base: HubSync-New-Repository(3).zip supplied in the conversation Library.

## Applied in this update
1. Hide the collapsed shelf's vertical grip (no change to root drag handling).
2. Add multi-select action to add selected items to an existing group.
3. Add repository operation for assigning items to an existing group.

## Already present in base source (needs regression testing, not blind replacement)
- Multi-select, select-all, create group, ungroup selected.
- Pinning, history search, undo for deletion, cleanup controls.
- Settings preview, color/opacity controls, JSON settings export/import.
- Clipboard request queue and clipboard snapshot-first capture.

## Not yet complete
The broader roadmap agreed with the user remains: six polished shelf templates and live customization; settings information architecture/search; robust clipboard capture fixes; enhanced smart search, favorites, activity history, recoverable deletion, backup/restore; sync center; onboarding and keyboard shortcuts.

## Safety and compatibility
Keep `applicationId` and all existing preference/file keys unchanged. Do not uninstall the installed app or clear app data. A release APK is an update only if signed with the exact same signing certificate as the installed app.

## Stage 5 corrective pass (2026-12-03)

- Muted all six shelf presets and corrected inherited style flags that could preserve saturated/opaque card effects across preset changes.
- Added a narrow migration for legacy Stage 4 Frost/Professional near-opaque card defaults.
- Added category navigation to Settings and reduced the preview footprint.
- Changed clipboard listener and polling paths to enqueue edge snapshots through the serialized capture queue; added duplicate-queue filtering and safe diagnostics.
- Build remains unverified because Gradle 8.9 download failed with DNS resolution error. Device tests remain pending. No APK is included.

## Pairing session input isolation (2026-12-13)

- The session registry now snapshots the invitation challenge, initiator public-key bytes, and expected responder public-key bytes at registration.
- This prevents callers from mutating their original `ByteArray` instances after registration and silently changing the cryptographic inputs retained by a live session.
- Added JVM regression cases for initiator invitation mutation and responder identity mutation.
- Validation remains source-level only; tests and Gradle build have not been executed.

## HUBSYNC2 identity and pairing track (2026-12-13)

### Implemented as source-level primitives
- P-256 device identity proof/fingerprint helpers with a role/purpose field included in the signed canonical transcript.
- Android Keystore-backed, non-exportable installation identity.
- HMAC-authenticated local trusted-device roster (64-peer bound).
- HUBSYNC2 invitation, responder response, and initiator confirmation primitives with distinct role-bound signature purposes.
- Bounded `HUBSYNC2:` wire codec: explicit message type/version, length-prefixed fields, strict UTF-8, canonical unpadded Base64URL, and bounded key/signature/message sizes.
- Process-local one-time session registry: ordered state transitions, responder binding to the exact local identity, five-minute default expiry, 32 pending-session cap, and 256 consumed-session IDs.
- JVM tests added for proof/handshake codecs, tampering, reflection, replay/order, expiry, capacity, cancellation, and responder substitution.

### Still pending — do not claim v2 pairing is enabled
- Human-visible fingerprint comparison and explicit peer approval UI.
- Calling `TrustedDeviceStore.approvePeer` only after both signature verification and out-of-band fingerprint comparison.
- Persistent replay/session journal and recovery policy; current pending-session registry is process-local and sessions are discarded on process death.
- Trust-roster management/revocation UI.
- Signed per-recipient delivery receipts, recipient-specific outbox state, v2 transport negotiation, and v2 activation.
- Web/desktop protocol parity and two-device Android validation.

### Validation
- Source-level review only. No successful Gradle build or JVM/instrumentation test execution is confirmed.
- The latest observed Actions attempt for an earlier head failed before job steps were exposed; no compiler/test result can be inferred. The current head has no associated pull_request or push workflow run.
- HUBSYNC1 pairing remains unchanged. Do not merge or distribute based on this source-only stage.


## HUBSYNC2 coordinator Android integration coverage (2026-12-13)

- Added AndroidJUnit4 integration tests that exercise two independent Keystore-backed device identities, separate authenticated trusted-device rosters, and separate persistent replay journals.
- The positive flow exchanges encoded/decoded HUBSYNC2 invitation, response, and confirmation messages; verifies that each device enrolls only the opposite peer after its own exact fingerprint approval; and checks that no self-device record is created.
- The negative flow supplies a mismatched fingerprint and verifies that neither trust roster is populated, then cancels both pending sessions.
- Test source: `androidApp/src/androidTest/java/com/bfbai/superhub/sync/PairingTrustEnrollmentCoordinatorTest.kt`.
- Validation: source review only. The instrumentation tests have not run on an emulator or physical device; no compile, test, or two-device pass is claimed. HUBSYNC2 remains disconnected from the UI and transport, and HUBSYNC1 remains unchanged.

## Floating Shelf density and clipboard FIFO correction — 2026-12-13

- Group containers, headers, collapsed previews, and action-row spacing were tightened. Nested text cards use compact padding while standalone cards retain their previous spacing. Group rename, pin, delete, ungroup, paste-next, drag/drop, and collapse behavior were not intentionally changed.
- Clipboard image snapshots now return a waiting state from the capture processor. The serialized queue advances only after asynchronous image persistence completes, preserving capture order when an image is followed quickly by another clipboard item.
- Validation performed: fetched the updated branch files and checked that the compact-layout changes, waiting state, and owner-token completion are present.
- Validation not performed: Gradle build, JVM/instrumentation execution, emulator/device interaction, or APK generation. The latest pull_request run (49136564049, attempts 1 and 2) failed before runner assignment: the job has no runner ID/name, no steps, and no downloadable logs. A targeted retry reproduced the same pre-step failure. This is not evidence of a Kotlin/Gradle failure; workflow source changes cannot repair a runner that GitHub never assigns. Next diagnostic if it persists: inspect the repository owner's Actions minutes/billing limits and GitHub-hosted runner availability, then contact GitHub Support with run 49136564049 and job 151152715253. Do not keep rerunning until runner assignment recovers.

## Clipboard image persistence timeout ownership — 2026-12-13

- Follow-up review found an edge case in the previous FIFO correction: the 8-second overlay safety timeout could still release the queue after an image result had arrived but before a slow image save completed.
- The timeout is now tracked by capture token and cancelled when the overlay returns an image and asynchronous persistence takes ownership. Normal request completion also removes the tracked timeout. The image callback remains responsible for advancing the queue.
- This keeps the timeout as protection against a missing overlay response without allowing it to overtake slow image I/O.
- Source-level checks passed for timeout tracking, cancellation on the asynchronous image path, cleanup on normal completion, and image-owned queue completion. Gradle compilation and runtime tests remain unverified because GitHub-hosted runner assignment is failing before steps start.


## Clipboard image callback completion hardening — 2026-12-13

- Made image-capture queue ownership release from a `finally` path, so a failure while scheduling a retry cannot strand later clipboard requests.
- Wrapped main-thread image-history handling so exceptions are reported as a failed capture while the completion callback still runs; if the main Handler refuses the callback, the request is released as failed instead of remaining stuck indefinitely.
- Preserved FIFO sequencing: the next capture starts only after image persistence/history handling has completed or failed.
- Validation: source patch and exact callback paths reviewed. Gradle compilation, automated tests, and device verification remain pending; GitHub Actions runner allocation is still unresolved.


## Relay outbox retry recovery — 2026-12-13

- Fixed a durable-delivery stall: after three failed Relay publish attempts, a queued message could remain `IN_FLIGHT` indefinitely until a manual/other lifecycle rebuild.
- Relay publication now retries the same persisted encrypted envelope and message ID with capped exponential backoff (1s to 60s) while the current Relay lifecycle remains active.
- If Relay is disabled or the retry loop exits without confirmed publication in the current generation, the record is returned to durable `PENDING`; generation cancellation remains recoverable by the existing rebuild path after transport writers are joined.
- A missing/invalid HTTPS Relay base also returns the record to `PENDING` rather than stranding it.
- Validation performed: source-level control-flow review and exact state-transition inspection. Gradle build, JVM/instrumentation execution, CI, and real-device/network interruption tests remain pending.


## LAN outbox retry recovery — 2026-12-13

- Replaced the three-attempt LAN send limit with retries using capped exponential backoff (500ms to 60s) while the discovered peer remains present and the same sync lifecycle is active.
- Retries reuse the same immutable encrypted envelope and message ID. A matching LAN ACK remains the only LAN delivery-completion signal.
- When a peer disappears or sync becomes inactive, a LAN-only pending item returns to durable `PENDING`; an active Relay publication is not downgraded by a concurrent LAN failure. Lifecycle cancellation remains recovered by the existing rebuild/reset path.
- Validation: source-level call-site and state-transition review only. Gradle build, automated tests, CI, and real two-device/network-loss tests remain pending.


## Bounded outbox payload reads — 2026-12-13

- Replaced unbounded `readBytes()` in durable outbox payload loading with a streaming reader capped by the validated journal-declared length and the global 32 MiB queue payload limit.
- Reject truncated and oversized payload files before returning a payload to a transport; memory use cannot grow beyond the configured payload ceiling.
- Added a JVM regression test for exact-length acceptance, short/long file rejection, and invalid expected lengths. Test authored but not executed; Gradle/CI/device validation remains pending.


## Roadmap and CI blocker checkpoint — 2026-12-13

- Added `ROADMAP.md` with closed phases P0–P5, explicit exit gates, and non-negotiable data-safety/privacy rules. Functional completion is the objective; commits alone do not close phases.
- Latest inspected branch head before roadmap commit: `91d2f4ebbb5fa08c4411a4aba943014b33e4ae95`. The roadmap is now committed on this PR branch.
- Latest observed Actions run `49153228944`, job `151204680506`: completed as failure at runner allocation with `runner_id=0`, empty `runner_name`, `steps=[]`, and no logs. Workflow YAML has a normal `runs-on: ubuntu-latest` job; the run did not reach checkout, JDK, SDK, Gradle, compilation, or tests.
- This proves a pre-step runner allocation failure, but does not identify whether the account/repository cause is Actions usage/billing, hosted-runner availability, or a policy/configuration issue. Those account-side settings are not exposed by the repository file/API access used here. Do not change application code or keep retrying CI as a supposed fix.
- Required next action for the repository owner: inspect Actions usage/billing and hosted-runner availability/policy for this repository/account; if not explained there, contact GitHub Support with run `49153228944` and job `151204680506`.
- Validation remains blocked: no successful Gradle build, JVM tests, instrumentation tests, APK artifact, or device verification is claimed.
- Release-critical privacy gaps remain open: History JSON and image files are plaintext at rest, and biometric/PIN app lock is not implemented. HUBSYNC2 is not wired to UI or transport and remains disabled. See `ROADMAP.md` P0–P5 for acceptance gates.

- After the roadmap/status commits, GitHub automatically started run `49153944587` (run #358) for the new head. It reproduced the same failure: job `151206984717`, `runner_id=0`, empty runner name, and zero steps. This confirms the blocker persists on the updated branch; it still does not identify the account-side root cause.


## Privacy data inventory — 2026-12-13

- Added `docs/PRIVACY_DATA_INVENTORY.md` after reviewing HistoryManager, ImageStore, SecureStore, PrivacyPolicy, ShelfSettings, ShelfBehavior, DiagLog, the outbox, pairing/trust stores, and AndroidManifest.
- Confirmed History JSON and image bytes are plaintext in app-private storage. App-private storage limits other apps' access but does not provide encryption at rest. SharedPreferences also hold privacy rules and app package identifiers in plaintext within the app sandbox; sensitivity classification remains part of P2.
- Confirmed backup is disabled in the manifest, cleartext network traffic is disabled, FileProvider is non-exported with URI grants, and selected sync metadata journals have Keystore-backed HMAC integrity. HMAC is not encryption. Outbox payloads are already encrypted envelopes; its metadata journal remains readable.
- The inventory defines a versioned AES-GCM/Keystore migration with crash recovery, verification-before-cleanup, key-loss handling, bounded memory, and explicit test cases. This is design/audit only: no migration or encryption code was changed, because it must not be attempted without a working validation loop.
- P2 remains open; no security certification or device verification is claimed.

- Follow-up run after the privacy inventory/docs commits: run `49154238244` (#362), job `151207922342`, again failed before runner assignment (`runner_id=0`, empty runner name, no steps). The runner-allocation blocker is still present on the latest documentation head.


## HubSync build recovery and identity-proof test correction — 2026-12-13

- Fixed the compile blockers in the sync branch: EC private-key cast, duplicate `PairingSessionReplayJournal` declaration, nullable replay-journal access, and internal visibility of pending Relay receipt loading.
- CI run `49158447740` reached the hosted runner and successfully built Debug and signed Release APKs for version `1.0.4` / build `331`.
- The unit-test task executed 58 tests and reported three failures in `DeviceIdentityProtocolTest`. Source inspection identified the shared cause: `DEVICE_IDENTITY_PROOF` uses `_`, while the purpose validator allowed only letters, digits, and `-`. The validator now permits `_`.
- This latest source correction has not yet been re-tested by CI. The failed run did not upload artifacts because the workflow uploads after unit tests. No current-head APK is available, and no two-device sync behavior is verified.
- Next gate: run CI against the latest branch head, pass all 58+ tests, upload the Debug APK, then verify pairing and message delivery on two physical devices. Only after that move to the encrypted History/image storage migration. History JSON and image files remain plaintext at rest; no encryption implementation is claimed.


## HubSync build and sync-protocol test recovery — 2026-12-13

- Fixed Kotlin compilation blockers: EC private-key typing, duplicate replay-journal interface declaration, nullable replay-journal access, and pending Relay receipt loader visibility.
- Corrected identity-proof purpose validation to accept the underscore in `DEVICE_IDENTITY_PROOF`.
- CI run `49160205328` on commit `731cc6dc30cbf437506d847a729b37d07822bc3e` passed Debug build, persistent-signed Release build, and all 58 JVM unit tests.
- Debug artifact `16696185225` and persistent-signed Release artifact `16695716715` were uploaded and retrieved. Version `1.0.4`, build `331`; APK SHA-256 values are recorded in `ROADMAP.md`.
- No two-device sync behavior is verified yet. Next gate: install on two devices and verify pairing, LAN/Relay send/receive, reconnect, and offline recovery. Then continue encrypted History/image storage migration. History JSON and image files remain plaintext at rest; no encryption implementation is claimed.


## 2026-12-14 — New user feedback recorded (implementation not started)

- Added `docs/USER_FEEDBACK_2026-12-14.md` with explicit acceptance criteria for consecutive code-block capture, legacy-history sync backfill, device names/colors, Shared group, menu ordering/reordering, diagnostics relocation, persistent Note, pairing theme/QR layout, import warning aggregation, and collapsed-shelf/drop-target redesign.
- Work is split into five bounded batches (A–E), beginning with clipboard FIFO and legacy-sync diagnosis.
- This is a requirements/documentation checkpoint only. No source implementation, build, automated test, CI pass, or device verification for these requests is claimed.
- Existing sync/clipboard/privacy behavior must be preserved; especially do not backfill deleted/private entries or duplicate records.


## 2026-12-14 — Initial source diagnosis for feedback batch A

- **Legacy history sync root cause identified:** `SyncManager.watch()` deliberately baselines every item already present when `HistoryRepository.loaded` first becomes true, adding those keys to `seenKeys` and returning without dispatch. Only later-added items are sent. This explains why new items sync while existing/older history does not. A bounded, consent/privacy-aware backfill policy is required; do not simply remove the baseline because it would replay the entire history on every start.
- **Consecutive code-block capture:** the clipboard listener already snapshots the primary clip at callback time and queues immutable snapshots; queued deduplication compares payload rather than timestamp, specifically to handle Android timestamp reuse. The exact reported failure still needs a reproduction/log trace, including Accessibility-triggered requests that may arrive without an edge snapshot. Do not replace this queue with a latest-clipboard polling loop.
- **Received-source metadata:** incoming messages currently retain a display source string (`↔ <device name>`) but `addRemoteTextAndAwait` creates a normal history item without a structured sender device ID. Device-name/color attribution and Shared grouping therefore need an explicit persisted source identity, not parsing the display string.
- **Implementation remains pending:** these are source-trace findings only. No code, tests, build, or device behavior has changed in this diagnostic batch.


## 2026-12-14 — Batch A source audit: legacy backfill safety gate

- Re-read the latest branch source for `SyncManager.watch()`, `HistoryRepository`, `HistoryManager`, `PrivacyPolicy`, and `ClipboardAccessibilityService`.
- Confirmed the legacy-sync behavior: the first loaded History snapshot is intentionally added to `seenKeys` and skipped; later additions are dispatched. This is the direct explanation for new items syncing while pre-existing history does not.
- **Safety blocker for legacy backfill:** persisted `ShelfItem` records do not carry durable capture-time privacy eligibility or a deletion/tombstone state. Deletion suppression is currently an in-memory bounded list (`dismissedTexts` / `dismissedImages`) and is not a durable deletion ledger. Current privacy settings cannot reliably reconstruct the policy that applied when each old item was captured. Therefore a blind backfill could resend previously deleted or privacy-ineligible content. No backfill code has been enabled.
- Safe next design gate: require an explicit user-triggered one-time backfill; define conservative eligibility and exclusions; add durable tombstones/opt-out provenance for future records before claiming deleted/private exclusion; preserve original timestamps and avoid creating a new identity for an already-received item. Existing legacy entries without provenance must remain excluded unless the user explicitly reviews/selects them.
- Clipboard audit: the clipboard listener snapshots at callback edge and queues immutable payloads; Accessibility copy events can independently schedule delayed reads. Current dedup checks queued payloads and last captured text, but does not expose a deterministic active-request test seam. The reported burst failure is not yet reproduced; no capture queue change is justified until the overlap is tested.
- Validation state: source audit only. No source code, tests, build, CI run, or physical-device behavior changed or verified in this checkpoint.

## Clipboard log evidence and repeated rejected-poll diagnosis — 2026-12-14

- Reviewed the latest Samsung-phone log against the current `fix/privacy-disclosure-sync-v1` source.
- Confirmed one end-to-end successful capture path: Chrome copy event → `text/html` snapshot → History save → sync enqueue → `lan delivery acknowledged`. Subsequent manual shelf reads of that same clip were correctly deduplicated. This proves the capture pipeline is not universally broken; it does not yet prove five rapid distinct code-block copies are lossless.
- The log also records two inbound text receptions (1,425 and 18,602 characters) and queued Relay receipts. These establish inbound receive activity and receipt publication, not a complete two-way physical-device delivery test.
- Identified a concrete repeated-poll cause in `pollClipboard()`: the duplicate guard checks `snap.uri != null || snap.text == lastCaptured`. A rejected `skipped` snapshot has both payload fields null; after `processSnap()` sets `lastClipTs`, the guard still fails whenever `lastCaptured` contains a previous non-null text. The same rejected timestamp is therefore enqueued again on each 1.5-second poll.
- The generic ignored message is emitted for multiple distinct classification outcomes in `readClipSnap()`: Android sensitive flag, unsupported/non-text MIME, or no usable nonblank coerced text. The `text/plain` diagnostic alone does not distinguish these cases. No evidence yet establishes which condition caused the Samsung rejection.
- Next implementation gate: introduce safe reason-specific classification diagnostics without logging clipboard contents; add rejected-snapshot repeat suppression that remains correct under timestamp reuse and distinct rapid copies; add deterministic tests for timestamp reuse, repeated identical rejected snapshots, and listener/Accessibility overlap. Do not weaken sensitive-content filtering.
- Validation: source inspection plus user-supplied device logs only. No source implementation, tests, build, CI, or new physical-device verification was performed in this checkpoint.

## Overflow menu does not dismiss — user report (2026-12-14)

- User reports that the menu/list opens but does not close.
- Added to Batch C as a functional defect: verify outside-tap, Back, and action-selection dismissal paths as applicable; ensure the menu does not block the shelf or trigger underlying actions during dismissal.
- No source diagnosis or implementation change has been made for this defect yet. Phone/tablet regression verification remains required.

## Clipboard poll privacy-block suppression — 2026-12-14

- Added exact in-memory snapshot identity for source-policy-blocked clipboard items (timestamp + text/URI payload). Repeated polling of the same excluded snapshot is suppressed without logging or persisting clipboard content.
- A different text/image payload that reuses Android's coarse timestamp remains eligible; this preserves the timestamp-reuse behavior already covered by ClipboardPollPolicy.
- Applied the suppression consistently to polling, clipboard-listener rejection, and the pre-focus privacy guard. Existing privacy decisions are unchanged; this only prevents repeated processing of an already-rejected snapshot.
- Added four JVM policy tests for same-snapshot suppression, distinct text/image payloads reusing a timestamp, and non-positive timestamps.
- Source commit: c011f2602bbda5f107f05d15bc0292136ab18aa4. CI for this commit is pending; no test/build pass is claimed for this newest change. Physical rapid-copy and two-device tests remain open.

## Clipboard active-request deduplication and bounded queue policy — 2026-12-14

- Added a payload identity key for text/image/rejected snapshots and applied duplicate detection to both the active capture and pending FIFO queue. This closes the overlap where the same payload could be enqueued again while its first request was still processing.
- Routed the existing 256-item pending-queue capacity check through a pure policy helper; queue order remains FIFO and distinct payloads are not collapsed by Android timestamp reuse.
- Added six JVM policy tests covering five distinct code-block payloads in order, duplicate listener/Accessibility payloads, active-request duplicates, distinct payloads, and queue capacity bounds.
- Source commit: c744ee29452c8a0e2f0c9f689feae3058a4284cc. Tests are authored; CI for the current branch head and physical-device rapid-copy verification remain pending. The tests exercise the policy seam, not Android accessibility timing or a real two-device run.

## Legacy history sync safety foundation — 2026-12-14

- Added nullable capture-time provenance to ShelfItem. Newly captured text/images are marked eligible only after the existing PrivacyPolicy gate; remote rows are marked local-only; older rows remain null/unprovenanced.
- Outbound watch now requires capture-time eligibility, non-remote origin, active sync, and Private Mode off. This prevents automatic replay of old history after startup or settings changes.
- Migrated history persistence from a bare JSON array to a versioned envelope while retaining legacy-array reads. Added opaque SHA-256 deletion tombstones, restored at startup; Undo clears the corresponding tombstone. Startup avoids deleting an image path still referenced by another retained row.
- Added `legacyBackfillCandidates()` as a repository query only. No user-facing review/selection UI or historical send path is enabled yet.
- Added JVM tests for legacy-array migration, versioned snapshot round trip, tombstone digest stability/privacy, and sync eligibility policy.
- Source batch latest code commit before documentation: `cd677bea27a49b17a48b70ac904cd69ff2cd69c5`; safety design doc: `docs/LEGACY_SYNC_BACKFILL_SAFETY.md`. CI for the latest source/docs head is pending; no pass is claimed for this batch.
- Physical phone/tablet tests are deferred per user instruction and remain on the roadmap. No device test is claimed.


## 2026-12-14 — Latest history retention implementation
- Implemented `HistoryRetentionPolicy` and integrated it into startup tombstone filtering and age-based cleanup.
- Shared image paths are retained whenever at least one live history row still references them.
- Age-expired rows receive durable opaque tombstones before the delayed snapshot write, closing a crash/restart resurrection window.
- Added three focused JVM tests. CI for the current branch head is pending; physical-device tests remain deferred by user instruction.


## 2026-12-14 — Tombstone ledger lifecycle and restart regression tests

- Replaced direct mutable-set access with HistoryTombstoneLedger, a synchronized component used by repository startup restore, deletion, Undo, and snapshot persistence.
- Added JVM tests for delete → persist → reload (deleted row stays excluded) and delete → Undo → persist → reload (row returns and tombstone is absent).
- Existing retention tests cover shared image-path ownership and deletion after the last live reference disappears.
- Validation boundary: these new source/test changes are committed, but their CI result is pending. The prior successful CI run is for the preceding commit and does not certify this latest change.
- Batch A remains open; no transition to Batch B.


## 2026-12-14 — Latest verified Batch A checkpoint (CI run 428)

- Branch: `fix/privacy-disclosure-sync-v1`; source commit: `915307b20666954f5fa19aed4cf6e6c24b4233e6`.
- Corrected FIFO regression tests to model queue lifecycle accurately: first request is active immediately; completing it promotes the next pending request. Five accepted requests are checked in delivery order; saturation preserves accepted FIFO order and rejects overflow.
- GitHub Actions run `49239291657` completed successfully: Debug APK build, persistent-signed Release APK build, Unit Tests, APK naming, and both artifact uploads all passed.
- Artifacts confirmed: `HubSync-v1.0.4-build331-debug` (ID `16729045601`) and `HubSync-v1.0.4-build331-release` (ID `16729310112`).
- **Completed:** source-level FIFO tests and hosted CI validation for this commit.
- **Still open:** physical-device rapid-copy acceptance; final review of queue completion/token ownership; explicit legacy review/selection and durable one-time backfill idempotency; update of all older status bullets that still say this CI is pending.
- No two-device delivery acceptance is claimed. Batch A remains open; Batch B has not started.


## 2026-12-14 — Batch A closed; Batch B opened

- **Batch A source/CI scope: CLOSED** on source commit `4f183a510c196dba40516612b8b366c5e5cabbaa`.
- GitHub Actions run `49243097535` succeeded end-to-end: Debug, signed Release, Unit Tests, APK naming, and both artifact uploads.
- Debug artifact ID `16730965548`; Release artifact ID `16730074282`. Their exact digests and names are recorded in `ROADMAP.md`.
- Completed source scope includes FIFO/rejected-poll policy, capture provenance, history envelope/tombstones/retention, and durable legacy backfill ledger/ACK integration.
- Not complete and not claimed: physical rapid-copy/two-device validation (deferred), and the user-facing explicit legacy review/selection + dedicated one-time send flow. Legacy rows remain local; no automatic replay.
- **Batch B is now OPEN:** device-name attribution, Shared/مشاركة classification, and stable per-device color markers. Start with source tracing; no re-audit of Batch A.


## 2026-12-14 — Batch B progress: recent sharing devices

- CI run `49244379242` passed all hosted steps on `83f087a572ce1f0354c469fe890cb6fb41d405fd`; Debug and Release artifacts are `HubSync-v1.0.4-build331-debug` (ID `16730741751`) and `HubSync-v1.0.4-build331-release` (ID `16730801643`).
- Added incoming sender attribution to history, Shared card/filter UI, and stable per-device colors.
- This follow-up adds a recent-sharing-device list in Sync settings, with sanitized display IDs/names and counts. It explicitly does not claim devices are currently online.
- Batch B remains open until a trustworthy live/paired roster is connected to the active pairing/transport path and its lifecycle is tested.


## 2026-12-14 — Batch B: LAN discovery device names

- Extended the existing DNS-SD advertisement with an optional short UTF-8 `dn` TXT attribute; old peers ignore it, and new peers fall back to a stable device-ID label when it is absent.
- Exposed resolved LAN peers through a read-only StateFlow and showed their sanitized names and stable color/ID in Sync settings. Peer loss and transport shutdown remove entries from the visible roster.
- UI wording is intentionally “available on this network”, not “connected” or “actively transferring”. Relay-only devices remain in the separate recent-sharing list.
- Hosted CI for the exact resulting commit is required before treating this batch as validated.


- Follow-up hardening: advertise the stable peer ID explicitly in the DNS-SD TXT record (while retaining service-name fallback), and clear the published peer roster on every transport shutdown path.


- CI run `49245525266` on `4fa3753320a8bda7516c0928c15cb0914b3cdd0e` caught two compile errors: public exposure of an internal peer type and passing byte arrays to the String overload of Android `NsdServiceInfo.setAttribute`. Both are corrected in the following commit; no artifact or test success is claimed for run 442.

## 2026-12-14 — Batch B deterministic test seam added

- `LanPeerRoster` now owns service-keyed add/remove/clear/snapshot transitions and is used by `SyncManager` for both peer-loss and shutdown cleanup.
- DNS-SD ID parsing now prefers a validated explicit TXT ID and preserves legacy service-name suffix fallback.
- Shared badge and filter now call one policy requiring a nonblank remote device ID.
- Added JVM coverage for roster lifecycle, DNS-SD compatibility/fallback, malformed IDs, and Shared classification.
- Latest source head: `10edbf07419836946970b81c6fd7827f83f94ee5`.
- CI for this exact head is not yet visible/confirmed; tests are authored, not reported as passed. Batch B remains OPEN pending exact-head CI. Physical device validation remains deferred.


## 2026-12-14 — Batch B closed on exact-head CI

- **Batch B status: CLOSED (source + hosted CI).** Exact branch HEAD: `94cd33c34b32774ff6dda389b44240f71ebe0aaf`.
- GitHub Actions run `49248363405` / run 449 passed on the exact SHA: Debug build, persistent-signed Release build, Unit Tests, APK naming, and both artifact uploads.
- Debug artifact: `HubSync-v1.0.4-build331-debug` (ID `16733200857`, SHA-256 `a773f94006cf256f4895e5f690a6a602891f091b56f6688ecb6008635a25b14c`).
- Release artifact: `HubSync-v1.0.4-build331-release` (ID `16733101227`, SHA-256 `f9ea54f9cf8926f1b93a785442ea2bd2098312d6fd009ccfea8f51d4a5b26f80`).
- Batch B includes sender attribution, Shared badge/filter, stable device hue, distinct recent-history and LAN-discovery lists, validated DNS-SD ID compatibility, thread-safe peer roster lifecycle, and JVM coverage for lifecycle/fallback/classification.
- Physical-device validation remains deferred. No active-transfer or global trusted-device roster is claimed.

## Next — Batch C (OPEN)
- Fix overflow-menu/list dismissal behavior and add a regression test.
- Audit History search while preserving all six filters and existing actions.
- Review notes-related History interactions without changing data semantics.
- Exit gate: focused regression tests plus exact-head Debug, signed Release, and Unit Tests.


## 2026-12-14 — Batch C task 1 closed; History search audit

- Closed the outside-tap menu-dismissal task on exact source HEAD `4203b18ffd56222e887d3ef72d6b6e71a11e37fe`.
- CI run `49251103514` / run 453 passed Debug, persistent-signed Release, Unit Tests, APK naming, and both artifact uploads.
- Added `ShelfMenuDismissPolicy` plus three JVM regression cases for outside/inside/no-menu touches. Menu-row handling and diagnostic-layer behavior remain separate.
- Debug artifact ID `16733472307`, SHA-256 `6accf399c4dcb948e4c879af8a7347977b3eee8f73f50b12e21dd7c3ac357b44`; Release artifact ID `16732494471`, SHA-256 `f4c9f2cb252998c527167ef07e8b24ce451278eeb0eeb3798048e3c2b1d616c4`.
- History search audit: query matches text/source/group name; UI exposes All plus six filters (Text, Links, Codes, Images, Pinned, Shared). Existing actions are preserved. Shared sender name is visible but not currently searchable; next task is to add sender-name matching with tests.
- Notes audit: `ShelfItem`, History UI, and History repository contain no note field or History note workflow. No data schema or persisted semantics changed. The shelf Note requirement is separate and remains pending.
- Device-level outside-tap behavior and repeated open/close cycles remain unverified on physical phone/tablet.

## Next — Batch C task 2 (OPEN)
- Add sender-name matching to History search while retaining text/source/group matching, all seven chips, sort order, and item actions.
- Add deterministic search-policy tests and validate the exact resulting branch head with full CI.


## 2026-12-14 — Batch C task 2 implementation checkpoint

- Added sender-name matching to History search while retaining item text, source, and group-name matching.
- Existing All + six category filters, descending timestamp order, Shared classification, and copy/share/pin/delete actions are unchanged.
- Extracted `HistorySearchPolicy` and added four JVM tests covering sender-name matching, legacy searchable fields, case-insensitivity, query trimming/blank query, and null metadata.
- Source commits: `d7a470e8bab3a05ecd3a6ce537c618a3134b4b9f`, `610e3ec81759ce1006ca9a1901d37b7f66201b9b`, `5313c683cde65f91d00f72fc85f45205a27b0ee0`.
- **Status: implementation committed; exact-head CI pending.** Do not close task 2 until Debug, signed Release, Unit Tests, naming, and both artifact uploads pass on the final documented head.
- Shelf Note remains a separate feature; History model and storage were not extended.


## Standalone Notes / ملاحظاتي — request captured (2026-12-14)

- Recorded a separate personal-notes feature, explicitly independent from the existing group-note workflow.
- Planned workflows: dedicated list/editor, create, view, edit, durable save, title/body search, timestamps, and recoverable delete/Undo.
- Notes are local-only in this scope and excluded from clipboard history, ShelfItem/HistoryRepository, group operations, Shared classification, LAN/Relay sync, and current backup/export paths.
- Acceptance criteria and engineering guardrails: `docs/STANDALONE_NOTES_SPEC.md`.
- **Status:** requirements only. No source changes, tests, builds, CI pass, or device validation are claimed.

## Standalone Notes / ملاحظاتي — implementation checkpoint (2026-12-14)

- Added `PersonalNote` and a dedicated `PersonalNotesRepository` using its own app-private AtomicFile JSON store. The repository does not use `ShelfItem`, `HistoryRepository`, group notes, or clipboard records.
- Added a dedicated `NotesActivity` with create/edit/review, title/body search, modified-time ordering, timestamps, delete confirmation and immediate Snackbar Undo.
- Added explicit text/plain Android Sharesheet actions for one note and all notes. The saved note remains unchanged.
- Added the Notes entry point to the main Settings screen and registered the activity as non-exported.
- Added four JVM tests for search, deterministic ordering, Gson round-trip, and created/modified timestamp semantics.
- **Not yet validated:** Gradle execution, exact-head CI, repository CRUD/failure/restart tests, and physical-device UX.
- **Sharing boundary:** direct HubSync-to-HubSync note transfer is not implemented. Existing sync receive logic is clipboard-history oriented; routing notes through it would contaminate History. A separate typed, authenticated note-transfer protocol is required before device-to-device sharing can be enabled.

## Standalone Notes device sharing — implementation checkpoint (2026-12-14)

- Added a dedicated versioned note-transfer payload with strict title/body/byte limits and timestamp validation.
- Added an explicit per-note HubSync device-share action. It requires active pairing and sync; it is not an automatic sync path.
- Sender uses the existing encrypted AES-GCM transport and durable outbox. LAN ACK and Relay receipt handling remain in the established transport path.
- Receiver routes note to `PersonalNotesRepository.addSharedNote`, assigning a new local UUID. It does not call `HistoryRepository`, write to Android clipboard, or reuse group-note storage.
- Added JVM tests for transfer payload round-trip, invalid version/timestamps, and size limits.
- Exact-head CI and two-device LAN/Relay tests for this increment are pending.


## 2026-12-14 — Build 331 user verification: corrective work required
- **Not accepted by user:** standalone general notes are not surfaced in the expected shelf workflow; requested menu ordering is not applied; launcher artwork is unchanged; rapid sub-second clipboard bursts still lose items.
- Notes screen/repository code exists, but current confirmed entry point is Settings; shelf discoverability remains incomplete.
- Clipboard queue implementation exists (bounded FIFO, 256 pending), but queue order alone does not guarantee one immutable snapshot per system clipboard transition. Event-to-snapshot race and saturation behavior require P0 investigation.
- Open next corrective batch: (1) clipboard event/snapshot integrity and no silent drops, (2) shelf Notes access + quick-note surface, (3) menu reorder/visibility/reset, (4) actual launcher artwork replacement and installed verification.
- No source fix or device acceptance is claimed by this status entry.

## Corrective implementation increment — 2026-12-14

**Source changes committed:**
- `22c234fc6bbc8a84b863dc63b754552130b1a84b` — clipboard queue key includes clipboard timestamp.
- `9ba6a6168890ca9e5720e9cb564adb646f458763` — removed delayed Accessibility-triggered reads; keep immediate listener snapshots; queue headroom changed to `Int.MAX_VALUE`.
- `4f0d6982aedb6b970a7fcbc5ff969b6a2284582c` — added regression test for same text copied at distinct timestamps.
- `70e8aad8b80f29d03d17dd9a698fe38442a3992e` — My Notes added as first overflow item; reordered menu into sections.
- `f54953ed4ef1f314a02948b90dbae0b5845252ed` — one-tap My Notes shortcut added to shelf header.
- `c029dcf57c81cdb6580d19f50f0acc5d0d413800` — adaptive launcher foreground switched from old bars to existing HubSync network mark.

**Validation:** XML validation passed in CI run `49320697870` at older source commit `70e8aad8b80f29d03d17dd9a698fe38442a3992e`. Debug build was still running when last checked. This run does not validate the subsequent shelf-header shortcut or launcher resource switch. Latest branch HEAD is `c029dcf57c81cdb6580d19f50f0acc5d0d413800`; exact-HEAD CI is not yet confirmed.

**Not yet verified:** physical rapid-copy burst behavior, installed launcher icon appearance, end-to-end behavior on device.

## Approved Floating Shelf redesign — 2026-12-14

- User approved the three-state visual direction and requested execution.
- Canonical requirements: `docs/SHELF_REDESIGN_SPEC.md`.
- Confirmed position rule: the shelf is not auto-centered. When closed and docked to an edge it uses a refined side grip; when the user manually positions it away from edges, only its shape changes to a near-square tile. Saved position remains user-controlled.
- Approved header: Groups dropdown → My Notes pencil → Settings → Close X. Settings and Close are removed from the overflow menu.
- Approved default overflow actions: Group & multiselect → Cleanup and undo → History & shelf → Private mode → Pair device.
- Required settings: master menu visibility with Settings recovery, per-action visibility, persistent drag/drop order and Reset, search visibility, and supported header/display controls.
- Required visual refinements: compact menu width; near-square Drag here target with matching linear icon; preserve privacy/MIME filtering; open workspace with notes/groups/device attribution.
- Shelf handle icon must return to its first approved design. This is separate from the Android launcher icon. Exact original icon asset/reference still needs source/history identification.
- **Status: approved/specification recorded; implementation not yet started or verified.** No build, test, CI, or device acceptance is claimed for this redesign.
- Next bounded action: inspect shelf icon assets/history and the current `ShelfController` geometry/interaction paths, then implement the closed-state geometry without altering saved positioning.

## Floating Shelf redesign — source implementation checkpoint (2026-12-14)

**Approved specification:** `docs/SHELF_REDESIGN_SPEC.md`.

Source work authored on `fix/privacy-disclosure-sync-v1`:
- `ShelfController.kt`: edge-docked narrow grip vs. free-position near-square closed tile; uses the shelf-specific `ic_tile_shelf` vector, count, and "Drag or view" hint. Drag resize preserves the tile center and does not change the user's default position or auto-center.
- Added Groups dropdown, My Notes pencil, Settings, and Close X in the open header. Settings/Close are absent from the overflow menu.
- Overflow menu now defaults to Group & multiselect → Cleanup and undo → History & shelf → Private mode → Pair device. App status/diagnostics removed from overflow; the app already has Settings → Troubleshooting with copy/clear diagnostics and service controls.
- Menu width is configurable. Menu search is toggleable and now temporarily enables window focus so the keyboard can be used.
- `ShelfSettings.kt`: persistent menu ordering, per-action visibility, master visibility, search visibility, header-control visibility, quick-note visibility, and reset APIs.
- `SettingsActivity.kt`: long-press drag reorder editor, visibility controls, reset, menu width, closed free-position square size/toggle, drop-target square size/toggle, and quick-note visibility.
- Added a configurable square Drag here target and linear vector asset `ic_drag_here.xml`; existing MIME/privacy checks remain in the external drag path.
- Added a quick-note card above shelf content backed by `PersonalNotesRepository`, separate from per-group notes and clipboard History.
- Added `ShelfMenuOrderPolicyTest.kt` for canonical order, partial custom order completion, and duplicate/unknown-ID normalization.

**Latest source commit:** `3303b3be072c058d849c0c614e78a86d5ca51a9f`.

**Validation:** GitHub provider reads confirm the edited source, settings, vector, and test files exist on the branch. No exact-head workflow run, Gradle build, unit-test execution, APK, or physical-device validation has been confirmed. The exact first icon visual match, drag reorder behavior, settings persistence, menu keyboard interaction, and phone/tablet layout remain acceptance items.

### Additional shelf source/test increment

- Added `ShelfClosedGeometryPolicy` as a pure policy used by `ShelfController.sizeFor(Mode.BAR)`.
- Added four JVM test cases covering edge grip, free-position square, square option disabled, and hidden touch sliver.
- Latest source/test commit: `16a5e46e62952f570f16392f9ab37fc76f067bda`.
- These tests are authored but have not yet been executed.

### CI runner status

- Workflow run `49366202539` (run 510, `HubSync Build and Test`) for earlier branch head `21fa49c0b4bfb8efc10bb831b4498c2a835e0a42` ended `cancelled` before jobs were assigned; no job steps/logs or APK artifacts were produced.
- The latest branch head `e60da202f81c9a5533a80542fd0e55195a74a46d` has no associated workflow run returned by GitHub.
- This is an infrastructure/runner limitation, not evidence of a source compile failure or success. Do not mark tests passed.

### Compact edge grip

- Changed the untouched default edge grip from 24 × 150 dp to 38 × 82 dp so the icon and count fit in a short, easy-to-tap handle.
- Added a narrow migration limited to users whose stored values are exactly the untouched old defaults. Custom dimensions are preserved, and the saved center is adjusted when resizing.
- Updated geometry policy tests to the new compact edge dimensions.
- Latest source/test checkpoint: `366cbc42a2d18a8065d2fd71af7aff740025bd84`.
- Migration and tests remain unexecuted until CI runner is available.

### Follow-up source increment

- Menu reorder rows now use stable Compose identity keyed by action ID; this prevents row movement from cancelling the active long-press drag detector.
- Quick-note card now opens NotesActivity directly into new-note mode. The header My Notes pencil continues to open the notes list.
- Latest source commit: `c31058c2425094bfa0bf65f204be284cf7a6bd30`.
- CI run `49367163902` on earlier checkpoint `b206d9d95e6586cd0007e24ee28bf1680e00d2f0`: Debug passed, signed Release in progress, Unit Tests pending. Exact-current-head verification remains open.

### CI result — intermediate shelf checkpoint

- Run `49367163902` (run 525) passed at `b206d9d95e6586cd0007e24ee28bf1680e00d2f0`: Debug, signed Release, Unit Tests, XML validation, artifact naming and uploads all succeeded.
- Debug artifact `16797809151` (SHA-256 `2c81fc843fdcb96f365a0a9f1631dc2b2850c78dbb61e49860e59213dcc645e1`).
- Release artifact `16797248026` (SHA-256 `2688c40859db9257c9dae985ac0b95f43fa804d4a0b6952b1e6b8bba94312b24`).
- The run predates later source commits `a17193e`, `63143e6`, and `c31058c`; it is not exact-latest-head verification. Re-run the workflow after those changes.

### Exact-current-head CI — PASSED

- Workflow `49368100804` (run 539) passed at `008d8617bf8937ebcedb8ad157ca278b6a7a6461`.
- Debug build, signed Release build, Unit Tests, Android resource XML validation, artifact naming, and artifact uploads all passed.
- Release artifact `16798804237`, SHA-256 `d4f02a044d6dadcb300d8ea7555f3a1c43ece23481ce7d7efe9e2428773c85ac`.
- Debug artifact `16796409185`, SHA-256 `432f92540aac9688ed3b5f1c6e4902fc0182bbb8dfe6cf03e8d9d36c5ed994f0`.
- Remaining acceptance: visual and interaction validation on actual phone/tablet. No device test is claimed.



## Drag-reorder hardening — 2026-12-14

- Centralized menu reordering in `ShelfMenuOrderPolicy.move(order, id, delta)`; the Settings drag gesture now delegates to the same deterministic policy used by tests.
- Added regression coverage for upward/downward movement, top/bottom clamping, unknown IDs, and preservation of all menu actions (including hidden actions).
- This removes duplicated inline list-mutation logic and gives the drag interaction a testable reorder contract.
- Status: source and tests committed; hosted CI execution is pending. This does not prove physical touch interaction or process-restart persistence on a device.


### CI failure and compile correction — 2026-12-14
- Run `49391216738` reached Android compilation and failed at `SettingsActivity.kt:704` because `ShelfMenuOrderPolicy` was referenced without importing it from `com.bfbai.superhub.service`.
- Added the missing import in commit `da2468ce6ddad5cf17d629be4189c890ea055ccc`.
- XML validation and Android SDK/JDK setup passed in the failed run; Debug compilation failed, so Release, Unit Tests, and artifact upload were skipped.
- A fresh CI run on the corrected exact head has not yet been observed. Do not mark this batch green until that run passes.


## 2026-12-14 — Notes + floating shelf 3D visual increment

- Source added for elevated rounded note editor surfaces and saved-note cards, with basic inline formatting actions.
- Source added for persisted 3D shelf settings (toggle, depth, corner rounding) and elevation on floating tile, quick note, item/image cards, and group cards.
- Settings UI controls are present under Shelf.
- Status: **implemented in source, not yet build-validated**. No claim of successful compile, tests, APK, or device rendering. Exact-head CI and physical acceptance are required.


## Standalone Notes — elevated editor cards and lightweight formatting — 2026-12-15

- Commit: `f997ef7b5b9155baf2286fae609b8ef1cced77d7`.
- Editor layout separates title, quick-format controls, and body into rounded elevated cards with subtle themed outlines/elevation.
- Added selection actions for bold, italic, underline, bullet lines, and four text colors. Inline markers remain in the existing body string; legacy plain-text notes require no migration. Saved-note previews render supported styles.
- Exact-head compile/test has NOT been run for this commit. CI run 557 passed on prior source `f48e323` only; no APK from that run includes this increment. Physical device validation is also pending.
- Remaining review: multiline/empty selection behavior, formatting search/share representation, accessibility/RTL, and persistence after reopen.


## Standalone Notes — compile fix and CI closure — 2026-12-15

- Removed the invalid explicit `androidx.compose.foundation.layout.weight` import in `NotesActivity.kt` (commit `1b86018`); the scoped Compose modifier usage remains in place.
- Exact source CI run `49429865980` (run 577) passed Debug build, persistent-signed Release build, Android resource XML validation, and `:androidApp:testDebugUnitTest`; both APK artifacts uploaded successfully.
- Debug artifact ID `16827569278`; Release artifact ID `16828841301`. This closes the compile/test gate for the source commit, not UI acceptance.
- Remaining acceptance: multiline/empty selection behavior, formatting after save/reopen, search/share representation, RTL/accessibility, and physical phone/tablet rendering.


## 2026-12-15 — QR / Pairing theme / Floating Shelf depth repair CI closure

- Exact repair source commit: 3c33e5d49bd9ab82fced79c226b73d56a51dfd3f.
- GitHub Actions run 49478566516 (run 593) passed Android resource XML validation, Debug APK build, persistent-signed Release APK build, JVM unit tests, artifact naming, and artifact uploads.
- Release artifact ID 16851825345; artifact ZIP digest sha256:35d437e77b910369adc5758bc4268e8904a51ec5398e2644e0eab707903dce7a.
- Debug artifact ID 16851635239; artifact ZIP digest sha256:bd44ebbf2f6e2e73a6f11899a7a414d036c21406020e576c931e75397c7db41c.
- Artifacts are available at https://github.com/Mohammedazizhedia/HubSync/actions/runs/49478566516. Digests identify the artifact ZIPs, not the APKs inside them.
- Automated build/test gate is closed for this repair commit. QR decoding and physical-device confirmation of launcher icon, QR scanning, visible 3D depth, and Pairing Light/Dark behavior remain open. Do not claim visual acceptance yet.

## 2026-12-15 — User-approved unified shelf layout (not implemented)

- One toolbar only: My Notes, Settings, searchable Groups dropdown, overflow, Close. Existing group names remain in that dropdown; do not add a second group-navigation strip.
- Merge existing Groups and Shelf content lists into one expandable/collapsible workspace without changing user data, group membership, item identity, or sync behavior.
- Keep All/Text/Images/Links filters compact and supported by existing content types; avoid a second permanent toolbar row.
- Group overflow actions into concise sections; avoid duplicate toolbar actions and long flat menus.
- Add independent Settings visibility/customization for toolbar actions, filters/search, and supported 3D surfaces; include global/per-surface 3D controls, depth, corner radius, reset, and preview/apply/cancel where practical.
- Pairing QR instructions remain outside/below the scan zone; Pairing follows effective app theme overrides. Scope is approved but not yet implemented or device-verified.


## 2026-12-15 — Pre-closure audit opened and first code warning corrected

- User added a mandatory pre-closure phase covering functional/code review and optimization, repository restructuring and removal of verified redundant copies, data/documentation updates, a professional Arabic user guide, and cryptographic signing verification.
- Added [docs/PRE_RELEASE_AUDIT.md](docs/PRE_RELEASE_AUDIT.md) with closed-plan work packages and exit gates.
- Added [docs/USER_GUIDE_AR.md](docs/USER_GUIDE_AR.md) as a practical Arabic draft. It explicitly distinguishes implemented workflows from features still awaiting encryption, device acceptance, and two-device sync verification; screenshots and final wording remain pending accepted UI.
- Refreshed README as the repository entry point and linked the roadmap, state, status, audit, user guide, security, privacy, and release history.
- CI run `49485671406` on source `345d1b3f1827c6ecfedb0a5185b763c43166036d` passed XML validation, Debug build, persistent-signed Release build, JVM unit tests, and both artifact uploads. Signing secrets were present; certificate inspection, signed Release build, and upload steps succeeded. Artifacts: Release `16856360485`, Debug `16856215863`.
- CI compiler warning identified a Kotlin 2.1 future error: `AndroidKeystoreDeviceIdentityStore.Identity` was a data class with a private constructor, allowing generated `copy()` exposure of the private-key handle. Changed it to a regular class in commit `ba637832920d47af4606ffc865e51a17565ee01c`; exact-head CI is required before this correction is considered validated.
- Additional deprecated Android API, Kotlin, and GitHub Actions runtime warnings remain queued for targeted review.
- **Not completed:** repository duplicate deletion/restructure, APK extraction and certificate fingerprint comparison against installed app, physical-device acceptance, two-device LAN/Relay testing, encryption/migration, and final user-guide screenshots.


### APK signature inspection — 2026-12-15 (partial)

- Downloaded and extracted Release artifact `16856360485` from run `49485671406`.
- APK SHA-256: `b7496229bed1be39c870aa07b1994c468aa3d709398f7ec4bdcfc8bd81cfbb1b`.
- `jarsigner -verify` confirms the v1/JAR signature. Certificate SHA-256: `14:E5:C1:6F:81:0D:51:0B:51:34:00:DC:F2:7F:92:71:FB:55:90:AE:CE:57:8E:27:EE:1C:D5:4C:A2:9C:6A:34`.
- Compared against prior Release artifact `16851825345`: certificate SHA-256 is identical. This confirms signing continuity across these two CI artifacts.
- APK v2/v3 signature verification and comparison with the user's currently installed APK remain open; no update installation is claimed.
- Exact-head CI for the Keystore Identity class correction is pending as run `49500011495` (no runner assigned at last check).


## 2026-12-15 — Exact-head CI and repository hygiene audit

- CI run `49500011495` passed all steps on PR snapshot `777edcbdc3b8c02265eda4a0baa28c9ce37f15ea`: resource XML validation, Debug APK, persistent-signed Release APK, JVM unit tests, naming, and both uploads.
- This snapshot includes source fix `ba637832920d47af4606ffc865e51a17565ee01c`, replacing the Keystore identity data class with a regular class to prevent generated `copy()` from exposing a private-key handle.
- Artifacts: Release `16860450222`; Debug `16858988689`. Release APK SHA-256 `baa3ce43529238c1563943f5510f64ae4e45d3c038936220f6619cd1917f7ff7`.
- Signer SHA-256 `14:E5:C1:6F:81:0D:51:0B:51:34:00:DC:F2:7F:92:71:FB:55:90:AE:CE:57:8E:27:EE:1C:D5:4C:A2:9C:6A:34` matches the previous CI Release artifact; v1/JAR verification passed. v2/v3 and installed-device comparison remain pending.
- Repository cleanup retires the stale source ZIP importer and BFB.txt, archives historical patch notes/setup, consolidates design/privacy documentation, and replaces inaccurate security design claims with implementation-accurate status.
- Physical device tests, Android instrumentation, two-device LAN/Relay, local History/image encryption, and final update-install acceptance remain open.

## Per-card custom names + menu order reset — 2026-12-15

Source implemented on fix/privacy-disclosure-sync-v1:
- ShelfItem.customName is optional and backward-compatible; the existing history snapshot codec persists it locally.
- Text and image cards render the custom name and expose a Name card action in the card action row.
- The action opens save/edit/clear controls. Names are trimmed and capped at 48 characters.
- Settings key cardNamingEnabled defaults true. Disabling it hides the rename action while retaining saved names.
- HistoryRepository.setCustomName updates only the matching item by existing text+timestamp identity; it does not change clipboard content or group membership.
- Existing overflow-menu drag reorder remains; Settings now exposes a direct reset to the approved default order: groups, cleanup, history, private, pair.
- Added HistoryFileSnapshotTest.customCardNameSurvivesSnapshotRoundTripAndLegacyRowsDefaultToNull.

Commits: 8e2976b2, b8010dcf, f760ad49, f050580b, c3da27b3, ca6a2afc, cd7ab4b8.

Validation: exact-head CI run 49509741301 / run 630 is pending. The earlier run 625 passed only for its earlier source SHA and does not validate this batch. No APK, build, test, or device acceptance is claimed for this batch yet.
