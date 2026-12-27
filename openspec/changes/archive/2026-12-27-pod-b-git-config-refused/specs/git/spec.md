## ADDED Requirements

### Requirement: ToolGate refuses a git config write
`ToolGate` SHALL refuse a `git config` write but one given `--worktree`: every other scope lands in a file the task's other worktrees share.
A read of the config passes.
#### Scenario: A session writes git config
- **WHEN** a session runs `git config user.email a@b.c`, `git config --global user.name x` or `git config --unset core.fsmonitor`
- **THEN** refused, the advice naming the host as the source of the commit identity and `outcome=question`
- **WHEN** a session runs `git config --get user.email`, `git config --list` or `git config --worktree user.name x` **THEN** it passes
