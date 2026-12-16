# HubSync
> **BFB.AI · Built For Benefits, by AI**

مزامنة لحظية للحافظة بين أجهزة أندرويد على نفس الشبكة المحلية.

---

## HubSync repository setup

See [NEW_REPOSITORY_SETUP.md](NEW_REPOSITORY_SETUP.md) before creating the new GitHub repository. The project is currently a Stage 1 working baseline, not a finished release. The Android application ID remains `com.bfbai.superhub` for compatibility.


## Current implementation status

The repository contains the Stage 1 baseline and the Stage 2 integration changes documented in `PATCH_NOTES_STAGE2.md`. This is not yet a fully completed release: local History and image files are not encrypted at rest, camera QR scanning, app lock, and custom font import are not implemented, and device validation is still required.

For update installations, use only the Release APK signed with the persistent keystore configured in GitHub Actions. Debug APKs are test builds and may be signed with a different temporary key on each runner.
