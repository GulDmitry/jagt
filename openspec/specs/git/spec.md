# git Specification
## Purpose
Holds shared-branch writes, commits, ships, worktree hooks and multi-repo tasks; read it before changing any git write.
## Requirements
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
- **WHEN** the target gained commits since the cut, or the session ships **THEN** it rebases and lease-pushes before the request is updated
### Requirement: A task never shares a branch with its base
`detachUpstream` SHALL unset the inherited `origin/<baseBranch>` at creation. Each
git call locks its repository (shared checkout). A task named after a base or deploy branch MUST be refused.
#### Scenario: A task named after the base branch
- **WHEN** a task is named after the base or a deploy branch **THEN** it is refused
### Requirement: No verdict gates deploy
`FlowRules`' `DEPLOY` SHALL ask only for an open request naming a deploy branch, plus DEPLOY_CONFLICT;
NEW, PLAN_PENDING, IN_PROGRESS, VERIFYING, SHIPPING, REVERTED and DONE
are refused; `ship` still runs from DEPLOYED. The confirm's `project → branch` line comes from `TaskView.confirmations` (`TaskAction.confirmation`).
#### Scenario: Confirms and REVERTED
- **WHEN** you press Deploy **THEN** one `project → branch` line per repository, nothing else; Revert: its last deploy's branches
- **WHEN** a task is REVERTED: `focus`, then `ship` or `done` **THEN** no `deploy`: re-merging it brings nothing
### Requirement: Deploy stops at the first conflict
`deploy` SHALL check every repository deployable before the **first** push, land them in the task's order, and stop at
the first conflict: DEPLOY_CONFLICT, naming both sides from there.
#### Scenario: Conflict
- **WHEN** a conflict: resolve it (`git add`), then `deploy` **THEN** DEPLOY_CONFLICT until you do
#### Scenario: Multi-repo deploy
- **WHEN** `deploy ABC-42` and one conflicts after another landed
- **THEN** the next `deploy` resumes there, or is refused naming the deploy worktree if it was deleted by hand
#### Scenario: Break-off
- **WHEN** it breaks off for something no worktree fixes **THEN** status untouched, naming what is already live
### Requirement: Deploy and revert worktrees live under the data folder
A deploy worktree SHALL be `<data>/tasks/<taskId>/worktrees/<project>-deploy`, a revert one `<project>-revert` beside it.
`hasDeployWorktree` asks git who cut it, `mergeIntoAndPush` **refuses** another repository's, only DEPLOY_CONFLICT resumes.
Every press starts the merge over unless the human's own work sits there (staged, committed or part done; committed only with its base on the target).
#### Scenario: Orphans
- **WHEN** a live task's deploy and revert worktrees stand under the data folder **THEN** they are not listed as orphans; a gone task's are
#### Scenario: Blocked path
- **WHEN** `deploy` keeps refusing over the deploy directory **THEN** names what is in the way; a sibling's worktree by name
- **AND** editor residue is **deleted** (`requireOnlyEditorResidue`); anything else is left and named (`StaleDeployPathException`)
#### Scenario: Where a deploy cuts
- **WHEN** a deploy or revert conflicts in a project at any path **THEN** its worktree stands under `<data>/tasks/<taskId>/worktrees/` alone
### Requirement: Commits carry task work, approved once
A commit SHALL carry task work, never jagt's plumbing (`WorktreeFiles.generated`, out of every diff jagt reads); a modified `AGENTS.md` is the
agent's. A ship approves ONE commit: only the next relay replaces `task_context.md`; re-reading it is no permission.
#### Scenario: Follow-up
- **WHEN** one more change after a ship: instruct the session **THEN** back uncommitted for review; only a new `ship` lands it
### Requirement: Ship hands the work to the agent
`ship` SHALL send ONE `ShipService` instruction for every repository holding work (changed in its worktree or ahead of
its target): commit, push, open or update a request against its own target, every link in one `update_agent_status` (`reviewRequests`;
a bare url only for a one-repository task). jagt calls no host and writes no git, but where a project ships by jagt (below); SHIPPING waits.
#### Scenario: Ship
- **WHEN** `ship ABC-42` **THEN** a commit, push and request per repository onto its base
- **AND** where `codeHost` is `none`, a push alone: the session reports REVIEW_PENDING and `deploy` is next; with no `remote`, neither
#### Scenario: A task no ticket names
- **WHEN** `ship` runs on a task with no ticket link
- **THEN** the agent writes one short imperative sentence as first commit and request title, never the task's name nor its cut instructions
- **AND** a ticketed task's title stays the pattern over its key and summary
#### Scenario: No request to open
- **WHEN** every repository has `codeHost` `none` or no `remote`, and none holds unpublished work
- **THEN** REVIEW_PENDING offers the deploy, read from the configuration and the worktrees each time; a sweep never asks them for a request
- **AND** nothing to ship or deploy is no failure (`NothingToDeployException`, `holdsWork`): passed over and named, no request opened
### Requirement: A request is merged when the host says so
A request SHALL count as merged when the host says so in a review read, which stands: git alone never sees a squash.
Otherwise git decides: a merge commit of the target took the branch tip in (`mergedIntoTarget`, after a fetch; a failed fetch is no answer).
`MergedReadJob` asks again every 5 minutes.
#### Scenario: A merged request
- **WHEN** `ship ABC-42` and !571 is merged
- **THEN** nothing is shipped and no SHIPPING step is recorded; a squash counts by the host's word, a never-diverged branch not
- **AND** once git no longer finds !571's tip in the target and the host never said it merged, `ship` is allowed and auto-review polls again
### Requirement: A new base is reported by the session
A session that rebased onto a new base on the human's or the Master's word SHALL report it with `retarget_task`; jagt records it (`TaskRetarget`)
only once origin has the branch and every worktree's HEAD holds it. A ship SHALL refuse, relaying nothing, when HEAD holds commits of a remote
branch its target lacks, other than the task's own: commits up to a tip jagt's deploy merged (`OwnTips`) are its own on any branch.
#### Scenario: A task stacked on another
- **WHEN** ABC-42's session calls `retarget_task` with `ABC-41` **THEN** ship targets `ABC-41` (`merges into ABC-41`), the diff read against it
#### Scenario: A base the worktree does not stand on
- **WHEN** `retarget_task` names a branch origin lacks, or one HEAD does not hold **THEN** it is refused and the base stays
#### Scenario: A HEAD standing on an unrecorded base
- **WHEN** ship ABC-42 finds HEAD holding commits of `origin/ABC-41`, or patch-id copies under new SHAs, that `main` lacks
- **THEN** ship is refused naming `ABC-41` and `retarget_task`, and no SHIPPING step is recorded
- **WHEN** HEAD holds only the target's commits and its own **THEN** ship is relayed as today
- **WHEN** ABC-42 was deployed to `dev` and its session adds a review fix **THEN** ship relays it and names no unrecorded base
### Requirement: Resume reconciles origin and target
`rebaseOntoTarget` SHALL put it on what origin holds: fast-forwarded when behind, REFUSED when both sides carry commits, left alone
when only this machine's do. Then it replays on its target, pushed back under a lease, a refusal undoing it; a CONFLICTING rebase
stands in the worktree for the session. One this machine never had comes from `origin/<branch>`, not the request's target.
#### Scenario: Base checkout
- **WHEN** the base repository holds the branch
- **THEN** `freeCheckout` detaches it **in place**, never before the strategy switch, ignoring **untracked** files
- **AND** tracked changes or another worktree holding it stay refusals
### Requirement: Push guard lives in the worktree
`.jagt/hooks/pre-push` (`WorktreeHooks`, the refs) SHALL refuse a push not to the task's branch or carrying an `Artifact` at the root.
`WorktreeHooks.gitEnv` sets `core.hooksPath` via `GIT_CONFIG_*` on the launch command: that session and children, no repository config.
A guardrail: a runtime-built push, an alias or a script passes; `deploy`, `revert` and a human's shell run ungated.
#### Scenario: Hooks
- **WHEN** a client-side hook fires **THEN** a stub runs the repository's own, re-resolved at run time with the override off, guard first
### Requirement: ToolGate refuses the line
`ToolGate` (`POST /api/agent/tool`) SHALL refuse that push too. It also refuses a push naming no branch, deleting the task's
(`--de`, `-ud`) or forced unleased; `HEAD` unless bare and unmoved; `send-pack`, `http-push`, `receive-pack`; a `gh`/`glab`
call but a read, however wrapped (quoted as data, it runs); a line naming the board's port or the Master's token.
It refuses a push and a host write while every repository of the task [ships by jagt](#requirement-jagt-ships-where-a-project-says-so).
#### Scenario: Skipping the hook
- **WHEN** a push line holds `--no-verify`, `git -c`, `core.hooksPath`, `alias.`, `GIT_CONFIG*`, `env -i`, `sh -c` or
  `eval`, however quoted; a git line holds `$'…'` or `$"…"` **THEN** refused
- **WHEN** the base moved on, the branch was rebased and the refused line held `--force-with-lease=<b>:<sha>`
- **THEN** its advice repeats that lease, alone on its line, which clears the request's conflict
- **WHEN** a session pushes or writes to the host, all repositories shipping by jagt or a run owed **THEN** refused naming `ship.by`, `REVIEW_PENDING`
### Requirement: Repositories multiply worktrees, not agents
`task/repo/TaskRepo` SHALL be a list, `repos.get(0)` running the session. Creation is all-or-nothing (`resolveRepos`),
unwinding what was cut wherever it fails; a task's repositories are one scope (`findByWorktree`). A round is merged
as the least finished (`RoundMerging.merged`): approved only when all are, the **worst** pipeline, each comment prefixed with its repository.
#### Scenario: Independent
- **WHEN** two repositories move independently **THEN** two tasks, every verb per task
#### Scenario: Joint change
- **WHEN** `do ABC-42 api,web` **THEN** one task, one session, a worktree per repository
### Requirement: Done retires checkouts, never in bulk
`done` SHALL end the agent and delete every worktree and checkout the task cut; the branch survives. `prune all` MUST be refused by name.
#### Scenario: Diff worktrees
- **WHEN** `done <task>` with `jagt-diff-*` worktrees **THEN** removed, its project in `jagt.yml` or gone
#### Scenario: A Master read finishing after done
- **WHEN** done removed the worktree and a Master read finishes
- **THEN** nothing is written, the worktree stays gone, INFO "gone"; a file unwritable in a live worktree stays ERROR
### Requirement: A code-host write goes only to the repository's own host
`CodeHost.closeRequest` SHALL send nothing unless the request's address is on the host the repository lives on: its
`codeHostName`, else the host its remote names. A remote naming no host (a local path, `file:`) refuses every address
while `codeHost` is not `none`. The refusal is a failed answer, logged at WARN with its cause. Reads keep judging no remote's links.
#### Scenario: A local remote and a foreign link
- **WHEN** ABC-42's repository has a local-path remote and a session reported a link on a public host
- **THEN** `remove-repo` fails naming the hostless remote, and no host CLI runs
#### Scenario: Another host, same project path
- **WHEN** the link is on a second host whose group and project match the remote's
- **THEN** `remove-repo` fails naming the other host, and no host CLI runs
### Requirement: A repository's change is one snapshot
`WorktreeChanges.snapshot` SHALL read a repository's change once, as a `RepoChange`: `Read` when git answered (`holdsWork`, `holdsChange`,
`newToShip` and `uncommitted` answer from it), `Unreadable` with its cause when git failed. A caller decides `Unreadable` by name: `ship`
refuses one, relaying nothing; only the uncommitted-diff check reads it as clean, since a failed probe must not invert a report.
#### Scenario: Git fails for a repository
- **WHEN** git fails for a worktree **THEN** its snapshot is `Unreadable`; `ship` names the project and records no SHIPPING step
- **AND** the merged-request sweep keeps the repository as holding work, and the owed-request read names it unread
#### Scenario: A job meets an unreadable repository
- **WHEN** reconcile, the ship content or a hostless ship reads one **THEN** it owes a ship; the tracker close is held back, naming the project
- **WHEN** a hand-back reads one **THEN** it holds work, so no round is recorded as no changes, and it holds no uncommitted diff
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
### Requirement: jagt labels the requests it holds, as the project names
`requestLabels` of a project SHALL name labels for `opened`, `merged` and `stopped.<trigger>`; none by default, an event naming none costs no call.
`github` and `gitlab` set them; a refusal is logged at WARN with its cause and stops nothing.
#### Scenario: The three events
- **WHEN** jagt creates a request, !571 merges unasked of change, or ABC-42 stops on SHIPS **THEN** each adds its event's labels
- **WHEN** a round asked a change before !571 merged, or ABC-42 is paused **THEN** no label is added
### Requirement: Jagt ships where a project says so
Where `projects.<p>.ship.by` is `jagt` (default `session`), the session SHALL only commit and report; jagt pushes the task branch and opens or updates
the request through `CodeHost.openRequest`, then links it like the session. An owed verification run holds both. A push refused as non-fast-forward
SHALL repeat under `--force-with-lease=<ref>:<sha>`, `<sha>` the tip jagt pushed last; any other refusal SHALL fail the report with the cause.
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
### Requirement: A pushed tip is read where the remote holds it
`BranchPosition.pushedTip` SHALL read the tracking ref, else `git ls-remote` of the remote: a push by URL leaves no tracking ref.
A tip neither names SHALL stay blank, logged at WARN `pushed tip unread` with its cause, and the sweep's sentence SHALL say so.
#### Scenario: A pushed tip by URL, or unread
- **WHEN** ABC-42's branch was pushed by URL, no tracking ref **THEN** its pushed tip is the commit the remote holds
- **WHEN** neither ref nor remote reads **THEN** one WARN `pushed tip unread` names the cause; the sweep says `nothing unresolved, pushed tip unread`
### Requirement: A request is found by its branch
Where none is recorded, jagt SHALL record the host's open request from a session-shipped project's pushed branch on a hand-back and every 5 minutes.
A pushed hand-back the host holds none for, or cannot be read for, SHALL be refused, naming `reviewRequestUrl` or the failed read.
#### Scenario: A request opened with an MCP tool
- **WHEN** ABC-42's session pushes, opens !3823 with an MCP tool and hands back naming none **THEN** jagt records !3823
- **WHEN** the host holds none from the pushed branch, or cannot be read **THEN** the hand-back is refused; an unread host is named, then repeat
