# infra-wait Specification

## Purpose
Holds what jagt waits out instead of asking, a pipeline dead on infrastructure; read it before changing a retry or a wait.

## Requirements

### Requirement: Infrastructure failures are waited out
A pipeline the host says failed with every failed job on infrastructure (`runner_system_failure`, `stuck_or_timeout_failure`, `api_failure`,
`scheduler_failure`, `data_integrity_failure`, `server_timeout_running`, `missing_dependency_failure`; `startup_failure` of a run) SHALL be
re-run by jagt after each of the first two waits of `infraWait.backoff` (5m, 15m), never told to the session. The reasons SHALL be read from the
host by its own CLI, not by a model.

#### Scenario: Red on infrastructure is retried
- **WHEN** ABC-42's pipeline went red because the runner died and nothing else
- **THEN** the status stays, the session hears nothing, and the checks' hover says `<reason>: <job> · retry 1/2 at HH:MM UTC`
- **AND** at that time jagt re-reads the reasons and, when still infrastructure, re-runs only the failed jobs
#### Scenario: A job the host dropped after its runner went silent
- **WHEN** a failed GitLab job says `server_timeout_running` and another says `job_execution_timeout`
- **THEN** the driver tells the first as infrastructure and the second as code
#### Scenario: The dependency artifacts expired
- **WHEN** a failed job of ABC-42's request pipeline says `missing_dependency_failure`
- **THEN** its retry starts a new request pipeline, as a re-run of the failed jobs would fail the same way
#### Scenario: A retry lands green
- **WHEN** the re-run goes green
- **THEN** the round reads as any green round, and the retries are forgotten
#### Scenario: Retries run out
- **WHEN** 2 reruns were sent since the last lift and the pipeline is red on infrastructure again
- **THEN** the task stops as `INFRA` at once, the evidence naming the job, its reason and `2 reruns`
#### Scenario: The re-run is refused
- **WHEN** the host or the CLI refuses to re-run jobs already read as infrastructure, or cannot list them at the retry
- **THEN** the task stops as `INFRA` at once, the evidence being the refusal's words or `unreadable, failed`; the log holds the host's
- **AND** the stop ends on a read, as below
#### Scenario: The request is unlinked
- **WHEN** a task stopped as `INFRA` or `CHECKS` has no request linked any more
- **THEN** the stop is voided as above
#### Scenario: A task past its review
- **WHEN** ABC-42 is `DEPLOYED`, `DEPLOY_CONFLICT` or `REVERTED` and its open request's pipeline dies on infrastructure
- **THEN** no retry is armed or sent and no `INFRA` stop is set
- **AND** a read of that request leaves a retry armed for the deploy pipeline standing
#### Scenario: The host is still failing
- **WHEN** the read of a task stopped as `INFRA` is red, or lists no checks at all
- **THEN** the stop stands and the read is made again at the next poll
#### Scenario: A stop for judgement
- **WHEN** a task stopped as `PACE`, `STALLED`, `SHIPS`, `ROUNDS`, `MISS` or `UNCHANGED_FAILURE` is read green
- **THEN** the stop stands until a human lifts it
#### Scenario: A human acts while it waits
- **WHEN** ABC-42 is pushed, swept, resumed or lifted before the retry is due
- **THEN** a read that is not red on infrastructure forgets the armed retry
- **AND** a due one is dropped where the task is closed, stopped or no longer red

### Requirement: A red the code owns goes to the session
Any other reason, a
mix, or none SHALL be the code's, and the round goes to the session ([review](../review/spec.md)). A pipeline red for infrastructure keeps the
task's status. `infraWait.backoff: []` SHALL turn this off.

#### Scenario: Red for the code
- **WHEN** one failed job failed its script, or the host gives a reason outside the list
- **THEN** the round goes to the session as before and the retries are forgotten

#### Scenario: The failed jobs cannot be read
- **WHEN** the CLI is missing, not logged in, or the host refuses to list ABC-42's failed jobs
- **THEN** the red is the code's and the round goes to the session as before, one warning naming the cause

### Requirement: A stop set by an outside condition ends on a read
A stop this sets (`INFRA`, `CHECKS`) SHALL end on the first read listing the task's checks not red.
`StopReadJob` makes that read every 5 minutes while the stop stands, whatever auto-review says; it relays, ships and presses nothing.

#### Scenario: Infrastructure comes back
- **WHEN** a task stopped as `INFRA` or `CHECKS` and a later read lists its checks, not red
- **THEN** the stop is voided and the log says `stop voided by read` once, with the task, the trigger and the pipeline
- **AND** a deploy conflict resolved while it stood finishes on the next tick

#### Scenario: The probe records what it read
- **WHEN** a task stopped as `INFRA` is read green after the outage
- **THEN** the task's checks and approval read that green, not the pre-outage word
- **AND** the read writes nothing else: no relay, no status move, no message to the session

#### Scenario: The request is gone
- **WHEN** a task stopped as `INFRA` or `CHECKS` and the host says a request it was counted on no longer exists or was closed
- **THEN** the stop is voided and the log says `stop voided by read` once, with `request=gone`
- **AND** a request the stop was not counted on that is gone leaves the stop standing
- **AND** a read refused because the host or CLI cannot answer leaves the stop standing

### Requirement: Every stop has a writer and an ending
Every `Trigger` SHALL name the classes that build it; only `StepPolicy` builds a `TaskStop`, a rule handing it the trigger.
A stop no beat of a step ends SHALL be a `StepPolicy.StopRow`, named as its trigger.
Every ending SHALL have a trigger and a reader, and every `StopReason` a trigger.
A trigger no class builds SHALL go; a stop stored under its old name loads as its successor.
#### Scenario: A stop with no writer
- **WHEN** no class builds a trigger, or one builds it outside its row or the trigger of a `StopRow` not through it
- **THEN** `stop-has-writer-and-end` fails naming both, as it does for a class but `StepPolicy` building a `TaskStop`
#### Scenario: An ending nobody reads
- **WHEN** no trigger ends on an `Ends` value, or no class but `TaskStop` names it
- **THEN** `stop-has-writer-and-end` fails naming it
#### Scenario: A stop written as undelivered
- **WHEN** a state file holds a stop of the trigger `UNDELIVERED` **THEN** it loads as `SILENT`, ending on the session's report

### Requirement: A pipeline that died on infrastructure is re-run
The reconcile job's infra rerun row SHALL re-run a pipeline whose armed retry is due, a lost reach of jagt's own holding its clock.
The task MUST be open and not stopped, its checks still red, the host's failed jobs still all infrastructure.
The armed and sent retries SHALL live on the task, so a restart keeps them.
A sent retry SHALL be a history step by `jagt` counted toward the hour's ceiling, which stops the task as `PACE` where it refuses one.

#### Scenario: A restart mid-wait
- **WHEN** jagt restarts with a retry armed and overdue
- **THEN** the first tick re-reads the reasons and re-runs it

#### Scenario: The task closed while it waited
- **WHEN** ABC-42 is done before its retry is due
- **THEN** the row drops the entry and sends nothing

### Requirement: A checks read is kept with the commit it was read on
A checks read or approval SHALL be kept with the pushed commit it was read on; read on any other commit than the
request's current one it reads as unknown, and a push disarms the retry armed for the commit before.

#### Scenario: The session pushes while a retry is armed
- **WHEN** a red read is recorded on commit A and the task's head moves to B
- **THEN** its checks read unknown, no retry is due, and the next read on B records afresh

### Requirement: A session waits out a dependency that is down
A session whose dependency is down SHALL report IN_PROGRESS with `outcome=wait`, its message naming what is down and how to probe it.
The turn SHALL stay the session's and nothing SHALL ask the human. After each wait of `infraWait.backoff` jagt SHALL say `wait-over`.
Once the session answered `wait-over` with a wait as many times as there are waits, the task SHALL stop as `WAIT`.

#### Scenario: A session waits
- **WHEN** ABC-42's session reports `outcome=wait`, "ledger db down: ping ledger.internal"
- **THEN** its status chip's hover says what is down and `next try HH:MM UTC`, and nobody is asked
- **AND** after the first wait jagt says `wait-over`; the session probes, and goes on, or reports `wait` again

#### Scenario: The dependency stays down
- **WHEN** the session answered `wait-over` with a wait 3 times
- **THEN** the task stops as `WAIT` with the session's last message as evidence

#### Scenario: Somebody else speaks first
- **WHEN** you type to the session, or a relay or an answer opens a new turn, before the wait is over
- **THEN** the wake of the old turn is never due

#### Scenario: A restart mid-wait
- **WHEN** jagt restarts while a wake is pending
- **THEN** the wake stands, and a `restarted` answered with a wait counts nothing

### Requirement: A stopped wait is woken again
A task stopped as `WAIT` SHALL be told `wait-over` again after the last wait of `infraWait.backoff`, each time the session waits again.
A report of the session that is no wait SHALL end the stop.
`outcome=wait` SHALL be refused where `infraWait.backoff` is `[]`.

#### Scenario: The wait stop keeps asking
- **WHEN** a task stopped as `WAIT` reaches the last wait of `infraWait.backoff`
- **THEN** jagt says `wait-over` once, though the task is stopped
- **AND** where the session waits again, the next wake is due after the same wait

#### Scenario: Waiting is switched off
- **WHEN** `infraWait.backoff` is `[]` and a session reports `outcome=wait`
- **THEN** the report is refused naming `outcome`, and the task keeps its status
#### Scenario: The session goes on
- **WHEN** a task stopped as `WAIT` has its session report `IN_PROGRESS` with no wait
- **THEN** the stop is voided and the log says `stop voided by read` once, with the task, the trigger and `read=session report`

### Requirement: A running pipeline is no wait
A session SHALL report a request's pipeline that is still running as CI_POLLING with the request link, never as `outcome=wait`.

#### Scenario: The pipeline is still running
- **WHEN** ABC-42's session finds its request's pipeline still running
- **THEN** it reports CI_POLLING with the request link, and no wait counts toward the `WAIT` stop

### Requirement: A lift re-runs a red deploy
A human's `lift` of a task held at `DEPLOY_CONFLICT` by a red pipeline SHALL run the failed jobs of that deploy commit's pipeline
again. The answer names it.

#### Scenario: A lift on a red deploy
- **WHEN** a human lifts ABC-42, held at `DEPLOY_CONFLICT` by a red pipeline
- **THEN** the failed jobs of the pipeline on its deploy commit run again and the answer names the re-run

### Requirement: A session names a precondition ticket, never builds it
A session whose ticket says another ticket's work comes first SHALL NOT build that work. If that ticket is not started, the session SHALL report
`outcome=question` naming it, and the Master SHALL answer by its tracker status. A deploy that needs another task's deploy,
not yet done, SHALL report IN_PROGRESS with `outcome=wait` naming that ticket and its probe. jagt SHALL add no intake hold.

#### Scenario: A table belongs to an unstarted ticket
- **WHEN** ABC-43's ticket says it needs ABC-42's table and ABC-42 is open and not started
- **THEN** ABC-43's session does not build the table and reports `outcome=question` naming ABC-42

#### Scenario: A deploy needs another deploy
- **WHEN** ABC-43's deploy needs ABC-42's deploy and ABC-42 is not deployed
- **THEN** ABC-43 reports `outcome=wait` naming ABC-42 and its probe, and deploys after it, with no revert and no loop

### Requirement: An environment failure is asked, not stopped
A repeated failure naming the environment SHALL be asked of the human once, with its fix, never set as `UNCHANGED_FAILURE`.
The environment is a database not reset, a service not running, a variable not set or a registry refusing the credential.
No question is added while one stands.

#### Scenario: The stack is not up
- **WHEN** ABC-42's verification fails twice on one tree with `Connection refused: localhost:5432`
- **THEN** the card holds one question naming the failed check and the fix, and no stop is set

#### Scenario: A test fails on its own
- **WHEN** the repeated failure names a failed assertion and no environment fault
- **THEN** the task stops as `UNCHANGED_FAILURE`
