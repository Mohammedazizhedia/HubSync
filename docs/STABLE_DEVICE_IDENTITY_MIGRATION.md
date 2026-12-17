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
