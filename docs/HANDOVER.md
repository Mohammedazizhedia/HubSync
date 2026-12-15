# HubSync — Execution Handover

Last verified: 2026-12-15
Repository: `Mohammedazizhedia/HubSync`
Default branch: `main`
App: HubSync 1.0.4 (331)
Application ID: `com.bfbai.superhub`

## Start here
1. Read `PROJECT_STATE.md` and `ROADMAP.md`.
2. Gate 0 is closed: main and Draft PR #1 exact-head CI runs passed.
3. Current work is Gate 0A: physical-device acceptance of My Notes and Floating Shelf changes in PR #1.
4. Keep PR #1 Draft/unmerged until device acceptance and diff review are complete.

## Approved brand baseline
- User-approved default launcher icon: the supplied navy HubSync mark with three horizontal light bars and cyan vertical accent.
- Existing `@mipmap/ic_hubsync` and enabled `AliasShelf` already match. This was approval of an existing asset, not a new icon implementation.
- Keep alternate Hub, Aurora, and Clip launcher choices available.

## Verified CI evidence
- Main: [run 49555654902](https://github.com/Mohammedazizhedia/HubSync/actions/runs/49555654902) passed Debug, persistent-signed Release, unit tests, and both artifact uploads.
- PR #1 branch `fix/privacy-disclosure-sync-v1`, exact head `51a57eb33a82830676b17fd86adfd1cb85809ba8`: [run 49551910232](https://github.com/Mohammedazizhedia/HubSync/actions/runs/49551910232) passed Debug, persistent-signed Release, release certificate continuity, unit tests, and artifact uploads.
- Main and PR artifact links are available from their respective Actions run pages. Debug is test-only; Release update install must be validated without uninstalling or clearing data.

## My Notes implementation
- Branch files: `ui/NotesActivity.kt`, `utils/PersonalNotesRepository.kt`, `sync/PersonalNoteTransferProtocol.kt`.
- Editor includes title/body elevated cards, formatting toolbar, 550ms autosave plus save-on-exit, keyboard-aware scrolling, content-driven RTL/LTR, saved-note preview, search, delete/undo, external Sharesheet, and explicit paired-device note share.
- Notes use a dedicated AtomicFile JSON repository and separate typed note transfer; they are not stored in clipboard History or group notes.
- Device acceptance remains pending: create/type/leave/reopen, formatting round-trip, Arabic/English direction, keyboard behavior, shelf tap/long-press and notes-list entry, delete/undo/search/share.

## Safety and data integrity
- Preserve `applicationId`, signing identity, History JSON/image paths, preferences, and pairing compatibility.
- Never generate a replacement keystore or expose secret values.
- Never uninstall the existing app or clear app data during validation.
- Local clipboard History JSON and images are not encrypted at rest.
- Camera QR scanning, optional biometric/PIN lock, and custom font import remain outstanding.
