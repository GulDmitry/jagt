## Why

A task stopped on `BASE_RED` because a module was not installed at the verify; the module was there a day later and the stop stood until a lift, though jagt can run the verify command again.

## What Changes

- `BASE_RED` ends on a new `VERIFY_READ`, not on a lift.
- `BaseRedRecheckJob` runs the project's verify command every 15 minutes for 3 days from the stop and ends the stop on the first pass, clearing the failed tree's record so the next hand-back is verified afresh.
- A start's `setupCommand` already runs before the session starts, so verification never precedes it; the requirement says so.

## Capabilities

### Modified Capabilities

- `task-stops`: a red base ends when the verify command passes.
