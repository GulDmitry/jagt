## Why

A done task left `<data>/tasks/<task>/` behind: only `plan-baseline.md`, an empty `worktrees/`, or a worktree's untracked build output.

## What Changes

- `done` deletes the whole task folder once no worktree directory holds a `.git` entry.
