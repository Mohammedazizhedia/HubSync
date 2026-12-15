## 2026-12-15 — Editor and persistence refinements

- Drafts autosave after a 550ms typing pause and are persisted again when the editor is exited. Draft identity is stable so a new note is not duplicated by successive autosaves.
- Editor layout uses adjustResize, IME padding and vertical scrolling so the body field can move above the keyboard.
- Text direction follows the first strong character, supporting Arabic RTL and English LTR in the same note.
- Formatting controls include bold, italic, underline, H1/H2, bullet and numbered lists, checklist, quote and inline colors. The read-only note card renders headings and quote styling.
- Existing note JSON storage and IDs are preserved.

# Standalone Notes — Product and Engineering Specification

Status: **Implementation in progress; exact-head validation pending**  
Requested: 2026-12-14  
Scope: HubSync Android app

## Product boundary
- This is a standalone personal-notes feature named **My Notes / ملاحظاتي**.
- It is independent of Floating Shelf groups and the existing group-note field/workflow.
- Do not change, migrate, reuse, or remove existing group notes.
- Notes are stored privately on this installation. Explicit user-initiated sharing is supported through Android Sharesheet as plain text; sharing never changes the saved original.
- Notes must not enter clipboard history, Shared classification, existing clipboard LAN/Relay sync, or group operations. Direct HubSync device-to-device note transfer requires a separate typed, authenticated protocol path and is not enabled in this batch.

## User workflows
1. Open **ملاحظاتي** from a clear, stable entry point in the main app; also expose a convenient shortcut from the Floating Shelf menu if it does not compromise menu recovery or existing action ordering.
2. View all notes in a dedicated list, newest edited first.
3. Create a note with a title and free-form body; title may be optional if the UI provides a readable preview.
4. Open any note, review it, edit it, and save changes reliably.
5. Search notes by title and body.
6. Share one note or all notes through Android Sharesheet to a user-selected external app; sharing is explicit and read-only.
7. Delete a note with a recoverable confirmation/Undo path; do not silently discard content.
8. Show useful created/last-edited timestamps and an empty state with a clear create action.

## MVP acceptance criteria
- A dedicated Notes screen and editor; no navigation through a group is required.
- Durable local persistence across app process death and device restart.
- Atomic/transaction-safe writes; interrupted saves must not corrupt the whole notes collection.
- Stable note IDs; edits update modified time without changing creation time.
- Search is case-insensitive and whitespace-safe; empty query shows all notes.
- Deterministic ordering by modified time, with stable tie-breaking.
- Delete/Undo and restart behavior are covered by tests.
- RTL Arabic and LTR English layouts; follows the app's current theme and accessibility sizing.
- Existing History, group-note, clipboard capture, menu, and clipboard sync behavior remain unchanged.
- Android Sharesheet sharing is text/plain and does not require new network permissions or cloud accounts.
- Direct HubSync-to-HubSync note transfer is deferred; do not tunnel note payloads through clipboard message types or insert received notes into History.
- No claims of device validation until tested on a real device.

## Engineering guardrails
- Inspect current navigation, theme, persistence, and manifest registration at the implementation checkpoint before editing.
- Use a dedicated Notes model/repository/storage namespace; do not store notes as ShelfItem or HistoryRepository records.
- Keep notes excluded from automatic backup/export and automatic sync. Explicit Sharesheet export is user initiated.
- Preserve application ID, signing identity, existing user data, and existing note/group data semantics.
- Add focused unit tests for serialization, CRUD, ordering, search, deletion/Undo, and legacy/empty storage.
- Close only after exact-head CI Debug, signed Release, and Unit Tests pass; physical-device verification is tracked separately.

## Out of scope for this first delivery
- Direct HubSync device-to-device note transport, cloud sync, collaboration, attachments, handwriting, reminders, folders/tags, rich-text formatting, and cross-device restore.
- Changes to existing group notes.


## Amendment — explicit HubSync device sharing (2026-12-14)

- External Android Sharesheet sharing remains supported.
- A user may explicitly share an individual note to paired HubSync devices. The sender uses a dedicated versioned and bounded `note` envelope inside the existing encrypted AES-GCM transport; this is not automatic note sync.
- The receiver stores the payload through `PersonalNotesRepository` as a new local note ID. It never inserts the payload into `HistoryRepository`, the Android clipboard, or group notes.
- Existing durable outbox, LAN ACK, Relay receipt, and consumed-message deduplication provide transport handling.
- Automatic background note sync, cloud sync, and cross-device restore remain out of scope.


## Amendment — visual editor and lightweight formatting (2026-12-15)

- Editor presents title and body as separate rounded elevated cards, with a compact formatting toolbar in its own card; styling follows the active light/dark app theme.
- Supported basic formatting: bold, italic, underline, bullet lines, and a small text-color palette. Saved-note cards render these supported inline styles in previews.
- Formatting uses inline markers inside the existing body string so legacy plain-text notes remain valid and no storage migration is needed. Advanced rich-text layout, images, tables, and background fills remain out of scope.
- Acceptance additions: save/reopen each format, ensure ordinary text remains unchanged, verify search and external sharing behavior, and test RTL/LTR plus keyboard resizing.
