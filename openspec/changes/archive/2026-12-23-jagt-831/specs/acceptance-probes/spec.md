## MODIFIED Requirements
### Requirement: A probe execing into a compose service follows its stack's start
A `command` probe running `compose exec` SHALL have a `compose up` probe of the same repository listed before it
(probes run one by one, no shell); else the plan is refused as `validation`, naming the probe and the fix.
An `UNCHANGED_FAILURE` stop's next step SHALL name a probe needing a stack it does not start.

#### Scenario: An exec with no stack up, or the stack started first
- **WHEN** a plan lists `command docker compose exec app ./check` and no `compose up` probe of its repository before it
- **THEN** the report is refused as `validation`, naming the probe and the `compose up` probe to list first
- **WHEN** a `command docker compose up -d --wait` probe of that repository is listed before the exec **THEN** the plan passes the check

#### Scenario: A task stops on the same failure
- **WHEN** a task stops on `UNCHANGED_FAILURE` **THEN** the hover's next step names a probe execing into a stack no earlier probe starts

### Requirement: A plan carries its tagged acceptance criteria
`plan.md` SHALL hold a `## Acceptance criteria` section of at least one `- ` item, each `- [here] <text>`,
`- [elsewhere: <part>] <text>` or `- [wrong: <why>] <text>`; `, own` inside the brackets marks one the session wrote itself
(`protocol/plan/PlanCriteria`). The criteria SHALL come from the ticket, read with every field, since a tracker may keep them in a
custom field; where it has none the session writes them. A criterion of a part this task does not build is `elsewhere`.

#### Scenario: Criteria in a custom field
- **WHEN** ABC-42 keeps its acceptance criteria in a custom field the tracker's default read omits
- **THEN** the session reads the ticket with every field and the plan lists each criterion, tagged

#### Scenario: A ticket without criteria, or a criterion for another part
- **WHEN** ABC-42 names no acceptance criteria **THEN** the plan holds criteria the session wrote, each tagged `, own`
- **WHEN** a criterion of ABC-42 describes the frontend and the task builds the backend **THEN** the plan keeps it as `- [elsewhere: frontend] <text>`

### Requirement: A flow that cannot be proven is never failed
A flow that could not be run or found, or whose test passed only on retry or was skipped, SHALL be `unprovable`.

#### Scenario: A test passes only on retry
- **WHEN** flow `AC-1`'s test passed on its second attempt **THEN** its result is `unprovable`

#### Scenario: The command cannot start, or no driver is configured
- **WHEN** the configured command is missing or the flows repository is unreachable **THEN** every flow is `unprovable` and none is `failed`
- **WHEN** `roles/acceptance/role.yml` and its `.dist` name no `flows.driver` **THEN** every flow is `unprovable` and nothing runs

### Requirement: jagt runs the probes at VERIFYING
A hand-back of a task carrying probes SHALL wait at VERIFYING. Once the project's command passes, `VerifyJob` SHALL
run every probe, five minutes each.
A probe runs in the worktree of the repository it names, the primary one where it names none, with `PWD` set to it.
Each result SHALL be recorded with its output's last 20 lines.
A command SHALL run under `ToolGate` and the worktree's own git hooks (`PlanProbing`).

#### Scenario: A probe fails, or names a repository
- **WHEN** a probe fails **THEN** the session gets that probe and its output, and the task is IN_PROGRESS
- **WHEN** a task of repositories `api` and `front` carries `command repo=front npm test` **THEN** it runs in `front`'s worktree, `PWD` included

#### Scenario: A probe the guard or the worktree refuses
- **WHEN** a command probe is `git push origin main` **THEN** it never runs and fails with the guard's refusal
- **WHEN** an `artifact` resolves outside the worktree **THEN** it fails

## ADDED Requirements
### Requirement: A plan may split the task into parts
`plan.md` MAY hold a `## Parts` section of `- [<id>] <repo>: <slice>` items, ending ` (after: <id>, …)` where one waits (`protocol/plan/PlanParts`).
A PLAN_PENDING report SHALL be refused as `validation` naming the part: repeated id, repository outside the task, unknown `after`, cycle.
Approval SHALL open one session per part, from the block alone; its brief holds its slice and the contract it needs from its `after` parts.
#### Scenario: A part naming a repository the task lacks, or waiting in a cycle
- **WHEN** a task of `api` and `web` reports a part `p1` naming `docs` **THEN** it is refused as `validation` naming `p1`
- **WHEN** `p1` is `after: p2` and `p2` is `after: p1` **THEN** it is refused naming both; no block means one session, as before
