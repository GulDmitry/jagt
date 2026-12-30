## MODIFIED Requirements

### Requirement: The dry real-work run asserts each case's end line
`:stand:realWorkRun -Pdry` SHALL fail when the case's record does not hold the case's `dry` line, naming the case and its observed status.
A case without a `dry` line SHALL fail the dry run.
A case marked `red` with the task that closes it SHALL be reported and not failed when it misses.
When it passes, the run SHALL fail naming the mark to remove.
The stand CI job on compose SHALL run it through `gateStand -Pdry`.

#### Scenario: A dry case misses its end line
- **WHEN** a dry case's record holds no line with its `dry` text
- **THEN** `realWorkRun` exits non-zero naming the case and its observed status

#### Scenario: An expected-red case misses
- **WHEN** a case marked `red` misses its `dry` line
- **THEN** the record reports it as expected-red naming the task, and the run passes

#### Scenario: An expected-red case never opens its task
- **WHEN** a case marked `red` opens no task within the opening wait
- **THEN** the record reports it as expected-red naming the task, and the run passes

#### Scenario: An expected-red case passes
- **WHEN** a case marked `red` holds its `dry` line
- **THEN** `realWorkRun` exits non-zero naming the case and telling to remove the mark

#### Scenario: The stand job runs the dry run
- **WHEN** the stand job runs on compose
- **THEN** its line is `gateStand` with `-Pdry`, and a missed end line turns the job red (`CiWorkflowTest`)
