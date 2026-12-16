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
2. Fix expanded-card colors: selected light theme and selected color must be honored; remove unintended dark tint.
3. Fix Create Group navigation and screen implementation: it currently opens a dark/legacy settings surface despite light mode being selected. Verify the actual destination and theme source; do not patch only the appearance.
4. Fix repeated paste in Quick Note: after a successful paste, a subsequent paste should remain available and work reliably; provide a clear paste affordance/state. Also verify that the note/paste UI remains usable when the keyboard is shown.
5. Correct the requested top/bottom positioning of the name/label (verify the precise component and settings path during code inspection before changing layout).
6. Restore the original icon assets. Identify the authoritative originals by comparing the earliest project/source snapshot supplied by the user with the version immediately preceding the full rectangular-shelf redesign. Verify actual asset contents/hashes and all references; do not assume version 1.4 is authoritative. Reuse exact original app, shelf, Quick Settings, notification-shade, and top/bottom curtain icons. The original shelf icon is the default. Do not redraw or substitute icons.
7. **QR scanability — unresolved blocker:** the QR code is present, but the initial text/label overlays the QR symbol and obscures part of it, preventing or impairing scanning. Separate the text from the QR quiet zone and visible symbol area while preserving the ability to copy the initial text. Verify that the complete QR is unobstructed and successfully scans with a scanner; merely rendering a QR image is not acceptance.

## Validation gates
- Build and static checks pass.
- No package ID, signing configuration, persisted preference keys, or user data migration changes without a separately reviewed need.
- Test light and dark themes, multi-digit counts, center and edge shelf positions, expanded cards, group creation, at least two consecutive pastes, and keyboard visibility.
- Confirm the icon resources and all launcher/shortcut/quick-settings references resolve to the restored original assets.
- QR acceptance requires a successful scan of the rendered code with no text overlapping the QR symbol or its quiet zone.
- Device acceptance is required; CI success alone is not visual acceptance.

## Scope discipline
- Keep `main`, the existing feature branch, and PR #1 untouched.
- Do not merge or delete historical branches/assets.
- Port later features only after reviewing them against this stable baseline.
- Build a new APK only after the fixes pass the relevant checks, unless a focused build is required for validation.
