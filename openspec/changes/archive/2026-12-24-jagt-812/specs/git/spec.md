## MODIFIED Requirements

### Requirement: Ship hands the work to the agent
`ship` SHALL send ONE `ShipService` instruction for every repository holding work (changed in its worktree or ahead of
its target): commit, push, open or update a request against its own target, every link in one `update_agent_status`
(`reviewRequests`; a bare url only for a one-repository task). jagt calls no host and writes no git, but for a repository
that [ships by jagt](#requirement-jagt-ships-where-a-project-says-so); the task waits in SHIPPING.
A repository whose `codeHost` is `none` is asked for the push alone and no request, one with no `remote` for neither.
#### Scenario: Ship
- **WHEN** `ship ABC-42` **THEN** a commit, push and request per repository onto its base
- **AND** where `codeHost` is `none`, a push alone: the session reports REVIEW_PENDING and `deploy` is next
#### Scenario: A task no ticket names
- **WHEN** `ship` runs on a task with no ticket link
- **THEN** the agent writes one short imperative sentence as first commit and request title, never the task's name nor its cut instructions
- **AND** a ticketed task's title stays the pattern over its key and summary
#### Scenario: No request to open
- **WHEN** every repository has `codeHost` `none` or no `remote`, and none holds unpublished work
- **THEN** REVIEW_PENDING offers the deploy, read from the configuration and the worktrees each time; a sweep never asks them for a request
- **AND** nothing to ship or deploy is no failure (`NothingToDeployException`, `holdsWork`): passed over and named, no request opened

## ADDED Requirements

### Requirement: Jagt ships where a project says so
Where `projects.<p>.ship.by` is `jagt` (default `session`), the session SHALL only commit and report; jagt pushes the task's branch and
opens or updates the request through `CodeHost.openRequest`, then links it as the session would. The description is the file
`ship.template` names in the worktree, `{key}`, `{title}` and `{branch}` replaced; none or unreadable, the title alone.
`ToolGate` SHALL refuse a session's push and host write while every repository of the task ships by jagt.
#### Scenario: Ship by jagt
- **WHEN** `ship ABC-42` on a project with `ship.by: jagt` **THEN** the session commits and reports, jagt pushes `ABC-42` and opens the request from the template
#### Scenario: A push from the session
- **WHEN** such a session runs `git push` or a host write **THEN** `ToolGate` refuses it naming `ship.by`
#### Scenario: A push or a request refused
- **WHEN** the push or the host refuses **THEN** the report is refused with the cause and the task stays SHIPPING
