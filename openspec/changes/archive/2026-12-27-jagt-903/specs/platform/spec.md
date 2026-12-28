## ADDED Requirements
### Requirement: A teardown command runs before a worktree is removed
A project's `teardownCommand`, an argv list, SHALL run in a task's worktree before jagt removes it, filled and bounded as `setupCommand` is.
It SHALL run first of all that removal does, at the one place every removal of a task's worktree crosses; jagt names no tool the command calls.
A non-zero exit or the limit MUST log one WARN naming the project, the task and the cause, and the removal MUST go on. Unset, nothing runs.
#### Scenario: A teardown command
- **WHEN** a task whose project names `teardownCommand` is closed **THEN** the command ran in its worktree before the worktree was removed
#### Scenario: A teardown that fails
- **WHEN** the command exits non-zero or passes `setupMinutes`
- **THEN** one WARN names the project, the task and the cause, and the worktree is still removed
