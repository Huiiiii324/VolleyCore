# Changelog

## 1.3.18 - 2026-04-29

### Fixed

- `/vc translate` now toggles technique item text between English and Russian instead of only refreshing Russian text.
- Added explicit `/vc translate ru` and `/vc translate en` options.

## 1.3.17 - 2026-04-29

Initial public beta release of VolleyCore.

### Added

- Clean `dev.rimumuru.volleycore` plugin identity with `/volleycore` and `/vc` commands.
- Arena setup flow with WorldEdit/FAWE selection splitting, preview particles, save/cancel, list and delete commands.
- Team and captain flow with team creation, invitations, lineup assignment, ready flow and adaptive minimum team size for testing.
- Match session basics: score, sets, side-specific score displays, serve flow, frozen serve ball and match cleanup.
- Display-based volleyball with custom resource-pack model instead of a slime entity.
- Technique hotbar: receive, set, attack, block and serve items.
- Client-side ability radius aura for the selected technique, clipped to the player side.
- Passive block near the net, rotation after side-out and basic movement restrictions.
- Practice bot for solo testing.
- Russian in-game guide menu and concise full guide document.

### Notes

- This is a beta release. Physics, hit tuning and UX will continue to be adjusted through playtesting.
- Requires Java 21, Paper/Spigot 1.21.x and WorldEdit or FastAsyncWorldEdit.
- The resource pack is required for the intended ball and technique item visuals.
