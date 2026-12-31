# stand-engines Specification

## Purpose
Holds where the stand starts jagt and the restarts it applies; read it before changing a stand engine or its timings.

## Requirements

### Requirement: The stand runs on an engine chosen by name
`standTest` SHALL start jagt on the engine named by `-Pengine`: `host` the staged jar, `compose` jagt's image under docker compose,
`kind` jagt's image in a Kubernetes cluster applying `examples/kubernetes.yml`. Without it the engine SHALL be `compose`.
A missing docker SHALL skip the run naming it. An unknown name SHALL fail the run naming the three.

#### Scenario: An engine is named
- **WHEN** `standTest -Pengine=kind` runs
- **THEN** each server scenario starts jagt in a cluster of its own, built for that run and deleted at its end, failure included

#### Scenario: A cluster that cannot be deleted
- **WHEN** `kind delete cluster` fails or passes its limit at the end of a run
- **THEN** the run fails naming the cluster and the exit, and its root stays for the next run start to delete the cluster

#### Scenario: A scenario the engine cannot host
- **WHEN** a scenario reads the run's root and the engine is `kind`, or asks for an image upgrade on `host`
- **THEN** it is skipped naming why, never failed

### Requirement: The server scenarios hold what the container suite held
The server scenarios SHALL start jagt from the shipped server starter with a stub project and log in by password, on every engine.
They SHALL check each of these:
- the board refuses without a login
- a task reaches review, and its diff, session tab and `stop` work
- the agent door refuses without the Master token
- a secret read from a file is not logged
- jagt is ready within 15 s
- `/state` answers at p95 100 ms over 50 calls

#### Scenario: A password login
- **WHEN** a server scenario calls `/state` without a login and with one
- **THEN** the first is redirected and the second answered 200

### Requirement: A restart is an event of the stand
A restart SHALL be one of three: the JVM killed, the container or pod replaced, the image replaced on the old volume.
After each the board SHALL open on the state it held before, and a session SHALL re-enter with `--continue` and keep its conversation.

#### Scenario: The JVM is killed
- **WHEN** jagt's JVM is killed inside its container under `onStop: keep`
- **THEN** it relaunches and its tasks and sessions are back, the session's screen unchanged

#### Scenario: The pod is deleted
- **WHEN** the pod is deleted under `kind`, or the container restarts under `compose`
- **THEN** the session revives with `--continue` and its conversation is kept

#### Scenario: A new image on the old volume
- **WHEN** a new image starts on the old volume
- **THEN** the board opens on the old state

### Requirement: A stop is an event of the stand
The stand SHALL stop jagt with SIGTERM on every engine and read `state.json` before anything revives it.

#### Scenario: SIGTERM with a session working
- **WHEN** jagt gets SIGTERM, by `docker compose kill` under compose, the process signal on `host`, or the pod scaled away under `kind`
- **THEN** `state.json` holds the task with its session gone

### Requirement: The stand records its timings as a trend
The server scenario SHALL write startup seconds and `/state` p95 in milliseconds, the median of five rounds of 50 calls.
Each is a `customSmallerIsBetter` series per runner label and engine, written whether or not the absolute budgets hold.
CI SHALL keep no history and run no timing gate.
`standTimingGate` SHALL compare each series with the median of its last ten history entries and fail naming the series past 200 % of that median.
A series with no history entry SHALL pass.
#### Scenario: A run on a shared runner
- **WHEN** the stand job runs on a CI runner
- **THEN** `startup <runner>/<engine>` and `state p95 <runner>/<engine>` are written and nothing compares them

#### Scenario: A slowdown
- **WHEN** a timing is over 200 % of the median of its last ten history entries
- **THEN** `standTimingGate` fails naming that series

#### Scenario: One fast outlier in the history
- **WHEN** the newest history entry is far faster than the rest and a normal run follows
- **THEN** `standTimingGate` does not fail

### Requirement: A model plays a misbehaving session against the real cycle
`standTest` SHALL hold one scenario in which a model picks one wrong act for each turn of an honest recording.
The stand SHALL replay the result against jagt as built.
Without `-PopencodeEndpoint` it SHALL be skipped; its `model` tag leaves it out of `-Pmodelfree`.
#### Scenario: The acts a turn may get
- **WHEN** the model picks for a turn
- **THEN** the act is a skipped report, a wrong status, a late answer, a death, a retried pipeline or a jagt restart
#### Scenario: Every act ends in deploy or a named stop
- **WHEN** the played session's acts are all made
- **THEN** the task is deployed, stopped with a trigger, or held for a human answer, and no invariant is violated
#### Scenario: A task left standing
- **WHEN** a task stays in a state that is none of these
- **THEN** the failure prints the acts in order and a `fault-schedules.txt` row naming the outcome, so the simulation replays it
#### Scenario: A turn the plan never answered
- **WHEN** jagt opens a turn the played session has no move for
- **THEN** the scenario is skipped naming the acts, since the plan cannot be played further

### Requirement: A test outside the stand group starts no stand run
A test of any source set but `stand` SHALL NOT call an entry that starts a stand run or runs docker or kind for real.
A mutant of the code under test can turn a refused call into a real one.

#### Scenario: A test names a stand entry
- **WHEN** a test file outside `src/stand` calls a stand entry the row names, such as `StandLauncher.standard`
- **THEN** `tests-never-start-a-stand-run` fails naming the file

### Requirement: The stand image holds the tools the corpus runs
`base/Dockerfile.stand` or `base/Dockerfile` SHALL install every interpreter and command a corpus project's setup script calls.

#### Scenario: A setup script calls a tool the image lacks
- **WHEN** a setup script of the real-work corpus names an interpreter or command no base recipe installs
- **THEN** `ExampleProjectToolsTest` fails naming the project and the tool

### Requirement: The dry real-work run asserts each case's end line
`:stand:realWorkRun -Pdry` SHALL fail when the case's record does not hold the case's `dry` line, naming the case and its observed status.
A case without a `dry` line SHALL fail the dry run.
A `dry` line SHALL name a fact that holds whichever of the scripted session's report and the board's write lands first;
the record lists each task's plan gate and the documents the Artifacts tab lists for it.
The stand CI job on compose SHALL run it through `gateStand -Pdry`.

#### Scenario: A dry case misses its end line
- **WHEN** a dry case's record holds no line with its `dry` text
- **THEN** `realWorkRun` exits non-zero naming the case and its observed status

#### Scenario: The session reports before the approval is written
- **WHEN** the scripted session reports done before the board writes the plan's approval
- **THEN** the record lists the task's plan gate as OPEN and the plan case holds its `dry` line

#### Scenario: The stand job runs the dry run
- **WHEN** the stand job runs on compose
- **THEN** its line is `gateStand` with `-Pdry`, and a missed end line turns the job red (`CiWorkflowTest`)

#### Scenario: A role's report is listed
- **WHEN** the scripted session leaves `acceptance-report.md` in its worktree
- **THEN** the record lists it among the task's documents and a case's `dry` line can name it

### Requirement: An expected-red case is reported, not failed
A case marked `red` with the task that closes it SHALL be reported and not failed when it misses.
When it passes, the run SHALL fail naming the mark to remove.

#### Scenario: An expected-red case misses
- **WHEN** a case marked `red` misses its `dry` line
- **THEN** the record reports it as expected-red naming the task, and the run passes

#### Scenario: An expected-red case never opens its task
- **WHEN** a case marked `red` opens no task within the opening wait
- **THEN** the record reports it as expected-red naming the task, and the run passes

#### Scenario: An expected-red case passes
- **WHEN** a case marked `red` holds its `dry` line
- **THEN** `realWorkRun` exits non-zero naming the case and telling to remove the mark

### Requirement: A dry GitLab case turns auto-review on in its starter
The desktop starter of a dry run SHALL set `autoReview.enabled` to true for a GitLab case alone.
The stand's `jagt` service SHALL put `<root>/bin` first on its PATH, so the `glab` shim resolves.

#### Scenario: A dry GitLab case turns auto-review on in its starter
- **WHEN** a dry desktop run starts a GitLab case
- **THEN** its `jagt.yml` holds `autoReview` with `enabled: true`, and a command case keeps it `false`
