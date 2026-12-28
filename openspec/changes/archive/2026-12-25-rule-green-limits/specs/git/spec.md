## MODIFIED Requirements

### Requirement: Jagt ships where a project says so
Where `projects.<p>.ship.by` is `jagt` (default `session`), the session SHALL only commit and report; jagt pushes the task's branch and
opens or updates the request through `CodeHost.openRequest`, then links it as the session would.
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
