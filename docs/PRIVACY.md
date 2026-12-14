# HubSync — Privacy and Data Handling
> BFB.AI · Built For Benefits, by AI

This notice describes the current app behavior. It is not a substitute for a jurisdiction-specific legal review.

## Local clipboard history
- Clipboard content and related metadata may be stored in HubSync's app-private History.
- Imported images are stored in the app's private image directory.
- History JSON and image files are not currently encrypted at rest. Android app-private storage restricts access by ordinary apps, but this is not equivalent to file encryption.
- Capture can be disabled, limited with app rules, or paused with Private Mode. Android and individual apps may restrict what can be captured.

## Device synchronization
- Synchronization is optional and only runs when enabled for paired devices.
- Eligible text and image payloads are encrypted before transfer between paired devices.
- Transfers can use the local network or the HTTPS relay configured by the user.
- A relay can observe connection metadata, such as network requests and timing, but should not be able to read correctly encrypted payload contents.
- OTP-like content is excluded from automatic synchronization by the current implementation.
- Disabling sync stops transfers. Unpairing removes the locally stored pairing secret and disables synchronization on that device.

## Diagnostics and third parties
- The current app does not include analytics or an advertising identifier.
- Crash reporting is not enabled by default.
- When an internet relay is used, network traffic necessarily reaches that relay provider. The relay's own service terms and metadata handling also apply.

## Security limitations
- Local History JSON and image files are not encrypted at rest.
- Pairing secrets use Android Keystore-backed encryption when available; legacy plaintext secrets are migrated when secure storage succeeds.
- Biometric/PIN application lock and a full encrypted export/import workflow are not yet implemented.
- Physical-device security testing, including tests with banking apps and sensitive clipboard content, remains required.
