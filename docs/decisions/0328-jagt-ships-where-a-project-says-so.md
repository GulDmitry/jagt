# 0328 — Jagt pushes and opens the request where a project says so

[← decisions](README.md) · spec: [`git`](../../openspec/specs/git/spec.md) · on
[0285](0285-a-guarantee-has-one-gate.md), [0130](0130-every-third-party-is-a-configured-seam.md)

## Status

Accepted by the owner 2026-12-22; lands with its code.

## Context

- A delivery pipeline needs one owner of the push and the request, and a session holds a push and a host CLI.
- Until now jagt wrote the code host unasked only in the closed list of `AGENTS.md` "The human in the loop".

## Decision

- **`projects.<p>.ship.by: jagt` is an opt-in unasked code-host write**, `session` by default: the session commits and reports,
  jagt pushes the task's branch and opens or updates the request through `CodeHost.openRequest`.
- **The description comes from `ship.template`**, a path in the repository, never from the session.
- **`ToolGate` is the one gate**: it refuses the session's push and host write while every repository of the task ships by jagt.
- The base branch stays read-only: only the task's own branch is pushed.

## Rejected

- Refusing per repository in a mixed task: a line names no repository, so only a task whose repositories all ship by jagt is gated.
- Jagt pushing in every mode: a project on `session` keeps the push of the session.

## Reopen when

- A line can name its repository to the gate.
