# HubSync — technical design

## Identity
The Android package identity remains `com.bfbai.superhub` for compatibility. The visible product name is HubSync.

## Main components
- `ClipboardAccessibilityService`: observes accessibility events, tracks foreground/source events, listens for clipboard changes, and coordinates passive or focus-assisted capture.
- `ShelfController`: floating shelf UI, drag/drop receiver, category filters, and history actions.
- `HistoryRepository`: history model, persistence, groups, pinning, deletion, and undo.
- `ImageStore`: image import, deduplication, storage, and FileProvider sharing.
- `PrivacyPolicy`: private mode, allow-only mode, excluded apps, and unknown-source behavior.
- `SyncManager` / `SyncPrefs`: local-network and relay synchronization, pairing, and secure pairing-secret storage.
- `SecureStore`: AES-GCM encryption for small secrets using Android Keystore.

## Clipboard capture model
Clipboard callbacks attempt a direct read first. If Android blocks access, the shelf can be focused and the clipboard read again. Accessibility copy/selection events and foreground history are used to attribute the source. A bounded FIFO request queue prevents pending requests from being replaced, but it cannot reconstruct a previous clipboard value if Android only allows reading after a later copy has already replaced it. That limitation must be evaluated on physical devices.

## Persistence and security boundaries
- History JSON and image files are stored in app-private storage but are currently plaintext at rest.
- Pairing secrets use Android Keystore AES-GCM when available. New secrets are not written as plaintext when Keystore encryption fails.
- Legacy plaintext pairing secrets are read for compatibility and migrated only when encrypted persistence succeeds.
- Sync payload encryption is separate from local-at-rest encryption.
- Biometric/PIN app lock and encrypted History/image migration are not implemented in this working version.

## Build and release identity
CI produces a Debug APK for testing. An installable Release APK is produced only when the four persistent signing secrets are configured. The same keystore must be preserved across all future releases.
