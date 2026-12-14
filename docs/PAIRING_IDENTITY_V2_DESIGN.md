# HubSync Pairing Identity v2 — Design Proposal

Status: partial protocol primitives implemented; pairing, trust, and receipts remain design-only and disabled.

Date: 2026-12-13

## 1. Why v1 is insufficient

The current `HUBSYNC1` pairing code transfers one 256-bit shared secret. Every installation holding that secret derives the same message and receipt-channel keys. A receipt's `senderDeviceId` and `recipientDeviceId` are authenticated as fields under that shared secret, but they are not cryptographically bound to one unique device.

Consequently, any paired installation can construct an authenticated receipt claiming another device ID. The current receipt flow is useful as a paired-group acknowledgement, but it cannot prove which specific peer persisted a message. It must not be described as per-device authenticated delivery.

## 2. Goals

- Give every installation a stable signing identity whose private key is generated and retained locally.
- Bind a peer's device ID to a public key explicitly approved by the other side.
- Authenticate delivery receipts with the issuing device's private key, not only the group pairing secret.
- Preserve existing v1 data and connectivity until a user deliberately completes an upgrade.
- Make trust state, key changes, revocation, and recovery visible and auditable.
- Keep the transport broker blind to plaintext and private signing keys.

## 3. Non-goals for the first v2 increment

- Do not silently convert a v1 shared-secret group into a v2 trusted device roster.
- Do not claim multi-peer delivery completion until the outbox tracks a separate delivery state for every registered recipient.
- Do not treat a public key supplied by an unverified peer as trusted merely because it is included in a signed self-description.
- Do not weaken Android Keystore protections by exporting or backing up private signing keys.

## 4. Proposed cryptographic identity

Each installation creates a signing key pair locally. Preferred algorithm: ECDSA P-256 with SHA-256 using Android Keystore, subject to API/device compatibility tests. The private key remains non-exportable. The public key is encoded in a canonical DER representation and assigned a SHA-256 fingerprint.

The device ID is bound to the public-key fingerprint. The v2 device ID is the first 128 bits (32 lowercase hex characters) of the SHA-256 public-key fingerprint; v1's existing 8-character random IDs remain a separate legacy namespace and are not silently reused as proof of identity. A v2 identity record contains:

- protocol version;
- device ID;
- public-key algorithm and canonical public key;
- public-key fingerprint;
- device display name (informational only);
- creation time (informational only).

Receipt signatures cover a canonical, length-delimited representation of at least: protocol version, receipt type, exact message ID, sender device ID, recipient device ID, and a random receipt nonce. Timestamps may be included for diagnostics and bounded future-time checks, but must not be compared across different devices as an ordering guarantee.

## 5. Implemented groundwork (not a pairing feature)

The Android source now contains a platform-neutral `DeviceIdentityProtocol` helper that:

- accepts only P-256 EC public keys in X.509 SubjectPublicKeyInfo form and computes a lowercase SHA-256 fingerprint over the canonical provider encoding; derives a 128-bit v2 device ID from that fingerprint;
- constructs a domain-separated, versioned, length-delimited proof transcript containing the session ID, 32-byte challenge, signer device ID/fingerprint, and peer device ID/fingerprint;
- signs the transcript with SHA256withECDSA and verifies it against the public key whose fingerprint is named by the signer;
- rejects malformed IDs/fingerprints, device IDs that do not match their fingerprint, identical signer/peer identities, invalid challenge lengths, unsupported public keys, oversized keys, and oversized signatures.

JVM tests have been added for valid signing/verification, transcript tampering, wrong signing keys, invalid fields, unsupported public-key bytes, and fingerprint stability.

The Android source now also contains `AndroidKeystoreDeviceIdentityStore`, which creates or reloads a P-256 signing identity under a fixed app-private Android Keystore alias. It returns only the public key/fingerprint/device ID and a private-key handle; it never exports private-key bytes or falls back to a software key. It fails closed if the alias/key cannot be loaded or validated. An instrumented Android test checks reload stability, non-exportability, and signing/verification through the Keystore-backed handle.

The Android source also contains `TrustedDeviceStore`, a bounded (64-peer) roster persisted with `AtomicFile` and authenticated by an HMAC-SHA-256 key held in Android Keystore. Each record is revalidated against its P-256 public-key fingerprint and derived device ID when read. Duplicate identities are idempotent only when the public key matches; implicit key replacement is rejected. Revocation rewrites the authenticated roster. If the roster file exists but its integrity key is missing or authentication fails, reads and mutations fail closed rather than recreating trust. An instrumented test covers approval, reload, tampered-file rejection, revocation, and missing-integrity-key behavior.

This is still not a complete pairing feature. The store's `approvePeer` API must only be called after a future UI has completed mutual cryptographic confirmation and the user explicitly approves the peer. No invitation/response/confirmation flow, trust UI, signed delivery receipt integration, change to `HUBSYNC1`, or v2 activation exists yet. The JVM and instrumented tests have not yet been executed; actual device/Keystore compatibility remains unverified.

## 6. Mutual trust establishment

A secure upgrade requires a two-way confirmation, not a one-way shared-secret import:

1. Device A creates a v2 invitation with a fresh pairing-session ID, random challenge, A's device ID and public identity, plus the existing secret only as a channel/bootstrap secret if required.
2. Device B imports the invitation, creates or loads its own local signing identity, and displays a response containing the session ID, challenge, B's identity, and B's signature over the complete invitation/response transcript.
3. Device A imports B's response through an explicit user action. A verifies the transcript and displays B's public-key fingerprint and device details for approval. A stores the approved mapping of B device ID to B public key.
4. A emits a signed confirmation bound to the same session transcript. B verifies that confirmation against A's public key from the invitation and marks A trusted.
5. Both sides persist the trust record before enabling v2 per-device receipts. Failed or interrupted sessions remain pending and cannot authorize receipts.

For the initial implementation, a manually copied response code is compatible with the existing paste-based UI and avoids assuming that QR scanning exists. A later scanner can improve usability without changing the transcript.

## 7. Receipt verification and delivery accounting

A v2 receipt is accepted only if all of the following hold:

- its signature verifies under the public key registered for the claimed sender device ID;
- its recipient is the local device ID;
- its exact message ID exists in the local outbox;
- its protocol version and canonical encoding are valid;
- its nonce has not already been consumed for a different receipt;
- its trust record is active and has not been revoked.

For a two-device installation, one registered recipient may transition that recipient's outbox delivery state to DELIVERED. For multiple peers, model delivery as a map keyed by recipient device ID; never mark the entire group message delivered because an arbitrary first peer replied.

A Relay HTTP publish response remains broker acceptance only. Only a verified recipient signature after durable content persistence counts as delivery to that recipient.

## 8. Storage and lifecycle

- Keep private signing keys in Android Keystore; never place private key bytes in SharedPreferences, pairing codes, logs, QR codes, or backup payloads.
- Store public trust records in app-private storage with atomic updates and integrity checks.
- Pairing replacement, explicit unpair, peer revocation, and key rotation must update trust state and pending receipts atomically or fail closed.
- A local key loss must require an explicit re-pair/re-approval; do not silently create a replacement identity under the old device ID.
- Keep v1 pairing and v1 receipts distinguishable from v2. V1 receipts remain group-authenticated only and must not be promoted to per-device proof.

## 9. Compatibility and migration

- Continue parsing `HUBSYNC1` codes for existing installations.
- Introduce a separate `HUBSYNC2` envelope and explicit UI path for mutual confirmation.
- Mixed v1/v2 peers may continue ordinary encrypted content sync only through a documented compatibility mode; they cannot claim v2 per-device receipt guarantees.
- Do not reset history, outbox payloads, consumed-message journals, or existing pairing state during a failed v2 upgrade.
- Web/desktop clients must implement the same canonical transcript, signature format, and trust-confirmation flow before they can participate as v2 peers.
- Version negotiation must be explicit and downgrade-resistant once a peer is marked v2 trusted.

## 10. Required tests before implementation is considered complete

- Key generation and public-key fingerprint stability across process restart.
- Private key is non-exportable and never serialized.
- Invitation/response/confirmation transcript tampering and replay rejection.
- Wrong challenge, wrong session, wrong peer key, wrong device ID, revoked key, and key rotation rejection.
- Signature canonicalization across Android and web/desktop implementations.
- Receipt exact-message binding and recipient-specific outbox transitions.
- Restart recovery with pending trust sessions and queued receipts.
- V1 interoperability and explicit mixed-version behavior.
- At least two physical Android devices; include one device with a deliberately incorrect system clock.
- Gradle compilation, JVM tests, and end-to-end LAN and Relay tests.

## 11. Current implementation boundary

As of this update, v1 still uses a shared pairing secret for receipt authentication. The timestamp comparison across peer clocks has been removed, but that correction does not provide unique peer identity. The source now includes isolated P-256 proof/fingerprint primitives, Android Keystore-backed local identity storage, an authenticated peer roster, and a pure Kotlin HUBSYNC2 handshake layer with invitation, responder acceptance, initiator confirmation, role-separated proof purposes, and bounded canonical Base64URL codecs. These are protocol primitives plus a process-local pending-session registry: no out-of-band fingerprint comparison UI, trust-roster enrollment call site, signed receipt wire protocol, transport negotiation, or v2 activation is implemented. The registry is intentionally volatile; process death invalidates all pending sessions and requires a fresh invitation. It is not a durable replay journal across restarts.

\n## 12. Implemented HUBSYNC2 handshake primitives (not enabled)\n\n`PairingHandshakeProtocol` now provides a bounded invitation → responder response → initiator confirmation flow. The responder and initiator signatures use distinct purpose strings inside the domain-separated identity proof transcript, preventing a response signature from being reflected as a confirmation. The transcript binds the session, challenge, ordered device IDs, and fingerprints; each public key is independently fingerprint-validated. The wire codec uses a distinct `HUBSYNC2:` prefix, version/type bytes, length-prefixed fields, strict UTF-8, canonical unpadded Base64URL, and bounded field/message sizes. JVM tests cover successful exchange, codec round trips, altered session/challenge/identity/signature, role reflection, malformed/non-canonical/trailing/oversized inputs, and invalid keys.\n\nThe implementation does not yet retain or expire pending sessions, persist replay protection, perform the required out-of-band fingerprint comparison, call `TrustedDeviceStore.approvePeer`, or activate v2 transports/receipts. The v1 path remains unchanged. Build and test execution are still pending.\n
\n## 13. Process-local handshake session registry\n\n`PairingHandshakeSessionRegistry` now enforces the expected one-time state sequence for both roles, binds responder-side sessions to the exact local installation identity (device ID, fingerprint, and public key), verifies each response/confirmation before advancing, rejects duplicate/out-of-order/substituted-responder messages, and consumes sessions on completion or cancellation. Pending state is capped at 32 sessions, expires after five minutes by default (configurable up to fifteen minutes), and retains a bounded 256-session consumed-ID window. The registry is process-local by design: process death drops pending state, so old response/confirmation codes cannot resume a session after restart. A persistent replay journal and end-to-end crash recovery remain unimplemented. JVM tests cover normal role flow, replay/out-of-order rejection, duplicate registration, expiry, capacity, and cancellation.\n