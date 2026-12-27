## Why

The server starter sets `notifier: none` and `terminal: none` on purpose, yet startup told a pod to set `desktop`, `kitty` or `ghostty`: advice it cannot apply.

## What Changes

- `adapter/channel/DesktopSession` answers whether a desktop exists; `NoNotifier` and `PlatformCheck` give their notes only where it does.
- Requirement `The notifier is chosen by orchestrator.notifier` of `platform` states it.
