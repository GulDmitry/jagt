## MODIFIED Requirements
### Requirement: A running task gains a repository
`add-repo` SHALL cut the task branch's worktree in the project the request names, as `do` does (`NewTaskWorktrees`),
or adopt one already on that branch (`BranchQueries.worktreeOf`). It SHALL register it after the session's own and rewrite
every worktree's briefing and sandbox. It SHALL clear the request, hand the session the path and move the task to `IN_PROGRESS`.
A cut that fails SHALL unwind and leave the request standing, the cause on the card.
#### Scenario: The request is granted
- **WHEN** you press `add-repo` on ABC-42, which asked for `schemaRegistry`
- **THEN** its worktree exists, the session is told where, the request is gone and the task is `IN_PROGRESS`
- **AND** a status only a human leaves keeps its own
#### Scenario: The cut fails
- **WHEN** git refuses the worktree **THEN** nothing of it is left, the request stands, and the card reads NEEDS INPUT with the cause
#### Scenario: A worktree already stands on the branch
- **WHEN** ABC-42's branch is checked out in a `schemaRegistry` worktree jagt did not cut
- **THEN** `add-repo` registers that worktree, its uncommitted work untouched, and a failure leaves it in place
#### Scenario: The session's repository ships its own memory file
- **WHEN** ABC-42's first repository ships `CLAUDE.md`, so jagt briefed it in `CLAUDE.local.md`
- **THEN** `add-repo` writes that briefing again in `CLAUDE.local.md` and attaches
#### Scenario: The attached repository is trusted as it stands
- **WHEN** `add-repo` attaches `schemaRegistry` to ABC-42
- **THEN** its git config and hooks join the trusted record as they are, and the next `ship` is not refused for them

### Requirement: A running task loses a repository
`remove-repo <task> <project>` SHALL close that repository's open request on its code host, then take the repository out of
the task as one the host closed leaves: its checkout goes, its branch stays, the session is told. A repository with no
request just leaves. The status does not change. A close that fails SHALL leave the repository on the task and report the cause.
It SHALL be typed with a project, offered only where the task holds several repositories.
#### Scenario: A repository with a request is removed
- **WHEN** you type `remove-repo ABC-42 schemaRegistry` on ABC-42, which works in `api` and `schemaRegistry`
- **THEN** the request of `schemaRegistry` is closed on its host, the repository leaves ABC-42 and the session is told
- **AND** ABC-42 keeps its status
#### Scenario: A repository with no request is removed
- **WHEN** `schemaRegistry` has no request on ABC-42 **THEN** it leaves with no call to a host
#### Scenario: The host refuses the close
- **WHEN** the host refuses to close the request **THEN** `schemaRegistry` stays on ABC-42 and the refusal carries the host's own words
#### Scenario: Nothing to remove
- **WHEN** ABC-42 works in one repository **THEN** `remove-repo` is not offered

### Requirement: A host closes a request through its driver
The code-host seam SHALL close a request as it reads a pipeline: `github` runs `gh pr close <url>`, `gitlab` runs
`glab mr close <iid> -R <repository>`, `command` runs the project's `closeCommand` with `{request}` replaced by the request's
address, `none` and `replay` close nothing and refuse. An unset `closeCommand` SHALL refuse naming the key.
#### Scenario: A GitHub request
- **WHEN** the request is `https://github.com/acme/shop/pull/7` **THEN** jagt runs `gh pr close https://github.com/acme/shop/pull/7`
#### Scenario: A GitLab request
- **WHEN** the request is `https://git.example.com/acme/shop/-/merge_requests/7` **THEN** jagt runs `glab mr close 7 -R git.example.com/acme/shop`

### Requirement: A review-request link is under its repository's own remote
A link SHALL be recorded for a repository only where its project path is under that repository's remote path.
A repository whose remote is unknown judges nothing.
A foreign link SHALL be dropped.
A ship whose every link is dropped SHALL be a missed one: no round is recorded and the status does not move.
A ship linking several repositories SHALL lose only its foreign links.
A foreign request found in `state.json` SHALL be cleared on the first read, with one INFO log line.
#### Scenario: The only link is foreign
- **WHEN** ABC-42 at `IN_PROGRESS` ships with a link outside its repository's remote **THEN** no round is recorded and the task stays `IN_PROGRESS`
- **AND** the board's head carries a line naming the expected remote path
#### Scenario: One of two links is foreign
- **WHEN** ABC-42 ships two repositories and one link is outside its remote **THEN** the good link is recorded as the round and the foreign one is not
#### Scenario: A foreign request already held
- **WHEN** `state.json` holds a request not under its repository's remote **THEN** the first read clears it and logs `foreign request cleared` once

### Requirement: A dropped link stands on the board's head
The board's head SHALL carry one line per dropped link, under the existing reach mark.
That line ends on the repository's next good link, or when the task closes.
The line SHALL stand whoever reported; only a reporting session SHALL be told, once, naming the expected remote path.
#### Scenario: The session is told once
- **WHEN** a session's link is dropped **THEN** the reporting session is sent one line naming the expected remote path
#### Scenario: The Master's link is foreign
- **WHEN** the Master or jagt reports a link outside its repository's remote **THEN** the board's head carries the line and no session is sent one
#### Scenario: The line ends on a good link
- **WHEN** that repository's next report carries a link under its remote **THEN** its line leaves the board's head
#### Scenario: The line ends with the task
- **WHEN** the task closes while its line stands **THEN** the line leaves the board's head on the next read

### Requirement: A repository holding no work leaves the task
Where a task's repository has a request, each repository with no request that holds no work SHALL leave the task, the
primary one included (`RepoDeparture.leaveWorkless`); one the plan marks unaffected too.
A primary holding no request and no work yields its place to the first repository holding a request, then leaves.
A primary SHALL stay while an agent runs in its checkout, or while its window cannot be read: that read is logged with its cause.
A task's only repository SHALL stay.
#### Scenario: The primary holds no work
- **WHEN** ABC-42 works in `api` and `web`, only `web` has a request, `api` holds no work and no agent runs
- **THEN** `api` leaves ABC-42 and its next session starts in `web`
#### Scenario: Requests in the other repository
- **WHEN** a task's requests are all in repository B and repository A holds no change **THEN** B is its primary and the card groups under B
#### Scenario: An agent runs in the primary
- **WHEN** an agent runs in the checkout of `api`, the primary one holding no work **THEN** `api` stays until a later read finds no agent in it
#### Scenario: The window cannot be read
- **WHEN** the session's windows cannot be listed as `api`, the primary one holding no work, would leave
- **THEN** `api` stays and one WARN line `agent window unread` names the cause
#### Scenario: The only repository holds no work
- **WHEN** ABC-42 works in `api` alone and it holds no work **THEN** `api` stays on the card and nothing waits on a request from it

### Requirement: A project's companions join every task started on it
A project's `companions` SHALL name projects every task started or placed on it also works in.
Each is cut after the named repositories; its own companions are not followed.
Startup MUST refuse a companion that is not a project, naming the key.
#### Scenario: A companion joins
- **WHEN** `api` names companion `specs` and ABC-42 starts on `api`
- **THEN** ABC-42 holds worktrees of `api` and `specs`, its session in `api`, and ships one request per repository
#### Scenario: A companion that is not a project
- **WHEN** `api` names companion `specs` and no project `specs` is configured **THEN** startup refuses, naming `orchestrator.projects.api.companions`

### Requirement: A request belongs to the project whose remote names it
`RequestProject` SHALL name the configured project whose remote holds the request's repository path, the host breaking a tie.
A project whose remote cannot be read SHALL judge nothing, and a refusal SHALL name it with its cause.
#### Scenario: One remote is unread
- **WHEN** no project's remote holds the request and the remote of `api` could not be read **THEN** the refusal ends `remote unread: {api=<cause>}`
