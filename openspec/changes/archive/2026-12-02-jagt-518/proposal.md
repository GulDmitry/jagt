## Why
A running task could not get the base's gitignored files again once they changed after its worktrees were cut.

## What Changes
- A `refresh` verb on a started task's card, and `refresh_files` for its session, copy the `worktree.copyGlobs` files from the base into every worktree again, replacing them.
