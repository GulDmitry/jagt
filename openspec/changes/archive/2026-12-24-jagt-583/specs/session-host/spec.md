## ADDED Requirements

### Requirement: A herdr project workspace mirrors its tasks
Each project with a running task SHALL have a workspace labelled `project <name>`,
holding a tab per task id that runs `terminal attach` on the task's terminal.
The session's workspace SHALL keep every task's tab.
A project's workspace SHALL open with its first task and close with its last: herdr closes a workspace with its last tab.
Starting a task over SHALL replace its mirror tab; a mirror herdr refuses SHALL log `project view failed` and never stop the task.
#### Scenario: Two projects each run a task
- **WHEN** ABC-1 of project alpha and XYZ-2 of project beta run
- **THEN** the session's workspace holds both tabs, `project alpha` holds ABC-1 alone and `project beta` holds XYZ-2 alone

#### Scenario: A project's tasks end
- **WHEN** project alpha runs ABC-1 and ABC-3, and ABC-1's windows close
- **THEN** `project alpha` holds ABC-3 alone
- **WHEN** ABC-3's windows close as well **THEN** `project alpha` is gone and `project beta` stays

#### Scenario: A task starts over
- **WHEN** ABC-1 of project alpha opens its window again
- **THEN** `project alpha` holds one tab ABC-1

#### Scenario: herdr refuses a mirror
- **WHEN** herdr refuses the call making ABC-1's mirror tab
- **THEN** ABC-1 runs, `project view failed` is logged with the cause, and no project workspace holds ABC-1
