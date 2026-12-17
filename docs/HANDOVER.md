# HubSync — Handover

**Date:** 2026-12-16  
**Active branch:** `rebuild/stable-c31058-feedback`  
**Latest commit:** `3b78d03e0e62d6fd1918ca66fadc0257240a9a42`  
**Main:** untouched; do not merge without explicit approval.

## Start here
- Current state: `PROJECT_STATE.md`.
- Closed phases and next work: `ROADMAP.md`.
- Change record: `CHANGELOG.md`.
- Release history: `docs/RELEASE_HISTORY.md`.

## Latest verified build
- GitHub Actions run 756: https://github.com/Mohammedazizhedia/HubSync/actions/runs/49849830213
- Exact head: `3b78d03e0e62d6fd1918ca66fadc0257240a9a42`.
- Debug APK, persistent-signed Release APK, Unit Tests, XML validation and artifact uploads all succeeded.
- Release artifact: `HubSync-v1.0.4-build332-release`, ID `17024501201`.
- Debug artifact: `HubSync-v1.0.4-build332-debug`, ID `17023053623`.
- Signing certificate fingerprint matches the previously established persistent key.
- Download via the run's Artifacts section; use Release for normal installation/update, Debug only for test purposes.

## Latest implementation checkpoint
- Card-type overflow menu; text card now shows Add name and long-press opens naming dialog.
- Compact, stronger 3D naming popup.
- Group header order is RTL: title far right, count far left; progress below and no duplicate footer.
- Group surface toggles expansion while child card actions remain usable.
- Layered 3D styling strengthened for groups and cards.

## Acceptance still required on device
1. Confirm group title/count placement on the target tablet.
2. Confirm group toggles when tapping its empty/background/header area.
3. Check every relevant card menu action (Paste next, Open, WhatsApp/Call, Email, image share, Copy as applicable).
4. Confirm Add name long-press opens a compact dialog with no excessive blank space.
5. Judge actual 3D depth/contrast and check clipping/RTL.
6. Report only concrete mismatches; fix on this branch and rerun exact-head CI.

## Release and safety boundaries
- V1 Stable remains rollback; V2 remains last delivered baseline; run 756 is the latest cumulative candidate.
- Preserve application ID `com.bfbai.superhub`, persistent signing key and user data.
- Never claim device validation before it occurs.
- Keep `main` untouched pending explicit approval.

## 2026-12-17 — Active HUBSYNC2 safety branch

**Active branch:** `fix/sync-reconciliation-theme-2026-12-17`  
**Exact-head CI candidate:** `c6f1f7f836fcf5a51d5e901189711662a0ac046e`  
**Draft PR:** https://github.com/Mohammedazizhedia/HubSync/pull/4 (do not merge)

- Exact-head Actions run `50075059198` passed XML validation, Debug, persistent-signed Release, JVM Unit Tests, and both artifact uploads.
- Release artifact ID `17127650405`; Debug artifact ID `17125724997`. Release signing fingerprint matches the established persistent key.
- This is not device validation. Android instrumentation and physical two-device LAN/Relay pairing remain open.
- Immediate implementation gate: authenticated versioned trust state repository with confirmed/pending/outbox namespaces and crash-safe HSTRUST1 migration. Do not wire HUBSYNC2 transport until durable mutual confirmation works.
- Preserve HUBSYNC1 behavior, application ID, signing key, and `main`. No APK delivery or merge has been approved.

