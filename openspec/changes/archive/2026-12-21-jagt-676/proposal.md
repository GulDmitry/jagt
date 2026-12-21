## Why

Unattended throughput is bounded by the human's review capacity: intake today stops only at `maxTasks` or a board-wide stop, so open requests pile up past what the human can review.

## What Changes

- `tracker.intake.maxYours`, unset by default: intake starts no item while that many open tasks have the human as owner.
- The pause is told once per pause, as an item intake cannot start is; no new board mark.

## Capabilities

### Modified Capabilities

- `unattended-work`: intake waits on the human's reviews.
