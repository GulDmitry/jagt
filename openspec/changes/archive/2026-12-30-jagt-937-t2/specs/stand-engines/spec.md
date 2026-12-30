## MODIFIED Requirements

### Requirement: The dry real-work run asserts each case's end line
`:stand:realWorkRun -Pdry` SHALL fail when the case's record does not hold the case's `dry` line, naming the case and its observed status.
A case without a `dry` line SHALL fail the dry run.
A `dry` line SHALL name a fact that holds whichever of the scripted session's report and the board's write lands first; the record lists each task's plan gate.
A case marked `red` with the task that closes it SHALL be reported and not failed when it misses.
When it passes, the run SHALL fail naming the mark to remove.
The stand CI job on compose SHALL run it through `gateStand -Pdry`.

#### Scenario: A dry case misses its end line
- **WHEN** a dry case's record holds no line with its `dry` text
- **THEN** `realWorkRun` exits non-zero naming the case and its observed status

#### Scenario: The session reports before the approval is written
- **WHEN** the scripted session reports done before the board writes the plan's approval
- **THEN** the record lists the task's plan gate as OPEN and the plan case holds its `dry` line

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
