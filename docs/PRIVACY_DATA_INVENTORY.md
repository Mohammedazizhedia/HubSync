# HubSync — Local Privacy Data Inventory

**Audit date:** 2026-12-13  
**Audited ref:** `fix/privacy-disclosure-sync-v1`  
**Purpose:** record observed local persistence boundaries before designing encryption or migration. This is a source review, not a device penetration test.

## Inventory

| Data | Current location / mechanism | Current protection | Required action |
|---|---|---|---|
| Clipboard text, source attribution, timestamps, pin/group state | `filesDir/hubsync_history.json` via `HistoryManager` + Android `AtomicFile` | App-private sandbox, atomic replacement; JSON content is plaintext | Encrypt at rest; authenticated format; preserve atomic recovery |
| Clipboard image bytes | `filesDir/hubsync_images/` via `ImageStore` | App-private sandbox; image bytes are plaintext | Encrypt at rest; decrypt only to bounded memory or controlled temporary output; secure cleanup policy |
| History image paths and metadata | Included in plaintext History JSON | Same as above | Migrate metadata and image payload as one recoverable unit |
| Outbox journal | `filesDir/hubsync_outbox/outbox.json` | Atomic file, bounded/validated metadata; journal itself is plaintext | Review metadata sensitivity; encrypt or minimize identifiers/metadata where appropriate |
| Outbox payloads | `filesDir/hubsync_outbox/*.payload` | Stored as immutable encrypted envelopes before transport | Retain; verify envelope cryptography and metadata leakage separately |
| Pairing replay journal | `noBackupFilesDir/hubsync_pairing_replay_v2.bin` | AtomicFile + Keystore-backed HMAC integrity; IDs not confidential | Keep integrity protection; assess whether identifiers reveal sensitive pairing metadata |
| Trusted device roster | `noBackupFilesDir/hubsync_trusted_devices.bin` | AtomicFile + Keystore-backed HMAC integrity; contains public keys/fingerprints, not private keys | Keep integrity protection; validate revocation and key-loss behavior |
| Device identity private key | Android Keystore alias `hubsync.device.identity.v2` | Non-exportable Keystore EC key | Keep non-exportable; test invalidation/recovery |
| Small secrets handled by SecureStore | Android Keystore AES-256-GCM; ciphertext encoding currently caller-managed | Authenticated encryption if callers persist returned ciphertext | Audit every caller and failure behavior; no plaintext fallback |
| Privacy preferences | `SharedPreferences("hubsync_privacy")` | App-private sandbox, plaintext | Minimize sensitive identifiers; define backup/export semantics; consider protected storage only if threat model requires |
| Shelf style preferences | `SharedPreferences("hubsync_style")` | App-private sandbox, plaintext | Mostly presentation settings; classify before deciding encryption |
| Behavior preferences | `SharedPreferences("hubsync_behavior")` | App-private sandbox, plaintext | Mostly behavior settings; classify before deciding encryption |
| Diagnostic messages | In-memory 300-line buffer and Android Logcat via `DiagLog` | Not persistent in app files, but Logcat visibility/retention depends on OS/device | Audit all call sites; prohibit clipboard text, secrets, tokens, pairing payloads, and personal content in logs |
| App backup | Manifest sets `android:allowBackup="false"` | Android app backup disabled in manifest | Preserve unless a deliberate encrypted backup/restore design is approved |

## Verified implementation details

- `HistoryManager` writes Gson JSON as UTF-8 directly through `AtomicFile`; it does not encrypt or authenticate the content.
- `ImageStore.saveFromUri` copies the original image bytes into app-private storage. The byte stream and later reads are not encrypted.
- `SecureStore` creates a Keystore AES-256-GCM key for small strings, but this does not automatically protect History or image files.
- `TrustedDeviceStore` and the pairing replay journal authenticate their serialized records with HMAC; HMAC provides integrity/authenticity, not confidentiality.
- `DurableOutboxStore` stores immutable encrypted message envelopes as payload files, but its JSON journal still contains message IDs, payload filenames, byte counts, timestamps, and state.
- The manifest disables Android backup, disables cleartext network traffic, and declares a non-exported FileProvider with URI grants. These are useful safeguards but do not replace encryption at rest.
- Settings export includes presentation/behavior settings and privacy mode/app package allow/block lists. It does not export History clipboard content in the inspected implementation.

## Migration design constraints — no implementation authorized by this audit

1. Keep the existing History filename and image path semantics readable during migration; do not overwrite or delete legacy data until a new encrypted snapshot has been written, reopened, authenticated, parsed, and cross-checked.
2. Use a versioned authenticated-encryption envelope (AES-GCM) with unique nonce per write and explicit format/version metadata. Never reuse a nonce with the same key.
3. Generate/store encryption keys in Android Keystore; fail closed on key invalidation or authentication failure. Never silently regenerate a key when encrypted user data exists.
4. Design for crash points between image conversion, metadata conversion, snapshot commit, and legacy cleanup. Migration must be resumable and idempotent.
5. Keep a recoverable legacy copy until verification and user-data integrity checks succeed. Cleanup is a separate later operation, not part of the first successful write.
6. Bound file size, decoded image dimensions, memory use, and temporary plaintext exposure. Do not create world-readable or externally accessible plaintext temporary files.
7. Test empty history, large history, missing images, duplicate images, malformed JSON, interrupted migration at every commit boundary, corrupted ciphertext/tag, missing Keystore key, low storage, and app process death.
8. Define key-loss behavior and user messaging before implementation. Never present data as recoverable if the device Keystore key is permanently lost.
9. Audit all diagnostic log call sites before release; logs must not include clipboard contents, pairing tokens, encryption material, or other personal data.
10. Verify upgrade installation from the existing app without uninstalling, clearing data, or changing `applicationId`.

## Current privacy gate

**P2 remains OPEN.** Local History JSON and image files are plaintext at rest. Settings are stored in app-private SharedPreferences without encryption; their sensitivity must be classified. The app lock is not implemented. No migration, encryption, or device verification is claimed by this inventory.
