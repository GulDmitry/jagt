## Why

A consumer's delivery pipeline needs the system, not the session, to own the push and the request: the session holds no push or request tool.

## What Changes

- `projects.<p>.ship.by` (`session` default, `jagt`) and `projects.<p>.ship.template` (a path in the repository) are added.
- In `jagt` mode the session only commits and reports; jagt pushes the task's branch and opens or updates the request through `CodeHost`.
- `ToolGate` refuses the session's push and host write while every repository of the task ships by jagt.
- Decision [0328](../../../docs/decisions/0328-jagt-ships-where-a-project-says-so.md) records the unasked code-host write, off by default.
