# HubSync — Durable Outbox and Relay Receipt Design

Status: stages 1–3 partially implemented in source (pure policy model, file-backed payload store, AtomicFile journal, enqueue-before-send dispatch, LAN ACK completion, and restart/peer-discovery draining); authenticated Relay receipts and runtime validation remain pending.

## Problem

The original sender created an encrypted payload in memory and started LAN and/or Relay jobs without durable retry state. The current staged implementation persists each immutable encrypted envelope before transport dispatch, handles message-specific LAN ACK/RETRY, and retains Relay publications in the outbox. Relay publish still confirms only HTTP acceptance; it does not prove that the paired device received or persisted the message.

A process death, force-stop, device reboot, or network loss can therefore lose a message that had not completed delivery. Treating a successful Relay HTTP response as recipient delivery would be incorrect.

## Required delivery semantics

1. Create one immutable message envelope with one stable message ID before any transport attempt.
2. Persist the envelope to an app-private durable outbox before reporting it as queued or starting transports.
3. LAN ACK for the exact message ID is recipient confirmation. LAN RETRY, EOF, timeout, malformed response, and socket failure leave the item pending.
4. Relay publish success is only PUBLISHED_TO_RELAY, never DELIVERED.
5. Relay delivery is confirmed only by a separately authenticated receipt from the paired receiver, carrying the exact message ID and a durable-consumption result.
6. Duplicate publication is expected and safe: receivers deduplicate by message ID and acknowledge an already-consumed ID.
7. Retrying after process restart must reuse the exact encrypted envelope and message ID; do not re-encrypt into a new logical message.

## Storage design

- Store payload bytes in app-private files, not SharedPreferences. Large image payloads can exceed several megabytes and should not inflate the preferences XML.
- Use a small atomic metadata journal (AtomicFile or an equivalent transactional store) containing message ID, payload filename, creation time, payload kind, target transport state, attempt metadata, and last error category.
- Write payload to a temporary file, flush/close it, atomically rename it into place, then commit metadata. On startup, reconcile orphan payload files and metadata entries.
- Bound the queue by both item count and total bytes. Proposed initial limits: 100 records and 32 MiB total payload bytes; reject/surface backpressure rather than silently evict unconfirmed messages.
- Keep a maximum age policy explicit and user-visible. Do not silently expire pending messages; surface expired/blocked records for user action.
- Delete payload files only after the required recipient confirmation or an explicit user discard. Cleanup must preserve files referenced by pending records.

## Relay receipt protocol

- Derive a dedicated receipt topic from the existing pairing secret and room derivation, with a versioned protocol label; do not publish receipts to the shared message topic.
- Receipt body must be encrypted/authenticated with existing pairing-derived cryptographic material and bind message ID, sender device ID, receiver device ID, protocol version, and result.
- Receiver publishes a receipt only after the local history repository confirms durable persistence (or a documented permanent rejection policy).
- Sender validates topic, cryptographic authentication, device identities, protocol version, and exact message ID before marking the outbox record delivered.
- Replayed receipts are idempotent. Invalid receipts never delete pending outbox data.
- Relay is a public transport by default: use unguessable topics and authenticated encrypted payloads; do not rely on topic secrecy as the sole authentication mechanism.
- Define receipt retry, cursor persistence, replay protection, and rate limits before enabling the protocol.

## State machine

    PENDING -> IN_FLIGHT (durable enqueue completed before transport)
    IN_FLIGHT -> DELIVERED (matching LAN ACK; record removed after journal commit)
               -> PUBLISHED_TO_RELAY (Relay HTTP accepted; still not recipient-delivered)
               -> PENDING after interrupted in-flight recovery on transport rebuild
               -> BLOCKED (missing payload during recovery; retain journal record)
    PUBLISHED_TO_RELAY -> DELIVERED (future authenticated Relay receipt)
                        -> PENDING (future retry/republication)
    BLOCKED -> PENDING (recovery/manual repair) or DISCARDED (explicit user action)
    Any active record -> DISCARDED only by explicit user action

## Implementation order

1. [x] Add a pure, testable outbox record/state model and limits (`OutboxPolicy.kt`, `OutboxPolicyTest.kt`).
2. [x] Add atomic file-backed payload storage and journal reconciliation (`DurableOutboxStore.kt`); enqueue commits payload before journal, terminal removal commits journal before payload cleanup, and startup preserves corrupt journals while blocking missing-payload records.
3. [x/partial] Integrate enqueue-before-send into `SyncManager.dispatch`; the same encrypted envelope and ID are used for LAN and Relay. Matching LAN ACK removes the durable record; Relay HTTP acceptance only marks `PUBLISHED_TO_RELAY`.
4. [partial] Recover interrupted `IN_FLIGHT` records during transport rebuild, republish pending Relay records, and drain records when the first LAN peer is discovered. A complete network-recovery scheduler and multi-peer delivery accounting remain outstanding.
5. [ ] Add the versioned encrypted Relay receipt topic and receiver receipt publication.
6. [ ] Add store-level tests for process restart recovery, interrupted writes, duplicate ACK/receipt, queue bounds, pairing changes, and cancellation.
7. [ ] Validate with Gradle/unit tests, then two real devices on LAN and Relay, including force-stop/reboot and network interruption.

## Non-goals and safety constraints

- Do not claim exactly-once delivery. The practical contract is at-least-once attempts plus idempotent receiver deduplication and durable receipts.
- Do not delete pending payloads on HTTP publish success.
- Do not silently drop queue entries when limits are reached.
- Do not change the existing wire format for old peers without a versioned compatibility path.
- Do not claim implementation or validation from this design document alone.

## Relay recipient receipt protocol — foundation added (integration pending)

The source now contains a versioned receipt payload and cryptographic foundation in
`RelayReceiptProtocol.kt`:

- Receipt topic derivation uses a dedicated HKDF info label
  (`hubsync-relay-receipt-topic-v1`), separate from the ordinary message-room label.
- Receipt encryption uses a different HKDF key label and AES-256-GCM with
  receipt-specific authenticated additional data; the existing message envelope and
  its wire format are unchanged.
- The bounded binary receipt binds protocol version, original message ID, sender
  device ID, recipient device ID, and issue time. Validation checks sender/message-ID
  binding, distinct valid device IDs, strict UTF-8, size limits, and a bounded age/skew.
- JVM tests cover codec round trips, malformed/truncated payloads, wrong version,
  sender mismatch, self-receipts, invalid IDs, and stale/future timestamps.

**Not yet integrated:** the Relay poller does not yet subscribe to the receipt topic,
receivers do not yet publish receipts after durable content persistence, and the
outbox is not yet advanced to DELIVERED from Relay receipts. The current pairing
format does not register a specific remote device identity; therefore a future
integration can authenticate a receipt as coming from a holder of the shared pairing
secret and bind it to the original sender, but cannot claim a preselected recipient
among multiple paired devices. Current LAN/Relay completion remains subject to the
existing single-peer/first-ack limitation. No Gradle build or tests have been run.
