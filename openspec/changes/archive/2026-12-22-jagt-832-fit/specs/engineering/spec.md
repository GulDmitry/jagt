## MODIFIED Requirements

### Requirement: Every run ends within a limit
A suite and a gate SHALL have a ceiling: an overrun warns, 3x stops it as hung, only fresh runs show a slowdown.
A run filtered with `--tests` SHALL run no property, an unfiltered one every property; a quick run (`-Pquick`, the turbo pace) SHALL skip
properties, JaCoCo and `pitestDiff` and keep compile, lint and the unit and rule tests (`PropertyTestsTest`, `QuickRunTest`).
#### Scenario: A suite or a gate overruns
- **WHEN** a suite runs past its ceiling and passes **THEN** it is green and one WARN line names suite, minutes, load and power state
- **AND** a run at 3x its ceiling is stopped, named hung; with `-Ptimed=false`, as on CI, no run gets a limit or a time record
#### Scenario: A run declares no limit
- **WHEN** a test task or a CI job declares none **THEN** `unlimited-runs` or `ci-jobs-without-timeout` fails

### Requirement: An outside contributor works only on an issue they hold
An outside contributor SHALL work only on a `help wanted` issue assigned to them. `take.yml` SHALL assign a `/take` commenter
only to an unassigned issue and SHALL comment the holder. `/drop` SHALL unassign the commenter
([decision 0286](../../../docs/decisions/0286-outside-work-comes-through-a-taken-issue.md)).
#### Scenario: A free issue is taken
- **WHEN** a commenter writes `/take` on a `help wanted` issue with no assignee
- **THEN** the commenter is assigned, and the issue gains a comment `Held by <login>. /drop releases it.` (`take.yml`, job `take`)
#### Scenario: A taken issue is refused
- **WHEN** a commenter writes `/take` on a `help wanted` issue that has an assignee
- **THEN** the issue gains the comment `Already taken. Pick an issue with no assignee.` and its assignee is unchanged
#### Scenario: The holder drops the issue
- **WHEN** the assignee writes `/drop` on the issue **THEN** the assignee is unassigned (`take.yml`, job `drop`)

### Requirement: A task's wait is reported by reason
`waitReport --task=<id or alias>` SHALL print the task's wall clock, agent active time and human wait by reason, and write nothing.
#### Scenario: A task has waits and session logs
- **WHEN** `waitReport` runs on a task whose record holds waits **THEN** it prints each reason with its count and hours; a wait still open ends now
- **AND** agent active time counts model gaps up to 5 min, tool calls up to 30 min once (shell calls apart), naming each missing log
- **AND** the unaccounted time is the wall clock less agent active time and human wait; it prints ids, durations and reasons only

## REMOVED Requirements

### Requirement: A narrow run does only its own work
**Reason**: Its text moves into the requirement "Every run ends within a limit", which the same limit governs.
**Migration**: Read "Every run ends within a limit".
