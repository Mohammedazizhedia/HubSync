# HUBSYNC2 — Mutual Trust and Replay Epoch Design

Date: 2026-12-17
Status: PARTIALLY IMPLEMENTED — mutual-trust persistence/coordinator code added; exact-head CI pending; replay epochs and transport remain unimplemented

## Scope

Close two security gaps in the existing HUBSYNC2 foundation before it is connected to UI or transport:

1. The current three-message handshake lets the initiator persist the responder as trusted before the responder user has approved the initiator.
2. The persistent replay journal now correctly fails closed at 256 IDs, but that is a per-installation lifetime ceiling until a safe epoch policy exists.

This design reuses the existing P-256 Keystore identity, fingerprint review, session registry, authenticated roster, AtomicFile journal, and HUBSYNC2 version separation. HUBSYNC1 remains unchanged and must never be silently upgraded or used as a fallback.

## A. What 256 means today

The replay journal is local to one app installation and records session IDs accepted by that installation, whether it is acting as initiator or responder. It is not a device-count, image-count, transfer-size, or number-of-paired-devices limit.

- IDs 1–256 can be recorded.
- A new ID after capacity is rejected.
- Previously recorded IDs are never evicted.
- The ceiling is currently lifetime-scoped because invitations have no authenticated expiry/epoch.
- Do not clear the journal, rotate its HMAC key, or raise the cap as a workaround.

The fail-closed behavior is the safe temporary state, not the intended permanent UX.

## B. Authenticated epoch and expiry

### B1. Versioned invitation fields

Introduce a new HUBSYNC2 protocol version (do not reinterpret existing v2 bytes) whose invitation carries:

- protocol version and message type;
- 128-bit random session ID and 256-bit challenge;
- initiator canonical device ID, fingerprint, and public key;
- monotonically increasing initiator epoch;
- issued-at and expires-at timestamps;
- initiator signature over the complete canonical invitation transcript, including all fields and a domain-separation label.

The responder verifies key/fingerprint/device-ID binding, signature, timestamp bounds, and expiry before reserving the session ID. Keep the accepted lifetime short and bounded (maximum 15 minutes, consistent with the current session TTL). Reject future-issued invitations outside a small documented clock-skew allowance. Never trust unsigned expiry fields.

### B2. Persistent epoch state

Persist, per initiator canonical identity, the highest authenticated epoch accepted by this installation. Protect the record with the existing Keystore-backed integrity mechanism and atomic persistence.

- Lower epoch: reject.
- Same epoch: consult the exact-ID replay journal; duplicates reject.
- Higher epoch: accept only after verifying the initiator signature and all invitation checks, then atomically advance the high-water epoch and begin a fresh bounded replay set for that identity/epoch.
- The high-water mark must survive process death and ordinary app updates. Epoch/replay state must be excluded from cloud/device backup and bound to the non-exportable Keystore identity; a missing or mismatched state/key after restore or reinstall requires fail-closed recovery, never an automatic empty journal.
- If the integrity record is missing, corrupt, rolled back, or cannot be authenticated, fail closed and require a separately designed recovery/re-pair flow. Do not silently reset to epoch zero.

The initiator increments its epoch durably before issuing invitations in that epoch. A full 256-ID set triggers a durable epoch increment and new signed invitations; it does not delete or reopen IDs in the prior epoch. A receiver that accepts the new epoch rejects all older-epoch invitations from that identity, including delayed ones. This intentionally expires outstanding invitations from prior epochs.

### B3. Capacity and atomicity

Retain a hard per-identity/per-epoch cap of 256 IDs. Journal update and epoch high-water advancement must be one crash-safe transaction (or a recoverable two-record protocol with an explicit commit marker). Never advance the high-water mark while losing the only durable replay state for the new epoch. Test crashes at every persistence boundary.

The design must also bound the number of tracked initiator identities so an attacker cannot exhaust storage by presenting many valid identities. New identity admission must be tied to explicit fingerprint review and bounded pending state, not merely receipt of an invitation.

## C. Mutual approval state machine

Use a new versioned message type for a responder-signed approval acknowledgement. Keep existing v2 message decoders intact for compatibility, but do not treat old three-message sessions as mutually trusted.

### C1. Exchange

1. Initiator creates signed, expiring invitation.
2. Responder verifies it, displays the initiator's full fingerprint, and returns its signed response.
3. Initiator verifies the response, independently compares the responder's full fingerprint, approves, and sends its signed confirmation. The initiator stores the responder as PENDING, not transport-eligible.
4. Responder verifies confirmation, independently compares the initiator's full fingerprint, approves, persists its local trust decision, and returns a responder-signed approval acknowledgement bound to the session, challenge, both canonical IDs, both fingerprints, and the exact confirmation transcript.
5. Initiator verifies the acknowledgement and promotes the pending responder record to MUTUALLY_CONFIRMED.

### C2. Durable state and retries

Persist explicit states, not a boolean trusted flag:

- PENDING_LOCAL_APPROVAL / AWAITING_PEER_APPROVAL;
- MUTUALLY_CONFIRMED;
- REJECTED, CANCELLED, EXPIRED, or PERSISTENCE_ERROR.

The responder must persist its approval and the exact acknowledgement bytes before reporting the acknowledgement as sent. It must be able to resend the same acknowledgement idempotently after process restart until the pending exchange expires or the initiator's acknowledgement is recorded. The responder may mark its local roster MUTUALLY_CONFIRMED in the same durable transaction that stores its approval and exact acknowledgement: the initiator's signed confirmation already proves the initiator approved the responder. The initiator marks its own roster MUTUALLY_CONFIRMED only after verifying the acknowledgement. The responder must retain and resend the stored acknowledgement idempotently until the session expires; the initiator must process duplicate acknowledgements idempotently.

Only MUTUALLY_CONFIRMED entries may be used for HUBSYNC2 transport, recipient snapshots, or canonical identity migration. Pending entries must not be exposed as paired/trusted recipients.

If the acknowledgement is lost, the initiator remains pending and requests/rescans the same acknowledgement; the responder resends its durable acknowledgement. Do not create a second trust record or a new session for a retry. If the bounded session expiry passes, require a fresh handshake and user approvals.

### C3. Failure and downgrade behavior

- Fingerprint mismatch or user rejection: terminate the session; do not create a confirmed roster entry.
- Persistence failure: do not send a success acknowledgement or enable transport.
- Invalid signature, wrong role, wrong session/challenge, wrong epoch, expiry, or replay: reject without fallback.
- HUBSYNC1 codes can never satisfy HUBSYNC2 approval.
- HUBSYNC2 parse/verification failure must never be retried as HUBSYNC1.
- Preserve existing HUBSYNC1 pairing and stored secrets untouched.

## D. Required implementation slices

1. Add protocol-v3 models/codecs and cryptographic tests for signed invitations, expiry, epochs, and approval acknowledgement.
2. Add durable epoch/replay repository with crash-safe atomicity and bounded identity admission.
3. Extend coordinator/session state to persist pending approval and idempotent acknowledgement retries.
4. Change tests so initiator roster is not transport eligible before valid acknowledgement; add lost-ACK, duplicate-ACK, process-restart, expiry, clock rollback, journal-full, epoch-advance, and tamper tests.
5. Add downgrade-separation tests for HUBSYNC1/HUBSYNC2.
6. Run JVM tests and Android instrumentation separately; then exact-HEAD CI.
7. Only after those pass, wire a distinct HUBSYNC2 UI. Transport identity migration remains a later gate.

## E. Acceptance criteria

- More than 256 legitimate invitations can be handled over time by authenticated epoch advancement without deleting replay history inside an epoch.
- Replaying any previously accepted invitation from the current or an older epoch is rejected.
- An unauthenticated party cannot advance an epoch or reset replay state.
- Process death, ordinary updates, backup/restore, detected clock rollback, HMAC failure, or storage corruption cannot silently reopen an old invitation. The implementation must explicitly document that a fully privileged rollback of both app-private state and device security state cannot be cryptographically ruled out offline without a hardware monotonic counter or trusted external witness; do not claim protection beyond the platform guarantees.
- No device becomes transport eligible until both user approvals are cryptographically evidenced and the local record is MUTUALLY_CONFIRMED.
- Lost/duplicate acknowledgement delivery is recoverable and idempotent.
- HUBSYNC1 behavior and queued legacy data remain unchanged.

## Implementation checkpoint — 2026-12-17

The first isolated cryptographic/wire primitive has now been added:
- `androidApp/src/main/java/com/bfbai/superhub/sync/PairingApprovalAcknowledgementProtocol.kt` — distinct `HUBSYNC3-ACK:` responder-signed acknowledgement bound to the exact encoded initiator confirmation digest, session challenge, and both canonical identities.
- `androidApp/src/test/java/com/bfbai/superhub/sync/PairingApprovalAcknowledgementProtocolTest.kt` — JVM regression tests for valid round-trip, altered confirmation/challenge/digest, wrong responder key, malformed/non-canonical encoding, and oversized signatures.

This is only the ACK primitive. The existing coordinator does not call it; there is no durable pending/confirmed roster state, responder ACK outbox/retry, signed expiring v3 invitation, epoch high-water store, crash-safe replay epoch transition, or transport eligibility gate yet. Tests and Android compilation have not been executed. No APK, physical-device verification, release, or merge is claimed.


## F. Persistence boundary refinement — source-audit result

The current source layout rules out a safe implementation that merely adds a second pending file beside the existing trusted roster:

- `TrustedDeviceStore` owns the authenticated `HSTRUST1` format and exposes the final trusted roster.
- The responder must durably store both (a) its local approval of the initiator and (b) the exact signed ACK bytes to be retried. These two facts must commit together; otherwise a crash can leave a trusted responder record with no recoverable ACK, or an ACK that claims approval which was not durably recorded.
- The initiator must durably retain the exact invitation, response, and signed confirmation until it receives a valid ACK. This state must survive process death and must not be returned by `listTrusted`/`isTrusted`.
- On valid ACK, the initiator's pending record must be promoted to confirmed trust in one authenticated atomic-file transaction. Duplicate ACKs must be idempotent; mismatched session, challenge, peer key, or confirmation digest must not mutate storage.

### Required storage API shape

Implement one versioned authenticated state repository (or a rigorously atomic equivalent) with two disjoint namespaces:

1. **Confirmed peers:** the only namespace returned by `listTrusted` and queried by `isTrusted`. Existing `HSTRUST1` records must be migrated as existing confirmed records without changing keys, timestamps, or identity fields. Migration must be crash-safe and must never silently reset the HMAC key or discard an unreadable legacy file.
2. **Handshake state:** bounded pending initiator transcripts and responder ACK outbox entries, keyed by the 32-hex session ID. Never surface these entries as trusted peers.

Minimum operations (all synchronized and authenticated):
- `saveInitiatorPending(sessionId, invitationCode, responseCode, confirmationCode)`: idempotent only for byte-identical transcript; conflicting data rejects.
- `approveResponderAndStoreAck(sessionId, peerRecord, exactAckCode)`: one atomic commit of confirmed peer plus exact ACK outbox entry; an existing identical entry returns the same ACK, conflicting peer/transcript rejects.
- `loadResponderAck(sessionId)`: returns the exact previously committed ACK for retry; no re-signing or regeneration.
- `promoteInitiatorAfterAck(sessionId, verifiedPeerRecord, exactAckCode)`: one atomic commit that removes pending state and adds the peer to confirmed state; duplicate identical ACK returns success without duplicate records.
- `cancelOrExpirePending(sessionId)`: removes only eligible unconfirmed pending data, never confirmed peers or replay history.
- `listTrusted`/`isTrusted`: read confirmed peers only.

Bound total file size, peer count, pending sessions, ACK outbox entries, string lengths, and encoded transcript lengths before allocation. Verify the full HMAC and every record invariant before returning any state. Preserve Android `AtomicFile` rollback behavior; if a key is missing or authentication fails, fail closed and do not create a replacement key over existing data.

### Coordinator transition contract

- Initiator fingerprint approval: create signed confirmation, durably save the pending transcript, return confirmation; do **not** call `approvePeer`, do not expose the peer as trusted, and do not consume the session as completed.
- Responder fingerprint approval: create the responder ACK, then atomically save the responder's confirmed peer and exact ACK outbox entry. Only after that commit succeeds may the ACK be returned/sent. The responder may then consume the in-memory session because retry state is durable.
- Initiator receives ACK: load the persisted transcript, verify ACK against the exact invitation/response/confirmation and responder key, then atomically promote to confirmed trust. Only then consume the pending session.
- Lost ACK: responder returns the exact stored ACK. Duplicate ACK: initiator's promotion is idempotent. Expired/rejected session: clear only pending transcript/outbox material according to the authenticated expiry policy; never clear replay IDs.

### Migration and acceptance tests

- Read an existing HSTRUST1 file unchanged; after first successful v2 write, confirm all previous peers remain trusted and new pending entries remain invisible.
- Crash/failure injection before write, during AtomicFile write, after responder commit but before ACK handoff, and after initiator promotion.
- Missing HMAC key, corrupt envelope, duplicate IDs, duplicate peer IDs, mismatched key/fingerprint, oversized transcript, and capacity exhaustion all fail closed.
- Initiator is not trusted after its local fingerprint approval or after sending confirmation; it becomes trusted only after a valid ACK.
- Responder is not trusted before its own fingerprint approval; after approval it has both a confirmed peer and durable exact ACK available for retry.
- Lost ACK/restart/retry and duplicate ACK/restart remain idempotent; altered ACK never promotes.
- Existing HUBSYNC1 secrets, roster data, and transport remain untouched.

This refinement is design-only. It deliberately precedes code changes because independent roster and ACK files cannot provide the required single-transaction responder guarantee without a recovery protocol.


## G. Implementation checkpoint — 2026-12-17 (code added; verification pending)

The following implementation has been added on branch `fix/atomic-mutual-trust-store-2026-12-17`:

- `AtomicPairingStateRepository.kt`: one HMAC-authenticated `AtomicFile` envelope for confirmed peers, pending invitation/response/confirmation transcripts, and exact responder ACK retry data. Existing `HSTRUST1` bytes are read with the original Keystore alias and are upgraded to `HSTRUST2` only on a successful state write. Missing keys or failed authentication remain fail-closed.
- `TrustedDeviceStore.kt`: compatibility facade now reads/writes confirmed peers through that shared repository.
- `PairingTrustEnrollmentCoordinator.kt`: responder transcripts are persisted before response handoff; initiator transcripts are persisted before fingerprint approval is completed; confirmation is attached durably; responder approval stores the peer and exact signed ACK in one transaction; initiator promotes only after verifying the ACK. A restarted coordinator can resume from the authenticated transcript, and the responder can retrieve the exact ACK for retry.
- Instrumentation coverage added/updated for authentic HSTRUST1 migration, atomic responder peer+ACK persistence, restart recovery on both sides, duplicate ACK idempotency, tampered ACK rejection, and fingerprint mismatch.

### Not yet accepted / remaining gates

- The newest CI run must pass on the exact current branch head. Earlier runs were cancelled while a stale emulator instrumentation job remained active; no success is claimed for the new code.
- ACK outbox expiry/retention and cleanup policy still needs implementation so the bounded outbox does not become a permanent pairing ceiling.
- The replay journal's 256-session lifetime ceiling still has no authenticated epoch/high-water implementation. Do not clear it or increase the cap as a workaround.
- Signed expiring invitations, epoch transition atomicity, rollback handling, full failure-injection tests, and HUBSYNC1 downgrade-separation tests remain open.
- The coordinator is not yet wired to the pairing UI or LAN/Relay transport. No peer is authorized for transport from this code alone.
- No merge, release, APK delivery, or physical two-device validation is claimed.


## H. Follow-up audit — 2026-12-17 (after PR #5 implementation)

This section supersedes earlier statements above where the implementation status has since changed.

- The responder-signed approval acknowledgement is implemented in the coordinator/protocol. The responder stores the exact ACK atomically with its confirmed peer; the initiator promotes only after validating the ACK.
- A signed ACK-delivery receipt protocol is also present. The responder deletes the exact persisted ACK only after validating the receipt against the trusted initiator identity. This is not an ACK-expiry policy: bounded retention/expiry and cleanup remain to be specified and implemented.
- The exact PR #5 Release build succeeded. The exact-head Android instrumentation job is still in progress; the API 34 emulator installation step has not completed, so no instrumentation pass is claimed yet. An earlier attempt was rate-limited by Maven Central HTTP 429 before tests started.
- The replay journal remains HMAC-authenticated and no-eviction, but no rollback-resistant epoch/high-water anchor is implemented. An older valid authenticated file can still be restored; integrity authentication alone does not establish freshness.
- The active UI and `SyncManager` remain HUBSYNC1-only. The legacy backfill ledger covers explicitly selected content/history items, not migration of HUBSYNC1 pairing secrets or short transport identities into HUBSYNC2 canonical identities.
- HUBSYNC2 transport integration, explicit legacy pairing migration, and physical two-device acceptance remain blocked.

The current consolidated gap list and execution order are maintained in `docs/HUBSYNC2_SOURCE_GAP_AUDIT_2026-12-17.md`.

## Operational decision checkpoint — 2026-12-18

The source audit and CI state were rechecked against PR #5 head `62dc24fe0d50b9980c4214086f43c655929981f1`. Six commits after source checkpoint `c7d6f9e8832a6558997167d83b7b722ccda6851c` change documentation only.

- Build job in run `50142848511`: Debug, persistent-signed Release, XML validation, and JVM Unit Tests passed.
- Android instrumentation retry job `154862211750`: currently in progress at Android SDK setup; emulator installation and instrumentation have not started. No Android instrumentation pass is claimed.
- No Android Keystore API in this implementation supplies a general-purpose monotonic counter. A local HMAC-protected epoch file remains rollbackable with an older valid snapshot. Do not ship a claimed anti-rollback guarantee based on it.
- Before implementation, choose and threat-model one of: (a) a trusted external/online witness that stores the latest epoch, including offline availability and privacy implications; or (b) an explicit user-confirmed re-pair/recovery policy that discards old trust and requires fresh fingerprints after loss/rollback suspicion. If offline use is mandatory, explicitly accept that fully privileged restoration of both app-private state and the corresponding device security state cannot be cryptographically excluded by this software design.
- Keep the current replay journal fail-closed at 256 until that decision is reviewed. Do not clear IDs, rotate its key, or add a plain local counter.
- ACK outbox expiry/retention is a separate required change. Implement it only with versioned authenticated persistence migration, bounded cleanup semantics, restart/lost-receipt tests, and no premature ACK deletion.

The pairing UI and LAN/Relay transport remain HUBSYNC1. No HUBSYNC2 UI or transport should be enabled until the trust and identity integration gates are complete.
