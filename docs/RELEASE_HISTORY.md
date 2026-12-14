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
