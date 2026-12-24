## ADDED Requirements
### Requirement: A bug's plan shows how to reproduce it
A bug's `plan.md` SHALL hold a `## Reproduction` section inside `<details>`: the API calls and/or UI steps that show the bug, the test environment
and the signal. The environment is an `environments` entry of `roles/acceptance/role.yml`. Where none can be shown, one line says why.
The session owns it, since it proves its fix RED by it. Where no test environment is named, the plan SHALL say so and the session SHALL ask.
#### Scenario: A bug with a reproduction, one without, or no environment
- **WHEN** ABC-42 is a bug and its session writes the plan **THEN** the plan holds `## Reproduction` with the steps, the environment and the signal
- **WHEN** ABC-42's bug cannot be shown by an API call or a UI step **THEN** `## Reproduction` holds one line saying why
- **WHEN** `roles/acceptance/role.yml` and its `.dist` name no environment **THEN** the plan says so and the session asks with `outcome=question`

### Requirement: A session may report whether a bug reproduced
`update_agent_status` SHALL take `outcome=reproduced` and `outcome=not_reproducible` with status `IN_PROGRESS`, its message the one-line summary.
The flow path, fixtures and steps, or what was tried, stay in `task_notes.md`. It SHALL refuse both while no project of the task has
`projects.<p>.reproduce` on, a violation of `outcome`. A report of either without a message, or from another status, SHALL be a violation.
#### Scenario: A project that reproduces
- **WHEN** a session of a task on a project with `reproduce` on reports `IN_PROGRESS` with `outcome=reproduced` and a message
- **THEN** the report is accepted as progress
#### Scenario: A reproduction without its message or off IN_PROGRESS
- **WHEN** a session reports `outcome=not_reproducible` with no message, or `outcome=reproduced` from `REVIEW_PENDING`
- **THEN** it is refused, naming `message` or `status`
#### Scenario: A project that does not reproduce
- **WHEN** no project of the task has `reproduce` on and its session reports `outcome=reproduced`
- **THEN** it is refused as a violation of `outcome`

### Requirement: A bug that does not reproduce stops before any code
A session reporting `outcome=not_reproducible` SHALL stop its task as `NOT_REPRODUCIBLE`, a `GUARD` stop whose evidence is the session's message.
It ends on your `lift`. It SHALL be owed through the reconcile row, as a `WAIT` stop is, and not asked twice while a stop stands.
#### Scenario: The bug does not show
- **WHEN** ABC-42's session reports `outcome=not_reproducible` with the message `no 500 on POST /offers after 3 tries`
- **THEN** ABC-42 stops as `NOT_REPRODUCIBLE`, its card reads `lift the stop` and its hover carries that message
#### Scenario: A stop already stands
- **WHEN** ABC-42 stands stopped and its session reports `outcome=not_reproducible` **THEN** no second stop is owed
