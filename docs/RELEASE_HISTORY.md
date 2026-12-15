# HubSync — Release History

## 1.0.4 / build 331

- Version source: `gradle.properties` (`superhub.versionName=1.0.4`, `superhub.versionCode=331`).
- Verified baseline commit: `1608fa527f3c7de55bf31de505a8a84d2dcbb888`.
- GitHub Actions run: `49321131383` — Debug, signed Release, Unit Tests, XML validation, artifact naming/upload passed at the exact baseline commit.
- Release artifact ID: `16773576484`; SHA-256: `f0169aa109d2f3f8d7826180593e759f57944e31b027f45dcdc3187d65bacd02`.
- Debug artifact ID: `16772386665`; SHA-256: `5d85b9a75045c0512f0b58f955c115e45b0ba5030fd508179a3257e0e31a0aa7`.

## Post-baseline work — not a release

- Floating Shelf redesign source changes were authored on `fix/privacy-disclosure-sync-v1`.
- Workflow run `49366202539` on an earlier intermediate checkpoint was cancelled before runner assignment; no jobs/logs/artifacts were produced.
- Workflow run `49367163902` was pending at the documented current head when this history was created; no job had been assigned yet.
- No new APK or release is claimed. Keep version/build unchanged until the new source passes exact-head CI and device acceptance.

## 1.0.4 / build 331 — Floating Shelf intermediate source checkpoint

- Commit: `b206d9d95e6586cd0007e24ee28bf1680e00d2f0`.
- Workflow run `49367163902` (run 525) completed successfully: Debug, signed Release, Unit Tests, XML validation, artifact naming, and uploads.
- Debug artifact ID `16797809151`; SHA-256 `2c81fc843fdcb96f365a0a9f1631dc2b2850c78dbb61e49860e59213dcc645e1`.
- Release artifact ID `16797248026`; SHA-256 `2688c40859db9257c9dae985ac0b95f43fa804d4a0b6952b1e6b8bba94312b24`.
- These artifacts verify the b206 checkpoint only. Later source refinements for stable drag-row identity and direct quick-note creation were committed afterward and require a new exact-head run.
- No new version was created or distributed.

## 1.0.4 / build 331 — exact-head CI verification

- Commit: `008d8617bf8937ebcedb8ad157ca278b6a7a6461`.
- Workflow run: `49368100804` (run 539), all steps passed: Debug, persistent-signed Release, Unit Tests, Android resource XML validation, artifact naming, and uploads.
- Release artifact ID `16798804237`; SHA-256 `d4f02a044d6dadcb300d8ea7555f3a1c43ece23481ce7d7efe9e2428773c85ac`.
- Debug artifact ID `16796409185`; SHA-256 `432f92540aac9688ed3b5f1c6e4902fc0182bbb8dfe6cf03e8d9d36c5ed994f0`.
- This is CI evidence, not physical-device acceptance. Version remains 1.0.4 / build 331; no merge or public release is claimed.


## 1.0.4 / build 331 — Notes compile fix and complete CI — 2026-12-15

- Source commit tested: `1b86018d5c5c44e790e9b4c1f63fe144b3633549` (removed the invalid Compose `weight` import from NotesActivity).
- GitHub Actions run `49429865980` (run 577) completed successfully: Android resource XML validation, Debug APK, persistent-signed Release APK, `:androidApp:testDebugUnitTest`, artifact naming, and both uploads passed.
- Debug artifact: `16827569278`, artifact ZIP SHA-256 `8f951441b6f177b1eba306d1d87f22a4a3874fbe439ffc8aa1848cf1286df26a`.
- Release artifact: `16828841301`, artifact ZIP SHA-256 `1e4e6570acda53f8bb9f4dbe18827fcba45ec5e45077d1927fae32fe86b84afb`.
- These SHA-256 values identify the downloaded artifact ZIPs, not the APK files inside them. Artifacts are available from the run page: https://github.com/Mohammedazizhedia/HubSync/actions/runs/49429865980
- PR head subsequently advanced to `cb8d9ac7b4c369a4b9b25dec608be5614b8efebf`; GitHub compare confirms that single commit changes only `PROJECT_STATE.md`. Thus application source is identical to the CI-tested source commit. No version bump, merge, or physical-device acceptance is claimed.


## 1.0.4 / build 331 — visual repair CI — 2026-12-15

- Source commit: 3c33e5d49bd9ab82fced79c226b73d56a51dfd3f.
- GitHub Actions run 49478566516 (run 593) passed Android resource XML validation, Debug build, persistent-signed Release build, JVM unit tests, artifact naming, and uploads.
- Release artifact ID 16851825345; artifact ZIP digest sha256:35d437e77b910369adc5758bc4268e8904a51ec5398e2644e0eab707903dce7a.
- Debug artifact ID 16851635239; artifact ZIP digest sha256:bd44ebbf2f6e2e73a6f11899a7a414d036c21406020e576c931e75397c7db41c.
- Download page: https://github.com/Mohammedazizhedia/HubSync/actions/runs/49478566516
- Digests identify artifact ZIPs, not APK payloads. Version remains 1.0.4 / build 331; no release, merge, or physical-device acceptance is claimed.


## 1.0.4 / build 331 — unified Floating Shelf navigation CI — 2026-12-15

- Tested source commit: `345d1b3f1827c6ecfedb0a5185b763c43166036d`.
- GitHub Actions run: `49485671406`; result: success.
- Passed: Android resource XML validation, Debug APK build, persistent-signed Release APK build, JVM unit tests, artifact naming, and both artifact uploads.
- Signing configuration was present (`SIGNING_CONFIGURED=true)); the release certificate inspection step and signed Release build passed.
- Release artifact ID `16856360485`; Debug artifact ID `16856215863`.
- Workflow page: https://github.com/Mohammedazizhedia/HubSync/actions/runs/49485671406
- This validates source commit `345d1b3f`. The branch later advanced through documentation commits; a subsequent source change correcting a Kotlin future-error warning is not covered by this run.
- **Signature boundary:** the workflow's keystore validation and signed Release build are confirmed, but APK-level signer SHA-256 and compatibility with the installed app have not yet been independently verified. No update-install or release approval is claimed.

## Pre-release audit gate — opened 2026-12-15

- Added `docs/PRE_RELEASE_AUDIT.md` and Arabic user guide draft `docs/USER_GUIDE_AR.md`.
- The mandatory audit includes functional/code optimization, architecture/security review, repository restructuring and duplicate cleanup, user documentation with real screenshots, APK signature verification, and update-install/data-preservation testing.
- No version bump or release declaration is made. PR #1 remains Draft/unmerged.
- First source correction after audit opening: `ba637832920d47af4606ffc865e51a17565ee01c` changes the Android Keystore identity holder from data class to regular class to prevent generated `copy()` from exposing the private-key handle. Exact-head CI is pending.


### APK signer continuity inspection — partial — 2026-12-15

- Downloaded Release artifact `16856360485` from run `49485671406`; extracted APK SHA-256: `b7496229bed1be39c870aa07b1994c468aa3d709398f7ec4bdcfc8bd81cfbb1b`.
- Release artifact ZIP SHA-256: `dc9742358e2c2fca704cdee688bec51ceeddd14575d7d6bd9cb70edf3d13edb6`.
- `jarsigner -verify` reported the APK's v1/JAR signature as verified.
- Signer certificate SHA-256: `14:E5:C1:6F:81:0D:51:0B:51:34:00:DC:F2:7F:92:71:FB:55:90:AE:CE:57:8E:27:EE:1C:D5:4C:A2:9C:6A:34`.
- The signer certificate matches the prior Release artifact from run `49478566516` exactly.
- APK Signature Scheme v2/v3 was not independently checked because `apksigner` was unavailable in the inspection environment. The signer has not yet been compared against the user's installed APK certificate, and no in-place update test is claimed.
- Treat this as CI-artifact continuity evidence, not final installation-signature approval.


## 1.0.4 / build 331 — Keystore warning correction and post-audit CI — 2026-12-15

- Source fix: `ba637832920d47af4606ffc865e51a17565ee01c` changed the Android Keystore identity holder from data class to regular class, removing the generated `copy()` method that exposed a private-key handle and triggered a Kotlin 2.1 future-error warning.
- PR workflow run `49500011495` passed all workflow steps on PR snapshot `777edcbdc3b8c02265eda4a0baa28c9ce37f15ea`: XML validation, Debug build, persistent-signed Release build, JVM unit tests, artifact naming, and uploads.
- Release artifact `16860450222`; Debug artifact `16858988689`.
- Extracted Release APK SHA-256: `baa3ce43529238c1563943f5510f64ae4e45d3c038936220f6619cd1917f7ff7`.
- Release signer SHA-256: `14:E5:C1:6F:81:0D:51:0B:51:34:00:DC:F2:7F:92:71:FB:55:90:AE:CE:57:8E:27:EE:1C:D5:4C:A2:9C:6A:34`; matches the prior CI Release artifact. v1/JAR verification passed.
- APK v2/v3 verification, comparison with the user's installed APK, and in-place update installation remain open. No final release is declared.


## 2026-12-15 — APK identity and versioning checkpoint

- Exact PR head `51a57eb33a82830676b17fd86adfd1cb85809ba8` passed GitHub Actions run 662: Debug APK, persistent-signed Release APK, certificate continuity, resource XML validation, and JVM unit tests.
- Retrieved Release APK SHA-256: `d6b61d0715f55251ee40063126de5f33df45c6066e8bf4b567d94eaa66815a33`; containing artifact ZIP SHA-256: `1f371982555e6570a7867b4a5c0c330ff77c97626a462df9345c9946dc9283d9`.
- The launcher manifest already referenced the HubSync adaptive icon. This batch also sets the same resource as `roundIcon` and restores the cyan vertical accent in the launcher glyph. Since `minSdk=26`, adaptive icon resources cover the supported Android baseline; no pre-26 raster fallback is required.
- The CI workflow now derives a unique `versionCode` from each new GitHub Actions run and appends it to the base version name (for example, `1.0.4+663`). Debug and signed Release builds receive the same assigned version. The workflow also checks package ID, label, version, and embedded application-icon metadata inside each APK.
- Source changes are not yet validated by a new CI run. The previously retrieved APK has not been installed on the user's device; file-manager icon rendering remains device/file-manager dependent.
