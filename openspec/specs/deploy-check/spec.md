# deploy-check Specification

## Purpose
Holds when a deploy stands: its pipeline, its checker and a red deploy; read it before changing a deploy read or a code host.

## Requirements

### Requirement: A deploy stands on the pipeline jagt reads on its commit
A deploy SHALL stand only once the host's pipeline on each target's recorded tip, its last fix else its merge, is green. `DeployCheckJob` reads it
every minute through the host's own CLI, not a model, until the deploy is asked about
([0109](../../../docs/decisions/0109-a-deploys-outcome-is-the-pipeline-jagt-reads-on-its-commit.md)). A pipeline running, not started, unknown or
unreadable keeps the deploy open, and the task's line says `waiting on its pipeline`.
#### Scenario: The deploy pipeline is not green yet
- **WHEN** ABC-42 is `DEPLOYED` and the pipeline on its deploy commit is running, not started or cannot be read
- **THEN** its session is not asked and the task stays `DEPLOYED`
- **AND** its line reads `deployed to dev — waiting on its pipeline: proj 01234567: pipeline running`
#### Scenario: The deploy pipeline goes green
- **WHEN** the pipeline on every deploy commit of ABC-42 reads green
- **THEN** its session is asked once, and the host is read no more for that deploy

### Requirement: A deploy stands with no pipeline where none can come
A deploy SHALL stand with no pipeline where none can come: the host lists none for `NO_PIPELINE_AFTER` (10 minutes) after the repository's recorded
push, the repository has no code-host address, or its `codeHost` is `none`. A `remote` of `none` implies that last one. A target that stood on the
first SHALL be read on while `DEPLOYED`.

#### Scenario: No pipeline will come
- **WHEN** the host lists no pipeline for ABC-42's deploy commit 10 minutes after its recorded push
- **OR** its repository's remote is a local path, or its `codeHost` is `none`
- **THEN** the deploy stands and its session is asked once; within the 10 minutes the line says the pipeline is not started
- **AND** one INFO says `deploy settled without a pipeline`, naming the cause
- **AND** a pipeline the host lists later is read while ABC-42 is `DEPLOYED`; red on the code makes it `DEPLOY_CONFLICT`

### Requirement: An unreadable pipeline host stops the deploy
A host that does not answer keeps the deploy open. A read that reached the host and could not list a pipeline counts: a timeout, a 5xx, output that
is not JSON. Three reads running SHALL stop it as `DEPLOY_UNREAD`. The first read listing every pipeline, run while that stop stands, SHALL end it.

#### Scenario: The deploy pipeline cannot be listed
- **WHEN** the host answers 500 three reads running on ABC-42's deploy commit
- **THEN** ABC-42 stops as `DEPLOY_UNREAD`; the first read listing every pipeline ends the stop

### Requirement: A deploy waits on a reach jagt lost
A read jagt could not make at all SHALL keep the deploy open as `waiting on its pipeline`. Such a read is a CLI missing, signed out or refused, a
credential the host or the project's command rejected, or a host unreachable. It counts toward no stop and resets no count. That is jagt's lost
reach: held per driver and host in memory, ended by the next read through that pair that succeeds. A retry waiting for its time stays armed.

#### Scenario: The CLI is signed out
- **WHEN** `glab` is signed out for three reads running
- **THEN** ABC-42 stays deployed, its line says `waiting on its pipeline`, and the header carries the lost reach
- **AND** once the human signs in, the next tick's read lists the pipeline and clears the lost reach

#### Scenario: A rejected token
- **WHEN** the host's CLI or the project's pipeline command answers that its token expired or was revoked
- **THEN** ABC-42 stays deployed and the header carries the lost reach, naming the environment variable the token came from where there is one

### Requirement: A deploy pipeline red on infrastructure is retried
A pipeline red on infrastructure SHALL be retried and counted as a request's is, and stops the task as `INFRA` after the last retry.
A `command` project's `pipelineCommand` exiting 70 SHALL read as `failed` with every failed job on infrastructure.
#### Scenario: The deploy pipeline dies on infrastructure
- **WHEN** the pipeline on ABC-42's deploy commit went red with every failed job on infrastructure
- **THEN** the deploy stays open and its line names the retry **AND** after the last retry the task stops as `INFRA`
#### Scenario: A command pipeline dies on infrastructure
- **WHEN** `pipelineCommand` prints `failed` and exits 70 for ABC-42's deploy commit
- **THEN** the pipeline is retried once and the line shows retry 1/2

### Requirement: A deploy pipeline red on the code goes to the session
A pipeline red on the code SHALL be re-run once per commit jagt pushed, kept on the deployment's target across a restart
([0133](../../../docs/decisions/0133-a-red-deploy-pipeline-is-rerun-once.md)); the deploy stays open. Red after its re-run, or refused
one with no second try, the read SHALL only record it; the tick hands the session the deploy worktree: `DEPLOY_CONFLICT`, as any deploy
conflict ([task-flow](../task-flow/spec.md#requirement-in-act-a-deploy-conflict-is-the-sessions)).
#### Scenario: The deploy pipeline is red on the code
- **WHEN** a failed job of the pipeline on ABC-42's deploy commit failed its script
- **THEN** its failed jobs are re-run once and the deploy stays open **AND** a restart in between re-runs nothing again
#### Scenario: The re-run is red again
- **WHEN** the pipeline on ABC-42's deploy commit is red again after its re-run, job `verifyBuild` failing its script
- **THEN** the next tick lands ABC-42 on `DEPLOY_CONFLICT`, its line reads `red pipeline on the deploy commit: proj 01234567, failed verifyBuild
  (script_failure)`, its worktree cut from `dev` as it stands
- **AND** where the Master acts the session is handed that worktree once; in `judge` the card says NEEDS YOU and nothing is pressed
#### Scenario: The session fixes the merge result
- **WHEN** the session stages its fix in full in the deploy worktree
- **THEN** the next `deploy` commits it and pushes it to `dev`, never the session, and ABC-42 is `DEPLOYED` on the new commit
- **AND** the pipeline is read on the commit pushed, re-run once if red on the code, and the session is asked once it is green
#### Scenario: A press before the fix
- **WHEN** a `deploy` is pressed on ABC-42 while nothing is staged in its fix worktree
- **THEN** it is refused, saying the deploy waits on the session's fix in that worktree; the worktree and the status stay

#### Scenario: The deploy worktree cannot be opened
- **WHEN** the pipeline is red on the code after its re-run and the worktree path holds a checkout jagt did not cut
- **THEN** the deploy stays open, its line says why, and the next read tries again

### Requirement: Every deploy is checked where it landed
With `roles.acceptance.enabled` off, `DeployCheckJob` SHALL ask the session once per deploy commit, keyed on the task's
turn. Neither another relay nor a restart asks again; what it asks is the brief's `deploy` step. Green MUST report nothing, the task
staying `DEPLOYED`; red is the session's `IN_PROGRESS`, the round running again: reviewed, deployed, checked.

#### Scenario: A deployed change fails its check
- **WHEN** the check fails **THEN** the task is `IN_PROGRESS`

### Requirement: The code host is chosen
jagt SHALL read a deploy's pipeline through the driver `codeHost` names, a project's key over `orchestrator.codeHost` over `github`. The drivers are
`github` (`gh`), `gitlab` (`glab`), `command`, `none` and `replay`. jagt MUST NOT guess the kind from a host name or an address, and the agent
chosen by `agent.cli` selects none. `replay` reads every commit green and re-runs nothing. A CLI or command holds the credential, jagt none.

#### Scenario: A host the name does not give away
- **WHEN** `projects.proj.codeHost` is `gitlab` and the remote is `git@git.example.invalid:acme/shop.git`
- **THEN** its pipelines are read through `glab` on `git.example.invalid`
- **AND** where neither the project nor `orchestrator` names a `codeHost`, they are read through `gh`

#### Scenario: A host the remote does not name
- **WHEN** `codeHostName` names the host where the remote does not
- **THEN** `gh` is told the host with `-R <host>/<owner>/<repo>`, and `glab` keeps a port the remote has in `--hostname`

#### Scenario: An enterprise host
- **WHEN** the remote is `git@ghe.example.invalid:acme/shop.git` and `codeHost` is `github`
- **THEN** `gh` is run with `-R ghe.example.invalid/acme/shop`

#### Scenario: Any provider
- **WHEN** `codeHost` is `command` and `pipelineCommand` is `["ci-state", "{sha}"]`
- **THEN** it runs in the project's directory with the deploy commit, and `retryCommand` gets that sha as `{pipeline}`
- **AND** what it prints, one of `success`, `failed`, `running`, `none`, `unknown`, is the pipeline
- **AND** anything else leaves the deploy open as unread, naming `pipelineCommand`

#### Scenario: A command reads one commit
- **WHEN** `pipelineCommand` prints `failed` **THEN** no branch is read: no WARN, no lost reach, the verdict stays red

#### Scenario: No code host
- **WHEN** `codeHost` is `none` **THEN** no pipeline is read and the deploy stands as for a repository with no code-host address

### Requirement: A driver tells its host's words in jagt's five
Each driver SHALL tell what its host says of a pipeline in five words: `success`, `failed`, `running`, `none`, `unknown`. It SHALL tell each failed
job as infrastructure or code. No host's wording passes it. A job the host calls a script failure SHALL be infrastructure when its trace shows it
ended before its script step ran.

#### Scenario: A cancelled run, and one that never started
- **WHEN** the host says a run was cancelled, or a run's conclusion is `startup_failure`
- **THEN** the driver tells the first `failed`, and the failed job of the second as infrastructure

#### Scenario: A job dead before its script ran
- **WHEN** a job says `script_failure` and its trace ends in `get_sources`, and another says it and its trace ends in `step_script`
- **THEN** the driver tells the first as infrastructure and the second as code

### Requirement: Startup finds the selected code host missing
Startup SHALL refuse a selected `gh` or `glab` that cannot be found, naming the `codeHost` key. It SHALL refuse a `command` whose `pipelineCommand`
is unset or whose program cannot be found, naming that key. It MUST NOT ask the network, and checks only what is selected.

#### Scenario: A CLI missing
- **WHEN** `codeHost` is `gitlab` and `glab` is on no path **THEN** jagt refuses to start naming `orchestrator.codeHost`

#### Scenario: A kind nobody answers for
- **WHEN** `codeHost` is `bitbucket` **THEN** jagt refuses to start naming the key and the kinds it knows

### Requirement: A project names its login
A `command` project MAY declare `loginCommand`, the argv the `login` verb opens; a `pipelineCommand` or `retryCommand` exiting 77 SHALL read as
signed out. `github` and `gitlab` name their own CLI's login on the host read.

#### Scenario: A command signed out
- **WHEN** `pipelineCommand` exits 77 and `loginCommand` is `["ci-login", "--web"]`
- **THEN** the lost reach names `ci-login --web` as the fix

### Requirement: A later green pipeline ends a red deploy
A deploy SHALL stand on every pipeline holding its commit: its own and the newest finished one on its deploy branch containing it.
A green one SHALL stand for a red own pipeline before any re-run or retry. A conflict held by red pipelines alone ends on it; a merge or
revert conflict SHALL never. `DeployHoldings` alone reads them, `DeployVerdict.over` alone derives the verdict (`deploy-pipelines-one-reader`,
`deploy-verdict-one-function`): the worst wins, red, unreadable, pending, green.

#### Scenario: A later pipeline containing the deploy commit is green
- **WHEN** ABC-42 is `DEPLOY_CONFLICT` on a red deploy pipeline and a later finished one on `dev` containing it is green
- **THEN** the read ends its conflict and the next tick lands ABC-42 on `DEPLOYED`, a question standing on the conflict cleared
- **AND** its session is asked to check the change once, as after any green deploy
- **AND** a later read stands on that green, not on the deploy commit's red, re-running nothing and opening no worktree
- **AND** the deploy commit's own pipeline, its failed jobs run again by anyone, ends it once it reads green
#### Scenario: A later green pipeline while the task is stopped
- **WHEN** ABC-42 is `DEPLOY_CONFLICT` on a red pipeline, stopped by any stop but a pause, and a later one on `dev` holding it is green
- **THEN** the conflict ends and ABC-42 lands `DEPLOYED`, its stall's `UNOWNED` stop ended, the card saying why **AND** a paused task has no read
#### Scenario: A later green exists before the re-run
- **WHEN** ABC-42's deploy commit is red, on the code not yet re-run or on infrastructure, and a later pipeline on `dev` holding it is green
- **THEN** the deploy stands on that green, the red pipeline's jobs are not re-run and no infrastructure retry is counted

#### Scenario: The newest containing pipeline is still red
- **WHEN** the newest finished pipeline on `dev` containing the deploy commit is red, running, not listed or unreadable
- **THEN** ABC-42 stays `DEPLOY_CONFLICT`, its verdict red as for a lone red pipeline, and the next read asks again

#### Scenario: A merge conflict
- **WHEN** ABC-42 is `DEPLOY_CONFLICT` for a merge that conflicts and `dev` has a green pipeline
- **THEN** ABC-42 stays `DEPLOY_CONFLICT`, no pipeline is read, and no tick lands it elsewhere

### Requirement: With acceptance on, acceptance checks the deploy instead of the session
With it on, acceptance checks the deploy ([acceptance](../acceptance/spec.md)) and `DeployCheckJob` MUST ask the session nothing.

#### Scenario: Acceptance checks the deploy
- **WHEN** a deploy lands with `orchestrator.roles.acceptance.enabled` on **THEN** `deploy` is never sent to the session; its check runs

### Requirement: A deploy holds its session until it is decided
Until each landed tip read green and while a checker reads it, a session's report moving the task off `DEPLOYED` SHALL be refused.
A new press SHALL keep a live target's push time and reads; only a new landing replaces them.

#### Scenario: The session leaves early
- **WHEN** ABC-42's pipeline runs, or acceptance reads its deploy, and its session reports `IN_PROGRESS`
- **THEN** the report is refused naming the undecided deploy; a red pipeline then hands the session the deploy worktree
- **AND** `deploy` pressed again keeps the push time its target recorded
