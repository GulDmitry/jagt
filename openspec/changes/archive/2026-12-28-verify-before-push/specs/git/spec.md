## MODIFIED Requirements

### Requirement: ToolGate refuses the line
`ToolGate` (`POST /api/agent/tool`) SHALL refuse that push too. It also refuses a push naming no branch, deleting the task's
(`--de`, `-ud`) or forced unleased; `HEAD` unless bare and unmoved; `send-pack`, `http-push`, `receive-pack`; a `gh`/`glab`
call but a read, however wrapped (quoted as data, it runs); a line naming the board's port or the Master's token.
It refuses a push and a host write while every repository of the task [ships by jagt](#requirement-jagt-ships-where-a-project-says-so).
#### Scenario: Skipping the hook
- **WHEN** a push line holds `--no-verify`, `git -c`, `core.hooksPath`, `alias.`, `GIT_CONFIG*`, `env -i`, `sh -c` or
  `eval`, however quoted; a git line holds `$'…'` or `$"…"`
- **THEN** refused
- **WHEN** the base moved on, the branch was rebased and the refused line held `--force-with-lease=<b>:<sha>`
- **THEN** its advice repeats that lease, alone on its line, which clears the request's conflict
- **WHEN** a session pushes or writes to the host, all repositories shipping by jagt or a run owed **THEN** refused naming `ship.by`, `REVIEW_PENDING`

### Requirement: Jagt ships where a project says so
Where `projects.<p>.ship.by` is `jagt` (default `session`), the session SHALL only commit and report; jagt pushes the task's branch and
opens or updates the request through `CodeHost.openRequest`, then links it as the session would. An owed verification run holds both.
A push refused as non-fast-forward SHALL repeat under `--force-with-lease=<ref>:<sha>`, `<sha>` the tip jagt pushed last.
Any other refusal SHALL fail the report with the cause.
#### Scenario: Ship by jagt
- **WHEN** `ship ABC-42` with `ship.by: jagt` **THEN** the session commits and reports; jagt pushes `ABC-42` and opens the request
- **WHEN** the push or the host refuses **THEN** the report is refused with the cause and the task stays SHIPPING
#### Scenario: The description is the project's template
- **WHEN** `ship.template` names a file in the worktree **THEN** the description is that file, `{key}`, `{title}` and `{branch}` replaced
- **WHEN** the file is missing or unreadable **THEN** the description is the title alone
#### Scenario: A lease names the tip jagt pushed
- **WHEN** the session rebased ABC-42 and the push is refused as non-fast-forward **THEN** it repeats under a lease on the tip jagt pushed last
- **WHEN** the host refuses for a hook, a protected branch or a commit jagt never pushed
- **THEN** nothing is overwritten and the report is refused with the cause
- **WHEN** jagt pushed nothing before and the push is refused **THEN** the report is refused with the cause
