## MODIFIED Requirements

### Requirement: jagt reaps a worktree's processes
A session's language servers outlive its CLI. jagt SHALL reap every process whose cwd is in the worktree, and its descendants
(`LsofWorktreeProcesses.reap`), on `done` and when `SessionEndings.endIfIdle` ends a session: last sign past the cache lifetime, status not watched or
report `WAIT`, no open question, no draft. An idle end SHALL reap the worktree of every repository of the task. `orchestrator.claude.disabledPlugins` SHALL write `enabledPlugins: {"<name>": false}` into worktree
settings, default empty.

#### Scenario: A session ends, works on or is relayed
- **WHEN** `done` runs **THEN** every process whose cwd is in the worktree is killed
- **WHEN** a REVIEW_PENDING session last signed past the cache lifetime **THEN** its window closes, its processes are reaped and no alarm shows
- **WHEN** an idle session of a task in two repositories ends **THEN** the processes of both worktrees are reaped
- **WHEN** a session is IN_PROGRESS without a `WAIT` report, is within the cache lifetime, has an open question or a draft **THEN** it runs on
- **WHEN** a relay reaches a task whose session was ended **THEN** a fresh session starts from `task_notes.md`
- **WHEN** a process the session started has another cwd **THEN** it is killed with the session
