# HubSync — Product Completion Roadmap

**Source of truth:** this roadmap tracks functional completion, safety, reliability, privacy, and release readiness. A code commit is not a completed milestone. Each phase closes only when its acceptance gate is evidenced.

## Product completion definition

HubSync is complete for its declared Android scope when:
- Clipboard capture, attribution, queue ordering, shelf actions, History, groups, and recovery behave predictably under normal use, rapid changes, interruptions, and denied permissions.
- Local user data is protected at rest, privacy controls are understandable and consistently enforced, and migrations preserve existing user data.
- LAN/Relay synchronization is authenticated, encrypted, replay-resistant, retry-safe, and reports broker acceptance separately from recipient delivery.
- Pairing and device trust require explicit user verification and revocation controls; unfinished protocol versions remain disabled.
- Accessibility, localization, performance, and phone/tablet layouts are verified on real devices.
- A reproducible build, automated tests, signed update path, and recovery/rollback plan pass before release.

## Non-negotiable safety rules

- Preserve `applicationId`, existing preference keys, History/image paths, and the persistent signing identity unless a separately reviewed migration is approved.
- Never uninstall the installed app, clear app data, overwrite user data, or run destructive migrations as a troubleshooting shortcut.
- Never put keystores, passwords, pairing secrets, clipboard contents, or private user data in GitHub, logs, analytics, or test fixtures.
- Do not enable HUBSYNC2 or claim it is production-ready until UI approval, persistent replay handling, transport negotiation, and two-device verification are complete.
- Keep Debug artifacts labeled as test-only. Release artifacts require the same persistent signing certificate used by the installed release.
- Do not merge or distribute until build, test, privacy, and device gates pass.

## Roadmap and exit gates

### P0 — Restore trustworthy validation (BLOCKED)
**Goal:** make every subsequent change verifiable.

- [ ] Resolve GitHub Actions job allocation failure. Latest observed run: `49153228944`; job `151204680506` ended with `runner_id=0`, empty runner name, zero steps, and no logs.
- [ ] Repository owner checks Actions usage/billing limits, hosted-runner availability, and repository Actions policy; contact GitHub Support with the run and job IDs if the account settings do not explain it.
- [ ] Obtain one successful run on the current branch head.
- [ ] Confirm Gradle wrapper, Android SDK setup, Debug APK build, and unit-test task execute.
- [ ] Ensure tests are actually discovered (not `NO-SOURCE`); add/repair test source sets and coverage as needed.
- [ ] Preserve the exact failing logs and distinguish runner/setup failures from source compilation/test failures.

**Exit gate:** a successful runner-backed CI run with a Debug build and discovered/passing unit tests. Until then, all recent code and tests remain source-reviewed only.

### P1 — Stabilize core clipboard and History behavior
**Goal:** reliable capture and no silent data loss.

- [ ] Test direct clipboard reads, accessibility fallback, foreground attribution, queue ordering, rapid-copy bursts, image capture, and timeout/retry behavior.
- [ ] Verify text and image capture across app switches, permission denial, background/foreground transitions, process death, and storage pressure.
- [ ] Verify groups, reorder, pin, search, copy/share, delete, undo, and retention/cleanup behavior.
- [ ] Close known recovery gaps, including orphaned image handling after process death, without deleting data when History recovery is uncertain.
- [ ] Add deterministic tests for queue ordering, persistence failure, duplicate capture, and recovery.

**Exit gate:** automated tests pass and physical-device scenarios show no lost/reordered captures or unrecoverable History data.

### P2 — Protect local data and enforce privacy
**Goal:** privacy by default, with transparent controls.

- [x] Inventory current local data stores and define non-destructive encryption/migration constraints in `docs/PRIVACY_DATA_INVENTORY.md` (source audit only; no encryption implementation yet).

- [ ] Design encrypted-at-rest storage for History metadata and image files using Android Keystore-backed key management and authenticated encryption.
- [ ] Build a crash-safe, resumable migration from existing plaintext data; preserve originals until verification succeeds and provide rollback/recovery.
- [ ] Define behavior for key invalidation, backup/restore, app reinstall, device migration, and low-storage interruptions.
- [ ] Add optional biometric/PIN app lock with secure fallback and no secret storage in preferences/plaintext.
- [ ] Audit Private Mode, allow-only mode, excluded apps, unknown-source behavior, Share/drag-drop entry points, and accessibility capture against one privacy policy.
- [ ] Verify sensitive clipboard data is not written to logs, crash reports, analytics, or notifications.
- [ ] Update the technical privacy disclosure to match the shipped behavior; do not present it as a legal notice.

**Exit gate:** migration tests pass from real legacy fixtures; encryption/decryption and key-loss cases are tested; privacy controls pass end-to-end checks.

### P3 — Close synchronization reliability and trust
**Goal:** safe, truthful delivery across LAN and Relay.

- [ ] Unblock and run existing outbox, cursor, bounded parsing, replay, trust-roster, and pairing tests.
- [ ] Test LAN-only, Relay-only, simultaneous LAN+Relay, duplicate events, reconnects, broker outages, peer disappearance, process death, and corrupted journals.
- [ ] Verify message identity and encrypted envelope remain stable across retries; never mark delivered on HTTP broker acceptance alone.
- [ ] Complete recipient-specific authenticated delivery receipts and correct multi-recipient state semantics before claiming per-device delivery.
- [ ] Complete human-visible fingerprint comparison, explicit approval, trust roster management, and revocation.
- [ ] Wire HUBSYNC2 only after its full pairing and transport design passes review; keep HUBSYNC1 compatibility explicit.
- [ ] Test two physical Android devices on local network and Relay, including clock skew and offline periods.

**Exit gate:** no message loss/false-delivery across fault scenarios; pairing requires independent user verification; revocation and replay tests pass; two-device evidence recorded.

### P4 — Finish everyday product workflows
**Goal:** turn the existing baseline into a coherent, complete app.

- [ ] Finish six shelf templates and live customization with preview/apply/cancel and accessible contrast.
- [ ] Finish Settings information architecture, search, clear descriptions, and consistent controls.
- [ ] Finish smart search, favorites, activity history, recoverable deletion, and backup/restore.
- [ ] Finish Sync Center with clear device state, transport state, last sync, retry status, and privacy explanation.
- [ ] Finish onboarding, permission education, keyboard shortcuts, and actionable empty/error states.
- [ ] Verify localization, screen readers, touch targets, phone/tablet layouts, and performance.

**Exit gate:** every user-facing workflow has an implemented state, an error/recovery path, and regression coverage; usability review passes on phone and tablet.

### P5 — Release readiness
**Goal:** safe installation and maintainable updates.

- [ ] Verify package identity and version/build display.
- [ ] Verify persistent release signing certificate and secure external keystore backup.
- [ ] Run clean-install and update-install tests without clearing user data.
- [ ] Run backup/restore and rollback rehearsal.
- [ ] Review permissions, exported components, network security, dependency updates, and release privacy disclosure.
- [ ] Produce signed Release APK only after all previous gates pass; verify certificate fingerprint and artifact provenance.
- [ ] Record test matrix, known limitations, release notes, and rollback instructions.

**Exit gate:** all P0–P5 gates pass, release artifact signature is verified, and the release checklist is approved.

## Current verified position — 2026-12-13

- Current working branch: `fix/privacy-disclosure-sync-v1`; PR #1 remains Draft and unmerged.
- Latest inspected head: `91d2f4ebbb5fa08c4411a4aba943014b33e4ae95`.
- Recent clipboard, History, pairing, and outbox work is present in source, with several regression tests authored.
- **No successful Gradle build, JVM test run, instrumentation test run, or physical-device verification is established for this branch.**
- Latest CI failure occurred before any runner step. It is an infrastructure/runner-allocation blocker, not evidence of a source-code failure.
- Known privacy gaps remain: History JSON and image files are plaintext at rest; app lock is not implemented.
- HUBSYNC2 remains disconnected from UI and transport; do not treat it as enabled.
- Existing broader UX work remains incomplete as listed in P4.

## Execution discipline

1. Work from the latest branch head and inspect the roadmap before each batch.
2. Choose one bounded phase objective; run independent review/test preparation in parallel only when changes do not conflict.
3. Do not open a new adjacent fix loop without a reproduced defect or a failing acceptance test.
4. Update this roadmap and implementation status only with evidence-backed changes.
5. Close a phase only at its exit gate, then move to the next phase.
