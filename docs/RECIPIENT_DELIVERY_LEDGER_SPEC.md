# Recipient Delivery Ledger — HubSync

**Status:** implementation gate / design decision  
**Date:** 2026-12-17  
**Branch:** `fix/sync-reconciliation-theme-2026-12-17`

## Delivery decision

For a batch transfer, the intended recipient set is a **snapshot of every currently paired/trusted device** at the moment the batch is approved. A later-discovered device is not silently added to an in-flight batch. A device that was in the snapshot remains pending until it durably acknowledges, or the user explicitly removes/cancels that recipient with a visible partial-result record.

This is the safe default for the user's device-history convergence requirement: a message is not considered delivered to the batch merely because one device received it.

The recipient identity is the stable HubSync device ID, never an IP address, DNS-SD service name, or Relay topic. LAN and Relay acknowledgements for the same device ID count once.

## Why this is a prerequisite

The current sender can fan out LAN sends to multiple discovered peers, but the callback has no per-recipient durable aggregation. A LAN ACK can transition the shared Outbox record to DELIVERED. The Relay receipt handler likewise transitions the record to DELIVERED on the first authenticated recipient receipt. The outbox record is then removed, so a second intended recipient may never be tracked.

The current `sendLan` loop is keyed by address; DNS-SD already resolves a stable device ID into `peerNames`, but the delivery callback does not carry that identity. Relay receipts already carry sender and recipient device IDs, but the handler does not aggregate them.

## Required durable data model

Persist one delivery ledger record per outgoing message:

- `messageId` — immutable outbox ID.
- `intendedRecipientIds` — sorted, unique stable device IDs captured at batch approval.
- `acknowledgedRecipientIds` — sorted, unique subset of intended recipients.
- `pendingRecipientIds` — derived as intended minus acknowledged; do not persist conflicting duplicate state.
- `createdAtMillis` and `updatedAtMillis`.
- `deliveryState` — PENDING, PARTIAL, COMPLETE, or BLOCKED.
- Optional diagnostic route metadata per recipient (LAN/Relay); route metadata never changes recipient identity.

All mutations must be atomic and idempotent. Reject acknowledgements for a message not in the journal, an unknown recipient, the local device, a mismatched sender, or a receipt that does not bind to the exact immutable message ID. Duplicate LAN/Relay receipts for the same recipient must not increment counts twice.

## Completion rule

- COMPLETE only when every intended recipient ID is durably acknowledged.
- PARTIAL while at least one intended recipient remains pending and the message is otherwise valid.
- BLOCKED for corrupt/missing payload or invalid ledger state; never infer success.
- A route publication, broker acceptance, socket write, or first-recipient ACK is not completion.
- Keep the immutable payload available while any intended recipient remains pending.
- Persist each recipient ACK before allowing the sequential image worker to advance.
- Process restart must restore the same recipient set and pending subset; it must not take a fresh snapshot and accidentally shrink the target set.

If there are no paired recipients at batch approval, do not mark delivery complete. Keep the batch waiting or ask the user to pair/select a recipient before sending.

## Integration sequence

1. Add an atomic, versioned recipient-ledger store with bounded record/recipient counts and corruption-safe recovery. Never replace a corrupt ledger with an empty one.
2. At batch approval, snapshot the stable IDs from the trusted-device registry. Verify the local device is excluded and all IDs are valid/unique.
3. Extend LAN send callbacks to return the authenticated/advertised stable peer ID associated with the exact address used. Do not use address-only ACK aggregation.
4. On Relay receipt, validate exact message ID + local sender ID + intended recipient ID, then commit the recipient ledger before advancing the receipt cursor.
5. Make Outbox terminal cleanup conditional on ledger COMPLETE. Keep retryable payloads for pending recipients and replay only to those recipients.
6. Add deterministic tests for duplicate cross-route ACKs, unknown recipients, reordered receipts, restart recovery, missing payload, corrupt journal, recipient removal, and empty target set.
7. Integrate the batch worker only after the recipient ledger is authoritative. It must await COMPLETE for the current image before sending the next image.

## Explicitly not done

This document is a design/acceptance gate, not an implementation claim. The existing first-ACK Outbox transition is still unsafe for multi-recipient batch completion until the integration above is implemented and tested. No device verification, APK, release, or merge is claimed.
