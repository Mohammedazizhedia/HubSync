# Stable Device Identity Bridge — HubSync

**Status:** blocking compatibility gate  
**Date:** 2026-12-17  
**Branch:** `fix/sync-reconciliation-theme-2026-12-17`

## Finding

The pairing trust subsystem and the existing sync transport currently use different device-ID namespaces:

- `DeviceIdentityProtocol.deviceIdForFingerprint()` derives a 32-character (128-bit) ID from the public-key fingerprint.
- `TrustedDeviceStore` validates and persists those 32-character IDs after explicit mutual approval.
- `SyncPrefs.deviceId` still generates a random 8-character (32-bit) ID.
- DNS-SD advertises `SyncPrefs.deviceId`; `DeviceAttributionPolicy` accepts 8–64 hex characters.
- Sync message IDs are formed from the 8-character `SyncPrefs.deviceId`.
- `RelayReceiptProtocol` currently validates sender/recipient IDs as exactly 8 lowercase hex characters and binds the message ID to that short sender ID.
- The LAN roster stores the DNS-SD ID, but the send callback currently returns no peer identity to the ACK aggregation layer.

Therefore, directly snapshotting `TrustedDeviceStore.listTrusted()` into a recipient ledger and comparing it with current LAN/Relay identities would fail: a trusted 32-character ID is not the same identity as the current 8-character transport ID. A partial migration could also strand old outbox records or reject valid receipts.

## Required migration design

1. **One canonical identity:** use the 128-bit public-key-derived device ID for all newly paired devices, DNS-SD attribution, message IDs, recipient ledger entries, LAN ACK association, and Relay receipts.
2. **Authenticated binding:** never infer that a legacy 8-character ID belongs to a trusted 32-character ID from display name, IP address, service name, or user-visible label. Establish the mapping only through a verified identity handshake on the active pairing session.
3. **Versioned wire compatibility:** version message-ID/receipt parsing and identity fields. Existing 8-character peers and queued messages need an explicit legacy compatibility path; do not weaken new-format validation or silently reinterpret old IDs.
4. **Persisted migration state:** store the verified legacy-to-canonical binding with the trust record, provenance, and protocol version. Make it idempotent and recoverable across process restart.
5. **Outbox safety:** preserve existing queued records exactly as written. New canonical-ID messages must not cause old pending messages to be discarded or misattributed.
6. **LAN identity:** carry the stable peer ID from the resolved peer record through each send attempt and ACK callback; bind the response to the exact destination and message.
7. **Relay identity:** upgrade receipt payload validation to support canonical IDs under a new version while retaining exact legacy v1 parsing for already queued messages.
8. **Tests:** cover old↔new pairings, identity collision/rebinding attempts, restart, stale/duplicate receipts, mixed protocol peers, and queued legacy messages.

## Acceptance criteria

- Every paired device has exactly one canonical 128-bit identity.
- Every transport ACK is attributed to that identity through authenticated pairing state.
- LAN and Relay acknowledgements for one device collapse to one recipient-ledger entry.
- A legacy device without a verified binding is not silently counted as a canonical trusted recipient.
- Old pending outbox messages remain retryable and parseable until explicitly completed or canceled.
- Recipient snapshots are derived from the trusted roster only after the identity bridge is proven.

## Explicitly not done

This is a source-audit finding and migration design, not an implementation. No IDs, wire formats, pairing behavior, or message formats were changed. No device validation, APK, release, or merge is claimed.


## Active pairing path audit — 2026-12-17

The active UI path has now been traced end to end:

- `PairingActivity` opens the existing `SyncContent()` screen and starts the legacy `SyncManager`.
- The create-pairing action calls `SyncPrefs.newSecret()`; the displayed QR/text code comes from `SyncPrefs.pairingCode()`.
- The scanner accepts only the `HUBSYNC1:` prefix. The manual-entry dialog also labels the field `HUBSYNC1:...`.
- The second device calls `SyncPrefs.applyPairingCode(input)`, then enables and restarts the existing v1 transport.
- The active UI does not invoke `PairingTrustEnrollmentCoordinator`, `PairingHandshakeProtocol`, `AndroidKeystoreDeviceIdentityStore`, or `TrustedDeviceStore`.

The coordinator source itself explicitly states that it is not wired to UI or transport activation. The v2 handshake and trust roster are therefore isolated groundwork, not an alternate pairing route currently available to users.

### Migration consequence

Do not try to map the random 8-character v1 ID to a 32-character v2 identity by guessing or truncating. The active v1 shared-secret pairing does not authenticate a unique peer public key. A safe upgrade needs a new, explicit HUBSYNC2 user flow with:

1. Local Keystore identity creation/reload on both devices.
2. Invitation → response → confirmation over a distinct `HUBSYNC2:` envelope.
3. Independent fingerprint comparison and explicit approval on both devices.
4. Persisted mutual trust before either device is eligible for per-recipient delivery accounting.
5. An explicit mixed-version policy: existing HUBSYNC1 peers may continue legacy group sync, but must not be counted as individually authenticated recipients.

The current v1 flow and stored pairing secret must remain intact during this upgrade. No automatic migration, implicit trust, or destructive reset is allowed.

### Current gate status

- [x] Trace the active UI entry point and confirm it remains HUBSYNC1.
- [x] Confirm the v2 coordinator/trust store are not wired into the active pairing UI.
- [ ] Design the explicit HUBSYNC2 UI state machine and mixed-version compatibility behavior.
- [ ] Add integration tests proving a v1 QR cannot enter the v2 path and a v2 invitation cannot fall back to v1.
- [ ] Implement the new pairing UI and persistent trust enrollment.
- [ ] Validate mutual approval on two physical devices before using trusted IDs in delivery ledgers.

**Evidence boundary:** this is a source audit only. No pairing implementation, build, runtime test, or device validation was performed in this checkpoint.
