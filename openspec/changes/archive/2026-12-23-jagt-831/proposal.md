## Why

A long multi-repository task restarts without end: one session and one worktree set per task read a 52 KB `plan.md` each round.
A task of clean cuts by repository needs one bounded session per cut.

## What Changes

- `plan.md` may hold a `## Parts` block; a validator refuses a part naming no repository of the task, a repeated id, an unknown `after` or a cycle.
- Approval opens one session per part whose dependencies ended; each brief holds its slice and contract only.
- A part past the fresh-start cap asks the human naming its id and count; the other parts go on.
- The task moves on when every part ended; the board keeps one card holding its parts.
- Spec pages stay under 200 lines: scenarios of neighbouring requirements merge, no fact drops.
