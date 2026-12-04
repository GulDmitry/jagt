## ADDED Requirements

### Requirement: A side change rides in the ticket's own request
The `context` rules SHALL let a session fix, at its cause, a gap stopping the build or checks in a worktree.
They SHALL let it make a small fix in a file the ticket changes; a large refactoring SHALL stay a task of its own.
Each such side change SHALL be a `side-change:` or `agent-file:` line of `task_notes.md`, never only in `plan.md`.
The `ship` step SHALL list each under the request's `Side changes` heading.
#### Scenario: A defect met in a file the ticket changes
- **WHEN** ABC-42 changes `PriceList.java` and its session meets a throw on an empty list there **THEN** it guards it, names it and hands back
#### Scenario: A worktree gap
- **WHEN** the project's agent file points the tests at the main checkout **THEN** the session fixes that line and names it
