# 0294 — Every registered repository is read on its base branch by any session

[← decisions](README.md) · rule: [`repo-attach`](../../openspec/specs/repo-attach/spec.md)

## Status

Accepted 2026-12-22. Amends the context of [0068](0068-a-session-asks-for-the-repository-it-lacks.md).

## Context

- The brief said another project's code is "reached by asking for one, never by a clone on disk", and listed bare keys.
- A frontend session that needed a value the backend computes asked the human for it.
- Reading holds no risk: git reads a base branch without a checkout, an edit or a write.

## Decision

- Every registered project is one workspace: a session preparing or planning reads any of them, read-only.
- The briefing lists each other project: its key, its `about` line (else its path), its repository path and its base branch.
- A session reads through git on the base branch (`grep`, `show`, `log`, `ls-tree`), never a checkout or a write there.
- Reading needs no request; changing a project stays 0068's `needsProject`, and rule 2 (edit only your listed worktrees) is unchanged.
- This replaces the brief's "never by a clone on disk".

## Rejected

- A read through `needsProject`: it cuts a worktree and waits on the human for what a git read answers.
- A checkout of the other project: a second writable tree, against rule 2.

## Reopen when

- A project's base branch is not readable from the machine the session runs on.
