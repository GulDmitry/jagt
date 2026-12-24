## Why

A bug's plan holds probes jagt runs, but no steps showing the bug. A reader cannot see how to reproduce it, by API, UI or
both, on a test environment.

## What Changes

- The session brief asks every bug plan for a `## Reproduction` section: API calls and/or UI steps, the test environment,
  the signal the report names; or one line saying why none exists.
- The task session owns the reproduction, since it proves its fix RED by it; acceptance supplies the environment allow-list
  (`environments`) and, through scenarios, the flow.
- No test environment named: the plan says so and the session asks with `outcome=question`.
- A reproduction naming a flow path: acceptance runs that flow and expects it to pass.

## Decided

- The test environment is an `environments` entry of `roles/acceptance/role.yml`: one allow-list, never a second list.
- The outcomes `reproduced` and `not_reproducible` are refused while no project of the task has `projects.<p>.reproduce` on, off by default.
- `not_reproducible` stops the task as `NOT_REPRODUCIBLE` through the reconcile row, before any code.
- The requirements live in `session-brief` (the plan section), `protocol` (the outcomes) and `task-stops` (the stop).
