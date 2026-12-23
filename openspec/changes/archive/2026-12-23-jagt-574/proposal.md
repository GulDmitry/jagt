## Why

A regression a real task met cannot fail the build until its trail replays through `TaskReducer`.

## What Changes

- `TaskReducerTrailReplayTest` replays every trail under `core/src/test/resources/trails/` through `TaskReducer`, each line a journal move with its expected status and whether it applied.
- A changed outcome fails the build naming the trail and the move; its expectation changes only with a reason the commit names.
- The first trail is hand-built from the journal's line format on ABC-1; recorded trails join with keys rewritten to ABC-<n> and texts dropped.

## Capabilities

### Modified Capabilities

- `task-flow`: the table requirement gains the replay scenario.
