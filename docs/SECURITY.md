# HubSync — Security Architecture and Verified Status

**Status date:** 2026-12-15  
**App:** `com.bfbai.superhub` · version `1.0.4` · build `331`

This is an implementation-status document, not a guarantee of security or a legal statement. It separates controls present in source from controls that still require implementation or validation.

## 1. Data and threat scope

HubSync processes clipboard text, metadata, images, notes, and paired-device messages. These may contain credentials, one-time codes, personal messages, or other sensitive content.

Relevant threats include unintended capture, access by another app, local file extraction, overlay abuse, network interception, replay/duplicate messages, compromised devices, and signing-key loss. No app can guarantee protection on a compromised/rooted operating system.

## 2. Controls present in the current implementation

### Clipboard privacy
- Capture can be disabled or restricted through Private Mode and app allow/exclusion rules.
- Unknown-source handling is configurable.
- External Android Share and drag/drop entry points are checked against the shared privacy policy in the current integration.
- Apps and Android versions may restrict clipboard access or source attribution. HubSync does not bypass those restrictions.

### Local storage
- History metadata and imported images are stored in app-private storage.
- Pairing secrets use Android Keystore-backed AES-GCM encryption when available. Legacy plaintext values are retained until encrypted migration succeeds; new secrets are not intentionally persisted as plaintext when secure storage fails.
- The Android Keystore device identity implementation creates a P-256 EC signing key under Android Keystore. The private-key handle is non-exportable on supported providers.
- The v2 identity and trust-enrollment components are not yet connected to the production UI/transport activation path. Their existence in source is not proof of an active v2 pairing flow.

### Synchronization
- The current sync implementation encrypts message payloads for transport and includes durable retry/outbox and receipt-related logic.
- Relay operators may observe connection metadata such as request timing and network endpoints even when payload encryption is functioning.
- Broker/relay acceptance is not equivalent to confirmed recipient delivery. End-to-end LAN/Relay and two-device behavior remains an acceptance gate.

### Release integrity
- CI uses a persistent Release keystore supplied through GitHub Actions secrets; the keystore and passwords are not stored in the repository.
- The 1.0.4/build 331 Release artifact from run `49500011495` was downloaded and its v1/JAR signature verified. Its signer certificate SHA-256 is:
  `14:E5:C1:6F:81:0D:51:0B:51:34:00:DC:F2:7F:92:71:FB:55:90:AE:CE:57:8E:27:EE:1C:D5:4C:A2:9C:6A:34`.
- The signer matches the preceding CI Release artifact. APK v2/v3 verification and comparison with the certificate of the APK installed on the user's device remain open.

## 3. Important controls not yet complete

- History JSON and image files are not encrypted at rest.
- Biometric/PIN app lock is not implemented.
- A complete encrypted backup/export/import and verified restore workflow is not complete.
- Full production trust enrollment, recipient-specific authenticated delivery, revocation, replay/reconnect fault testing, and two-physical-device verification remain open.
- Physical review of sensitive accessibility semantics, overlay/tapjacking protections, permissions, exported components, and Android-version behavior is still required.
- Root/Frida/Xposed detection, an SBOM, automated SAST/DAST, and a complete dependency vulnerability gate are not evidenced as completed controls.
- The Release build currently has minification disabled; do not assume R8/ProGuard hardening is active.

## 4. Validation currently evidenced

- GitHub Actions run `49500011495` passed Android resource XML validation, Debug build, persistent-signed Release build, JVM unit tests, artifact naming, and both APK uploads.
- The Android Keystore identity holder was changed from a data class to a regular class to remove a Kotlin warning that would become an error in Kotlin 2.1; this source change passed that run.
- Android instrumentation tests and physical-device tests are separate from the JVM unit-test task and are not claimed as passed.
- The app has not yet passed final phone/tablet acceptance, installed-certificate comparison, in-place update, or two-device LAN/Relay acceptance gates.

## 5. Operational rules

- Never commit keystores, passwords, private keys, pairing tokens, clipboard payloads, or user data.
- Never uninstall the user's installed app or clear app data during validation.
- Preserve `applicationId`, persistent signing identity, preferences, History/image paths, notes, clipboard identity, and sync identity.
- Install only a Release APK whose signer is verified to match the installed app.
- Keep PR #1 Draft/unmerged until the roadmap gates are satisfied.

## 6. Review queue

1. Complete local History/image encryption design and non-destructive migration.
2. Complete pairing trust/revocation and delivery semantics before enabling v2.
3. Run Android instrumentation and physical-device security/functional tests.
4. Verify APK v2/v3 signature and installed-app certificate continuity.
5. Audit dependencies, exported components, permissions, and deprecated APIs.
6. Revisit this document after every release; remove planned controls from the "not complete" list only with implementation and test evidence.
