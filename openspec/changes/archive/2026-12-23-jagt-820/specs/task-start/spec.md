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
- **WHEN** you run `do ABC-42 from <branch>`
- **THEN** it is cut from that branch and the request targets it ([git](../git/spec.md))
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
- **WHEN** you type `do ABC-42` with no project, or intake opens ABC-42
- **THEN** the project is chosen by routing as before

### Requirement: A start the server never finished is kept
A start SHALL be recorded, with its request, in `pending-starts.json` beside `state.json` before its first read or cut.
The record SHALL end once the task's state is written, and on every refusal.
A restart SHALL log `task start interrupted` with `key` and `cause` per leftover and keep it, once, on the first read of the record.
It ends on `resume <key>`, which runs the saved request again, on `resume <key> discard`, or once a task has that key. No task status exists for it.
#### Scenario: The server stops while the ticket is read
- **WHEN** jagt restarts after `do ABC-42 tighten the parser` was cut short at the ticket read
- **THEN** no task exists, the record holds `ABC-42` and the words, and the head shows one mark with them in its hover
- **WHEN** a start of your own words is cut short before its branch is named
- **THEN** its record holds the words under a generated key
#### Scenario: Resume or discard
- **WHEN** you run `resume ABC-42`, or `resume ABC-42 discard`
- **THEN** the start runs again from the saved words, or the record is deleted; either way the mark ends
