## 2026-12-16 — Fix false Accessibility Service Off status

- Read enabled Accessibility services from Android's `AccessibilityManager` and match HubSync's exact service component rather than treating the in-process service singleton as the enabled state.
- Display enabled-but-not-connected separately from disabled and connected states.
- Clear service singleton safely on unbind/destroy without allowing an old instance to clear a newer connection.
- Validation pending exact-head CI and physical-device reconnect/restart checks.

## 2026-12-15 — Fix CI launcher-icon metadata assertion

- Run 685 (`49642034871`) successfully built Debug, compiled Android instrumentation tests, built the signed Release APK, and verified the pinned signing certificate.
- The only failure was the metadata check searching for a nonexistent `application-icon` line in `aapt dump badging`. Updated the check to validate the actual `application:` record's non-empty `icon` field.
- APK identity was confirmed as `com.bfbai.superhub`, `HubSync`, version `1.0.4+685`, build 685. The workflow stopped before unit tests and artifact upload; no downloadable APK is claimed from this run.
- Fix commit: `e2a7c7d6dec5e3a5e7c0957cf2636eaaa2337126`. Exact-head rerun remains required.

## 2026-12-15 — CI Maven Central throttling mitigation

- Run 684 (`49640419903`) reached Debug dependency resolution but failed because Maven Central returned HTTP 429 for numerous unrelated transitive artifacts. This is repository throttling, not 19 independent missing dependencies or an Android source compile failure.
- Added Google's Maven Central mirror ahead of Maven Central in plugin and project dependency repositories (`beda1a0a3786ab06d194e249776c3a92865cc07b`). The original repositories remain as fallbacks.
- A fresh exact-head CI run is required; no APK or successful build is claimed.

## 2026-12-15 — Fix Compose instrumentation-test BOM resolution

- Added the existing Compose BOM to `androidTestImplementation`, so `androidx.compose.ui:ui-test-junit4` resolves to the same Compose version as the app.
- Source/configuration fix only. Exact-head CI, instrumentation-test execution, and APK generation remain pending.

## 2026-12-15 — CI repair for clipboard queue regression test

- Run 657 built Debug and signed Release APKs and verified the pinned release certificate, then failed in unit-test compilation because `ClipboardCaptureQueuePolicyTest.kt` used `assertTrue` without importing it.
- Added the missing JUnit `assertTrue` import in commit `c12cc7a3ff0517eeae78ba3d58336d61e2c581ef`. No production behavior changed.
- A fresh exact-head workflow is required; no test pass or APK artifact is claimed yet.

## 2026-12-15 — Restore direct group rename from the Shelf

- Restored the Shelf group-card Rename action to open the existing `GroupNameActivity` editor directly, without navigating through Settings.
- Kept Settings → Groups name management as a second entry point; both paths call the same `HistoryRepository.setGroupName` persistence operation.
- No group IDs, membership, ordering, preferences, or stored history data are changed by this navigation repair.
- Exact-head CI and physical-device verification are pending.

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

## 2026-12-14 — Clipboard poll retry suppression

- Suppress repeated rejected clipboard snapshots using a dedicated timestamp marker, fixing the 1.5-second poll retry loop without dropping distinct text payloads that reuse a timestamp.
- Add fixed, content-free rejection reason codes for sensitive items, unsupported MIME types, and unavailable text/image payloads.
- Add four JVM regression tests for rejected-snapshot suppression and timestamp-reuse behavior.
- Validation remains pending: Gradle/JVM tests, CI, rapid-copy burst tests, and physical-device verification.

## 2026-12-13

- Added `ROADMAP.md` with closed product-completion phases P0–P5 and evidence-based exit gates.
- Added `docs/PRIVACY_DATA_INVENTORY.md` documenting current local persistence, protection boundaries, and non-destructive encryption migration requirements. Audit only; no encryption migration implemented.
- CI remains blocked before runner allocation; see `IMPLEMENTATION_STATUS.md`.

## 2026-12-13 — Preserve accepted Relay state during concurrent LAN fallback
- Allow PENDING → PUBLISHED_TO_RELAY when an accepted Relay response completes after a concurrent LAN failure reset the record to PENDING.
- This records broker acceptance only; recipient delivery still requires a matching LAN ACK or authenticated Relay receipt.
- Added a state-policy regression assertion. Not executed.

## 2026-12-13 — Bound Relay event stream parsing
- Replaced unbounded Relay message and receipt `readLine()` calls with bounded streaming reads (8,000,000 chars for message events; 64 KiB for receipts).
- Oversized lines are drained without buffering and discarded without advancing their cursor; later events remain processable.
- Added bounded-reader JVM tests. Not executed.

## 2026-12-13 — Reject malformed outbox journal encoding
- Decode bounded outbox journal bytes with strict UTF-8 validation; malformed sequences are rejected before JSON parsing instead of being silently replaced.
- Added malformed-UTF-8 coverage to the bounded journal test. Not executed.

## 2026-12-13 — Preserve the active outbox store across repeated starts
- Make `SyncManager.start()` idempotent before initializing/replacing the outbox store, avoiding a second in-memory journal instance while transport jobs from the first lifecycle may still be active.
- Runtime/concurrency verification pending.

## 2026-12-13 — Harden outbox recovery retries and journal reads
- Stage recovered records separately and publish them to in-memory state only after repair persistence succeeds, avoiding duplicate records if recovery is retried after a write failure.
- Bound journal input to 512 KiB before JSON parsing and add a JVM test for oversized journal rejection.
- Tests are authored but not executed; runtime validation remains pending.

## 2026-12-13 — Block outbox payload length mismatches
- A completed bounded payload read that detects truncation or excess bytes now durably marks the record `BLOCKED` while retaining the original payload file for diagnosis. Transient I/O exceptions remain retryable.
- Added a regression test for the BLOCKED transition and preservation of payload metadata. Runtime test execution remains pending.

## 2026-12-13 — Reject duplicate outbox payload ownership
- Reject a recovered outbox journal if multiple message records reference the same payload filename, preventing terminal cleanup for one message from deleting another message's data.
- Added a regression test for the unique-payload ownership invariant. The parser fails closed and skips orphan cleanup when the journal violates it.
- Validation remains source-level only; Gradle and test execution are pending.

## 2026-12-13 — Bound durable outbox payload reads

- Replaced unbounded payload `readBytes()` with a bounded streaming read capped by the validated journal length (maximum 32 MiB).
- Reject payload files whose actual length differs from journal metadata, preventing oversized/corrupt files from causing unbounded allocation.
- Added JVM regression coverage for exact, truncated, oversized, and invalid-length inputs. Execution remains pending.

## 2026-12-13 — Keep LAN outbox delivery retryable

- Replaced the fixed three-attempt LAN send with capped exponential retry (500ms–60s) while the peer remains discovered and the current sync lifecycle is active.
- Reuse the exact durable envelope and message ID; only a matching ACK marks LAN delivery complete.
- Restore LAN-only records to PENDING when the peer disappears or sync becomes inactive, without downgrading a concurrent Relay publication. Runtime/build validation remains pending.

## 2026-12-13 — Keep failed Relay outbox publications retryable

- Replaced the three-attempt Relay publish limit with capped exponential retry (1s–60s) while the current Relay lifecycle is active, reusing the exact durable encrypted envelope and message ID.
- Return unconfirmed records to durable PENDING when Relay is disabled, the configured Relay URL is unusable, or the retry loop exits in the same lifecycle generation; avoid messages remaining stuck IN_FLIGHT after transient outages.
- Relay HTTP success remains publication-only and never marks recipient delivery. Source-level review only; Gradle, automated tests, CI, and two-device verification remain pending.

## 2026-12-13 — Bound clipboard image imports and thumbnail decoding

- Enforced a 50 MiB stream limit and actual raster-dimension validation for clipboard images, independent of provider MIME claims; reject invalid images and images above 100 megapixels.
- Switched to collision-safe temporary filenames and corrected thumbnail sampling to downsample against the longest edge.
- Added JVM regression coverage for oversized streams, image pixel bounds, and panoramic thumbnail sampling.
- Source/test review only; Gradle and test execution remain pending.

## 2026-12-13 — Wait for durable clipboard image history writes

- Replaced the fire-and-forget image-history insert in clipboard capture with `addImageAndAwait`, so the serialized capture queue is released only after the repository confirms durable history persistence or bounded retries are exhausted.
- Retry transient retained-but-not-durable outcomes up to three attempts; preserve repository-owned image files when persistence remains unconfirmed and report the capture as failed.
- Validation: source-level review only; Gradle build, automated tests, CI, and device verification remain pending.

## 2026-12-13 — Snapshot trusted peer key bytes before validation

- TrustedDeviceStore now snapshots the caller-provided public-key byte array before validation, then uses only that snapshot for identity checks, duplicate comparisons, and persistence.
- Added an Android instrumentation regression test proving mutation of the caller's original array after approval cannot alter the stored trusted key.
- Source review only; instrumentation, Gradle build, and device verification remain pending.

## 2026-12-13 — Serialize trusted-device roster access across instances

- Added a shared process-wide lock around authenticated roster reads and read-modify-write operations, preventing concurrent TrustedDeviceStore instances from losing approved peers or racing revocations.
- Added an Android instrumentation regression test for concurrent approvals through two instances sharing the same AtomicFile and Keystore alias.
- Source-level review only; instrumentation, Gradle build, and device verification remain pending. Cross-process synchronization is not claimed.

## 2026-12-13 — Serialize HUBSYNC2 replay journal access across instances

- Added a shared process-wide lock for the replay journal's AtomicFile read-modify-write path, preventing concurrent journal instances from overwriting one another's newly reserved session IDs.
- Added an Android instrumentation regression test that writes concurrently through two instances and checks that all successful reservations survive reload.
- Source-level review only; the instrumentation test, Gradle build, and device validation have not run. Cross-process synchronization is not claimed.

## 2026-12-13 — Improve Floating Shelf category filter usability
- Increased the category strip height slightly and gave each filter chip a 40dp minimum touch target with a 56dp minimum width.
- Added localized accessibility descriptions that announce the category, item count, and selected state; chips are keyboard/screen-reader focusable.
- Kept the existing six filters, persisted filter selection, filtering logic, and scroll-to-top behavior unchanged.
- Validation: source-level review only; no successful Gradle build, automated test, or physical-device interaction test is claimed.

## 2026-12-13 — Make Floating Shelf actions easier to use
- Increased item and group pin/unpin and delete controls to 40dp minimum touch targets and centered their icons.
- Added Arabic/English accessibility descriptions and focusability without changing the underlying action handlers.
- Validation: source-level review only; build and device verification remain outstanding.

## 2026-12-13 — Make History browsing denser and clearer
- Reduced History screen side gutters and card/list spacing so more clipboard entries fit in the available viewport.
- Added a live count showing filtered results against the total saved items, updating with the existing search and filter state.
- Preserved the existing search, all six filters, pinned section, and copy/share/pin/delete/clear actions; no repository or data behavior changed.
- Validation: source-level review only; no successful Gradle build or device test is claimed.

## 2026-12-13 — Add HUBSYNC2 coordinator Android integration tests

- Added AndroidJUnit4 coverage for a complete two-identity HUBSYNC2 enrollment exchange using independent Android Keystore identities, replay journals, and authenticated trust rosters.
- Exercise serialized invitation/response/confirmation handoff and require exact fingerprint approval independently on both devices before trust enrollment.
- Add a mismatch case proving that neither side enrolls on a fingerprint mismatch; both pending sessions are explicitly cancelled.
- Tests are authored but not executed. No build, instrumentation, or two-device validation is claimed; HUBSYNC2 remains inactive and HUBSYNC1 unchanged.

## 2026-12-13 — Preserve pending versus consumed replay state
- Keep a newly registered handshake pending in the in-memory registry while its ID is durably reserved against reuse after restart.
- Validate the registry clock before persisting an ID, avoiding unnecessary journal entries for sessions that cannot be created.
- Added a regression assertion for the state distinction; tests remain unexecuted.

## 2026-12-13 — Add Android replay journal instrumentation coverage
- Added AndroidJUnit4 tests against the actual Keystore-backed replay journal.
- Covers persistence across instances, duplicate/malformed IDs, corrupted journal rejection, missing integrity-key rejection, and the 256-entry rolling bound.
- Tests have not yet been executed; no build or device pass is claimed.

## 2026-12-13 — Add persistent HUBSYNC2 replay protection
- Added an app-private AtomicFile journal authenticated by a dedicated Android Keystore HMAC-SHA-256 key, retaining the most recent 256 seen session IDs.
- Persist session IDs before accepting invitations; restore them on registry creation and reject replayed invitations across process restarts.
- Fail closed on missing/corrupt journal data, missing integrity keys, journal exceptions, or failed writes.
- Added production coordinator construction that pairs the persistent replay journal with the authenticated trusted-device roster.
- Added JVM tests for restart replay rejection and journal read/write failure paths. Tests remain unexecuted; no build or device validation is claimed.
- This does not activate HUBSYNC2 or change HUBSYNC1; runtime UI integration and two-device validation remain pending.

## 2026-12-13 — Require signed confirmation at trust-session completion

- Require the actual cryptographic confirmation message in both initiator and responder registry completion paths; verify it against the retained session transcript before trust persistence or session consumption.
- Add a direct coordinator adapter for the authenticated `TrustedDeviceStore` and an explicit pending-session cancellation entry point.
- Update session-registry tests to complete only with a valid signed confirmation.
- Validation remains source-level only; no successful Gradle or JVM test run is available.

## 2026-12-13 — Add mutual fingerprint-gated trust enrollment orchestration

- Add a coordinator around the HUBSYNC2 invitation/response/confirmation flow; each side must explicitly confirm the exact full peer fingerprint before its local trust record can be written.
- Verify signed messages and local identity binding before enrollment; reject mismatches, wrong local initiator keys, malformed/expired sessions, and failed trust persistence.
- Execute the trust-store write as part of the synchronized session-completion transition; consume the one-time session only if persistence succeeds.
- Add JVM regression coverage for both-side approval, wrong fingerprints, persistence failure and retry, wrong local identity, and modified confirmation.
- This remains a non-UI orchestration primitive: no UI, production store adapter, v2 transport activation, or HUBSYNC1 change is included.
- Validation: source-level review only; Gradle and JVM tests have not been run.

## 2026-12-13 — Isolate mutable inputs retained by pairing sessions

- Snapshot the invitation challenge and initiator public-key bytes when a session is registered; snapshot the expected responder public key as well.
- Prevent callers from mutating their original byte arrays after registration and thereby changing the cryptographic inputs of a pending handshake.
- Add JVM regression coverage for post-registration mutation on both initiator and responder session paths.
- Validation: source-level review only; Gradle and JVM tests have not been run.

## 2026-12-13 — Correct session registry test source and document handshake status

- Corrected the session registry test file formatting after source review and retained the substituted-responder regression case.
- Updated the HUBSYNC2 protocol specification with the actual implementation boundary: role-separated codec and process-local session state exist, while UI fingerprint comparison, durable replay journal, trusted-roster enrollment, and v2 activation remain pending.
- Pending session state expires after five minutes by default and is intentionally discarded on process death; a fresh invitation is required after restart.
- Validation: source review only; no successful compiler, Gradle, or test execution is claimed.

## 2026-12-13 — Bind responder sessions to the local installation identity

- Require responder-side session registration to capture the local installation's device ID, fingerprint, and public key.
- Reject a signed response whose advertised responder identity differs from that exact local key, preventing the session registry from accepting a valid signature belonging to an unrelated installation.
- Extend JVM coverage with a substituted-responder attempt before accepting the expected local response.
- Validation remains source-level only; Gradle build and JVM tests have not run.

## 2026-12-13 — Add bounded HUBSYNC2 handshake session registry

- Added a synchronized process-local state registry for initiator and responder roles; only correctly ordered, cryptographically verified responses and confirmations advance a session.
- Rejects duplicate/out-of-order messages, consumes sessions on completion/cancellation, expires pending sessions after five minutes by default (maximum configurable TTL 15 minutes), caps pending sessions at 32, and retains the latest 256 consumed session IDs.
- Added JVM tests for both role flows, replay/out-of-order rejection, duplicate registration, expiry, capacity, and cancellation.
- Pending sessions intentionally do not survive process death; a new invitation is required after restart. This is not a durable replay journal.
- Fingerprint comparison UI, explicit trust enrollment, persistent replay protection, v2 transport/receipts, and activation remain pending.
- Validation: source-level review only; no Gradle build or tests have run. The latest GitHub Actions job failed before exposing any job steps, so it does not establish a Kotlin compile/test failure.

## 2026-12-13 — Implement bounded HUBSYNC2 handshake primitives

- Added a pure Kotlin invitation → responder acceptance → initiator confirmation flow using the existing P-256 identity primitives and Android Keystore identity handle.
- Added distinct role-bound proof purposes to the signed transcript, preventing response/confirmation reflection; proofs bind the session, challenge, ordered device identities, and key fingerprints.
- Added a strict `HUBSYNC2:` codec with version/type separation, length-prefixed fields, strict UTF-8, canonical unpadded Base64URL, and bounded message/key/signature sizes. HUBSYNC1 is not parsed or modified by this layer.
- Added JVM tests for successful mutual exchange, all message codec round trips, session/challenge/identity/signature substitution, role reflection, malformed/non-canonical/trailing/oversized codes, and invalid public keys.
- Not yet implemented: pending-session/replay state manager, out-of-band fingerprint comparison UI, trusted-roster enrollment call site, v2 transport negotiation, signed receipt integration, or activation. Cryptographic signatures alone do not prevent first-contact MITM; explicit fingerprint comparison remains mandatory.
- Validation: source-level review only. Gradle build and JVM tests have not been run; GitHub Actions runner allocation remains unresolved.

## 2026-12-13 — Specify the HUBSYNC2 mutual pairing handshake

- Added `docs/PAIRING_HANDSHAKE_V2_PROTOCOL.md` defining a backward-compatible `HUBSYNC2:` handshake with invitation, responder acceptance, and initiator confirmation.
- Bound the two signature roles to distinct domain-separated purposes, the same session/challenge, both ordered device identities, and both public-key encodings to prevent reflection and transcript substitution.
- Defined strict bounded parsing, canonical Base64URL, replay/downgrade protections, explicit trust enrollment, cancellation behavior, and the out-of-band fingerprint comparison required to mitigate first-contact man-in-the-middle attacks.
- This is a specification only: no handshake codec, UI, trust enrollment call site, v2 transport, or signed receipt activation has been added. HUBSYNC1 remains unchanged.
- Validation: documentation review only; no Gradle build or tests were run.

## 2026-12-13 — Add authenticated trusted-device roster storage

- Added a bounded 64-peer roster persisted through Android AtomicFile and authenticated with an HMAC-SHA-256 key retained in Android Keystore.
- Revalidates every peer public key, fingerprint, and fingerprint-derived v2 device ID when loading the roster.
- Rejects implicit key replacement; supports explicit approval of a new peer and revocation of an existing peer.
- Missing integrity keys, malformed records, invalid MACs, and storage failures fail closed. Existing v1 pairing and history are untouched.
- Added Android instrumentation coverage for approval, reload, tampered-file rejection, revocation, and missing-integrity-key behavior.
- The approval API is not connected to UI or pairing yet and must only be called after mutual cryptographic confirmation and explicit user approval.
- Validation: source-level review only; no tests or Gradle build have been run.

## 2026-12-13 — Add Android Keystore-backed v2 device identity storage

- Added `AndroidKeystoreDeviceIdentityStore` to create/reload an installation-local P-256 signing key under an app-private Android Keystore alias.
- The private key is used through a Keystore key handle and is never serialized or exported; the store fails closed instead of falling back to a software key.
- Added an Android instrumentation test for identity stability across reload, private-key non-exportability, and signing/verification with the Keystore-backed key.
- This does not yet establish peer trust, alter HUBSYNC1, add v2 pairing or signed receipts, or enable v2 in the UI.
- Validation: source-level review only; instrumentation tests and Gradle build have not been run on a device.

## 2026-12-13 — Add isolated v2 device-identity proof primitives

- Added a platform-neutral P-256 public-key fingerprint helper, a 128-bit v2 device ID derived from that fingerprint, and a domain-separated, versioned, length-delimited ECDSA proof transcript for a signer, peer, pairing session, and 32-byte challenge.
- Verification checks the signer's public-key fingerprint before accepting the SHA256withECDSA signature; malformed identity fields, unsupported keys, and oversized inputs are rejected.
- Added JVM tests for valid signatures, session/challenge tampering, wrong keys, invalid fields, and fingerprint stability.
- Scope is intentionally limited: no Android Keystore key generation/storage, trust enrollment, pairing UI or format, signed receipt integration, or v2 activation. Existing HUBSYNC1 behavior is unchanged.
- Validation: source-level review only; the new tests and Gradle build have not been run.

## 2026-12-13 — Specify mutually authenticated device pairing v2

- Documented why the current v1 shared pairing secret authenticates a paired group but cannot prove the unique device identity named by a Relay receipt.
- Specified a non-breaking v2 direction: per-installation Android Keystore signing identity, public-key fingerprint, mutual invitation/response/confirmation, explicit peer approval, signed receipts, and recipient-specific delivery state.
- Documented v1 compatibility, downgrade protection, web/desktop interoperability requirements, key lifecycle, and required protocol/device tests.
- Design only: no pairing code format, key storage, UI, or wire protocol has been changed. Existing v1 pairing remains active; per-device receipt authentication is not yet available.

## 2026-12-13 — Receipt queue integrity and clock-skew handling
- Keep the receipt publisher retrying with capped exponential backoff until queued receipts are accepted or the transport lifecycle stops.
- Do not silently trim or skip malformed, duplicate, or over-limit entries in the pending receipt journal; fail closed and preserve the stored journal for recovery.
- Match receipts to the exact durable outbox message ID without comparing timestamps from different devices, avoiding false rejection when peer clocks drift.
- Keep validating positive issue times and reject implausible future timestamps against the receiving device's own clock; delayed receipts are not expired solely due to receiver downtime.
- Validation remains pending.

## 2026-12-13 — Continuous Relay receipt retry and delayed acknowledgements
- Keep the receipt publisher active with capped exponential backoff (3 seconds up to 60 seconds) while Relay is enabled, rather than stopping permanently after three failed attempts.
- Accept delayed receipts for an existing outbox record using exact message identity; do not compare receipt issue time with the sender's enqueue timestamp because the two devices' clocks may differ.
- Updated the reliability document to reflect the retry worker and delayed-receipt semantics.
- Runtime validation remains pending.

## 2026-12-13 — Durable Relay receipt retries and stricter matching
- Persist encrypted outgoing delivery receipts in a bounded 100-entry local journal before network publication.
- Retry queued receipts after transport startup/rebuild; retain entries through transient failures and remove them only after Relay accepts publication.
- Clear pending receipt entries when pairing is replaced or removed, preventing old-pairing ciphertext from leaking into a new pairing's receipt channel.
- Require a receipt to match the exact outbox message and local sender identity. Timestamp validation is limited to positivity and implausible future values on the receiving device; cross-device enqueue-time comparisons are intentionally avoided.
- Added unit coverage for exact message binding, delayed receipts despite peer clock drift, and invalid/future timestamps.
- Runtime/Gradle validation remains pending; receipt cryptography still uses the shared pairing secret and does not uniquely authenticate a specific peer device.

## 2026-12-13 — Integrate authenticated Relay delivery receipts
- Added an independent persisted Relay receipt cursor and a bounded journal of message IDs whose actual text/image content was durably stored; pairing replacement/unpair clears this state, while legacy secret migration preserves it.
- Receiver now emits encrypted receipts only after durable HistoryRepository persistence and both content/consumed markers commit. Known-persisted duplicates can regenerate a lost receipt; permanent rejections do not claim content delivery.
- Added a dedicated receipt poller. Sender authenticates/decrypts receipts, validates sender identity and exact message ID against the durable outbox, then commits DELIVERED; invalid/replayed receipts cannot delete pending payloads.
- Allowed delayed valid receipts to complete records recovered as PENDING or BLOCKED after restart/payload recovery.
- Preserved legacy content receive compatibility; legacy/malformed sender identity is simply not eligible for receipt generation.
- Multi-peer limitation remains: shared pairing secret means any holder can issue a receipt, and the sender does not yet have an expected recipient identity or per-recipient outbox state.
- Source implementation only; Gradle build, unit test execution, ntfy interoperability, and two-device validation remain pending.

## 2026-12-13 — Add Relay receipt cryptographic foundation
- Added a dedicated, versioned Relay receipt topic derived with its own HKDF info label, separate from the ordinary message topic.
- Added a receipt-only HKDF encryption key and AES-256-GCM authenticated payload using receipt-specific AAD; existing sync-message wire format is unchanged.
- Added a bounded binary receipt binding protocol version, original message ID, sender/recipient device IDs, and issue time, with strict validation for sender binding, distinct device identities, UTF-8, size, positive issue time, and implausible future timestamps.
- Added JVM policy/codec tests for round trips, malformed/truncated frames, invalid identities, sender mismatch, self-receipts, and stale/future timestamps.
- This is cryptographic/protocol groundwork only: Relay subscription, post-persistence receipt publishing, outbox delivery transitions, Gradle tests, and device validation remain pending. Pairing currently does not register one expected remote device ID, so multiple-peer delivery cannot yet be claimed.

## 2026-12-13 — Wire durable outbox into outbound dispatch
- `SyncManager.dispatch` now writes the immutable encrypted envelope and stable message ID to the file-backed outbox before launching LAN or Relay sends; enqueue failure withholds transport sends.
- Matching LAN ACK marks the message delivered and removes its durable record. Relay HTTP publish only advances the record to `PUBLISHED_TO_RELAY`; it is not treated as recipient delivery.
- Added recovery draining for persisted Relay publications after transport restart and for messages queued before the first LAN peer is discovered. Interrupted `IN_FLIGHT` records are reset to pending during transport rebuild.
- LAN peer-discovery recovery now runs its journal/payload file I/O on the IO-backed coroutine scope rather than the NSD callback thread.
- Transport rebuild now joins cancelled poll/send jobs before resetting interrupted outbox records, preventing late transport completions from racing recovery journal writes.
- Each transport restart now advances the lifecycle generation, invalidating stale NSD callbacks and send jobs from the prior configuration before recovery begins.
- Relay recipient receipts, complete multi-peer delivery accounting, and live retry scheduling remain outstanding. No Gradle build, unit test execution, or device validation has been completed.

## 2026-12-13 — Add file-backed durable outbox storage
- Added `DurableOutboxStore` with one AtomicFile payload per encrypted envelope and a separate AtomicFile metadata journal; payload bytes are committed and synced before the journal can reference them.
- Added startup recovery and orphan cleanup. Missing payload references are retained as BLOCKED rather than silently discarded; malformed/unsupported journals fail closed and leave payload files untouched for recovery.
- Terminal delivery/discard commits journal removal before deleting payload files, so a crash can leave only a cleanup-safe orphan. Queue limits and duplicate IDs are enforced by the pure policy layer.
- The store is not yet connected to `SyncManager.dispatch`, transport ACKs, restart draining, or Relay receipts. No Gradle build or tests have run; validation remains source-level only.

## 2026-12-13 — Add pure outbound outbox policy model
- Added an Android-free `OutboxRecord`/state model with validation for opaque message IDs, safe payload filenames, payload sizes, and creation timestamps.
- Added deterministic FIFO ordering, active queue accounting, duplicate-ID rejection, and initial limits of 100 active records / 32 MiB total payload bytes; capacity checks reject rather than evict unconfirmed records.
- Added guarded state transitions for pending, in-flight, relay-published, delivered, blocked, and explicitly discarded records, with JVM unit tests for limits, validation, ordering, and transitions.
- This is stage 1 only: no file-backed payload store, crash-recovery journal, dispatch integration, Relay receipt, or runtime test result is claimed.

## 2026-12-13 — Specify durable outbox and Relay recipient receipts
- Added `docs/SYNC_RELIABILITY_OUTBOX.md` defining enqueue-before-send, file-backed payload storage, bounded queue/backpressure, restart recovery, LAN ACK semantics, and a separately authenticated Relay receipt protocol.
- Explicitly distinguishes Relay HTTP publish acceptance from recipient delivery; no outbox or receipt implementation is claimed in this documentation-only batch.
- Implementation and validation remain pending.

## 2026-12-13 — Persist consumed-message deduplication across restarts
- Store the most recent 500 consumed encrypted-message IDs in app-private SharedPreferences using a synchronous commit before LAN ACK or Relay cursor advancement.
- Restore the bounded journal when SyncManager starts and refresh it before transport restarts (including pairing changes while the process remains alive), so replayed events remain duplicates across restarts; a failed journal commit returns RETRY instead of acknowledging or advancing the Relay cursor.
- Clear the journal atomically when pairing changes or is removed, while preserving it during legacy pairing-secret migration.
- This is a bounded replay-protection window, not an exactly-once guarantee for arbitrarily old messages.
- Validation remains source-level only; Gradle build, unit tests, CI, and two-device delivery tests are pending.

## 2026-12-13 — Retry transient Relay publish failures
- Retry a failed Relay HTTP publish up to three total attempts, with 1 s then 2 s delays, while preserving the same encrypted payload and message ID.
- Cancel further attempts immediately when sync stops, pairing becomes inactive, or the lifecycle generation changes.
- Clarify that HTTP publish success means the Relay accepted the request, not that a recipient device acknowledged or persisted it; a durable outbound queue/end-to-end Relay ACK is still not implemented.
- Validation remains source-level only; Gradle build, unit tests, CI, and two-device delivery tests are pending.

## 2026-12-13 — Validate inbound LAN message IDs
- Apply the ACK frame's 512-byte UTF-8 and control-character constraints to inbound encrypted message IDs before invoking the ACK callback or processing the payload.
- Add pure JVM tests for ordinary and Arabic IDs, empty/control-character IDs, and character-count versus UTF-8-byte-count boundaries.
- This prevents oversized or unsafe IDs from being persisted as consumed while being impossible to acknowledge with the bounded response frame.
- Validation remains source-level only; Gradle build, unit tests, and two-device LAN testing are pending.

## 2026-12-13 — Bound incoming LAN protocol lines and expand ACK frame tests
- Replace unbounded `BufferedReader.readLine()` on accepted LAN sockets with a character-by-character reader capped at 8,000,000 characters, rejecting oversized lines before allocating the full input.
- Extend pure response-frame tests to cover Arabic/UTF-8 IDs, the 512-byte limit, and non-canonical Base64URL encodings.
- Validation remains source-level only; Gradle build, unit tests, and two-device LAN testing are still pending.

## 2026-12-13 — Allow durable LAN persistence before ACK timeout
- Increased the bounded sender response wait to 20 seconds so slower durable history writes have a chance to complete before the sender starts a duplicate retry; EOF from legacy peers still returns immediately.
- Validation: source-level review only; Gradle build, unit tests, and two-device testing remain pending.

## 2026-12-13 — LAN ACK-aware sender/receiver integration review
- Corrected retry diagnostic interpolation and synchronized the protocol document with the implemented three-attempt policy (500 ms and 1 s inter-attempt delays).
- Validation remains source-level only; Gradle tests, CI, and two-device behavior are not yet confirmed.

## 2026-12-13 — Add bounded LAN ACK-aware sending
- LAN senders now wait for a bounded response line after writing the unchanged encrypted payload and accept only a response carrying the exact message ID.
- Matching ACK ends delivery attempts; RETRY, timeout, EOF, malformed/mismatched responses, and socket errors trigger at most three attempts with bounded delays.
- Response reads are capped at 1024 characters; sockets and send jobs remain tracked for stop/unpair cancellation, and each retry reuses the same encrypted line and message ID.
- Legacy receivers remain compatible: no response means unconfirmed delivery, followed by bounded retries rather than a false success.
- Validation: source-level review only; Gradle build, unit tests, and two-device LAN tests remain pending.

## 2026-12-13 — Send LAN receive outcomes from new receivers
- New LAN receive sessions capture the validated message ID and write a Base64URL ACK after consumed/durably persisted outcomes or RETRY after transient failures.
- Duplicate consumed IDs return ACK through the existing receive path; in-flight and persistence failures return RETRY.
- Response-write failure is isolated from the already completed receive result, preserving compatibility with legacy senders that close immediately after writing.
- Validation: source-level review only; sender ACK reading/retries, Gradle build, unit tests, and two-device testing remain pending.

## 2026-12-13 — Add LAN ACK/RETRY response-frame primitives
- Added pure Kotlin response-frame models and strict Base64URL encode/decode helpers for HSACK1 and HSRETRY1; IDs are bounded, UTF-8 validated, and control characters are rejected.
- Added unit tests for ACK/RETRY round trips, malformed and unexpected frames, newline/control injection, empty IDs, and mismatched message IDs.
- Updated the LAN ACK protocol document to mark only the frame-helper stage complete; socket integration, bounded retries, and two-device validation remain pending.
- Validation: source-level review only; Gradle build and unit tests have not been run.

## 2026-12-13 — Bound the seen-message ID cache
- Centralize message-ID retention for both outgoing and incoming sync events.
- Enforce the existing 500-ID cap on every insertion, preventing send-only sessions from growing the in-memory deduplication set without bound.
- Validation: source-level review only; Gradle build, unit tests, and device tests remain unconfirmed.

## 2026-12-13 — Collision-resistant LAN message IDs and ACK protocol design
- Add a random UUID nonce to opaque outgoing message IDs while retaining the original event timestamp for freshness checks; older receivers continue treating IDs as opaque strings.
- Add a unit test proving two messages from the same device with the same timestamp can still have distinct IDs.
- Document a backward-compatible LAN ACK/RETRY response protocol, rolling-upgrade behavior, bounded retry policy, persistence rules, and required integration tests. This protocol is a proposal only and has not been implemented.
- Validation: source-level review only; Gradle build, unit tests, and device tests remain unconfirmed.

## 2026-12-13 — Reject stale Relay events after stop/unpair
- Recheck the Relay lifecycle generation and active pairing before parsing/handling an already-read event and again before passing its payload to the history repository.
- A stale event no longer mutates local history or advances the Relay cursor after a stop/unpair race.
- Validation: source-level review only; Gradle build, unit tests, and device tests remain unconfirmed.

## 2026-12-13 — Cancel in-flight Relay attachment downloads on shutdown
- Track incoming attachment HTTP connections separately from outgoing Relay sends and disconnect them during transport shutdown.
- Bind each attachment download to the Relay lifecycle generation; stale downloads are cancelled and removed from tracking in a finally block.
- Validation: source-level review only; Gradle build, unit tests, and device tests remain unconfirmed.

## 2026-12-13 — Retry pairing-secret decryption after transient Keystore failure
- Do not cache a failed Android Keystore decryption as an empty/unpaired secret; subsequent reads can retry if Keystore becomes available again during the same process.
- Reuse the pairing-secret validator during pairing-code import so its temporary decoded key bytes are zeroed instead of leaving an extra un-cleared copy.
- Validation: source-level review only; Gradle build, unit tests, and device tests remain unconfirmed.

## Unreleased

- Reject malformed or incorrectly sized pairing secrets before persistence or legacy migration; invalid encrypted/legacy values fail closed, and key derivation now handles malformed stored data without crashing. Zero the temporary room-key derivation bytes after use.

- Pairing secret migration now fails closed when Android Keystore persistence is unavailable; legacy data is retained for retry, and derived keys are returned as defensive copies.
- Zero temporary input keying material and HKDF intermediate bytes after derivation; serialize room-ID reads with pairing-key invalidation.
- Clear temporary AES key copies after message encryption/decryption, including exceptional exits.

# HubSync Changelog

## 2026-12-13 — Restore Android build and correct identity-purpose validation
- Fixed four Kotlin compilation blockers in the draft sync branch: EC private-key typing, duplicate replay-journal interface declaration, nullable replay-journal smart casts, and visibility of the pending Relay receipt loader.
- GitHub Actions run `49158447740` compiled the Android app and successfully assembled Debug and persistent-signed Release APKs (version `1.0.4`, build `331`).
- The same run discovered and executed 58 JVM tests; three identity-proof tests failed because the default purpose token `DEVICE_IDENTITY_PROOF` contained an underscore rejected by the validator. The validator now accepts `_`; the fix is committed but awaits a fresh test run. No APK artifact was uploaded because upload currently follows the test gate.
- No two-device sync test or local History/image encryption is claimed.


## 2026-12-13 — Cancel accepted LAN receive sessions on shutdown
- Registered accepted LAN socket handlers as transport jobs before starting them, allowing stop/restart to cancel receive coroutines as well as close their sockets.
- Captured the lifecycle generation for each accepted connection and rechecked started/enabled/paired state before processing incoming lines, preventing stale LAN sessions from continuing after stop or unpair.
- Rechecks sync state when posting a received text to the clipboard and again on the main thread, suppressing delayed clipboard writes after stop or unpair.
- Validation: source-level review only; Gradle build, unit tests, and device tests remain unconfirmed because GitHub Actions runner allocation is unresolved.

## 2026-12-13 — Prevent stale image sends after sync stop/unpair
- Tracked asynchronous image-send jobs with the other transport jobs so lifecycle shutdown can cancel them.
- Captured the sync lifecycle generation for image sends and rechecked started/enabled/paired state both before and after image file I/O.
- Guarded the common dispatch path against inactive sync and stale lifecycle generations, preventing delayed watcher/image work from initiating LAN or Relay sends after stop, restart, or unpair.
- Validation: source-level review only; Gradle build, unit tests, and device tests remain unconfirmed because GitHub Actions runner allocation is unresolved.

## 2026-12-13 — Make pairing secret changes durable
- Changed pairing-secret writes and removals to use synchronous SharedPreferences commits; success is reported only after the encrypted secret is durably stored or both encrypted and legacy keys are removed.
- Added an explicit Boolean result for setting a secret and creating a new pairing secret. Applying a pairing code now validates its version and refuses success if secure persistence fails; relay/cursor settings are not changed before the secret is saved.
- Made unpair disable synchronization but report whether secret removal succeeded. A failed removal keeps the in-memory secret state intact so the UI cannot falsely claim the device is fully unpaired; the UI now reports the failure and allows retry.
- Zeroes the temporary random secret byte array after encoding and immediately invalidates any previously derived in-memory pairing key whenever a secret is successfully replaced or removed.
- Validation: source-level review only; Gradle build, unit tests, and device tests remain unconfirmed because GitHub Actions runner allocation is unresolved.

## 2026-12-12 — Clear cached pairing key on unpair
- Updated `SyncPrefs.derive()` to zero the previously derived key bytes and clear the cached room/key identity when the pairing secret becomes empty. Replacing a pairing secret also zeroes the previous derived key before deriving the new one, reducing the lifetime of stale pairing material in process memory.

## 2026-12-12 — LAN startup rollback
- Added generation- and ownership-checked LAN cleanup when NSD registration/discovery fails or LAN startup throws after opening its server socket. This closes the partial listener and unregisters any successfully created NSD operations without touching a newer lifecycle generation.

## 2026-12-12 — Relay send cancellation
- Updated `SyncManager.httpPost` to rethrow `CancellationException` instead of converting coroutine cancellation into an ordinary send failure; the existing `finally` cleanup still unregisters and disconnects the HTTP connection.


## Unreleased — 2026-12-12 (Draft PR #1)
- Use Android `AtomicFile` for crash-safe history snapshots; explicitly report persistence success or failure and preserve cancellation semantics.
- Wait for initial history hydration before persisting incoming Relay/LAN text or images, preventing early sync traffic from replacing an existing history snapshot.
- Keep incoming sync events retryable until the corresponding history snapshot is durably written; do not advance the Relay cursor on transient persistence failure.
- Preserve image-file ownership across duplicate recovery, failed persistence, Undo, and delayed cleanup.
- Harden attachment downloads with HTTPS/origin/path checks, redirect blocking, and bounded streaming reads.
- Classify Relay attachment download outcomes: retry transient HTTP/network failures, but consume permanent HTTP rejections and oversized responses so one bad attachment cannot block the Relay cursor indefinitely.
- Propagate coroutine cancellation from bounded Relay attachment reads instead of converting service shutdown into a retryable network failure.
- Serialize transport rebuilds with a generation check so delayed restarts cannot revive transports after service stop, and wait for the previous Relay poll job to finish before starting its replacement.
- Track and close the LAN accept job and accepted client sockets during shutdown; prevent duplicate Relay poll jobs and clear only the connection owned by the finishing poll.
- Recheck LAN socket ownership after publishing each accepted socket, closing late accepts that race with shutdown; ignore stale NSD discovery callbacks once LAN transport is stopped.
- Bind NSD registration, discovery, and resolve callbacks to the LAN lifecycle generation; ignore stale callbacks from previous sessions. Track outgoing LAN sockets and Relay POST connections/jobs, and cancel/close them when transports stop.
- Validation status: source review only. No Gradle build, unit tests, device tests, or APK artifact has been confirmed; GitHub Actions runner allocation remains unresolved.

## 1.0.4 (build 331) — 2026-12-03
- Added independent open and closed shelf opacity controls with live preview, including gradient panel colors.
- Reworked the shelf menu hierarchy, added visual glyphs, and moved Settings to the final item.
- Added a dedicated light palette instead of reusing the dark Professional preset.
- Enlarged settings helper text and improved shelf preview proportions; preview now shows open and closed states.
- Increased the FIFO clipboard capture queue capacity to handle longer rapid-copy bursts.
- Preserve captured text in history if the shelf overlay is temporarily unavailable.


> **BFB.AI · Built For Benefits, by AI**

## 1.0.3 (build 330) — 2026-12-03
- Fixed consecutive clipboard capture deduplication when Android reuses clipboard timestamps.
- Improved multi-select hit targets, visible selection count, and item accessibility.
- Reorganized the shelf overflow menu into concise, actionable destinations.
- Fixed QR pairing code layout so long codes wrap below the QR image.

## 1.0.2 (build 329) — 2026-12-03

- Increment Android version metadata for this update.
- Includes the Stage 5 corrective source changes documented below.

## 1.0.1 (build 328) — 2026-12-02

- Preserve queued clipboard snapshots so rapid copy events are not all resolved against the latest clipboard value.
- Keep QR pairing generation and provide a direct Pair device entry from the shelf menu.
- Reorganize the shelf overflow menu into History, Pairing, Groups, Content management, Privacy & Security, and Diagnostics.
- Update the shelf preview while appearance sliders are being adjusted.
- Add BFB.AI brand signatures to the splash, shelf footer, and documentation.
- Use descriptive APK filenames containing app name, version, build number, and build type.

## 2026-12-13 — Floating Shelf density and clipboard ordering

- Tightened grouped-card spacing and compact nested-item padding to expose more useful content within the same shelf viewport; group actions and expand/collapse behavior remain unchanged.
- Kept the clipboard capture queue occupied while an image is being persisted asynchronously. This prevents a later clipboard item from being committed to history ahead of an earlier image capture.
- Source-level checks confirm both changes are present. Gradle compilation, automated tests, and device verification remain pending; no successful build is claimed.

## 2026-12-13 — Clipboard image save timeout ownership

- Cancel the overlay response safety timeout once an image result has been received and asynchronous persistence owns the capture queue. This prevents a slow image save from losing FIFO ownership to the timeout.
- Source reviewed; build and runtime verification remain pending while GitHub Actions cannot assign a hosted runner.


## Clipboard image callback completion hardening — 2026-12-13

- Made image-capture queue ownership release from a `finally` path, so a failure while scheduling a retry cannot strand later clipboard requests.
- Wrapped main-thread image-history handling so exceptions are reported as a failed capture while the completion callback still runs; if the main Handler refuses the callback, the request is released as failed instead of remaining stuck indefinitely.
- Preserved FIFO sequencing: the next capture starts only after image persistence/history handling has completed or failed.
- Validation: source patch and exact callback paths reviewed. Gradle compilation, automated tests, and device verification remain pending; GitHub Actions runner allocation is still unresolved.


## 2026-12-13 — HubSync build and sync-protocol test recovery
- Fixed Kotlin compilation blockers in the draft sync branch: EC private-key typing, duplicate replay-journal interface declaration, nullable replay-journal access, and pending Relay receipt loader visibility.
- Corrected identity-proof purpose validation to accept the underscore in `DEVICE_IDENTITY_PROOF`.
- CI run `49160205328` on commit `731cc6dc30cbf437506d847a729b37d07822bc3e` passed Debug and persistent-signed Release builds plus all 58 JVM unit tests.
- Uploaded and retrieved Debug artifact `16696185225` and persistent-signed Release artifact `16695716715` (version `1.0.4`, build `331`). APK hashes are recorded in `ROADMAP.md`.
- Two-device sync and local History/image encryption remain unverified/open.


## 2026-12-14 — Record HubSync user feedback and next execution batches
- Added `docs/USER_FEEDBACK_2026-12-14.md` with acceptance criteria for clipboard capture, legacy sync, device attribution, Shared group, overflow-menu customization, Note, pairing/import polish, and floating-shelf redesign.
- Defined five isolated implementation batches (A–E), with clipboard/legacy-sync diagnosis first.
- Documentation only; implementation and verification remain pending.


## 2026-12-14 — Batch A source audit (no implementation change)

- Confirmed why existing History is skipped by the sync watcher: initial loaded records are baselined rather than dispatched.
- Identified a privacy/deletion provenance gap that makes automatic legacy backfill unsafe: current dismissed-item tracking is in-memory only, and persisted entries do not retain capture-time privacy eligibility or deletion tombstones.
- Confirmed clipboard capture has both edge-snapshot and delayed Accessibility request paths; rapid-copy overlap still needs deterministic reproduction before modifying queue behavior.
- No source implementation or test/build verification is claimed.

## 2026-12-14 — Clipboard diagnostics from Samsung phone log

- Confirmed a successful Chrome `text/html` copy was saved and queued for sync; LAN delivery was acknowledged. Reopening the shelf correctly recognized the same payload as already handled.
- Recorded inbound text receive events and Relay receipt publication separately from end-to-end delivery verification.
- Diagnosed why an ignored clipboard snapshot can be polled repeatedly: its null text/URI fields do not satisfy the current duplicate guard when a previous `lastCaptured` value is non-null.
- No runtime behavior changed. Reason-specific safe diagnostics, timestamp-reuse-safe suppression, and deterministic regression tests remain pending.

## 2026-12-14 — Overflow menu dismissal defect reported
- Recorded the user-reported issue that the opened menu/list does not close as expected.
- Added expected dismissal behavior and phone/tablet acceptance checks to the feedback plan. No code behavior changed.

## 2026-12-14 — Clipboard rejected-poll and privacy-block suppression

- Added reason-specific rejected-snapshot diagnostics using fixed codes, without logging clipboard content.
- Suppressed repeated polling of identical rejected snapshots while allowing distinct payloads that reuse a platform timestamp.
- Added source-privacy-blocked snapshot suppression in memory only; existing privacy filtering remains unchanged and no clipboard content is persisted by the suppression marker.
- Added JVM policy regression coverage. CI for the latest commit is pending; physical-device burst verification remains open.

## 2026-12-14 — Active clipboard request deduplication

- Prevented the same payload from being queued again while an identical capture is already active, in addition to the existing pending-queue duplicate check.
- Kept distinct payloads independent of coarse/reused Android clipboard timestamps and retained the bounded FIFO queue.
- Added deterministic JVM policy coverage for five distinct code blocks, overlapping duplicate callbacks, active-versus-queued identity, and queue saturation boundaries. CI and physical-device validation remain pending for this patch.

## 2026-12-14 — Legacy history sync safety foundation

- Added capture-time sync provenance to history records; unprovenanced legacy rows and remote rows are excluded from automatic outbound sync.
- Added backward-compatible migration from the old JSON-array history file to a versioned snapshot envelope.
- Added opaque persistent deletion tombstones, Undo restoration, and safe startup cleanup for image paths shared by retained rows.
- Added JVM coverage for legacy migration, snapshot serialization, tombstone identity, and outbound eligibility gates.
- Historical backfill remains disabled pending a user-facing review/selection flow. Current CI is pending; physical-device tests are deferred.


## 2026-12-14 — History retention safety
- Extracted a testable history retention policy.
- Prevented deletion of image files still referenced by retained history entries during startup tombstone cleanup and age-based expiry.
- Persisted age-expiry tombstones before the debounced save to prevent expired text history from reappearing after a crash.
- Added JVM tests for tombstone filtering and shared image-path lifetime.


## 2026-12-14 — History tombstone lifecycle hardening

- Centralized tombstone restore, snapshot, deletion, and Undo operations in a thread-safe ledger.
- Added restart/snapshot regression tests for deletion persistence and Undo restoration.
- Kept legacy rows local by default; no automatic historical replay was enabled.


## 2026-12-14 — Pass FIFO regression tests and hosted CI (run 428)

- Corrected the FIFO queue test harness to reflect production semantics: the initial request is active at offer time, and `complete()` promotes only the next pending request.
- Verified five distinct rapid requests drain in FIFO order and queue saturation rejects overflow without reordering accepted requests.
- GitHub Actions run `49239291657` passed Debug APK, persistent-signed Release APK, all Unit Tests, APK naming, and both artifact uploads on commit `915307b20666954f5fa19aed4cf6e6c24b4233e6`.
- Uploaded artifacts: `HubSync-v1.0.4-build331-debug` (ID `16729045601`) and `HubSync-v1.0.4-build331-release` (ID `16729310112`).
- Physical-device burst validation and explicit legacy-history backfill remain open; this CI result does not establish end-to-end two-device delivery.


## 2026-12-14 — Close Batch A source/CI scope; open Batch B

- Closed the current Batch A source/CI batch after run `49243097535` passed Debug, persistent-signed Release, Unit Tests, APK naming, and both artifact uploads on `4f183a510c196dba40516612b8b366c5e5cabbaa`.
- Recorded the exact Debug/Release artifact IDs and SHA-256 digests in `ROADMAP.md`.
- Explicitly retained two deferred items without overstating completion: physical-device acceptance and the user-facing explicit legacy review/one-time backfill flow. Legacy history remains excluded from automatic outbound sync.
- Opened Batch B for stable device names, received-item attribution, Shared/مشاركة classification, and deterministic per-device colors.


## 2026-12-14 — Recent sharing device visibility

- Added a compact list of devices previously seen sharing items, showing sanitized name, item count, and stable device ID suffix.
- Explicitly labels this as historical/recent activity rather than live connectivity; no false online status is inferred from history.
- Rejects malformed peer IDs from display attribution while preserving the existing sync content path.
- Batch B remains open for a trustworthy live paired-device roster and its lifecycle tests.


## 2026-12-14 — LAN discovery names

- Added optional DNS-SD TXT metadata for the local device display name, preserving the existing service name and transport format.
- Exposed resolved peers with validated IDs, sanitized names, and deterministic per-device color in Sync settings; remove peers on NSD loss or LAN shutdown.
- Clearly distinguishes local-network discoverability from an active connection or transfer; recent Relay peers remain listed separately.

- Added explicit stable device-ID TXT metadata with backward-compatible service-name fallback; ensured transport shutdown clears the visible peer list as well as the internal address map.


- Corrected the LAN peer StateFlow visibility to remain internal and used the Android SDK's `setAttribute(String, String)` API for DNS-SD TXT values, while continuing to decode resolved TXT attributes as UTF-8 bytes.

## 2026-12-14 — Batch B lifecycle and classification tests

- Extracted LAN peer roster lifecycle into a thread-safe, service-keyed component used by runtime discovery, loss, and shutdown paths.
- Centralized DNS-SD peer-ID resolution with validated TXT preference and legacy service-name fallback.
- Unified Shared badge/filter classification and added JVM tests for lifecycle, compatibility, invalid IDs, and blank/missing remote identity.
- Validation pending for the resulting branch head; no test/build success is claimed for this change set.


## 2026-12-14 — Batch B validated and closed

- Closed Batch B on exact branch HEAD `94cd33c34b32774ff6dda389b44240f71ebe0aaf` after GitHub Actions run `49248363405` (run 449) passed Debug, persistent-signed Release, Unit Tests, APK naming, and both uploads.
- Debug artifact `HubSync-v1.0.4-build331-debug` (ID `16733200857`, SHA-256 `a773f94006cf256f4895e5f690a6a602891f091b56f6688ecb6008635a25b14c`).
- Release artifact `HubSync-v1.0.4-build331-release` (ID `16733101227`, SHA-256 `f9ea54f9cf8926f1b93a785442ea2bd2098312d6fd009ccfea8f51d4a5b26f80`).
- Batch B source scope includes sender attribution, Shared classification, stable per-device hue, LAN discovery metadata and lifecycle, backward-compatible DNS-SD identity fallback, and deterministic JVM tests.
- Physical-device validation remains deferred; no active transfer or global trusted-device roster is claimed.

## Next — Batch C
- Fix overflow-menu/list dismissal behavior with regression coverage.
- Audit History search while preserving existing filters and actions.
- Review notes-related History interactions without changing persisted data semantics.


## 2026-12-14 — Batch C menu dismissal and History audit

- Fixed the custom shelf menu's outside-tap dismissal path without intercepting menu-row actions; diagnostic-layer handling remains separate.
- Added a pure dismissal policy and three JVM regression tests.
- Exact-head CI run `49251103514` on `4203b18ffd56222e887d3ef72d6b6e71a11e37fe` passed Debug, persistent-signed Release, Unit Tests, APK naming, and both artifact uploads.
- Debug artifact `16733472307` (`HubSync-v1.0.4-build331-debug`), SHA-256 `6accf399c4dcb948e4c879af8a7347977b3eee8f73f50b12e21dd7c3ac357b44`.
- Release artifact `16732494471` (`HubSync-v1.0.4-build331-release`), SHA-256 `f4c9f2cb252998c527167ef07e8b24ce451278eeb0eeb3798048e3c2b1d616c4`.
- Audited History search: it matches text, source, and group name; All plus six category filters remain unchanged. Shared sender names are displayed but not searchable; adding sender-name matching with regression tests is the next task.
- Confirmed the History model/repository/UI currently have no note field or note workflow. The separate shelf Note requirement remains open; no History persistence semantics were altered.
- Physical-device menu interaction remains deferred.


## 2026-12-14 — History search includes shared sender

- Extended History search to match the sender/device display name already shown on Shared cards.
- Preserved matching against item text, source, and group name, plus all existing filters, sorting, and item actions.
- Extracted a pure search policy and added four JVM regression tests for sender matching, prior fields, case-insensitivity, whitespace handling, and absent metadata.
- Source commits: `d7a470e8bab3a05ecd3a6ce537c618a3134b4b9f`, `610e3ec81759ce1006ca9a1901d37b7f66201b9b`, `5313c683cde65f91d00f72fc85f45205a27b0ee0`.
- Validation pending on the final branch head; no build/test success is claimed for this change yet.


## 2026-12-14 — Standalone Notes feature requested

- Recorded the new independent **ملاحظاتي / My Notes** feature: dedicated note list/editor, create/view/edit/save, search, timestamps, and recoverable delete.
- Kept existing group notes unchanged and explicitly isolated standalone notes from clipboard history and device sync.
- This entry records scope only; implementation and validation have not yet occurred.

## 2026-12-14 — Standalone Notes implementation checkpoint

- Added isolated personal-note storage with stable IDs, title/body, and created/modified timestamps, using a dedicated AtomicFile JSON file in app-private storage.
- Added a standalone Notes list/editor, search, delete confirmation with immediate Undo, and explicit single/all-note Android Sharesheet export.
- Added the main Settings entry point and non-exported NotesActivity registration.
- Added four JVM policy/serialization tests. Build, tests, CI, and device validation are pending.
- Direct HubSync-to-HubSync note transport remains deferred; notes are not routed through clipboard sync or History.

## 2026-12-14 — Explicit HubSync personal-note sharing

- Added a versioned, bounded note-transfer payload and an explicit per-note share action to paired HubSync devices.
- Added a dedicated receive route into standalone local notes, with new local note identity and no clipboard/history/group-note insertion.
- Reused encrypted transport, durable outbox, and delivery acknowledgements; automatic note sync remains disabled.
- Added transfer payload validation tests. Exact-head CI and physical two-device validation pending.


## 2026-12-14 — Build 331 user acceptance feedback
- User reported standalone general notes are not discoverable in the shelf, requested menu ordering still has not been applied, launcher icon artwork appears unchanged, and rapid consecutive clipboard copies still lose items at sub-second intervals.
- Opened a corrective P0 clipboard burst investigation and P1 shelf-notes/menu/icon work. Build 331 CI success is not treated as proof of these user-facing acceptance criteria.

## 2026-12-14 — Corrective HubSync usability and clipboard increment
- Added direct shelf-header access to standalone My Notes and placed it first in the overflow menu.
- Reordered menu actions into primary navigation and secondary management/privacy/status sections.
- Removed delayed clipboard reads triggered by Accessibility copy/selection events; clipboard-change callback remains the immediate snapshot source.
- Added clipboard timestamp to in-flight payload identity so identical text copied again as a new system clipboard event is not deduplicated.
- Increased the service queue pending limit to `Int.MAX_VALUE` to avoid finite queue-capacity drops during normal burst use.
- Switched the default adaptive launcher foreground to the existing HubSync network-mark artwork.
- Build/device validation remains pending; no claim of fixed physical-device burst capture is made.

## 2026-12-14 — Floating Shelf redesign approved

- Recorded user approval for the three-state shelf redesign: edge-docked closed grip, near-square free-position closed tile, and open workspace.
- Confirmed that shape changes with the user's current position; no automatic centering or default-position change.
- Specified header controls, the five-item overflow-menu order, compact menu width, persistent configurable menu visibility/order/search, and in-app diagnostics placement.
- Added the near-square linear Drag here target requirements while preserving existing MIME/privacy checks.
- Canonical specification: `docs/SHELF_REDESIGN_SPEC.md`.
- Documentation/approval only. Implementation and verification remain open.

## 2026-12-14 — Floating Shelf redesign: first source increment

- Added edge-docked closed grip and a near-square free-position closed tile with a shelf-specific icon, count, and "Drag or view" cue; preserved user-controlled position without auto-centering.
- Added Groups, My Notes, Settings, and Close X header controls; removed Settings, Close Shelf, and Diagnostics from the overflow menu.
- Replaced overflow actions with the approved five-item order and compact configurable width.
- Added persistent menu ordering, per-action visibility, master visibility, search visibility, header visibility, reset, and long-press drag reorder UI.
- Added keyboard focus handling for menu search.
- Added a configurable square Drag here target and linear vector icon.
- Added a quick-note card above shelf content backed by standalone My Notes storage.
- Added menu-order normalization tests.
- Build, automated test execution, exact-head CI, and physical-device acceptance remain pending.

- Extracted closed shelf sizing into a pure policy and added JVM tests for edge, free-position square, opt-out, and hidden states. Execution is pending.

- CI note: run 49366202539 was cancelled before runner assignment on an earlier checkpoint; no build/test result or artifact was produced.

- Compact the default edge-docked shelf grip to 38 × 82 dp; migrate only untouched legacy defaults and preserve custom sizing/position.

- Stabilized menu reorder item identity during drag and made the quick-note card open a new standalone note directly.

- CI run 49367163902 passed Debug, signed Release, Unit Tests, XML validation, naming, and uploads at intermediate commit b206d9d. Later source refinements still require exact-head CI.

- Exact-head CI run 49368100804 passed Debug, signed Release, Unit Tests, Android resource XML validation, artifact naming, and uploads at 008d8617bf8937ebcedb8ad157ca278b6a7a6461. Device acceptance remains pending.



## Unreleased — 2026-12-14

- Hardened Floating Shelf menu drag reordering by centralizing the move policy and adding regression tests for direction, boundaries, unknown IDs, and hidden-action retention.
- Validation: GitHub Actions run 49391037236 was cancelled while newer commits were pushed; a fresh run is required on the settled branch head. Physical drag interaction and restart persistence remain unverified on device.


### Unreleased — 2026-12-14
- Corrected a missing SettingsActivity import discovered by CI while compiling the shelf menu reorder hardening. Fresh exact-head CI remains pending.


## Unreleased — 2026-12-14 — Notes and Floating Shelf depth

- Added separate elevated title/body surfaces and a formatting toolbar to standalone My Notes.
- Added bold, italic, underline, bullet-list, and restrained text-color formatting; saved-note previews render the formatting markers.
- Restyled saved notes as rounded elevated cards with a subtle outline.
- Added Settings controls for floating-shelf 3D treatment, elevation depth, and corner rounding; applied the appearance to shelf tiles, quick note, item/image cards, and groups.
- Build, automated tests, artifact upload, and physical-device validation are pending for this increment. Earlier CI run 557 does not include these commits.


## 2026-12-15 — Standalone Notes visual polish

- Split the note editor into rounded elevated cards for title, quick formatting, and body content, following the active app theme.
- Added lightweight selection formatting for bold, italic, underline, bullet lines, and four text colors; saved-note previews render these styles.
- Formatting is stored inline in the existing note body field; no migration is required for existing plain-text notes.
- Not yet build-verified: CI run 557 is for the preceding source commit, not this Notes change. Exact-head Debug/Release/Unit Tests and physical-device review remain pending.

## 2026-12-15 — Visual acceptance repair batch

- Restored the first Floating Shelf glyph as the default Android launcher artwork through the existing `ic_hubsync` adaptive icon; kept the package ID, launcher alias identity, and signing configuration unchanged.
- Isolated the pairing QR in a white, padded scan area and moved pairing instructions below it so text cannot cover the QR quiet zone.
- Made the PairingActivity root explicitly paint the app's Material theme background, preventing the Android window's dark default background from showing through in day mode.
- Fixed Floating Shelf depth rendering by allowing row/list shadows to draw beyond child bounds and applying elevation + Z translation + explicit shadow colors to floating cards.
- Validation pending: XML/resource validation, Debug and signed Release builds, JVM tests, QR decode verification, and physical device acceptance. No device pass is claimed.

## 2026-12-15 — Visual repair build correction

- CI run 587 exposed a missing `fillMaxSize` Compose import in the QR layout; added the import in `SyncUi.kt`.
- Follow-up shelf depth hardening disables root-outline clipping that could suppress child shadows and routes the quick-note card through the shared depth helper.
- New validation run is being monitored. Previous failure was a compile error, not a QR or theme runtime test result.


## 2026-12-15 — Approved Floating Shelf layout direction

- Approved one compact toolbar containing My Notes, Settings, a searchable Groups dropdown, overflow, and Close; no second persistent group-name strip.
- Approved merging the existing Groups list and Shelf content list into one expandable/collapsible content area while preserving all existing data and sync semantics.
- Display filters (All, Text, Images, Links where supported) stay compact; overflow actions are grouped to avoid a long flat menu.
- All new toolbar actions, filters, search, and 3D surfaces require independent visibility/customization controls in Settings, safe reset/recovery, and preview/apply/cancel where practical.
- Pairing QR must have an unobstructed scan zone with instructions below/outside; Pairing follows the app's effective Light/Dark/System theme.
- 3D appearance is configurable globally and per supported surface (shelf, groups, items/images, quick note), including depth and corner rounding.
- This is approved design scope only; unified-layout implementation and physical acceptance have not yet been completed.

## 2026-12-15 — Repair CI run 593

- CI run 49478566516 passed Android resource validation, Debug, persistent-signed Release, JVM unit tests, and both artifact uploads at 3c33e5d49bd9ab82fced79c226b73d56a51dfd3f.
- Artifacts: Release 16851825345, Debug 16851635239. Automated success does not replace QR decoding or physical-device confirmation.


## 2026-12-15 — Pre-closure audit and repository hygiene

- Added mandatory pre-release audit covering functional optimization, architecture/security review, repository cleanup, Arabic user documentation, and cryptographic signing verification.
- Added Arabic user guide draft and refreshed repository README navigation.
- Corrected a Keystore identity data-class warning that would become a Kotlin 2.1 error; exact-head CI run 49500011495 passed.
- Inspected Release APK signer continuity against the preceding CI Release artifact; v1/JAR signature verified and certificate fingerprints match. Installed-device and APK v2/v3 verification remain pending.
- Retired the stale ZIP import workflow and archive, moved historical patch notes to docs/archive, consolidated design/privacy documents, and rewrote security status to distinguish implemented controls from planned work.

## 2026-12-15 — Floating Shelf card naming and menu ordering

- Added optional individual names for text and image cards, with save/edit/clear controls and local snapshot persistence.
- Added a Settings switch to show/hide the card-naming action without deleting existing names.
- Added a visible reset for the existing drag-reorderable overflow menu. Default sequence remains Groups & multiselect, Cleanup & undo, History & shelf, Private mode, Pair device.
- Added regression coverage for card-name persistence and legacy records. Exact-head CI run 630 is pending.


## 2026-12-15 — Restore original Shelf launcher mark

- Restored the original stacked-shelves mark as the app's launcher icon for existing installations, using the existing `ic_shelf_launcher_fg` adaptive-icon asset.
- Added a one-time preference migration that changes the saved launcher choice to Shelf without clearing or rewriting history, images, notes, groups, pairing, or other app data.
- On app startup, launcher alias state is reconciled with the saved icon preference. Later manual icon choices remain supported.
- Source commits: `5abc1b74160383048dc7d8ed650c45f6936d1a89` and `c94ca5cf63d05f9a7e0d9c8538c33cc4486fb109`. CI and physical launcher rendering are pending; launcher cache refresh may depend on the device launcher.


## 2026-12-15 — APK identity and versioning checkpoint

- Exact PR head `51a57eb33a82830676b17fd86adfd1cb85809ba8` passed GitHub Actions run 662: Debug APK, persistent-signed Release APK, certificate continuity, resource XML validation, and JVM unit tests.
- Retrieved Release APK SHA-256: `d6b61d0715f55251ee40063126de5f33df45c6066e8bf4b567d94eaa66815a33`; containing artifact ZIP SHA-256: `1f371982555e6570a7867b4a5c0c330ff77c97626a462df9345c9946dc9283d9`.
- The launcher manifest already referenced the HubSync adaptive icon. This batch also sets the same resource as `roundIcon` and restores the cyan vertical accent in the launcher glyph. Since `minSdk=26`, adaptive icon resources cover the supported Android baseline; no pre-26 raster fallback is required.
- The CI workflow now derives a unique `versionCode` from each new GitHub Actions run and appends it to the base version name (for example, `1.0.4+663`). Debug and signed Release builds receive the same assigned version. The workflow also checks package ID, label, version, and embedded application-icon metadata inside each APK.
- Source changes are not yet validated by a new CI run. The previously retrieved APK has not been installed on the user's device; file-manager icon rendering remains device/file-manager dependent.


## 2026-12-15 — Settings and Floating Shelf review repairs

- Added Settings color pickers for panel border, source metadata, neutral text cards, and image cards.
- Fixed live refresh of the closed shelf tile's 3D elevation, outline, fill, border, and corner radius after settings changes.
- Kept global, shelf-tile, and group 3D toggles distinct; item/image cards follow the global 3D master.
- Changed quick-note card tap to open the editor directly; the header pencil still opens the full notes list.
- Source commits: `9ce870f801e6416aa5401cabacab884b6776baa1`, `47e4bad9ed13affd4a638b85af6c225bb94bb5fb`.
- Exact-head CI/APK and physical-device validation remain pending.

- Completed a key-to-control pass across 77 registered settings and exposed the previously missing card-gradient-end opacity slider.
- Source commit: `d46e2645ced54272ec97b5874f0683e85d3b2dd8`. Exact-head validation pending.


- Reviewed current Context7 Compose Foundation and AndroidX guidance for IME and bring-into-view behavior; kept existing `imePadding` and vertical scrolling pending device evidence.
- CI status clarified: latest successful run #679 is for main SHA `339d9518c63ea351dbeaf1a0917934c0fd1b8d78`, not this branch. Current branch head has no workflow run.

 
## 2026-12-15 — Settings import integrity

- Settings import now stages and validates the complete JSON payload before applying settings or privacy changes, preventing malformed late fields from leaving partially imported values.
- Added Android instrumentation regression coverage for malformed payloads, incorrect types, valid imports, and unsupported schema versions.
- Validation status: source changes read back from GitHub; tests and exact-head APK build are pending.

 
## 2026-12-15 — Transactional Settings import hardening

- Settings JSON import now validates the full payload before applying any changes, including supported setting types and nested privacy values.
- Invalid schema versions, wrong types, unsupported icons/presets/font/behavior options, malformed privacy lists, and unsupported auto-wipe periods are rejected without partial application.
- Added five Android instrumentation regression tests and CI compilation of the instrumentation test APK.
- Validation remains pending: no exact-head CI run, instrumentation execution, or APK exists for current head `8636363e2b292a0675be039743070c9cda6d8212`.


## 2026-12-15 — CI verification fix

- Fixed run 686's sole failure: APK identity validation was scanning the instrumentation-test output alongside app APKs.
- Restricted validation to Debug and Release application output directories; retained package/version/label/icon assertions.
- Commit: `73bbcdfd10f91ee3e59f465b894c86e7addb7cd4`. Exact-head rerun pending.



## 2026-12-15 — Floating Shelf layout and drag corrections

- Reserved header space for the HubSync title and replaced the crowded “All · Links” header label with a compact group-navigation control.
- Kept category labels, card metadata, group notes, and the closed-shelf count to one line with ellipsizing.
- Disambiguated repeated group names for display only; persisted data and group membership remain unchanged.
- Added an explicit open-state drag handle wired to the existing shelf movement gesture.
- LAN logs show transient socket timeouts followed by delivery acknowledgements; retry/peer behavior remains under review. Context7 is not part of runtime behavior.
- Validation: source changes are committed; exact-head CI and physical-device acceptance are pending.

## 2026-12-15 — Floating Shelf root-cause fixes

- Fixed the open-shelf drag grip’s actual view hierarchy and visibility: it is now attached above the toolbar and visible only while the shelf is open (`f4506f8`).
- Unified duplicate group-name display in the “Add to group” selector with the navigation/card display, without changing stored group names or IDs (`c05fbc0`).
- Exact-head CI and physical-device validation remain pending; no APK is approved from these changes yet.

## 2026-12-15 — Feature-branch CI enablement

- Added the active feature branch to the workflow's push trigger so the branch can validate itself without changing `main`.
- Run #688 started on exact SHA `d3778b9`; result and APK artifact verification pending at this entry.
- Previous successful run #687 is based on older SHA `86e4ed9` and is not the build for the latest shelf repairs.
