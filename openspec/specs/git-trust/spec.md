# git-trust Specification

## Purpose
Holds how git runs only the config and hooks the human trusted; read it before changing what git runs with credentials.

## Requirements

### Requirement: A task records the git state it was cut with
A task SHALL carry one digest per config key and per hook file, read as its worktrees are cut (`GitTrust`). The
config is the repository's shared `config` and the worktree's `config.worktree`; the hooks are the directory
`core.hooksPath` names. It holds no value, folds to one digest per file past 512 entries, and leaves with the task.
No `branch.<name>.*` key is recorded: each names a ref or a remote, whose `remote.<name>.url` is recorded.

#### Scenario: Cut
- **WHEN** `do ABC-42` cuts its worktree
- **THEN** the task holds the digests of what its git obeys

#### Scenario: Nothing recorded
- **WHEN** a task holding no record is checked
- **THEN** what the check reads becomes its record

#### Scenario: An editor writes a branch key
- **WHEN** an editor sets `branch.ABC-42.vscode-merge-base` and you press Deploy
- **THEN** nothing parks

#### Scenario: A remote's url changes
- **WHEN** a session changes `remote.origin.url` and you press Deploy
- **THEN** refused: `remote.origin.url in <repo>/.git/config changed`, the task parked

### Requirement: Git with the human's credentials waits for trust
`ship`, `deploy`, `revert` and a Master read (`ChargedReviews`) SHALL compare the record with
what git obeys now. A difference refuses, naming each key and file, and parks the task: `NEEDS YOU` on its card,
`trust` its only move among those three. A state that cannot be read is `Unreadable` and refuses without parking, with
`git state of <task> could not be read: <cause>`; the detail of the failure is logged.

#### Scenario: A session sets a program
- **WHEN** a session runs `git config core.fsmonitor /tmp/x` and you press Deploy
- **THEN** refused: `core.fsmonitor in <repo>/.git/config added`, nothing merged, the task parked

#### Scenario: The Master reads a changed task
- **WHEN** the Master's read meets a changed state
- **THEN** nothing is read and the round's question goes to you

#### Scenario: A push writes tracking
- **WHEN** a session pushes with `-u`
- **THEN** nothing parks

#### Scenario: Git is read on a press only
- **WHEN** the board is projected, or a verb git does not gate is pressed
- **THEN** git's state is not read

#### Scenario: Git cannot be read
- **WHEN** git fails while its state is read as you press Deploy
- **THEN** refused with `git state of ABC-42 could not be read` and the cause, the task not parked

### Requirement: Only the human adopts a change
`trust` SHALL record what git obeys now as the task's record and unpark it. It is offered only to a parked task and
is the human's in every Master mode.

#### Scenario: Trust
- **WHEN** you press Trust git on a parked task
- **THEN** its record is what git obeys now, and `deploy` is offered again
- **WHEN** its session had asked you to trust it
- **THEN** the session is told `answered`: retry what the git-state precondition refused

### Requirement: A parked task is not read before its ship
The code reviewer's pre-ship read SHALL NOT start for a parked task, record no entry for its tree and leave its job clean;
the tree is read once the human trusts the task.

#### Scenario: A task parked on its git state is not read
- **WHEN** ABC-42's git config changed since it was trusted and its handed-back tree is unread
- **THEN** no review starts, nothing is recorded and the code reviewer's job shows no fault

### Requirement: A session writes no git config
The `<hard_safety>` block SHALL forbid a `git config` write: its file is shared by every worktree.
A commit finding no identity SHALL be a question.

#### Scenario: A commit with no identity
- **WHEN** ABC-42's commit fails for want of `user.email` **THEN** the session asks with `outcome=question` and runs no `git config`

### Requirement: ToolGate refuses a git config write
`ToolGate` SHALL refuse a `git config` write but one given `--worktree`: every other scope lands in a file the task's other worktrees share.
A read of the config passes.

#### Scenario: A session writes git config
- **WHEN** a session runs `git config user.email a@b.c`, `git config --global user.name x` or `git config --unset core.fsmonitor`
- **THEN** refused, the advice naming the host as the source of the commit identity and `outcome=question`
- **WHEN** a session runs `git config --get user.email`, `git config --list` or `git config --worktree user.name x` **THEN** it passes

### Requirement: A worktree git cannot read is logged when it turns so
`WorktreeRepos` SHALL log WARN `worktree read failed` once when a task's worktree turns unreadable,
and INFO `worktree read again` once when it reads again.
A read failing alike while the worktree stays unreadable logs nothing.

#### Scenario: A worktree stays unreadable
- **WHEN** ABC-42's worktree points at a repository that is gone and every board read meets it
- **THEN** the log holds one WARN `worktree read failed` with `path` and `cause`, not one per read

#### Scenario: A worktree reads again
- **WHEN** ABC-42's unreadable worktree reads again, then turns unreadable once more
- **THEN** one INFO `worktree read again` follows the first WARN, and a second WARN follows the second turn
