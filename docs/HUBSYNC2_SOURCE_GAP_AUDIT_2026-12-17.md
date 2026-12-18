# HUBSYNC2 Source Gap Audit — 2026-12-17 (PR #5 follow-up)

**Audited branch:** `fix/atomic-mutual-trust-store-2026-12-17`  
**Audited head:** `c7d6f9e8832a6558997167d83b7b722ccda6851c`  
**Related draft PR:** #5 (base: `fix/sync-reconciliation-theme-2026-12-17`)

## Executive result

HUBSYNC2 is a substantial, partially implemented foundation. Do not rebuild its primitives. PR #5 adds durable mutual-approval state and the final responder-signed approval acknowledgement to the earlier identity, handshake, session, roster, and replay work.

The active product pairing and transport flow is still HUBSYNC1. The new trust protocol is not yet a usable end-to-end product feature.

## Verified implementation

| Area | Source | Verified status |
|---|---|---|
| Device identity | `DeviceIdentityProtocol.kt`, `AndroidKeystoreDeviceIdentityStore.kt` | P-256 identity, non-exportable Keystore private key, fingerprint/device-ID binding |
| Handshake | `PairingHandshakeProtocol.kt`, `PairingHandshakeSessionRegistry.kt` | Versioned HUBSYNC2 invitation/response/confirmation codec and bounded process session state |
| Replay journal | `PairingSessionReplayJournal.kt` | AtomicFile + Keystore HMAC; no eviction; capacity reached means fail closed |
| Trust persistence | `AtomicPairingStateRepository.kt`, `TrustedDeviceStore.kt` | Authenticated atomic peer/pending-transcript/ACK state; legacy HSTRUST1 read compatibility and HSTRUST2 migration on successful mutation |
| Mutual approval | `PairingTrustEnrollmentCoordinator.kt` | Initiator remains pending until final responder approval acknowledgement is verified |
| Responder ACK | `PairingApprovalAcknowledgementProtocol.kt`, `PairingAcknowledgementReceiptProtocol.kt` | Exact signed ACK is durably retained and retryable; signed receipt is verified before deleting that exact ACK |
| Legacy content backfill | `LegacyBackfillIdentity.kt`, `LegacyBackfillLedgerPolicy.kt`, `LegacyBackfillLedgerStore.kt` | Explicit legacy-item backfill idempotency ledger; this is not HUBSYNC1 pairing-identity migration |
| Existing sync delivery | `SyncManager.kt`, `DurableOutboxStore.kt`, `RelayReceiptProtocol.kt` | Existing HUBSYNC1 LAN ACK/RETRY and Relay receipt/outbox path; not HUBSYNC2 identity-aware transport |
| Tests | `androidApp/src/test`, `androidApp/src/androidTest` | JVM protocol/policy tests and Android Keystore/AtomicFile instrumentation tests are present |

## Remaining gates

### 1. Exact-head Android instrumentation validation

The exact PR #5 head has a successful Release build. Its Android Keystore/AtomicFile job is still running while installing the API 34 emulator; Gradle and the instrumentation test step have not yet started. Do not report the Android tests as passed until the job concludes successfully.

An earlier attempt was blocked during dependency download by Maven Central HTTP 429. That was an infrastructure/rate-limit failure, not a test assertion result.

### 2. Replay anti-rollback epoch

The replay journal authenticates its persisted bytes with a Keystore-backed HMAC and fails closed on missing/corrupt/authentication-failed state. It also retains all consumed IDs and rejects new IDs at its fixed capacity.

**It does not establish rollback resistance against restoration of an older, previously valid authenticated file.** HMAC proves authenticity, not freshness. Do not claim an anti-rollback epoch/high-water mark exists. Do not clear the journal, rotate its key, or raise the cap as a workaround.

The epoch design remains a separate security gate. Any implementation must explain its rollback anchor and recovery behavior; a normal AtomicFile plus HMAC is insufficient.

### 3. HUBSYNC2 UI and transport integration

The active UI still:
- scans only `HUBSYNC1:` QR payloads;
- displays a `HUBSYNC1:...` manual-code field;
- creates/imports pairing through `SyncPrefs`.

The active `SyncManager` still encodes and decodes `HUBSYNC1:` pairing codes and uses the existing short transport device IDs. It does not yet negotiate HUBSYNC2 or bind LAN/Relay peers to the HUBSYNC2 mutually confirmed roster.

Do not enable HUBSYNC2 transport by merely exposing the new coordinator in the UI. The end-to-end flow must bind QR/manual exchange, user fingerprint comparison, durable mutual confirmation, transport peer identity, revocation, and delivery attribution. Preserve HUBSYNC1 data and pairing; never silently upgrade or fall back between protocol versions.

### 4. Legacy identity migration

The repository contains a `LegacyBackfillLedgerStore` for explicitly selected legacy history/content items. That does **not** migrate the HUBSYNC1 pairing secret or 8-character transport identity into the HUBSYNC2 public-key identity/32-character canonical device ID.

A separate, user-visible migration/re-pair policy is still required. No automatic identity equivalence may be inferred from matching display names, relay topics, or shared secrets.

### 5. Device acceptance and operational validation

No physical two-device HUBSYNC2 pairing, restart recovery, LAN delivery, Relay delivery, revoke, or mixed-version acceptance has been established. The existing HUBSYNC1 delivery mechanisms and their tests do not prove HUBSYNC2 transport integration.

## Execution order

1. Finish exact-head Android instrumentation CI and resolve any genuine source/test failures.
2. Design and independently review a rollback-resistant epoch/recovery mechanism before changing replay semantics.
3. Implement HUBSYNC2 pairing UI as an isolated versioned flow, preserving HUBSYNC1.
4. Integrate canonical identity and mutually confirmed trust into LAN discovery, LAN session authentication, Relay addressing, receipt attribution, and revoke behavior.
5. Define explicit HUBSYNC1 coexistence/migration behavior; never silently convert existing peers.
6. Run automated and two-device acceptance, including restart, lost ACK, replay, expired invitation, revoke, and mixed-version cases.

PR #4 and PR #5 remain Draft. No merge, release, APK handoff, package-ID change, or signing-key change is authorized by this audit.

## Verification refresh — 2026-12-18

- Current PR #5 head: `62dc24fe0d50b9980c4214086f43c655929981f1`.
- Compared with source checkpoint `c7d6f9e8832a6558997167d83b7b722ccda6851c`: six commits ahead, all changes documentation-only. No application source changed after the tested source checkpoint.
- CI run `50142848511`: Debug and persistent-signed Release builds passed; resource XML validation and JVM Unit Tests passed. The latest Android instrumentation retry job `154862211750` is in progress at Android SDK setup. Emulator installation and test execution remain pending. The prior retry was cancelled before Gradle/instrumentation; this is not a test failure and not a pass.
- Re-inspected `SyncUi.kt` and `SyncManager.kt` at the current PR branch: QR/manual pairing remains HUBSYNC1-only, and LAN/Relay transport still uses the legacy short device identity. HUBSYNC2 is not end-to-end active.
- Re-confirmed that existing trust persistence, coordinator, exact signed ACK, signed receipt, and no-eviction replay journal are already implemented. Do not recreate those components.
- Open security/implementation gates: replay rollback freshness and recovery; ACK outbox bounded expiry/retention; HUBSYNC2 UI; canonical identity binding across LAN/Relay and revocation/receipt attribution; explicit HUBSYNC1 pairing migration/coexistence; physical two-device acceptance.
- Security boundary: Android Keystore HMAC authenticates a journal but supplies no monotonic freshness counter. An older valid snapshot can be restored. Do not claim otherwise or implement an ordinary local counter as anti-rollback. A future design must use a trusted external witness/authority or an explicit user-confirmed re-pair/recovery policy and clearly state offline limitations.

PR #4/#5 remain Draft. No merge, release, APK handoff, package ID/signing-key change, or physical-device validation is authorized or claimed.
