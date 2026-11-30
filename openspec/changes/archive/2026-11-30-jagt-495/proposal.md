## Why

A plan put a task's field mapping only in `task_visual.md`, so the human approving `plan.md` saw no field list.

## What Changes

- `plan.md` alone holds the whole task: every field, value and behaviour, a mapping as one source -> target row each.
- The picture repeats the plan, never replaces it.
- The Master's plan check returns not ready for a plan whose content sits only in `task_visual.md`.

## Capabilities

### New Capabilities

### Modified Capabilities

- `session-brief`: the plan is the task's single source of truth.
