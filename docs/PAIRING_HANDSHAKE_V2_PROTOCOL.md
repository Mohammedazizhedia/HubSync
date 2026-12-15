# HubSync HUBSYNC2 Mutual Pairing Handshake

Status: protocol specification only. No wire messages, pairing UI, trust enrollment, or v2 activation are implemented by this document.

Date: 2026-12-13

## 1. Compatibility and activation boundary

- Keep `HUBSYNC1` parsing, QR generation, shared-secret derivation, and transport behavior unchanged.
- A v2 invitation must use a distinct, explicit prefix (`HUBSYNC2:`) and a separately versioned bounded payload. A v1 parser must reject it; a v2 parser must never reinterpret a v1 code as v2.
- Do not auto-upgrade a v1 peer or infer v2 trust from possession of the v1 group secret.
- Do not enable v2 transport or signed-receipt claims until both peers complete this handshake and the UI obtains explicit approval.

## 2. Identity material

Each installation obtains its stable P-256 signing identity from `AndroidKeystoreDeviceIdentityStore`:
- device ID: first 128 bits of SHA-256 over the canonical public-key fingerprint;
- fingerprint: lowercase 64-character SHA-256 hex;
- public key: X.509 SubjectPublicKeyInfo, at most 1,024 bytes;
- private key: non-exportable Android Keystore handle only.

The peer roster is written only after successful handshake verification and explicit user approval, through `TrustedDeviceStore.approvePeer`. Never enroll a peer merely because its public key appears in an invitation.

## 3. Handshake state machine

### A. Invitation (initiator A)

A creates:
- random session ID (16–64 ASCII alphanumeric/hyphen characters);
- cryptographically random 32-byte challenge;
- A's device ID, fingerprint, and encoded public key.

The invitation is an unauthenticated offer, not proof of A's identity. Its fields are bounded and strictly validated. B must display A's fingerprint for comparison before trusting it.

### B. Response (responder B)

B validates the invitation structure and public-key/fingerprint/device-ID binding, creates its own identity, then signs a responder-role transcript containing:
- protocol and transcript version;
- literal role/purpose `HUBSYNC2-RESPONDER-ACCEPT`;
- exact session ID and challenge;
- A's device ID and fingerprint;
- B's device ID and fingerprint;
- hashes of the exact canonical A and B public-key encodings.

B returns its identity and signature. A verifies the signature using the public key carried in the response, checks every identity binding against the invitation and response, and displays B's fingerprint for comparison.

### C. Confirmation (initiator A)

Only after A's explicit confirmation of B's fingerprint does A sign a distinct initiator-role transcript with purpose `HUBSYNC2-INITIATOR-CONFIRM`. It binds the same session, challenge, both ordered identities, and both public-key hashes. B verifies the signature using A's invitation public key.

The different role/purpose labels prevent a response signature from being reflected as a confirmation. The transcript must encode fields with explicit lengths and a domain separator; concatenated ambiguous strings are forbidden.

### D. Local trust enrollment

After cryptographic verification and the required human fingerprint comparison:
- A may approve B in its local trusted roster.
- B may approve A in its local trusted roster.
- Each side records the exact public key, fingerprint, device ID, and local approval time.
- Existing device IDs with different keys are rejected; key replacement requires a separate explicit revoke-and-repair flow.
- If either side cancels, times out, sees a mismatch, or cannot persist the trust record, the session remains untrusted.

The UI must clearly distinguish “signature verified” from “fingerprint compared and approved”. Cryptographic signatures alone do not prevent a man-in-the-middle who can substitute keys during the initial exchange. Use an authenticated out-of-band comparison (e.g. both users compare the same short authentication string/fingerprint over a trusted channel) before approval. QR transfer by itself is not an authenticated out-of-band channel.

## 4. Encoding and parser requirements

The eventual codec must:
- use a unique `HUBSYNC2:` prefix and explicit message type/version;
- use canonical Base64URL without padding, with strict decode/re-encode equality;
- impose a maximum decoded invitation/response/confirmation size of 8 KiB;
- impose fixed 32-byte challenges, bounded session IDs, public keys <=1,024 bytes, and ECDSA signatures <=256 bytes;
- reject unknown versions/types, missing or duplicate fields, invalid UTF-8/ASCII, trailing bytes, non-canonical encodings, and oversized input before allocating unbounded buffers;
- bind the exact encoded public keys into signed transcripts and independently recompute fingerprints/device IDs;
- use `SecureRandom` for session IDs/challenges; timestamps and device display names are informational only and never identity proof.

## 5. Replay, downgrade, and lifecycle

- A session ID and 32-byte challenge are single-use. Keep a bounded, expiring session replay cache; do not accept a response or confirmation for an unknown/closed session.
- Bind each message to the same session and both ordered identities. Reject role reversal, changed keys, changed challenge, or changed session.
- Never fall back from a failed v2 verification to v1 parsing or shared-secret acceptance.
- Cancel and invalidate pending sessions on user cancellation, timeout, unpair, identity-key invalidation, or process/session reset.
- Key loss or corruption must require a new explicit pairing. Do not silently regenerate a key and retain the old trust roster.

## 6. Required tests before implementation can be called complete

Pure JVM tests:
- valid invitation/response/confirmation round trip;
- wrong signer, wrong peer, changed session/challenge/key/fingerprint/device ID;
- response-as-confirmation reflection rejection;
- replay, duplicate, unknown-session, and out-of-order messages;
- malformed/truncated/trailing/oversized/non-canonical encodings;
- unsupported curves, malformed signatures, and invalid key encodings;
- explicit v1/v2 prefix separation and downgrade rejection.

Android instrumentation/device tests:
- Keystore-backed signing and verification on supported Android versions/devices;
- key reload stability and private-key non-exportability;
- process death and interrupted handshake recovery;
- cancellation/unpair during every handshake phase;
- trust persistence failure and corrupted/missing HMAC key;
- two physical devices with independent clocks and a fingerprint comparison performed by users.

## 7. Explicitly out of scope until later stages

This specification does not implement a handshake codec/state machine, UI, trusted-device enrollment call sites, v2 transport, recipient-specific outbox state, or signed delivery receipts. The existing v1 group-secret receipt mechanism remains group-authenticated, not per-device authenticated. Do not claim otherwise.

\n## Implementation status — 2026-12-13\n\nThe source now includes the role-separated handshake codec and a process-local session registry. The registry binds responder sessions to the exact local responder identity, enforces message ordering, expires sessions after five minutes by default, and rejects recently consumed session IDs. Pending sessions are not persisted across process death; a restart requires a new invitation. The UI fingerprint comparison, persistent replay journal, trusted-roster enrollment, and v2 activation remain pending.\n
## Implementation update — mutual trust enrollment orchestration

The source now includes `PairingTrustEnrollmentCoordinator` as a separate human-gated orchestration layer. The initiator verifies the responder's signed response, obtains the responder identity for review, and may persist that peer only when the exact full responder fingerprint is supplied as independently compared by the user. The responder verifies the initiator's signed confirmation, obtains the initiator identity for review, and likewise requires independent confirmation of the initiator fingerprint before local enrollment.

The coordinator does not perform the human comparison itself and must not be called with a fingerprint merely copied from the same untrusted pairing payload. The caller must implement an independent trusted-channel comparison. Trust persistence is injected as a callback (production integration should pass the authenticated `TrustedDeviceStore.approvePeer` operation). Session consumption and the trust write are serialized; failed persistence leaves the pending session available for retry. This code is not wired to UI or transport and does not enable HUBSYNC2.

JVM regression tests have been added for both-side approval, mismatched fingerprints, persistence failure/retry, wrong local identity, and altered confirmation. Runtime validation remains pending.

### Completion and cancellation hardening

Both registry completion paths now require the actual signed confirmation object and verify it against the retained invitation/response transcript before running the trust-persistence callback. The callback runs inside the synchronized one-time session transition; a failed write leaves the session pending, and a successful write consumes it. The coordinator exposes explicit cancellation for user-aborted sessions. The production constructor accepts `TrustedDeviceStore` directly so the authenticated roster is the intended persistence boundary.

