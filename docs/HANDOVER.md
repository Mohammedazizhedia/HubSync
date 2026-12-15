# HubSync — Execution Handover

Last verified: 2026-12-15
Repository: `Mohammedazizhedia/HubSync`
Branch: `main`
App: HubSync 1.0.4 (331)
Application ID: `com.bfbai.superhub`

## Start here
1. Read `PROJECT_STATE.md`.
2. Follow `ROADMAP.md` in order. Current gate is Gate 0 (reproducible build).
3. Read `docs/DECISIONS.md` before changing persistence, identity, signing, or pairing.
4. Inspect the latest GitHub Actions run before editing source.

## Approved brand baseline
- Default launcher icon approved by user: the supplied navy HubSync mark with three horizontal light bars and cyan vertical accent.
- Current manifest/default launcher alias already reference `@mipmap/ic_hubsync`, which matches the approved mark.
- Keep the alternate Hub, Aurora, and Clip launcher choices available.

## Last verified source state
- Source import commit: `7a71a8e4ccb477457ba724b4c1782f2f4ea1953d`.
- Project-state documentation commit: `1b757ccaaf059df2d2cf23a23609bafc8bd15e51`.
- Current version metadata: `superhub.versionName=1.0.4`, `superhub.versionCode=331`.
- Modules: `:androidApp` and `:shared`.
- Gradle wrapper targets Gradle 8.9; Android Gradle Plugin 8.5.2; Kotlin 2.0.20; JDK 17.
- CI workflow file exists at `.github/workflows/hubsync-ci.yml`.
- A workflow-run lookup for the source import commit and the project-state commit returned no runs. Build/test status remains unverified.

## Immediate next action
Open GitHub → Actions → **HubSync Build and Test** → Run workflow on `main`. Then inspect the build and unit-test jobs. If it fails, capture the failing step/log and fix only that demonstrated cause.

## Signing and data safety
- Do not generate a new keystore.
- Do not change `applicationId`.
- Do not expose or copy secret values.
- Debug artifacts are not suitable for update installation.
- Do not uninstall the existing app or clear its data during validation.

## Known unfinished work
Local History/images encryption at rest; camera QR scanning; optional biometric/PIN app lock; custom font import; real-device clipboard/privacy testing; signed Release update validation.
