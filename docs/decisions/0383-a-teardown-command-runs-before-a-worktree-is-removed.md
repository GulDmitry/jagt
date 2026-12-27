# 0383 — A teardown command runs before a worktree is removed

[← decisions](README.md) ·
spec: [`platform`](../../openspec/specs/platform/spec.md#requirement-a-teardown-command-runs-before-a-worktree-is-removed) ·
on [0285](0285-a-guarantee-has-one-gate.md),
[0301](0301-a-task-leaves-no-container-stack-running-between-its-checks.md)

## Status

Accepted 2026-12-27.

## Context

- `setupCommand` and `installCommand` start state outside the worktree: processes, volumes, scratch folders.
- Removal knew no counterpart, so that state outlived every closed task.
- jagt names no tool such a command calls; whoever creates the state knows how to remove it.

## Decision

- **A project names `teardownCommand`**, an argv list read as `setupCommand` is: `{branch}` and `{worktree}` filled, bounded by `setupMinutes`.
- **It runs at the one gate** every removal of a task's worktree crosses, `WorktreeDisposal.removeWorktree`.
  It runs first of all that removal does, outside the repository lock: a close, a drop, a repository's departure and an unwound start.
- **A non-zero exit or the limit logs one WARN** naming the project, the task and the cause, and the removal goes on.
  A dead tool never keeps a worktree.
- Two paths remove a task's worktree without the gate and call the same `WorktreeTeardown.run` first:
  `WorktreeOrphans.delete`, and a start over a directory a prior run left at the worktree's path (`WorktreeDisposal.teardownLeftover`).
- A husk holds no checkout for a command to act on; a deploy or revert worktree and a cut's own rollback never saw a project command.
  They run none.
- `ProjectProgramsReach` reads `teardownCommand`'s program as it reads `setupCommand`'s.
- A worktree already gone runs nothing; `teardownCommand` unset runs nothing.
- The session's brief asks it to stop and remove what it started itself, so the command only covers what the setup started.

## Rejected

- Docker-specific detection in the container gate: it would name a vendor in the gate and still miss state a project's own commands create.
- A separate timeout key: one more key for the same kind of command.

## Reopens when

- A third removal path outside the gate holds state a project command started: it calls `WorktreeTeardown.run` first too.
- Row `worktree-removal-runs-teardown` fails a new class that runs `git worktree remove`, so a third path is judged when it is written.
