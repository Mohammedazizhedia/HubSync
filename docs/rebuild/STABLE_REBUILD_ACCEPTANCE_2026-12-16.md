# HubSync Stable Rebuild — Build 331 Acceptance Notes

Date: 2026-12-16
Baseline: `c31058c2425094bfa0bf65f204be284cf7a6bd30`
Working branch: `rebuild/stable-c31058-feedback`
Device validation source: user-tested Build 331 release artifact.

## Accepted baseline — preserve without redesign
- Closed shelf appearance is approved and must remain visually unchanged.
- Shelf presentation in center and at screen edge is approved.
- Opening the shelf and pulling text out is approved.
- Rectangular shelf geometry and current drag/open behavior are approved.

## Required fixes
1. Closed-shelf count display (approved 2026-12-16): keep digits upright and on one line. Show the full count while it fits the measured available width; only when it does not fit, show `99+`. Preserve the exact count in the accessibility description and show the real count in the expanded shelf. Two-line wrapping and rotated digits are rejected.
2. [partially implemented — startup theme initialization fixed in source; CI/device validation pending] Ensure the resolved light/dark preset is actually applied on first launch without overwriting saved custom colors. The broader composited-card contrast audit remains open.
3. [implemented — device validation pending] The shelf route opens `GroupNameActivity`, which was declared with the platform legacy `Theme.DeviceDefault.Dialog`. Changed it to `Theme.DeviceDefault.NoActionBar` so the screen uses its own app palette rather than the platform dialog surface. Verify light/dark appearance and sizing on device.
4. [implemented — device validation pending] Quick Note editor now has a persistent Paste from clipboard action that reads the clipboard on every tap, appends the text without replacing existing note content, and shows a clear empty-clipboard message. The editor applies IME padding and gives the body field the remaining height so it stays usable with the keyboard open.
5. Correct the requested top/bottom positioning of the name/label (verify the precise component and settings path during code inspection before changing layout).
6. [partially implemented — historical comparison/device validation pending] Restored the original Floating Shelf launcher glyph from historical commit `002d9113b9863b35bab70b9f72a68859e8a816ee` (later centered in `40af5b01a0b17051f6bc69994a151efc01d4c2fa` and cyan accent retained from `a1b7b48e52ae1631623ba6239f17038be77bf9bb`). The default adaptive launcher icon and roundIcon now use this shelf glyph. Quick Settings already resolves the default shelf tile to `ic_tile_shelf`; the foreground sync notification now uses that same white shelf glyph. Still compare the earliest uploaded ZIP/source snapshot with the pre-full-rectangle snapshot for all top/bottom curtain and remaining notification/shortcut icon references. Do not assume version 1.4 is authoritative, redraw, or substitute icons.
7. [implemented — scan validation pending] QR generation now requests the standard four-module quiet zone, places the QR on a separate white padded surface, and labels/displays the text pairing code below it with spacing. The text remains independently copyable. Verify a real scanner can read it from the rendered dialog; rendering alone is not acceptance.

## Validation gates
- [ ] Build and static checks pass. GitHub Actions run 704 was created for head `b8052762756287f841ac50df20a75804c8a15519` and is still pending; no pass/fail result is available yet.
- [ ] Device-check repeated paste, keyboard visibility, and real QR scanning.
- No package ID, signing configuration, persisted preference keys, or user data migration changes without a separately reviewed need.
- Test light and dark themes, multi-digit counts, center and edge shelf positions, expanded cards, group creation, at least two consecutive pastes using both system paste and the new persistent action, and keyboard visibility.
- Confirm the icon resources and all launcher/shortcut/quick-settings references resolve to the restored original assets.
- QR acceptance requires a successful scan of the rendered code with no text overlapping the QR symbol or its quiet zone.
- Device acceptance is required; CI success alone is not visual acceptance.

## Scope discipline
- Keep `main`, the existing feature branch, and PR #1 untouched.
- Do not merge or delete historical branches/assets.
- Port later features only after reviewing them against this stable baseline.
- Build a new APK only after the fixes pass the relevant checks, unless a focused build is required for validation.


## Continuation update — 2026-12-16 (08:5x local)
- The previously pending Actions run 704 is now **cancelled** (run ID `49737223447`); GitHub returned no jobs for that attempt. It is not a passing build and no APK was produced by that run.
- Expanded-card color inspection confirmed the Day preset defines a light panel (`#F2F5F9`) and light card fill (`#DCE6F0`) with a translucent fill alpha (`0x42`). The card renderer applies that alpha over the shelf surface. The expanded root also applies `openOpacity` to the entire root view, including text and cards. This is a credible source of overall dimming if a low value was saved, but it is not yet proven to be the user's observed cause; do not reset custom settings or change opacity semantics blindly.
- Next code-inspection gate: trace preset application versus persisted `cardFillColor`/`cardFillAlpha` values and inspect the settings UI's opacity control. Then implement the narrowest fix that preserves user-selected colors and independent opacity controls.
- Metadata row inspection confirms the current card footer is a single horizontal line: source-app icon + source name + copy time. The user's earlier “above and below the name” note is still not specific enough to safely reorder; keep unchanged until the intended elements are clear from the full UI/context.


## Continuation update — 2026-12-16 (08:57 local)
- Rechecked the actual shelf implementation and settings screen. `openOpacity` is an explicit user-facing control named “Open shelf opacity” (range 10–100%) and is intentionally applied to the whole expanded shelf root. Do **not** remove or bypass this behavior as a presumed bug; doing so would silently break a documented control.
- `panelAlpha` separately changes the alpha channel of the panel colors, while `cardFillAlpha` controls card fill. These controls are independent in storage and in the UI. Preserve saved values.
- Day preset values are light: panel `#F2F5F9`, card fill `#DCE6F0`, card fill alpha `0x42` (~26%). The renderer correctly applies the configured card alpha. This alone does not prove the dark-card report; the next safe step is to trace preset-selection/persistence order and compare the effective values after loading the user's selected preset, rather than changing alpha globally.
- Confirmed the footer structure in `ShelfController.buildMeta()`: source app icon, then source app name and copy time in one horizontal row. No speculative layout change made.
- No source-code fix was committed in this pass because the visual cause is not yet established. Build 704 remains cancelled; no APK or device validation is claimed.


## Continuation update — 2026-12-16 (preset/persistence trace)
- Traced the complete startup and preset path in `ShelfSettings.load()`, `ShelfSettings.applyPreset()`, and `ShelfStyle.applyPreset()`. On startup, persisted numeric/color/flag values are loaded directly; the saved preset key is read afterward. Startup does not re-apply a preset over saved custom values. Selecting a preset explicitly applies its palette and persists the resulting values. No preset-vs-persistence ordering defect was found.
- Confirmed the preset card-fill alpha values are intentionally very translucent: Ocean `0x25`, Graphite `0x22`, Aurora `0x25`, Frost `0x20`, Emerald `0x22`, Professional `0x20`, and Day `0x42`. This can make cards look weak or visually mixed with the panel, but it does not by itself prove the reported dark tint. Do not overwrite saved custom values or change the documented opacity controls without a device comparison.
- The renderer uses the selected `cardFillColor` with `cardFillAlpha` (unless the optional per-kind tint mode is enabled). The expanded root separately applies `openOpacity` to the complete shelf, as already documented.
- Acceptance item 2 remains open: compare the actual selected light preset and custom card color on device, then make a narrowly scoped correction to preset contrast only if the unwanted tint is reproduced. No source-code change made from static evidence alone.
- Source files inspected at branch head `47c7da81beb1eddd93bf9d4f76bc033a40fcdeb1`: `ShelfSettings.kt`, `ShelfController.kt`, and `SettingsActivity.kt`. No build, test, or device validation is claimed.


## Continuation update — 2026-12-16 (icon resource comparison)
- Compared the current branch's complete `res/drawable` and `res/mipmap` resource paths against the historical approved-icon snapshot `002d9113b9863b35bab70b9f72a68859e8a816ee`. The resource inventory is the same (21 files); only `ic_shelf_launcher_fg.xml` and the adaptive launcher wrapper `mipmap-anydpi-v26/ic_hubsync.xml` differ, consistent with the subsequent centering/accent restoration work. The shelf tile, clip, hub, private-mode, and other drawable resources are byte-identical by Git blob SHA to that historical snapshot.
- The current launcher foreground retains the white shelf bars and cyan vertical accent; the historical intermediate at `40af5b01a0b17051f6bc69994a151efc01d4c2fa` has the same geometry but a white vertical bar. This confirms the intended accent-only variation, not a replacement icon.
- This comparison does **not** close the requested full icon audit: the earliest uploaded ZIP and the immediately pre-full-rectangle snapshot have not yet been compared, and the inventory comparison does not establish the rendered appearance on device. Keep the icon acceptance item partial until those references are compared and device validation is done.
- Branch safety rechecked after the documentation update: working branch head is `2a11613c9f20c0198d2d038dd4b132a536a2986f`; `main` remains at `339d9518c63ea351dbeaf1a0917934c0fd1b8d78`.


## Permanent visual acceptance rule — readable contrast (user-confirmed 2026-12-16)
- Every theme, preset, custom color combination, card state, and group state must keep foreground content clearly distinguishable from the surface behind it. A visually attractive palette is not accepted if the text becomes hard to read.
- Evaluate the **rendered/composited card surface**, not just the raw selected color: card fill alpha, panel color/gradient, and the expanded-shelf opacity can all affect the perceived result.
- Primary text must remain strongly readable; secondary/meta text, labels, chips, counters, and actionable icons must also remain legible and distinguishable. Do not allow dark text on a dark card or light text on a light card.
- Preserve user-selected colors whenever they already meet the contrast requirement. If a chosen foreground fails contrast, automatically select a readable foreground (or a safe contrasting variant) rather than silently changing the user's card color. Manual custom colors must be checked by the same rule as built-in presets.
- This is a release acceptance requirement for both light and dark modes, including gradients, translucent fills, per-kind tinting, OTP/link/email/phone cards, image cards, group headers/notes, and pasted/dimmed states. Verify representative combinations at actual device brightness and scale.
- Implementation should use a single shared contrast calculation/policy rather than ad-hoc color choices in individual views. Aim for WCAG-style contrast: at least 4.5:1 for normal-size text; larger text may use 3:1. Icons and essential controls should reach at least 3:1 against their adjacent surface.
- Do not claim completion until the actual composited UI is checked; automated color math is necessary but not a substitute for visual/device acceptance.

## Contrast audit — source inspection started
- Standard text cards currently use global `textColor`, `subTextColor`, and `metaColor`, independently of the effective card fill. This confirms the failure mode described by the user is possible when a dark preset/custom card is paired with a dark foreground.
- Kind chips use each item's kind color over a translucent version of that same color; their legibility also needs explicit checking. Group headers use fixed group colors for several labels/actions while the header surface is separately derived.
- Next implementation step: centralize composited-surface and contrast resolution in the shared style layer, then apply it consistently to standard cards, image cards, group headers, chips, metadata, and controls. Keep raw user choices stored unchanged; derive safe display colors at render time. No source code was changed in this audit step.


## Continuation update — first-launch theme initialization fix
- Root cause confirmed in `ThemeEngine.init()`: when `AppPrefs.applied` was empty, startup only stored the resolved preset name and did not apply that preset to `ShelfStyle`. On a fresh install this left the default classic/dark shelf colors active even when the resolved mode was Day. Switching to Dark and back to Day then called `ensure()` with a changed preset name and applied the correct palettes, matching the user's observed behavior.
- Fixed on the isolated working branch in commit `60304dd9b23274ee43ed6f39f8ed534323686cdf`. First initialization now applies the resolved preset when no visual settings are stored; if visual settings already exist, it preserves them and only records the resolved preset. This avoids resetting saved custom colors during migration.
- `ShelfSettings.applyPreset()` persists the preset and emits its existing change signal, so the service's existing observer can update the shelf; no extra forced redraw or preference reset was introduced.
- GitHub reports no Actions run and no status checks for this commit yet. No build, APK, CI pass, or device validation is claimed.
- Next acceptance checks: clean first launch in Day mode; clean first launch in Dark mode; existing install with saved custom colors and an empty `applied` marker; switching Day/Dark/System; confirm expanded cards update immediately and saved custom colors remain intact when the mode itself has not changed.
- The shared contrast resolver and full-surface audit remain separate open work. This startup fix does not close the 4.5:1 text / 3:1 control contrast requirement or the remaining direct-color call sites.

- CI follow-up: GitHub Actions run **717** (run ID `49748015955`) was subsequently created for source commit `60304dd9b23274ee43ed6f39f8ed534323686cdf`. At the latest check, setup and Android resource validation had passed; Debug APK build was in progress; signed Release build and unit tests had not yet run. This is not a completed CI result and no APK is available yet.

## QR pairing correction — camera scan path added
- Review found the earlier QR work only improved the displayed bitmap (white quiet-zone card, ZXing margin/error-correction hints, separate text token). It did **not** add a camera scanner to the receiving-device flow; the receiver still only accepted manual text entry. Therefore the QR pairing workflow was incomplete.
- Added a camera-scan action to the existing “I have a pairing code” dialog using the already-declared `com.journeyapps:zxing-android-embedded:4.3.0` dependency and Activity Result `ScanContract`. The scanned payload is accepted only when it begins with `HUBSYNC1:`, then populated into the existing field for user confirmation; existing manual entry remains available.
- Increased generated QR bitmap size from 512 to 768 pixels and explicitly declared `android.permission.CAMERA`. No pairing format, secret encoding, sync transport, or storage behavior changed.
- Source commits: `ee06773fb8321c6ceafa4facea98ddcd6235c967` (scanner + QR bitmap) and `b880f012d304fefc6ed97919568ae27516c200e5` (camera permission).
- GitHub Actions run 720 (run ID `49753160248`) started for the scanner change. At the last check it was still in setup; compile, unit tests, signed APK, and device camera scan remain unverified.
- Device acceptance: show QR on device A; on device B open Sync → I have a pairing code → Scan QR; grant camera permission; scan; verify exact `HUBSYNC1:` payload appears; tap Pair; confirm both devices connect and exchange a harmless test item. Also verify manual paste still works and camera denial leaves manual entry available.

## Continuation update — QR scanner CI verification (2026-12-16)
- GitHub Actions run **720** (run ID `49753160248`) completed successfully for the scanner implementation: Debug APK, persistent-signed Release APK, unit tests, artifact naming, and both APK uploads all passed.
- The camera permission and final source alignment were subsequently committed; the latest branch commit `2107750526ecccc56b3a8cc40c16b988752077f9` has its own push-triggered Actions run **723** (run ID `49753274442`), also completed successfully. All build, signing, unit-test, and artifact-upload steps passed on that run. This closes the CI/build gate for the latest scanner source.
- The manifest on the working branch declares `android.permission.CAMERA`; `SyncUi.kt` uses JourneyApps `ScanContract` / `ScanOptions`, accepts only a `HUBSYNC1:` payload, and retains manual text entry. The scanner fills the existing field and leaves pairing to the user's explicit confirmation.
- This does **not** establish successful camera permission handling or a real scan/pair exchange on a physical device. QR device acceptance remains open. No claim is made that two devices have paired.
- The broader contrast audit remains open. Current inspection still finds direct, unresolved foreground assignments in toolbar/closed-shelf counters and hints, select/undo/drop controls, title, empty-state/footer, menu/search/diagnostics, checkbox, and manual-group banner paths. The resolver already covers standard card content, metadata, chips, and several group surfaces, but it is not yet applied consistently to all UI surfaces. Preserve custom colors and opacity settings; continue by resolving each foreground against its actual rendered surface (including translucent/gradient backgrounds) before considering the audit complete.
- Build remains at versionCode 331; do not distribute it as an update over an installed Build 331. A new installable update requires a deliberate versionCode 332 increment and a fresh signed build, after the relevant code changes are ready. Device validation is still required before acceptance.


## Continuation update — contrast follow-through (2026-12-16)
- Actions run **725** (run ID `49756633229`) for source commit `53763c71d436de012fa9b7b065d2aca40674c4ae` completed successfully: Debug APK, persistent-signed Release APK, unit tests, and both artifact uploads passed.
- A final source review found the custom menu's translucent `menuColor` was being evaluated as though it were an opaque surface. Updated `menuForeground()` to resolve text against `menuColor` composited over the actual shelf panel surface (including both gradient endpoints). Source commit: `8a1fac305d2818626a6ebcaeece009f938541206`.
- Re-audited every `setTextColor()` and `setColorFilter()` call in `ShelfController.kt`: no remaining direct, unresolved foreground assignments were found; all now route through the panel/menu/card/group/chip contrast helpers.
- The explicit `idleOpacity` / `openOpacity` behavior remains intact. In particular, `root.alpha` still applies to the complete shelf subtree by design, matching the user-facing opacity controls. Because that fades both foreground and background against the device wallpaper, static color math cannot guarantee a fixed contrast ratio for every wallpaper/opacity combination. Do not silently remove or reinterpret this control; actual device testing across representative backgrounds and opacity settings remains mandatory.
- GitHub Actions run **726** (run ID `49757264373`, attempt 2) completed successfully for commit `8a1fac305d2818626a6ebcaeece009f938541206`: Debug APK, persistent-signed Release APK, unit tests, and both artifact uploads passed. The release certificate fingerprint matched the established signing identity (`14:E5:C1:6F:81:0D:51:0B:51:34:00:DC:F2:7F:92:71:FB:55:90:AE:CE:57:8E:27:EE:1C:D5:4C:A2:9C:6A:34`). Build 726 is versionCode 331 and is not an update over installed Build 331.
- Still open: physical-device visual acceptance for light/dark/custom/gradient themes, translucent menu and cards, all opacity settings, QR scan/pairing, Quick Note paste/keyboard, group creation, count overflow, and launcher icon appearance. No device acceptance is claimed.


## Build 332 device-validation candidate
- After successful CI 726 and branch diff inspection, incremented `superhub.versionCode` and `BUILD_NUMBER` to 332 while keeping `superhub.versionName=1.0.4`, application ID, signing identity, and persisted data identifiers unchanged.
- This is a test candidate for device acceptance, not a merge/release approval. Build 332 must pass its own exact-head CI and artifact upload before installation.
- Branch comparison against `main` reports 678 commits ahead and 17 behind from merge base `7a71a8e4ccb477457ba724b4c1782f2f4ea1953d`; this large history divergence needs a dedicated reconciliation review. No merge is authorized or performed.

## Continuation update — Build 332 CI and QR layout check (2026-12-16)
- GitHub Actions run **730** (run ID `49759066260`) completed successfully for exact candidate head `9226af8c75d42b3db6df4d182d14df621d2d2ee8` on `rebuild/stable-c31058-feedback`. Debug APK, persistent-signed Release APK, unit tests, APK renaming, and both artifact uploads all passed.
- Uploaded artifacts: `HubSync-v1.0.4-build332-release` (artifact ID `16981250462`) and `HubSync-v1.0.4-build332-debug` (artifact ID `16980790827`). Release artifact SHA-256: `111c80007b09e640405758b20f793ee333ca06574afa137a5783e9e92bda0795`. Debug artifact SHA-256: `e3356581db79ae6abc41bc310c2d955bc2708664abd295823eea8aa642abd8fc`.
- Source inspection of `SyncUi.kt` at the candidate head confirms the pairing dialog composes the QR image first, inside its own white padded surface, then a spacer, then a separate text-code label and a wrapped text-code container. The token is chunked to fixed-width lines; it is not intentionally overlaid on the QR bitmap. This confirms source layout only, not rendered-device appearance.
- User explicitly restated the visual acceptance requirement before/after the build: QR image must be at the top and the link/text code must be below it, with no overlap. Keep physical-device confirmation open; inspect the actual dialog on the target device and verify the QR quiet zone remains unobstructed and scannable.
- Build 332 is a CI-passing device-validation candidate, not final visual acceptance. No physical QR scan, pairing, theme, contrast, keyboard, or icon test is claimed. No changes to `main` and no merge performed.
