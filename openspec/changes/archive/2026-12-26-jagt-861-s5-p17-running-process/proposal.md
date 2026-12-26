## Why

`RepositoryLocks` read a lock holder's liveness through `ProcessHandle.of` beside the host reads, and a handle of an ended process still counted as alive.

## What Changes

- `runtime` names `Processes.process` as the process-table read that stays in `adapter/host` (no scenario changes).
- `RepositoryLocks` reads it through `Processes.process`; `env-built-once` falls from 15 to 14.
