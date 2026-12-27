## MODIFIED Requirements

### Requirement: The notifier is chosen by orchestrator.notifier
`orchestrator.notifier` SHALL select the `UserNotifier`: `desktop` (default, the platform's own notifier) or `none`.
`none` shows no banner and logs each skipped one; startup SHALL say once, naming `notifier`, that banners are off.
Where no desktop session exists (Linux with no `DISPLAY` or `WAYLAND_DISPLAY`; macOS always has one), startup SHALL give neither this note nor the `terminal: none` note.
#### Scenario: banners with no notifier
- **WHEN** `orchestrator.notifier` is `none`
- **THEN** startup notes that no banner is shown and names `notifier` as the key enabling them, and no notifier binary is needed
- **WHEN** `notifier` and `terminal` are `none` on Linux with no `DISPLAY` and no `WAYLAND_DISPLAY`
- **THEN** startup gives no note about either key
#### Scenario: A machine with no display
- **WHEN** `terminal`, `notifier`, `keepAwake` and `editor` are `none` on a machine with no kitty and no display
- **THEN** jagt starts and the board answers
