# HUBSYNC2 Source Gap Audit — 2026-12-17

**Branch:** `fix/sync-reconciliation-theme-2026-12-17`  
**Initial audited head:** `77e5d1c6da7edde11dd0e3368a8c9ed0dee620c2`  
**Follow-up source change:** `ceb0fe1956063e0af6a4cb52d7c1fb5a1fe88007`  
**Regression test change:** `a5bdfbf21c19c3ccccfb21741a651766cd556028`

## Executive result

HUBSYNC2 is partially implemented in the active branch. It must not be rebuilt from scratch. The current source contains the P-256 identity protocol, Android Keystore identity, bounded three-message handshake codec, process-local session state machine, authenticated trusted-device roster, persistent HMAC replay journal, enrollment coordinator, and both JVM and Android instrumentation tests.

The active product flow is still HUBSYNC1. `PairingActivity` starts `SyncManager` and renders `SyncContent()`; the visible flow creates/imports `HUBSYNC1:` codes through `SyncPrefs`. The coordinator explicitly says it is not wired to UI or transport. HUBSYNC2 is therefore groundwork, not an available trusted-pairing feature.

## Existing implementation verified in source

| Area | Current source | Status |
|---|---|---|
| Canonical identity | `DeviceIdentityProtocol.kt` | P-256/SHA-256 fingerprint and 128-bit device ID derivation |
| Private identity | `AndroidKeystoreDeviceIdentityStore.kt` | Non-exportable Android Keystore P-256 key; fail-closed loading |
| Handshake codec | `PairingHandshakeProtocol.kt` | HUBSYNC2 invitation, response, confirmation; bounded versioned encoding and role-separated signatures |
| Session state | `PairingHandshakeSessionRegistry.kt` | Ordered roles/phases, TTL, pending cap, mutable-input snapshots |
| Persistent replay journal | `PairingSessionReplayJournal.kt` + contract | AtomicFile + Keystore HMAC; fail-closed on read/key/integrity errors |
| Trusted roster | `TrustedDeviceStore.kt` | Atomic authenticated roster, validated public-key binding, approve/revoke |
| Enrollment orchestration | `PairingTrustEnrollmentCoordinator.kt` | Human-supplied independent fingerprint comparison and trust persistence |
| Tests | `androidApp/src/test` and `androidApp/src/androidTest` | JVM protocol/state/coordinator tests plus Android Keystore/journal/roster instrumentation tests |

Historical implementation evidence was retrieved by exact commit:
- `65bec4d08a12499bb55215a743afc63bdea6c8f1` — initial HUBSYNC2 source primitives and tests recorded.
- `642a18ff1300f53aeb1e64d633eb4fa3725eccf4` — signed-confirmation enrollment hardening documented.
- `5bd56cfcf841129266c5a8918d85e125c6a22ca3` — mutable session input isolation documented.

The current branch contains the corresponding source and test files. These historical commits are ancestors of the audited head; the source must be reused and extended, not duplicated.

## Blocking gaps found in the current implementation

### 1. No active HUBSYNC2 user journey or transport integration

- The current pairing screen still creates/imports HUBSYNC1 codes.
- The active UI does not instantiate the HUBSYNC2 coordinator, Keystore identity store, or trusted roster.
- There is no verified end-to-end exchange of the three HUBSYNC2 message types through a user-facing QR/manual workflow.
- No HUBSYNC2 transport negotiation or canonical identity propagation into DNS-SD/LAN/Relay has been established.
- Preserve HUBSYNC1 pairing and stored secrets; never silently upgrade or fall back between versions.

### 2. No final responder approval acknowledgement to the initiator

The initiator's `approveInitiatorPeer()` persists the responder in its local trusted roster and consumes its session as soon as it creates the signed confirmation. The responder only persists the initiator after receiving that confirmation and independently approving its fingerprint. The current three-message flow has no final authenticated acknowledgement telling the initiator that the responder completed approval.

This is not proof that the responder approved the initiator. Before trusted-roster membership authorizes v2 transport or recipient delivery, add an explicit final acknowledgement (or a durable pending/confirmed trust state) so both sides can distinguish:
- locally approved / awaiting peer approval;
- mutually confirmed and transport-eligible;
- rejected, cancelled, expired, or persistence-failed.

The Android instrumentation test currently asserts the initiator roster contains the responder before the responder has approved the initiator. Keep that behavior only as a clearly non-mutual pending state; do not let it qualify as a mutually trusted recipient. The proposed protocol-v3 exchange and durable state rules are specified in `docs/HUBSYNC2_MUTUAL_TRUST_AND_REPLAY_EPOCH_DESIGN_2026-12-17.md`.

### 3. Replay journal's 256-entry eviction weakens single-use semantics

The initial journal implementation evicted the oldest ID after 256 entries, which made an old invitation admissible again after eviction. This was corrected in source commit `ceb0fe1`: previously seen IDs are no longer evicted. The journal now rejects any new ID once its 256-entry capacity is reached, preserving all prior replay records and failing closed. Instrumentation regression test commit `a5bdfbf` verifies that the 257th ID is rejected, the first 256 remain persisted, and neither the first nor the rejected ID can be registered again.

**Operational limitation:** after 256 lifetime HUBSYNC2 invitation IDs have been recorded by one installation, new invitations cannot be accepted. This is not a limit on devices, files, or transfers. A separately designed authenticated epoch/expiry migration is required before production rollout. Do not clear the journal or rotate its HMAC key automatically; that would erase replay history. The proposed signed-invitation epoch/high-water-mark design is specified in `docs/HUBSYNC2_MUTUAL_TRUST_AND_REPLAY_EPOCH_DESIGN_2026-12-17.md`.

### 4. Android persistence tests are not JVM unit tests

The Android Keystore, AtomicFile replay journal, and trusted roster integration tests live under `androidApp/src/androidTest`. A successful `testDebugUnitTest` run does not prove these tests ran. Require an explicit instrumentation runner/device/emulator result for those tests before claiming Android persistence validation.

### 5. Compatibility and identity migration remain unimplemented

- HUBSYNC1 transport IDs are 8 lowercase hex characters; HUBSYNC2 canonical IDs are 32 lowercase hex characters derived from the public-key fingerprint.
- No authenticated legacy-to-canonical identity binding exists.
- Current message IDs, DNS-SD attribution, Relay receipt v1, and LAN ACK callback identity remain in the legacy namespace.
- Do not truncate, infer, or map IDs by display name, address, service name, or topic.
- Keep old outbox messages parseable/retryable while introducing a versioned canonical-ID path.

## Closed implementation sequence

1. **Reuse and harden HUBSYNC2 foundations:** close replay-window semantics; add explicit pending-vs-mutual trust and final responder acknowledgement; add v1/v2 downgrade-separation tests.
2. **Build the separate HUBSYNC2 UI journey:** create invitation → scan/enter → response → independently compare full fingerprints on both devices → confirmation → final approval acknowledgement. Keep HUBSYNC1 as a separate legacy route.
3. **Persist and activate only mutual trust:** use the existing Keystore identity and authenticated roster; add trust listing/revocation UI and process-restart recovery.
4. **Migrate transport identity safely:** authenticated legacy bridge, versioned message IDs/Relay receipts, canonical peer ID carried through LAN send and ACK, legacy outbox compatibility.
5. **Implement durable recipient ACK aggregation:** snapshot trusted recipients; deduplicate LAN/Relay receipts by canonical ID; wait for every snapshot recipient.
6. **Only then implement image batches:** whole-batch preflight, one sequential worker, bounded chunk streaming, resumable progress, visible retry and completion states.
7. **Run verification:** JVM tests, Android instrumentation, exact-head CI, then two physical-device LAN/Relay pairing and round-trip tests.

## Verification boundary

This follow-up changed the replay journal and its Android instrumentation regression test only. GitHub source writes were confirmed. Gradle/JVM tests and Android instrumentation were not executed; no APK, physical-device validation, release, or merge is claimed.


## Follow-up design checkpoint — 2026-12-17

A focused protocol design was added at `docs/HUBSYNC2_MUTUAL_TRUST_AND_REPLAY_EPOCH_DESIGN_2026-12-17.md`. It defines signed expiring invitations, per-initiator monotonic epochs, a bounded 256-ID replay set per identity/epoch, crash-safe epoch advancement, explicit pending versus mutually confirmed trust, a responder-signed approval acknowledgement, idempotent retries, and acceptance tests. This is design only: no protocol-v3 implementation or validation is claimed.


## Approval acknowledgement primitive checkpoint — 2026-12-17

An isolated `HUBSYNC3-ACK:` protocol primitive was added in `PairingApprovalAcknowledgementProtocol.kt`. The responder signature binds the session/challenge, both canonical identities, and SHA-256 digest of the exact signed initiator confirmation. A JVM test file covers signature verification, exact-confirmation binding, tampering, wrong responder key, and bounded canonical wire encoding. It is not connected to the enrollment coordinator or persistence: the initiator still cannot rely on this ACK until durable pending/confirmed state and retry handling are implemented. Tests/build were not executed.


## Coordinator and roster source inspection — 2026-12-17

A focused read of the current coordinator, session registry, authenticated roster, and Android/JVM tests confirms the mutual-trust gap is structural, not just a missing wire message:

- `PairingTrustEnrollmentCoordinator.approveInitiatorPeer()` creates a `TrustedDeviceRecord` and passes it to the roster persistence callback before the responder has reviewed or approved the initiator. The initiator then calls `sessions.completeInitiator()`, consuming the in-memory session.
- `PairingHandshakeSessionRegistry.completeInitiator()` removes the pending session after that persistence callback. There is no state transition that waits for or verifies the responder's final ACK.
- `TrustedDeviceStore` has only a confirmed-roster record format (format 1 / `HSTRUST1`) and exposes `approvePeer`, `listTrusted`, `isTrusted`, and `revokePeer`; it has no pending state. Keep pending records out of this store and do not make them visible to existing trust checks.
- The Android coordinator instrumentation test currently asserts that the initiator trusts the responder immediately after generating its confirmation. That assertion must be replaced with pending/ineligible assertions, then a valid responder ACK must promote the initiator's record.
- `SyncManager.kt` currently uses the legacy `SyncPrefs.deviceId` identity in its message, DNS-SD, and Relay paths. The inspected file contains no call to the HUBSYNC2 coordinator or trusted roster; do not wire mutual trust into transport until canonical identity migration is complete.

Safe next slice: introduce a separately authenticated pending-approval/ACK-outbox store and explicit coordinator phases, preserving the existing `HSTRUST1` roster reader and legacy HUBSYNC1 data. Before implementation, enumerate all roster call sites and define crash-safe atomic promotion and idempotent ACK retry. No source implementation or tests were executed in this inspection checkpoint.


## Atomic mutual-trust persistence decision — 2026-12-17

The next code change is gated on a single authenticated persistence transaction for responder approval + exact ACK outbox, and initiator pending-transcript promotion. A separate pending file next to HSTRUST1 is insufficient because it cannot atomically commit the responder's confirmed peer and retryable ACK. The implementation design now specifies a versioned state repository, HSTRUST1 migration preserving all existing confirmed peers, bounded pending/outbox namespaces, exact idempotent ACK retry, and fail-closed recovery. See section F of `docs/HUBSYNC2_MUTUAL_TRUST_AND_REPLAY_EPOCH_DESIGN_2026-12-17.md`. No source code or tests were changed in this checkpoint.


## Production call-site enumeration — 2026-12-17

A fresh recursive-tree audit at the branch HEAD `48f4ecaa0241d8b796abcb638abe07ec8633782a` scanned the complete `androidApp` Kotlin/Java source set (35 source/test paths, including all sync-package production files and JVM/Android tests). In production code, `TrustedDeviceStore` is referenced only by `PairingTrustEnrollmentCoordinator`; the roster API surface is limited to `approvePeer`, `listTrusted`, `isTrusted`, and `revokePeer`. No additional production consumer was found in the scanned Android source set. This narrows the compatibility boundary for the atomic repository migration, but does not remove the need to preserve the current trusted-roster API for future transport/UI consumers.

The inspected coordinator still routes both approval methods through the same `approvePeer` callback. Initiator approval persists the responder before the responder's approval and consumes the initiator session. Responder approval persists the initiator after local approval but has no durable ACK outbox. The isolated `HUBSYNC3-ACK` primitive remains unused. The existing Android coordinator test still encodes premature initiator trust and must be rewritten.

**Next implementation gate:** introduce one bounded authenticated repository that preserves `HSTRUST1` records and atomically stores confirmed peers, initiator pending transcripts, and exact responder ACK outbox entries. Do not change coordinator behavior until repository migration and failure/retry tests exist. This is source inspection only; no source code, tests, build, APK, device validation, release, or merge was performed.
