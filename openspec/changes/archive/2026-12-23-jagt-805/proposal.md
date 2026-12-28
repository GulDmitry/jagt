## Why

A finished task's session logs vanish with its worktree cleanup, so a measurement or a replay of past work finds only their paths.

## What Changes

- `archive.retentionDays` (unset by default): where set, `done` copies each session log of the task into its snapshot, and `finished.jsonl` and `finished.json` name the copies.
- The byte bound spares a snapshot younger than the retention and drops one past it. Where both cannot hold, the snapshot stays, one ERROR line says so and the board's head carries one reach mark until a read finds the bound met.
- Unset, `done` copies no log and the byte bound is what it was.
