# HubSync — Durable Outbox and Relay Receipt Design

Status: stages 1–5 partially implemented in source (durable outbox, LAN ACK completion, separately keyed encrypted Relay receipt topic, receiver receipt publication after durable content persistence, receipt polling, and authenticated outbox completion). Store-level recovery tests and all runtime validation remain pending.

## Problem

The original sender created an encrypted payload in memory and started LAN and/or Relay jobs without durable retry state. The current staged implementation persists each immutable encrypted envelope before transport dispatch, handles message-specific LAN ACK/RETRY, and retains Relay publications in the outbox. Relay publish still confirms only HTTP acceptance; it does not prove that the paired device received or persisted the message.

A process death, force-stop, device reboot, or network loss can therefore lose a message that had not completed delivery. Treating a successful Relay HTTP response as recipient delivery would be incorrect.

## Required delivery semantics

1. Create one immutable message envelope with one stable message ID before any transport attempt.
2. Persist the envelope to an app-private durable outbox before reporting it as queued or starting transports.
3. LAN ACK for the exact message ID is recipient confirmation. LAN RETRY, EOF, timeout, malformed response, and socket failure leave the item pending.
4. Relay publish success is only PUBLISHED_TO_RELAY, never DELIVERED.
5. Relay delivery is confirmed only by a separately encrypted/authenticated receipt from a holder of the shared pairing secret, carrying the exact message ID and a durable-consumption result. This shared-key proof is not a unique device signature.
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
5. [x/partial] Add a versioned receipt topic and AES-GCM authenticated receipt payload; receiver publishes only after history persistence plus durable received-content/consumed-ID markers; sender polls a separate cursor and commits matching receipts to DELIVERED. Multi-peer intended-recipient identity remains unresolved.
6. [partial] Add receipt payload/identity validation tests and delayed-receipt state-transition coverage. Store-level tests for process restart recovery, interrupted writes, duplicate receipt idempotence, queue bounds, pairing changes, and cancellation remain pending.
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

**Integration status:** the receipt poller, receiver publication after durable content persistence, independent receipt cursor, and sender-side outbox transition are now wired into source. This is symmetric authentication under the shared pairing secret, not a unique device signature: any holder of that secret can create a valid receipt and self-assert its device ID. The pairing format still does not register an expected remote device, so the first valid paired-device receipt can complete the single outbox record. This is not per-recipient delivery accounting. The LAN first-ACK path has the same multi-peer limitation. No Gradle build or tests have been run.


## Relay receipt integration — source implementation added (runtime validation pending)

The source now wires the receipt foundation into the Relay lifecycle:

- A separate persisted `receipt_cursor` tracks the receipt topic independently of the normal message cursor. Both Relay cursors are cleared on pairing replacement/unpair and when the configured Relay server changes.
- A bounded `received_content_message_ids` journal distinguishes successfully persisted text/image content from messages merely consumed due to rejection. It is committed before a receipt is emitted, and is retained across legacy secret migration but cleared for a new pairing.
- The receiver emits a receipt only after the HistoryRepository reports durable persistence and both the received-content marker and general consumed-ID marker have committed. A duplicate of a known-persisted message can regenerate a lost receipt; rejected/invalid messages do not receive a delivery receipt.
- The sender polls the derived receipt topic, decrypts/authenticates each receipt, requires the receipt's original sender to be this device, rejects self-recipient receipts, and requires the exact message ID to still exist in the durable outbox before transitioning it to DELIVERED.
- The receipt cursor is independent from the message cursor. Invalid/replayed/unmatched receipts cannot remove outbox data. If outbox lookup or transition persistence fails, the event is retried from the same cursor.
- Delayed receipts can complete records recovered as PENDING or marked BLOCKED after payload recovery. Terminal completion still removes the journal record before payload cleanup.
- Legacy content messages remain receivable; only messages with a valid current device ID bound to the message ID are eligible to generate a receipt.

**Multi-peer boundary:** all devices sharing the pairing secret derive the same receipt topic and key. A receipt proves that a holder of that pairing secret claims to have durably consumed the exact message, and identifies the issuing device ID, but the sender has no registered expected-recipient identity. Therefore the first valid paired-device receipt can complete the single outbox record; this is not per-recipient delivery accounting and must not be represented as such.

**Validation boundary:** this is source integration only. Gradle compilation, JVM test execution, ntfy interoperability, and two-device LAN/Relay tests have not been run.
