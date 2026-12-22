## Why

A hand-back of an unchanged tree after a fix outside tracked files (a dependency install) was stopped on the earlier run's output, never probed again.

## What Changes

- A hand-back of the tree a verification already failed on runs the failed checks once more before any stop.
- The stop carries the output of that re-run.

## Capabilities

### Modified Capabilities

- `board-judgement`: a failed check is run once more on an unchanged tree; its stop shows the re-run's output.
