# HubSync — Project State

**Last updated:** 2026-12-17 13:02 EET  
**Repository:** https://github.com/Mohammedazizhedia/HubSync  
**Active branch:** `fix/sync-reconciliation-theme-2026-12-17`  
**Main branch:** untouched; no merge authorized.

## Identity and release checkpoints
- Application ID: `com.bfbai.superhub` — preserve.
- Current app version/build: `1.0.4 / 332`.
- Signing certificate SHA-256: `14:E5:C1:6F:81:0D:51:0B:51:34:00:DC:F2:7F:92:71:FB:55:90:AE:CE:57:8E:27:EE:1C:D5:4C:A2:9C:6A:34` — matches the established persistent signing identity.
- V1 Stable rollback: run `49368100804`, commit `008d8617bf8937ebcedb8ad157ca278b6a7a6461`.
- V2 last delivered: run `49847162889`, commit `10866f4941484cf4a8cdc1b7134e870f1c2f2fde`.
- Last successful cumulative candidate: run **756** `49849830213`, exact HEAD `3b78d03e0e62d6fd1918ca66fadc0257240a9a42`.
- Newer docs-only source head before this batch: `0ffd26fedbf2e98ed3a4e36cae9a55e6c36b7e31`; run 760 `49857373063` built Debug/Release successfully but unit-test dependency resolution failed because Maven Central returned the JUnit/Hamcrest JARs as unavailable (not a Kotlin compile/test assertion failure).
- Release artifact: `HubSync-v1.0.4-build332-release`, artifact ID `17024501201`, ZIP SHA-256 `f590e09a5b2fdf1ef4833dc1a49171558898e2b6655764c8ede1add4a8e8c4ac`.
- Debug artifact: `HubSync-v1.0.4-build332-debug`, artifact ID `17023053623`.
- Run 756 exact-head Debug, signed Release, Unit Tests, XML validation, APK naming and artifact uploads all passed.
- CI evidence: https://github.com/Mohammedazizhedia/HubSync/actions/runs/49849830213

## Active approved feedback batch — 2026-12-17

- Branch: `fix/sync-reconciliation-theme-2026-12-17`.
- Base: `0ffd26fedbf2e98ed3a4e36cae9a55e6c36b7e31`; tracking commits: `203d50da4097b8eb13daf35798455f7bef1b7afa`, `5fe7de0efc6af62a5c282b4263993e8baa34f1e0`.
- Scope and acceptance gates: `docs/FEEDBACK_BATCH_2026-12-17.md`.
- Priority order: (1) initial history union/backfill with privacy selection and tombstones, (2) image delivery and visible retry states, (3) QR pairing feedback/trust, (4) initial shelf theme resolution, (5) Settings preview/runtime parity audit and redesign, (6) defer card/group interaction redesign until core behavior passes.
- User clarified the shelf must start light when the app is in Day mode and must follow theme changes without a second toggle; also requested a professional Settings shelf preview and verification that every exposed setting reaches the live shelf.
- First source change: `6401728` adds explicit QR scanner result handling for successful HubSync codes, unrelated QR codes, cancellation, missing camera permission, and unreadable results. This is source-level feedback handling only; camera launch, real QR recognition, and end-to-end pairing remain unverified on devices.
- Preview inspection confirmed it is already placed outside the vertically scrolling settings content, so it remains fixed beneath the Settings header while the controls scroll below. The preview was previously a simplified mock and did not resolve text colors against the translucent/gradient panel and card surfaces. Commit `96cb914` updates preview text and labels using the same composited-surface contrast policy as the live shelf (4.5:1 normal text, 3:1 labels/icons). This improves the preview only; it does not yet provide a separate draft/Apply/Cancel workflow.
- User specifically asked to retain the ready-made Appearance presets while correcting contrast over translucent/light backgrounds. The updated acceptance criteria are in `docs/FEEDBACK_BATCH_2026-12-17.md`; preset-by-preset device verification and staged apply/cancel are still pending.
- No APK, physical-device verification, release, or merge is claimed. V1 and V2 release checkpoints remain unchanged.

## Latest implemented feedback
- Cards use the organized group-like treatment and a card-type-specific overflow menu.
- Text card label is replaced by `Add name` / `إضافة اسم`; long-press opens the naming dialog.
- Naming dialog compacted and given a stronger layered 3D surface.
- Group header: title at far right, item count at far left; progress row remains below; old footer count removed.
- Group background/header/progress/note surfaces toggle expansion; child card interactions remain separate.
- Card and group surfaces have stronger layered gradients, strokes, elevation and translationZ.
- Latest commit `3b78d03` explicitly restores RTL header order.

## Verification boundary
- Hosted CI/build/tests passed at exact HEAD.
- Release signing fingerprint matches the established persistent key.
- **Not yet device-verified:** actual 3D appearance, tablet layout/order, naming-dialog fit, group tap target, and every card-menu action. User must install and visually/behaviorally validate.
- Build success does not mean user acceptance or physical-device verification.

## Non-negotiable constraints
- Preserve app ID, signing identity, user data, preference keys, History, groups, notes, clipboard privacy and sync identity.
- Never log or commit private clipboard contents.
- Never uninstall or clear app data as a routine validation step.
- Keep V1 Stable immutable as rollback.
- Do not merge to `main` without explicit approval.
- Do not claim device verification without user evidence.

## Next bounded phase
1. User installs the Release artifact from run 756 and checks the corrected header, card menus, Add name dialog, group tap behavior and visible 3D styling.
2. Collect only concrete failures; fix them on this branch with focused tests.
3. Run exact-head CI after fixes.
4. Update release history and propose merge only after user acceptance.
