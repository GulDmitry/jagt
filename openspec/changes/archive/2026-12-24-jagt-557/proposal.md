## Why

A new worktree reinstalled the project's dependencies each time, and a rejected registry token showed only at a task's verify probe.

## What Changes

- `installCommand` runs once in the project's own checkout for each commit its base branch reaches; `installFolders` are cloned into every new worktree.
- A registry answering 401 or 403 raises the project's lost-reach mark and stops no start.
- Short WHEN/THEN pairs merge and the pending-start requirement moves to `shutdown`, so `task-start` stays inside its line budget.
