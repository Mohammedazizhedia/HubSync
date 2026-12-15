# HubSync — Pre-release Audit & Optimization Plan

**Status:** mandatory pre-closure phase, opened 2026-12-15.  
**Branch:** `fix/privacy-disclosure-sync-v1`  
**App identity:** `com.bfbai.superhub`, version `1.0.4`, build `331`.  
**Rule:** no destructive cleanup, no data migration without rollback, no merge/release until every applicable gate is evidenced.

## 1. Entry baseline

- Latest app-source checkpoint: `345d1b3f1827c6ecfedb0a5185b763c43166036d`.
- Current branch head at opening: `7729dcf8a627731627baad028d78aa9601a77c34`; its parent is the source checkpoint above and it changes documentation only.
- CI run `49485671406` completed successfully on source checkpoint `345d1b3f`: XML validation, Debug APK, persistent-signed Release APK, JVM unit tests, and both artifact uploads passed.
- CI job confirmed `SIGNING_CONFIGURED=true`; the release certificate inspection step, signed Release build, and Release artifact upload all succeeded.
- Artifacts: Release `16856360485`, Debug `16856215863`. The artifact ZIPs have not yet been downloaded here for APK-level certificate extraction and SHA-256 verification.
- PR #1 remains Draft/open/unmerged. Physical-device acceptance remains outstanding.

## 2. Closed-plan work packages

### A. Functional audit and optimization
- [ ] Build a feature inventory from source, settings, navigation, services, repositories, tests, and the approved specifications.
- [ ] Trace critical flows end-to-end: capture → queue → shelf → History → edit/group/share/delete/undo; pairing → trust → LAN/Relay send → receipt/retry; Notes create/edit/search/share/delete/undo.
- [ ] Find duplicate logic, redundant state, repeated I/O, main-thread work, unbounded collections, lifecycle leaks, race conditions, stale callbacks, and silent error paths.
- [ ] Profile cold start, capture latency, burst copying, image handling, large History, long group lists, search, and sync reconnect.
- [ ] Optimize only reproduced or measured problems; preserve behavior and user data; add regression tests for each change.
- [ ] Audit accessibility, RTL/LTR, contrast, touch targets, keyboard behavior, phone/tablet layouts, and Light/Dark/System.

**Exit:** no known critical/high functional defect; measurable regressions fixed; tests and device evidence attached.

### B. Code quality and architecture
- [ ] Map module/package responsibilities and dependency direction.
- [ ] Review storage boundaries, coroutine scopes/dispatchers, cancellation, thread safety, serialization limits, error handling, and lifecycle ownership.
- [ ] Review security-sensitive code: Keystore, encryption, pairing identity, QR payloads, LAN/Relay protocol, replay/dedupe, privacy filters, exported components.
- [ ] Review dependency versions, licenses, known advisories, deprecated APIs, Kotlin/Gradle warnings, and Android target compatibility.
- [ ] Remove dead code and duplicate implementations only after reference/search and test confirmation.
- [ ] Add/adjust unit, integration, and instrumentation tests for uncovered critical paths.

**Exit:** reviewed code map, prioritized findings, each accepted fix tested, and no unresolved critical/high finding.

### C. Repository restructuring and cleanup
- [ ] Inventory every root-level file, documentation file, build output, generated file, binary, archive, duplicate, and obsolete experiment.
- [ ] Define a stable structure for app code, shared code, docs, assets, scripts, and release records.
- [ ] Identify duplicate/obsolete copies by content hash and Git history; distinguish canonical source from historical evidence.
- [ ] Delete only confirmed unnecessary copies; retain legal notices, source assets, Gradle wrapper, migration fixtures, and release provenance.
- [ ] Move files in small commits, repair all links/references, and verify Git history where useful.
- [ ] Normalize filenames, README navigation, ownership, and contribution/build instructions.
- [ ] Add repository hygiene checks for accidental APK/keystore/secrets, generated build folders, and duplicate artifacts.

**Exit:** clean root, one canonical copy per maintained document/asset, all references valid, build/tests pass. No keystore, passwords, clipboard data, pairing secrets, or user data in Git.

### D. Professional Arabic user guide
- [ ] Complete Arabic guide for first launch, permissions, clipboard capture, Floating Shelf, groups, History, Notes, pairing, sync state, privacy, settings, troubleshooting, and safe updates.
- [ ] Explain what each status means; distinguish queued, broker accepted, delivered, and confirmed on recipient.
- [ ] Add annotated screenshots from the accepted app build; do not fabricate screens or claim unimplemented functions.
- [ ] Include device differences, accessibility, backup/recovery limitations, known limitations, and support/diagnostic steps.
- [ ] Review terminology, RTL layout, links, version compatibility, and readability.

**Exit:** guide matches the tested release exactly and is accessible from repository README and in-app help/about where appropriate.

### E. Release signing and provenance
- [x] CI confirmed persistent signing secrets configured and Release signing inspection/build/upload steps succeeded on run `49485671406`.
- [ ] Download Release artifact and extract APK; run `apksigner verify --verbose --print-certs`.
- [ ] Record APK SHA-256 and signer certificate SHA-256 in release evidence (never store private key/password).
- [ ] Compare signer SHA-256 with the currently installed production app certificate or trusted historical release fingerprint; a successful CI build alone is not proof of update compatibility.
- [ ] Verify package ID, versionCode/versionName, min/target SDK, manifest permissions/exported components, and APK contents.
- [ ] Install as an update over the existing app on target devices without uninstalling or clearing data; verify app data and startup.
- [ ] Verify secure keystore backup/restore and documented signing-key custody; never rotate key casually.
- [ ] Produce release notes, known limitations, rollback plan, and provenance record.

**Exit:** APK cryptographically verified, signer matches installed app, update install succeeds without data loss, and provenance is recorded.

## 3. Required final gates

1. Functional audit and measured optimization closed.
2. Security/privacy and data-preservation review closed.
3. Repository cleanup and link/reference validation closed.
4. Arabic user guide approved against tested UI.
5. Exact-head Debug, signed Release, unit/instrumentation tests pass.
6. APK signer fingerprint matches installed app and update install is accepted.
7. Phone/tablet acceptance and LAN/Relay two-device test evidence recorded.
8. PR review approved, merge authorized, release record complete.

## 4. Non-negotiable constraints

- Never uninstall HubSync or clear app data during verification.
- Preserve `com.bfbai.superhub`, version/update compatibility, signing identity, preferences, notes, History/image paths, clipboard identity, and sync identity.
- Do not delete files based only on filename similarity; compare content, references, history, and role first.
- Do not claim optimization, cleanup, signature compatibility, or device validation without evidence.
- Keep PR #1 Draft/unmerged until all required acceptance gates pass.


## First code-audit finding — 2026-12-15

- CI run 49485671406 exposed a Kotlin warning in `AndroidKeystoreDeviceIdentityStore.Identity`: a private primary constructor on a data class is exposed through the generated `copy()` method, and Kotlin warned this becomes an error in Kotlin 2.1.
- Confirmed the identity holder is only consumed through its read-only properties and `sign()`; the Android Keystore test verifies identity reload/signature behavior and does not depend on data-class equality/copy/destructuring.
- Replaced `internal data class Identity` with `internal class Identity` in commit `ba637832920d47af4606ffc865e51a17565ee01c`. This removes the generated copy API that could expose the Keystore private-key handle while retaining the constructor/properties/signing method.
- **Validation pending:** exact-head CI must compile and run unit tests after this source change. Android Keystore instrumentation test remains a separate device/instrumentation gate; hosted JVM unit tests do not execute it.
- Other compiler/API deprecation warnings and GitHub Actions Node 20/setup-java warnings were observed. They are recorded for prioritized review; do not perform broad API migrations without checking supported SDK behavior and tests.
