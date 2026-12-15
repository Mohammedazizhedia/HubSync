# HubSync LAN delivery acknowledgement protocol

Status: implemented in source — response frames, receiver ACK/RETRY, and bounded sender retries are wired; validation remains pending

Date: 2026-12-13

## Goals

- Do not report LAN delivery success merely because a TCP write/flush completed.
- A sender may retry when the receiver cannot durably persist an incoming item.
- A receiver acknowledges only after the history repository confirms durable persistence, or after it intentionally rejects/recognizes an already-consumed message.
- Keep existing v1 encrypted payloads and existing peers working during a rolling upgrade.
- Stop retries promptly on service stop, unpair, or lifecycle-generation change.

## Existing v1 behavior and limitation

Each LAN connection carries an encrypted message line. New receivers now write a response frame after `handleLine` returns; legacy senders may already have closed and do not read it. New senders now wait for a bounded response, validate the exact message ID, and retry at most three times on RETRY, timeout, EOF, or mismatched response. Legacy receivers simply close without a response, so delivery remains unconfirmed after bounded retries. Relay has its own cursor/reconnect mechanism. Relay publishing now also retries a failed HTTP publish up to three total attempts (1 s then 2 s delays), reusing the same encrypted line and message ID. An HTTP success confirms only that the relay accepted the publish request; it is not a recipient ACK. A durable outbound queue and end-to-end Relay acknowledgement remain out of scope.

Message IDs are opaque to receivers. The sender now generates IDs as `deviceId:timestamp:UUID`, retaining the timestamp separately for freshness checks and avoiding same-millisecond collisions. Older receivers treat the ID as an opaque string, so this remains payload-compatible.

## Proposed v1-compatible response frame

Keep the current encrypted message line unchanged. After processing it, a new receiver may write one plaintext response line:

- `HSACK1:<base64url(message-id)>` — message is durably consumed.
- `HSRETRY1:<base64url(message-id)>` — receiver could not durably consume it; sender may retry.
- No response before timeout/EOF — peer is legacy or connection failed; delivery is unknown, not confirmed.

The message ID is base64url-encoded without padding in the response so delimiters/newlines cannot be injected. The sender must validate the exact ID it is waiting for and ignore any mismatched response.

### Receiver rules

1. Read each incoming encrypted line with an 8,000,000-character cap before allocating the complete line; oversized input closes the connection.
2. Decrypt and validate the existing payload as today.
3. Validate the message ID against the same 512-byte UTF-8 and control-character constraints used by response frames; invalid IDs are not processed or acknowledged.
4. If the ID is already in the receiver's consumed-ID cache, respond ACK (idempotent replay).
5. If the same ID is currently in flight, respond RETRY rather than ACK.
6. For a valid text/image, wait for the existing durable repository result:
   - `PERSISTED` -> ACK.
   - permanent invalid/rejected payload -> ACK (it has been intentionally consumed).
   - transient storage failure -> RETRY.
7. Before ACK or Relay cursor advancement, synchronously persist the consumed message ID in the pairing-scoped local deduplication journal. If that commit fails, return RETRY and do not acknowledge/advance.
8. Restore the journal on service start so replayed Relay/LAN messages remain duplicates after process restart. Keep it bounded to the most recent 500 consumed IDs; clear it atomically when pairing changes or is removed. Legacy-secret migration preserves the current journal.
9. Do not add an ID to the consumed cache before the durable/intentional-consume decision.
10. If writing the response fails because a legacy sender already closed, keep the completed receive result; response I/O failure must not roll back a persisted item.

The persistent journal narrows duplicate delivery across process restarts, but its 500-ID bound means it is not an exactly-once guarantee for arbitrarily old replays. A future protocol version may need durable per-message receipts or server-side acknowledgement semantics.

### Sender rules

1. Use the same encrypted line and same message ID for every attempt of one dispatch.
2. Open one connection, write exactly one message line, flush, then wait for one bounded response.
3. Matching ACK -> delivered to that peer.
4. Matching RETRY, timeout, EOF, or socket error -> delivery unknown/retryable.
5. Retry a small bounded number of times (3 total attempts with 500 ms then 1 s between attempts); cap each connect/read wait (current response read timeout: 20 seconds) and stop immediately on cancellation or stale lifecycle generation.
6. Never claim delivery from a successful socket write alone.
7. Do not retry indefinitely while a peer is unavailable. A later durable outbox can be considered separately if product requirements call for delivery across app restarts.

## Rolling-upgrade compatibility

- New receiver + old sender: receiver attempts to send ACK after processing. The old sender may already have closed; receiver ignores response-write failure and preserves the completed result.
- Old receiver + new sender: old receiver ignores the response protocol and closes without ACK. New sender treats this as unknown and performs bounded retries. Existing receiver-side text/hash deduplication and the opaque message ID cache make repeated delivery safe within current behavior, but old versions do not provide a durable exactly-once guarantee.
- New receiver + new sender: matching ACK/RETRY provides explicit delivery outcome.
- No new plaintext payload or pairing secret is introduced. Only the small response line is plaintext; it contains an opaque message identifier, not clipboard content.

## Required implementation and tests before enabling

- [x] Add pure response-frame encode/decode helpers and unit tests for matching/mismatched IDs, malformed/non-canonical Base64URL, unexpected prefixes, newline/control characters, UTF-8 IDs, and the 512-byte bound.
- [x] New LAN receivers return an ACK/RETRY response after processing each identified payload; response-write failure does not roll back the receive result.
- [x] Add a bounded ACK read to the sender, validate the exact message ID, retry at most three attempts, and tie sockets/delays to lifecycle cancellation.
- [x] Persist a bounded 500-ID consumed-message journal before LAN ACK or Relay cursor advancement; restore it on start and clear it on pairing changes/unpair.
- Add tests for ACK only after durable text/image persistence, RETRY on transient persistence failure, and ACK for already-consumed IDs.
- Add integration tests for new/new, new/old, and old/new behavior where feasible.
- Verify that legacy receivers do not create visible history entries for a response line (the response travels receiver-to-sender, never as a payload).
- Run Gradle unit tests, CI build, and at least two-device LAN tests before considering the feature complete.

## Explicit non-goals

- This proposal does not claim exactly-once delivery across device restarts.
- It does not add a persistent outbound queue.
- It does not change the Relay/ntfy wire protocol.
- It does not claim a peer received an item when no ACK was received.
