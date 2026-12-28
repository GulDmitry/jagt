## Why

A review round relayed just before a fresh start was lost: the fresh start appended the carried block after the round, so `task_context.md` ended on the old session's background and the new session read it as its instruction-less state. `TaskState.round().untaken` stayed set and the Master's ship was held 70+ minutes.

## What Changes

- A fresh start ends `task_context.md` with the untaken review round, under its `TAKE THIS REVIEW ROUND NOW` heading, after the carried block.
- The round is re-attached from the task's state, so the relay and the fresh start never race to drop it.

## Capabilities

### Modified Capabilities

- `runtime`: a fresh start begun after a relay carries the relayed round.
