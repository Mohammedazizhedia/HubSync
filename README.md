# HubSync

> **BFB.AI · Built For Benefits, by AI**

HubSync is an Android clipboard and content workspace with a Floating Shelf, History, groups, standalone notes, and device-sharing capabilities.

**Current app identity:** `com.bfbai.superhub`  
**Current version/build:** `1.0.4 / 331`  
**Current development branch:** `fix/privacy-disclosure-sync-v1`  
**Release status:** not yet approved for final release; PR #1 remains Draft pending functional, security, device, and signing acceptance.

## Start here

- [Arabic User Guide](docs/USER_GUIDE_AR.md) — practical usage guide (draft pending device/UI review).
- [Product Roadmap](ROADMAP.md) — completion phases and acceptance gates.
- [Project State](PROJECT_STATE.md) — latest verified project checkpoint and constraints.
- [Implementation Status](IMPLEMENTATION_STATUS.md) — implementation and validation evidence.
- [Pre-release Audit](docs/PRE_RELEASE_AUDIT.md) — mandatory function/code optimization, repository cleanup, documentation, and signing audit.
- [Changelog](CHANGELOG.md) — chronological changes.
- [Release History](docs/RELEASE_HISTORY.md) — build and artifact provenance.
- [Handover](docs/HANDOVER.md) — continuity and next actions.
- [Technical Design](docs/DESIGN.md) — current component and data-flow overview.
- [Security](docs/SECURITY.md), [Privacy](docs/PRIVACY.md), and [Privacy Implementation Status](docs/PRIVACY_IMPLEMENTATION_STATUS.md) — security controls, user-facing behavior, and implementation details.

## Build and validation

The repository uses Gradle and Android Gradle Plugin with JDK 17. The hosted workflow is [hubsync-ci.yml](.github/workflows/hubsync-ci.yml).

Typical local commands:

```bash
./gradlew :androidApp:assembleDebug
./gradlew :androidApp:assembleRelease
./gradlew :androidApp:testDebugUnitTest
```

A Release build requires the persistent signing configuration. Never commit a keystore, signing passwords, pairing secrets, clipboard contents, or personal data. Debug APKs are test-only and must not be used as update packages over a Release installation.

## Safety and update rules

- Preserve application ID, persistent signing identity, existing user data, preference keys, History/image paths, notes, clipboard identity, and sync identity.
- Never uninstall the installed app or clear app data as a troubleshooting shortcut.
- Install updates only when the APK signer certificate matches the currently installed app.
- A successful CI build is not physical-device acceptance or proof of end-to-end LAN/Relay delivery.
- Keep PR #1 Draft/unmerged until all roadmap acceptance gates are passed and reviewed.

## Project status

The latest source checkpoint has passed hosted Debug and persistent-signed Release builds, Android resource XML validation, JVM unit tests, and artifact uploads. Physical phone/tablet acceptance, two-device synchronization verification, local-data encryption/migration, final repository audit, and APK signer comparison against the installed app remain open. See the linked roadmap and audit for exact gates.
