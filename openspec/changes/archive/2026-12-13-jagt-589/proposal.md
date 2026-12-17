## Why

Run now on a slow job left its row at "running now" with Run disabled until some task write repainted the open jobs table, and on a stopped board it promised a run that never came.

## What Changes

- A job run's start and end repaint the open jobs table.
- `run <job>` on a stopped board says so and starts nothing.

## Capabilities

### New Capabilities

### Modified Capabilities

- `board-workspace`: the jobs table follows each run, and Run now answers for a stopped board.
