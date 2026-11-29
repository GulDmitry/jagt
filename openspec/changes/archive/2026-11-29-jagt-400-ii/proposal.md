## Why

A round read still lands a status on its own event, so a missed read leaves a task where no fact puts it.

## What Changes

- The sweep records checks, approval, head and threads, and lands nothing.
- The tick lands `CI_FAILED` from red head checks on a task waiting on the host, unless a rerun is armed.
- The tick ends a host-read stop once the stored checks are listed and not red.
- A report the facts contradict falls back on the next tick.

## Capabilities

### New Capabilities

### Modified Capabilities

- `task-flow`: only the tick lands a verdict; a round read writes facts.
- `review`: a red round is relayed by the sweep and landed by the tick.
