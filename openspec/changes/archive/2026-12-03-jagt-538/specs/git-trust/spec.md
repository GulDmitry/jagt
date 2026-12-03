## MODIFIED Requirements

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
