## ADDED Requirements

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
