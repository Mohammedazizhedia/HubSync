# HubSync — Architecture and Product Decisions

## Accepted decisions
1. Keep visible product name **HubSync**.
2. Preserve Android `namespace` and `applicationId` as `com.bfbai.superhub` for installation/update compatibility. No change without explicit approval.
3. Preserve existing History JSON, image paths, preference keys, and pairing-code format until a backward-compatible migration is designed and tested.
4. Treat Debug APKs as test-only artifacts. An update-install Release must use the original persistent signing identity.
5. Never commit keystores, passwords, tokens, pairing secrets, or private user data.
6. Local History JSON and image files are not encrypted at rest in the current baseline; transport encryption is not evidence of local encryption.
7. QR generation exists; camera QR scanning remains outstanding.
8. Optional biometric/PIN lock and custom font import remain outstanding.
9. Do not claim build, test, or physical-device success without recorded evidence from that run/device.
10. **Primary launcher icon approved (2026-12-15):** use the user's supplied HubSync mark (navy rounded-square field, three horizontal light bars, and cyan vertical accent) as the default app icon. The current `ic_hubsync` adaptive-icon foreground/background and the enabled `AliasShelf` launcher alias already match this approved mark. Keep the other launcher icon choices available; do not remove or overwrite the alternate icons. The approved mark is the default, not the only option.

## Configuration discrepancy to resolve
- `.github/workflows/hubsync-ci.yml` reads `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`.
- `NEW_REPOSITORY_SETUP.md` and `PATCH_NOTES_STAGE2.md` refer to `ANDROID_KEYSTORE_*` names.
- Resolve documentation/configuration consistently after inspecting actual workflow results. Never read, print, or transfer secret values.

## Deferred decisions
- Encryption-at-rest format and migration strategy.
- Camera QR scanner implementation.
- App-lock recovery behavior.
- Custom-font file formats and import validation.
