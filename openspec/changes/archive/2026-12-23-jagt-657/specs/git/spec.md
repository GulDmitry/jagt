## ADDED Requirements

### Requirement: Each request is a track of its own
A task's facts SHALL be read over its open tracks: a track is one repository and its request, finished once the host or git says it merged.
A finished track SHALL leave the round, the pushed tips and the deploy targets, and hold the tick only for work beyond its target branch.
A deploy landed SHALL be reverted on its landed targets only. A hostless track holds the task only while it holds work.
#### Scenario: One request merged, the other open
- **WHEN** ABC-42's `specs` request merged unapproved, by the host or by git, and its worktree was rebased onto the target
- **THEN** `api` alone decides REVIEWED and APPROVED, tip and deploy name `api` alone
- **AND** work beyond the target holds the tick, and `ship` opens a new `specs` request for it
#### Scenario: No deploy branch
- **WHEN** only `web`, whose project names no `deployBranch`, stays open **THEN** deploy is not offered and its merge offers done
- **WHEN** `web` is open beside `api` **THEN** both are reviewed and deploy lands `api`, naming `web` skipped

## MODIFIED Requirements

### Requirement: Only deploy and revert write shared branches
`deploy` SHALL merge `origin/<task>` into `deployBranch` (`mergeIntoAndPush`), `revert` its merge commit (`revertMergeAndPush`); root-only
(`Audience.ROOT`). `do <ticket> from <branch>` (`Ticket.baseBranch`) moves the cut and the request's **target**, never the merge destination
(`baseBranchOr`). A `deployBranch` naming `baseBranch`, however spelled, MUST be refused. With `remote: none` both fast-forward the target's
checkout (git refuses a push to it), else push within the repository.
#### Scenario: One repository without a deployBranch
- **WHEN** `web` names none **THEN** `api` deploys, `web` is skipped, named in the outcome, never recorded
- **WHEN** no repository names one **THEN** refused, naming every one
#### Scenario: Diff base
- **WHEN** `code <task> diff` shows files the task never touched **THEN** read against the request's target, never `deployBranch`

### Requirement: Nothing rewrites what left the machine
`GitDeploy` (`HEAD:<target>`), `BranchSync` (`refs/heads/x:refs/heads/x`) and `WorkspaceBranch` (`HEAD:refs/heads/<branch>`) SHALL push **one**
branch, never `--force` or `-u`; no `commit --amend` or `reset --hard` onto a pushed commit (sub-agent rule 6). The one exception: a rebase of the
task's own branch onto its request's target. The resume or the session pushes it under `--force-with-lease` when the target moved on.
#### Scenario: Release request
- **WHEN** resuming a `dev` → `main` request **THEN** refused
#### Scenario: Target moved on
- **WHEN** the target gained commits after the branch was cut, or the session ships
- **THEN** it rebases onto the target and lease-pushes before the request is updated, so the request lists only the task's commits

### Requirement: No verdict gates deploy
`FlowRules`' `DEPLOY` SHALL ask only for an open request naming a deploy branch, plus DEPLOY_CONFLICT; NEW, PLAN_PENDING, IN_PROGRESS, VERIFYING, SHIPPING, REVERTED and DONE
are refused; `ship` still runs from DEPLOYED. The confirm's `project → branch` line comes from `TaskView.confirmations` (`TaskAction.confirmation`).
#### Scenario: Confirms
- **WHEN** you press Deploy **THEN** one `project → branch` line per repository, nothing else; Revert: its last deploy's branches
#### Scenario: REVERTED
- **WHEN** a task is REVERTED: `focus`, then `ship` or `done` **THEN** no `deploy`: re-merging it brings nothing

### Requirement: Repositories multiply worktrees, not agents
`task/repo/TaskRepo` SHALL be a list, `repos.get(0)` running the session. Creation is all-or-nothing (`resolveRepos`),
unwinding what was cut wherever it fails; a task's repositories are one scope (`findByWorktree`). A round is merged
as the least finished (`RoundMerging.merged`): approved only when all are, the **worst** pipeline, each comment prefixed with its repository.
#### Scenario: Independent
- **WHEN** two repositories move independently **THEN** two tasks, every verb per task
#### Scenario: Joint change
- **WHEN** `do ABC-42 api,web` **THEN** one task, one session, a worktree per repository
