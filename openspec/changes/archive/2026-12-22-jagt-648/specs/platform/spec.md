## ADDED Requirements

### Requirement: A task leaves no container stack running between its checks
`WorktreeContainers.suspend` SHALL stop the projects `stop` takes down, and keep their volumes
([decision 0301](../../../docs/decisions/0301-a-task-leaves-no-container-stack-running-between-its-checks.md)).
jagt SHALL call it when a verification ends and when a task leaves the session's hands for REVIEW_PENDING, CI_POLLING or a stop.
The next verification or session starts the stacks again. A failing Docker logs one WARN and never stops a task's move.

#### Scenario: A verification ends
- **WHEN** a verification of ABC-42 ends, its command and its plan probes run, passed or failed
- **THEN** each worktree's stacks are stopped, volumes kept
- **AND** the next verification starts them again

#### Scenario: A task leaves the session's hands
- **WHEN** ABC-42 leaves IN_PROGRESS for REVIEW_PENDING, CI_POLLING or a stop
- **THEN** each worktree's stacks are stopped, volumes kept

#### Scenario: A stack cannot be stopped between checks
- **WHEN** Docker fails while a verification's stacks are stopped
- **THEN** one WARN names the cause and the stacks left running, and the task moves on
