## Why

The tick can land a status while a `deploy` or a `revert` runs. `FlowEngine` then drops the verb's outcome: a deploy that stops at a conflict stays
`APPROVED`, and a deploy that a revert took out stays `DEPLOYED`. The guard that drops it was meant for a session's report.

## What Changes

- `FlowRules.outlives` names what still stands against an outcome: a status a report landed or restated, or one the outcome has no edge from.
- `Session.reportedAt`, not earlier than the status itself, tells a report from a tick. A report at a held status sets nothing, so it does not count.
- A relayed outcome yields to every status that landed meanwhile, as before.
- Requirement `Door one runs an action` of `task-flow` says so, with a scenario.
- Three other requirements of `task-flow` join a WHEN and its THEN on one line, no word changed: the page stays at its limit.
