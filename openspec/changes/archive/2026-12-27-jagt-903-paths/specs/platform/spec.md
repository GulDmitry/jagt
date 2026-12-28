## MODIFIED Requirements
### Requirement: A teardown command runs before a worktree is removed
A project's `teardownCommand`, an argv list, SHALL run in a task's worktree before jagt removes it, filled and bounded as `setupCommand` is.
It SHALL run first of all that removal does, at the one place every removal crosses.
It SHALL run too before an orphan's deletion and a start's clearing of a leftover directory.
A non-zero exit or the limit MUST log one WARN naming the project, the task and the cause, and the removal MUST go on. Unset, nothing runs.
#### Scenario: A teardown command
- **WHEN** a task whose project names `teardownCommand` is closed **THEN** the command ran in its worktree before the worktree was removed
#### Scenario: A teardown that fails
- **WHEN** the command exits non-zero or passes `setupMinutes` **THEN** one WARN names project, task and cause, and the worktree is removed
#### Scenario: A leftover directory
- **WHEN** a start finds a directory at ABC-42's worktree path **THEN** the command ran in it before the cut cleared it
#### Scenario: An orphan that is deleted
- **WHEN** you delete an orphan worktree of a project naming `teardownCommand` **THEN** the command ran in it before the delete
