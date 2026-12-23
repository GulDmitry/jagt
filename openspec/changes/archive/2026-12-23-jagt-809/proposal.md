## Why

An unattended pilot needs a ceiling per task: today only a headless read is capped, and a task's session may spend without end.

## What Changes

- `usageLimits.perTask` holds `tokens`, `costUsd` and `wallClock`, each unset by default.
- A task passing one stops as `BUDGET`, its evidence naming what is spent and the limit.

## Capabilities

### New Capabilities

### Modified Capabilities

- `usage-limits`: a per-task spend ceiling.

## Impact

- `UsageLimitsProperties`, a `BUDGET` stop trigger, a task job `budget`, both `.dist` files, `docs/features.md`.
