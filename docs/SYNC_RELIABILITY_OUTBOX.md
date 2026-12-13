## Concurrent LAN fallback and Relay publish completion — 2026-12-13

A narrow completion race exists because LAN and Relay share one durable outbox state. If LAN reports the peer unavailable, its callback can transition IN_FLIGHT → PENDING while a Relay HTTP request already accepted by the broker is still returning. The subsequent IN_FLIGHT → PUBLISHED_TO_RELAY transition then no longer matches the record's current state and would be rejected, leaving a broker-accepted message recorded as PENDING. This is safe against data loss but causes unnecessary re-publication after restart and makes durable state under-report the confirmed publication.

The transition policy now permits PENDING → PUBLISHED_TO_RELAY to account for that ordering. It records only broker acceptance, never recipient delivery; DELIVERED remains reachable only through a matching LAN ACK or authenticated Relay receipt. A JVM policy regression assertion covers the delayed Relay completion after LAN fallback. Runtime test execution remains pending.



## Relay event line bounds — 2026-12-13

- Both Relay polling streams now read newline-delimited JSON through a bounded reader rather than `readLine()`, which can allocate an arbitrarily large string before validation.
- Message events have an 8,000,000-character ceiling, sized above the Base64 representation of the currently supported 4 MiB image envelope plus JSON framing. Authenticated receipt events have a separate 64 KiB ceiling.
- An oversized line is drained with constant retained memory and discarded; its cursor is not committed. The poller can continue to later events in the same stream. If no later event arrives, the uncommitted event may be encountered again on reconnect, but it cannot force unbounded line allocation.
- JVM tests cover the exact limit with CRLF, draining an oversized line before a valid next event, and EOF without a final newline. Tests remain unexecuted pending a working Gradle runner.



## Strict journal encoding — 2026-12-13

- The 512 KiB bounded journal reader now rejects malformed or unmappable UTF-8 bytes before JSON parsing. This prevents silent replacement characters from changing opaque identifiers or metadata during recovery.
- The JVM bounded-reader test now covers both oversized input and malformed UTF-8. Execution remains pending.



## Sync manager repeated-start guard — 2026-12-13

- `start()` now checks `started` before creating a new `DurableOutboxStore`. This preserves one in-memory journal snapshot for the active lifecycle; otherwise a repeated start could replace the manager's store property while earlier transport jobs still retain access to the previous instance.
- This is a source-level lifecycle safeguard. It has not been exercised with concurrent runtime tests.



## Recovery retry and journal-size safety — 2026-12-13

- Recovery stages parsed/repaired records in a local snapshot. If persisting a missing-payload `BLOCKED` repair fails, the store throws without mutating its in-memory record list; a later call on the same instance can retry without duplicating entries.
- The journal is limited to 512 KiB at read time, before JSON parsing. Oversized metadata fails closed and payload cleanup is not reached.
- A JVM test covers the bounded journal reader. The store-level write-failure retry path has source-level review only; fault-injection/runtime verification remains pending.



## Payload length mismatch recovery — 2026-12-13

- Payload reads remain bounded by the journal-declared byte length and global payload cap.
- If the bounded read completes but returns no payload because the stored byte count differs from the journal declaration (truncated or oversized file), the store attempts to durably transition the record to `BLOCKED`. It does not delete or rewrite the original payload, and it does not claim delivery.
- An exception while opening/reading the file is treated separately as a potentially transient I/O failure; it returns no payload without permanently blocking the record.
- A regression test covers the mismatch policy and preservation of payload identity/length. Test execution is pending.

# HubSync — Durable Outbox and Relay Receipt Design

Status: stages 1–5 are integrated in source, including durable outbox, LAN ACK completion, separately keyed Relay receipts, receiver-side durable receipt queue/retry, receipt polling, and sender-side outbox completion. Store-level recovery tests and all runtime validation remain pending.

## Problem

The original sender created an encrypted payload in memory and started LAN and/or Relay jobs without durable retry state. The current staged implementation persists each immutable encrypted envelope before transport dispatch, handles message-specific LAN ACK/RETRY, and retains Relay publications in the outbox. Relay publish still confirms only HTTP acceptance; it does not prove that the paired device received or persisted the message.

A process death, force-stop, device reboot, or network loss can therefore lose a message that had not completed delivery. Treating a successful Relay HTTP response as recipient delivery would be incorrect.

## Required delivery semantics

1. Create one immutable message envelope with one stable message ID before any transport attempt.
2. Persist the envelope to an app-private durable outbox before reporting it as queued or starting transports.
3. LAN ACK for the exact message ID is recipient confirmation. LAN RETRY, EOF, timeout, malformed response, and socket failure leave the item pending.
4. Relay publish success is only PUBLISHED_TO_RELAY, never DELIVERED.
5. Relay delivery is confirmed only by a separately encrypted/authenticated receipt from a holder of the shared pairing secret, carrying the exact message ID and a durable-consumption result. Cross-device timestamps are not used as an ordering proof because device clocks may drift. This shared-key proof is not a unique device signature.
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
4. [partial] Recover interrupted `IN_FLIGHT` records during transport rebuild, republish pending Relay records, and drain records when the first LAN peer is discovered. Relay publication now retries continuously with capped exponential backoff while its lifecycle remains active; records return to `PENDING` if Relay is disabled or the retry loop exits without confirmation. A complete multi-peer delivery accounting model remains outstanding.
5. [x/partial] Add a versioned receipt topic and AES-GCM authenticated receipt payload; receiver publishes only after history persistence plus durable received-content/consumed-ID markers; sender polls a separate cursor and commits matching receipts to DELIVERED. Multi-peer intended-recipient identity remains unresolved.
6. [partial] Add receipt payload/identity validation tests and delayed-receipt state-transition coverage. Store-level tests for process restart recovery, interrupted writes, duplicate receipt idempotence, queue bounds, pairing changes, and cancellation remain pending.
7. [ ] Validate with Gradle/unit tests, then two real devices on LAN and Relay, including force-stop/reboot and network interruption.

## Non-goals and safety constraints

- Do not claim exactly-once delivery. The practical contract is at-least-once attempts plus idempotent receiver deduplication and durable receipts.
- Do not delete pending payloads on HTTP publish success.
- Do not silently drop queue entries when limits are reached.
- Do not change the existing wire format for old peers without a versioned compatibility path.
- Do not claim implementation or validation from this design document alone.

## Relay receipt integration — source implementation added (runtime validation pending)

The source now wires the receipt foundation into the Relay lifecycle:

- A separate persisted `receipt_cursor` tracks the receipt topic independently of the normal message cursor. Both Relay cursors are cleared on pairing replacement/unpair and when the configured Relay server changes.
- A bounded `received_content_message_ids` journal distinguishes successfully persisted text/image content from messages merely consumed due to rejection. It is committed before a receipt is emitted, and is retained across legacy secret migration but cleared for a new pairing.
- The receiver emits a receipt only after the HistoryRepository reports durable persistence and both the received-content marker and general consumed-ID marker have committed. A duplicate of a known-persisted message can regenerate a lost receipt; rejected/invalid messages do not receive a delivery receipt.
- Before attempting network publication, the receiver now commits the encrypted receipt to a bounded 100-entry SharedPreferences journal. A transient publish failure leaves it queued; a capped exponential-backoff worker retries while the transport is active and startup/transport rebuild resumes it. The entry is removed only after Relay returns a successful publish response. Repeated publication is safe because the sender matches the stable message ID and completion is idempotent.
- The sender additionally requires the authenticated receipt issue time to be no earlier than the exact outbox record's durable creation time, besides matching the local sender ID and message ID.
- Relay sender publication retries with capped exponential backoff while the current Relay lifecycle is active. A failed or disabled Relay path returns the record to `PENDING` instead of leaving it stuck `IN_FLIGHT`; transport-generation cancellation is recovered after cancelled writers are joined.
- LAN senders retry the same immutable envelope/message ID with capped exponential backoff while the discovered peer remains present. A matching LAN ACK is required for delivery completion. If the peer disappears or sync becomes inactive, LAN-only records return to `PENDING`; a concurrent Relay publisher is not downgraded by LAN failure.
- The sender polls the derived receipt topic, decrypts/authenticates each receipt, requires the receipt's original sender to be this device, rejects self-recipient receipts, and requires the exact message ID to still exist in the durable outbox before transitioning it to DELIVERED.
- The receipt cursor is independent from the message cursor. Invalid/replayed/unmatched receipts cannot remove outbox data. If outbox lookup or transition persistence fails, the event is retried from the same cursor.
- Delayed receipts can complete records recovered as PENDING or marked BLOCKED after payload recovery. Terminal completion still removes the journal record before payload cleanup.
- Legacy content messages remain receivable; only messages with a valid current device ID bound to the message ID are eligible to generate a receipt.

**Multi-peer boundary:** all devices sharing the pairing secret derive the same receipt topic and key. A receipt proves that a holder of that pairing secret claims to have durably consumed the exact message, and identifies the issuing device ID, but the sender has no registered expected-recipient identity. Therefore the first valid paired-device receipt can complete the single outbox record; this is not per-recipient delivery accounting and must not be represented as such.

**Validation boundary:** this is source integration only. Gradle compilation, JVM test execution, ntfy interoperability, and two-device LAN/Relay tests have not been run.

 
**Receipt queue semantics:** local receipt publication is at-least-once until the Relay accepts the encrypted event. A successful HTTP publish is still broker acceptance, not proof that the sender has read the receipt. The sender's separate cursor and exact outbox-message-ID binding (without comparing sender and receiver clocks) govern subsequent processing; valid delayed receipts are not rejected solely because the receiver was offline. The current design does not yet implement a receipt-of-receipt or per-recipient acknowledgement ledger.

- Payload reads are streamed and capped at the journal-declared length (bounded by the 32 MiB outbox maximum); truncated or oversized files are rejected before transport use.


## Journal ownership validation — 2026-12-13

- Recovery validates that each message record owns a unique payload filename, in addition to validating each filename's safe character set and bounds.
- A duplicate payload reference makes the journal invalid. Recovery fails closed before loading records or running orphan cleanup, so one record's terminal cleanup cannot delete another record's payload and the conflicting files remain available for diagnosis.
- Added a pure policy regression test for duplicate ownership. Test execution remains pending.
