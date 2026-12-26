## MODIFIED Requirements

### Requirement: A child process starts with one environment
`StartEnvironment` SHALL build every child process jagt starts: its directory and the same directory as its PWD, and the variables it
drops and adds. No other main class SHALL build a process or read or write its environment; jagt's own
environment SHALL be read through `HostMachine` (`env-read-owner`, `env-write-owner`, `process-builder-owner`).
A cgroup read and a process-table read (`Processes.process`) SHALL stay in `adapter/host` (`env-built-once`, a ratchet that only falls).
#### Scenario: A command runs in a worktree
- **WHEN** a command runs in ABC-42's worktree
- **THEN** the child's working directory and its PWD are that worktree
- **AND** it sees every variable the start added, such as `TMPDIR`
#### Scenario: A start drops and adds variables
- **WHEN** a start drops every variable whose name begins `CLAUDE` and adds `TMUX_TMPDIR`
- **THEN** the child sees no `CLAUDE*` variable and sees `TMUX_TMPDIR` as added
#### Scenario: A class builds a process itself
- **WHEN** a main class other than `StartEnvironment` calls `new ProcessBuilder` or edits the environment map of a process builder
- **THEN** `process-builder-owner` or `env-write-owner` fails naming it
- **WHEN** a main class other than `SystemHost`, `Executables`, `ProcessInputs` and `GuardsGateTask` calls `System.getenv`
- **THEN** `env-read-owner` fails naming it
