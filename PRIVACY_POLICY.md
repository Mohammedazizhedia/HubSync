# HubSync — privacy and data handling (technical status)

This document describes the current implementation and is not a legal privacy notice.

## Data stored on the device
- Clipboard text and metadata are stored in the app's History repository.
- Imported images are stored in the app's private image directory.
- The current History JSON and image files are **not encrypted at rest**. Android app-private storage restricts access to other ordinary apps, but this is not equivalent to file encryption.
- Pairing secrets are encrypted with AES-GCM using Android Keystore when available. New secrets are not persisted as plaintext if secure storage fails. Legacy plaintext pairing secrets are retained until encrypted migration succeeds.

## Clipboard and sharing behavior
- Clipboard capture can be disabled globally or limited to an allow-list.
- Excluded applications are blocked by package name when the source can be identified.
- Unknown-source blocking is configurable and applies when exclusion rules exist, as described in Settings.
- Private mode blocks new captures.
- External drag/drop and Android Share input are checked against the same privacy policy in the current integration.
- Some apps intentionally restrict clipboard access or hide their identity. HubSync does not bypass Android or app security restrictions; such content may not be capturable or attributable.

## Synchronization
- The sync implementation encrypts sync payloads between paired devices.
- A relay service may still observe connection metadata such as network requests and timing, even though it should not be able to read correctly encrypted payload contents.
- Local storage encryption and sync transport encryption are separate protections.

## Permissions and controls
HubSync uses Accessibility Service access for clipboard-related interaction and its floating shelf, and network access for synchronization. Users can disable capture, configure excluded/allowed apps, enable private mode, or disable synchronization in Settings.

## Known security work not yet implemented
- Encryption and verified migration of History JSON and image files at rest.
- Biometric/PIN application lock.
- A full encrypted export/import workflow.
- Physical-device security testing, including banking apps and sensitive clipboard content.
