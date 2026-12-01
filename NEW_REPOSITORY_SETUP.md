# HubSync — new repository setup

This archive is a clean starting point for a **new GitHub repository**. It contains the supplied Android project and the current Stage 1 source changes.

## Important compatibility decision

The visible project name is HubSync. The Android `namespace` and `applicationId` remain `com.bfbai.superhub` intentionally so an eventual migration can preserve installed-app identity and local data. Do not change them without a deliberate migration plan.

## Before first push

1. Create an empty GitHub repository named `HubSync` (or your chosen name).
2. Extract this archive and upload the **contents** of the `HubSync` folder to the repository root (not the enclosing folder itself).
3. Ensure the default branch is `main`.
4. Open **Actions** and run **HubSync CI** (it also runs on push/PR).
5. Download the `HubSync-debug-apk` artifact only after the workflow succeeds.

## Safety changes in this starter

The old workflows that generated and printed a keystore using a hard-coded password, executed a batch of source-rewriting shell scripts, automatically committed version bumps, or performed broad text-only renaming were removed. The replacement CI workflow is read-only with respect to repository contents: it tests and builds a debug APK and uploads it as an artifact. It does not sign a release, push commits, or alter version numbers.

The optional Cloudflare relay deployment workflow is retained; it runs only when manually dispatched and requires repository secrets.

## Current implementation status

Stage 1 includes the clipboard source-attribution/timebase changes, shelf category filters, and OTP contrast adjustment. This is **not yet a complete implementation** of the full requested roadmap. InstaPay behavior has not been verified on a physical device; clipboard source attribution needs real-device tests; encrypted history/image migration, biometric lock, QR scanning UI, custom font import, and the remaining diagnostics/documentation work are still outstanding.

## First validation

The first action in the new repository should be a successful `HubSync CI` run. No release signing secrets are required for this debug build.
