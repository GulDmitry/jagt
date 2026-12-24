# 0323 — A project's dependencies install once per base commit and are cloned into each worktree

[← decisions](README.md) · spec: [`task-start`](../../openspec/specs/task-start/spec.md) · on
[0130](0130-every-third-party-is-a-configured-seam.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted with the commit landing `installCommand`.

## Context

- A new worktree reinstalled the project's dependencies, or the human wrote a `setupCommand` that linked them by hand.
- A rejected registry token showed only at a task's verify probe, once per task.

## Decision

- **`installCommand` runs in the project's own checkout**, within `setupMinutes`, when the fetched base branch holds a commit other than
  the one `installed-<project>` beside `state.json` records; a green run writes it.
- **`installFolders` are cloned into the worktree** link for link, a file the worktree already holds staying; a name outside the project is refused.
- **One run per project at a time**: a second start waits for the lock, reads the recorded commit and skips the run.
- **A red run fails the start as `setupCommand` does**; one whose output a registry's 401 or 403 explains raises the project's `install` reach
  (`CredentialRejection.inBuildLog`, optional), stops no start and records nothing, so the next start runs it again and a green run ends the mark.
- The command comes from `jagt.yml`, never from a build file; `setupCommand` keeps running per worktree.

## Rejected

- Changing `setupCommand` to this meaning: a configuration written for the per-worktree run would change under its owner.
- A cache keyed on each worktree's lockfile: the base commit is the one fact every project has.

## Reopen when

- A project's install must differ per task branch.
