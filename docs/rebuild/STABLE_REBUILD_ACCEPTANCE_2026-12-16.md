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
1. Rotate the closed-shelf note/card count 90 degrees clockwise so multi-digit counts remain on one line and follow shelf orientation.
2. Fix expanded-card colors: selected light theme and selected color must be honored; remove unintended dark tint.
3. Fix Create Group navigation and screen implementation: it currently opens a dark/legacy settings surface despite light mode being selected. Verify the actual destination and theme source; do not patch only the appearance.
4. Fix repeated paste in Quick Note: after a successful paste, a subsequent paste should remain available and work reliably; provide a clear paste affordance/state.
5. Correct the requested top/bottom positioning of the name/label (verify the precise component and settings path during code inspection before changing layout).
6. Restore the original icon assets from the user's earlier 1.4 baseline. Reuse the original app, shelf, Quick Settings, and notification-shade/top-and-bottom curtain icons. The original shelf icon is the default. Do not redraw or substitute icons.

## Validation gates
- Build and static checks pass.
- No package ID, signing configuration, persisted preference keys, or user data migration changes without a separately reviewed need.
- Test light and dark themes, multi-digit counts, center and edge shelf positions, expanded cards, group creation, and at least two consecutive pastes.
- Confirm the icon resources and all launcher/shortcut/quick-settings references resolve to the restored original assets.
- Device acceptance is required; CI success alone is not visual acceptance.

## Scope discipline
- Keep `main`, the existing feature branch, and PR #1 untouched.
- Do not merge or delete historical branches/assets.
- Port later features only after reviewing them against this stable baseline.
- Build a new APK only after the fixes pass the relevant checks, unless a focused build is required for validation.
