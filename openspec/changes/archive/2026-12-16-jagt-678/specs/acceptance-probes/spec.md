## MODIFIED Requirements

### Requirement: A plan declares its probes in one form
`plan.md` MAY hold a fenced `probes` block, one probe a line: `command [repo=<project>] [exit=<n>] <argv…>`,
`ref <ref>` or `artifact <relative path>`, at most ten (`protocol/plan/PlanProbes`). `repo=` and `exit=` each stand at most once,
before the argv, and only a `command` takes `repo=`. A command SHALL run as argv with no shell.
A probe whose `repo=` is no repository of the task SHALL be refused as `validation`.

#### Scenario: A line no probe reads, or a repository the task lacks
- **WHEN** a session reports PLAN_PENDING with `command ./gradlew test | tee out.log` in its block
- **THEN** the report is refused as `validation`, naming the line
- **WHEN** it reports `command repo=front npm test` and the task has no repository `front`
- **THEN** the report is refused as `validation`, naming the line

#### Scenario: An option in brackets
- **WHEN** a block holds `command [exit=0] ./gradlew test`
- **THEN** the report is refused as `validation`, naming `command exit=0 ./gradlew test`

#### Scenario: A plan without probes
- **WHEN** `plan.md` holds no `probes` block **THEN** the task behaves as before
