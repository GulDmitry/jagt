## MODIFIED Requirements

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
