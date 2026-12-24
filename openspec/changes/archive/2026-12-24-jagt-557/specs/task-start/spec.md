## ADDED Requirements
### Requirement: A project's dependencies install once and reach every new worktree
`installCommand`, an argv list, SHALL run in the project's own checkout within `setupMinutes`.
It SHALL run only where the fetched base branch holds a commit other than the last green run recorded.
`installFolders` SHALL name the folders it fills, cloned into every new worktree before the session starts.
A red run MUST fail the start as `setupCommand` does, but a registry answering 401 or 403 MUST raise the project's lost-reach mark instead.
#### Scenario: A base branch that has not moved
- **WHEN** ABC-42 starts and the base branch holds the commit its last green install recorded **THEN** no install runs, the folders are cloned
#### Scenario: A base branch that gained commits
- **WHEN** the base branch gained a commit since the last green install, or none ran **THEN** the install runs, then its folders are cloned
#### Scenario: Two starts at once
- **WHEN** two tasks of one project start at once **THEN** the install runs once and both worktrees hold its folders
#### Scenario: A red install
- **WHEN** the install exits non-zero or passes `setupMinutes` **THEN** the start fails naming the project, the exit and the tail, recording nothing
#### Scenario: A registry refuses the credential
- **WHEN** the install shows its registry answering 401 or 403 **THEN** the board's head marks that project, the start goes on, nothing is cloned
- **WHEN** the next install is green **THEN** the project's mark ends with no restart

## MODIFIED Requirements
### Requirement: A task starts on its own branch in its own worktree
`do` SHALL cut a branch from the project's base into its own worktree, an agent in it; at most `maxTasks` open, 50 unless `jagt.yml` sets it.
A ticket label `projects.<p>.baseByMarker` maps to a branch SHALL make that branch the task's base; a typed `from <branch>` wins.
A message opening a task SHALL carry `mode` `auto` or `plan`, `branchStrategy` `fresh`, `recreate` or `resume`, an http(s) `ticketUrl`.
#### Scenario: A task starts
- **WHEN** you run `do ABC-42`, or `do ABC-42 <project>` **THEN** branch `ABC-42` is cut from the project's base
- **WHEN** you run `do <project> <what to do…>`
- **THEN** your words are the instructions; four words at most on what the work changes, a lightest-model reading, name the branch
- **WHEN** no reading is available **THEN** the task opens all the same, your opening words naming the branch
- **WHEN** you run `do ABC-42 from <branch>` **THEN** it is cut from that branch and the request targets it ([git](../git/spec.md))
- **WHEN** `baseByMarker` is `{hotfix: origin/production}` and `do` or intake starts ABC-42 labelled `hotfix`
- **THEN** it is cut from `origin/production` and the request targets it; a task with no such label keeps the project's base
#### Scenario: Plan before code
- **WHEN** you pick `plan first` **THEN** the card reads `plan waiting`; `approve-plan` starts the session on it
#### Scenario: A task past the cap
- **WHEN** `maxTasks` tasks are open (50, or 10 where `jagt.yml` says 10), or the task is on the board, and you start it
- **THEN** it is refused before anything is cut, naming the cap, or the board: open its tab or press done on it
#### Scenario: A message with a value no door takes
- **WHEN** a task is opened with `mode=fast`, `branchStrategy=copy` or `ticketUrl=ABC-42`
- **THEN** it is refused naming `mode`, `branchStrategy` or `ticketUrl`, and nothing is cut

### Requirement: An outside system's plan gate is jagt's
A task SHALL record the `ActionOrigin` that opened it. Where an outside system did, the flow MUST refuse `no_plan` while its gate is closed.
It MUST refuse a Master approval of a plan not headed `verdict: sound`; each is a `Refusal`, and your approval is never refused.
#### Scenario: An outside-opened plan
- **WHEN** the session of tracker-opened ABC-42 reports `no_plan` with its gate closed **THEN** the report is refused and the gate stays closed
- **WHEN** ABC-42's plan is headed `verdict: unsound`
- **THEN** the approval of the Master in act is refused and the plan waits for you **AND** your approval opens the gate

### Requirement: A task may plan before it has a repository
The board form's `plan first` with no project ticked SHALL start a task with no project, never routed (`ProjectRouting` is not asked).
A typed `do <ticket>` without a project and tracker intake SHALL still go through the router.
Its planning session SHALL run in `scratch/<slug>`, a sibling of `state.json` under jagt's work dir: no git
(`GIT_CEILING_DIRECTORIES` set for that session, `scratch/` gitignored), no push, no ship; the plan gate holds there as anywhere.
#### Scenario: Planning with no project
- **WHEN** you press Start with `plan first` ticked, no project ticked, and notes
- **THEN** the task is `PLAN_PENDING`-bound, its session runs in `scratch/<slug>` and no repository is cut
- **WHEN** a task holds only its scratch folder
- **THEN** it holds no worktree, branch or request, a push, `ship` and `deploy` are unavailable and `scratch/` is untracked
- **AND** its repositories begin with `approve-plan`
- **WHEN** a start names no project and is not `plan first` **THEN** it is refused and nothing is created
- **WHEN** you `done` a task that never left its scratch folder **THEN** `done` deletes the folder
#### Scenario: Routing stays for typed and tracker starts
- **WHEN** you type `do ABC-42` with no project, or intake opens ABC-42 **THEN** the project is chosen by routing as before

### Requirement: An approved plan places the task
`approve-plan` on a task with no repository SHALL cut a worktree per `[changed]` key of the plan's `## Repositories`, the first primary.
The scratch folder SHALL be deleted after the state write; the session starts fresh in the primary and the task is `IN_PROGRESS`.
#### Scenario: A plan-first session with no project
- **WHEN** such a task's session is briefed **THEN** it is told it plans in a scratch folder
- **AND** it reads that `plan.md` names every project the task changes, configured or not, as a `- [changed] <key>` under `## Repositories`
#### Scenario: Placed
- **WHEN** you approve a plan listing `- [changed] api` and `- [changed] web`, both configured
- **THEN** worktrees exist for both, with `plan.md` and the task's other artifacts copied into them
- **AND** `api` runs the session fresh, the scratch folder is gone, the task is `IN_PROGRESS`
#### Scenario: An existing ticket branch
- **WHEN** the plan's repository already holds ABC-42's branch
- **THEN** its own commits are resumed, else the branch is recreated, as the intake rule says
#### Scenario: A key jagt.yml lacks
- **WHEN** the plan lists `- [changed] billing`, not configured, or a typed base branch a named project lacks
- **THEN** nothing is cut, the task stays `PLAN_PENDING` and the question names `billing` and the add-project form
#### Scenario: The Master approves
- **WHEN** the Master in `act` approves that plan
- **THEN** the Master never adds a project: nothing is cut, and the session is told to revise the plan: `billing` and the registered projects
#### Scenario: A cut fails
- **WHEN** the second worktree's cut fails **THEN** every cut is unwound, the first is removed, and the task keeps its scratch folder

### Requirement: A project names the remote its branches are shared through
`projects.<key>.remote` SHALL name the git remote every fetch, push and remote-tracking ref of that repository uses, `origin` where unset.
`none` SHALL mean a repository kept on this machine. Startup MUST refuse a remote `git remote` does not list, and `none` beside a `codeHost`
that is not `none`, each naming its keys; it reads no network.
A base branch is read with that remote's prefix dropped, and the briefs and refusals that name a push name that remote.
#### Scenario: A repository kept on this machine
- **WHEN** `remote` is `none` and ABC-42 starts
- **THEN** its worktree is cut from the local base branch `main`, nothing is fetched or pushed, and a deploy merges into the local deploy branch
#### Scenario: A remote the repository lacks
- **WHEN** `remote` is `upstream` and `git remote` lists `origin` alone **THEN** startup refuses, naming `orchestrator.projects.<key>.remote`

### Requirement: A worktree's local files come from the project's local folder
A project's `localFiles` SHALL name the folder `worktree.copyGlobs` copies from into every new worktree; blank, it is the project's path.
A clone is fetched before a task is cut from it.
#### Scenario: A clone's gitignored file
- **WHEN** a cloned project's `localFiles` holds `.env` and `worktree.copyGlobs` names `.env` **THEN** every new worktree has it
#### Scenario: A clone fetched before a task
- **WHEN** the url's repository gained a commit after the clone and a task starts
- **THEN** the task's branch is cut from the base including that commit

## REMOVED Requirements
### Requirement: A start the server never finished is kept
**Reason**: A restart is what leaves it, so it moves to the shutdown capability.
**Migration**: Read it in `shutdown`.
