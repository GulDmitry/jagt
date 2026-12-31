## MODIFIED Requirements

### Requirement: The dry real-work run asserts each case's end line
`:stand:realWorkRun -Pdry` SHALL fail when the case's record does not hold the case's `dry` line, naming the case and its observed status.
A case without a `dry` line SHALL fail the dry run.
A `dry` line SHALL name a fact that holds whichever of the scripted session's report and the board's write lands first;
the record lists each task's plan gate and the documents the Artifacts tab lists for it.
The stand CI job on compose SHALL run it through `gateStand -Pdry`.

#### Scenario: A role's report is listed
- **WHEN** the scripted session leaves `acceptance-report.md` in its worktree
- **THEN** the record lists it among the task's documents and a case's `dry` line can name it

## ADDED Requirements

### Requirement: An expected-red case is reported, not failed
A case marked `red` with the task that closes it SHALL be reported and not failed when it misses.
When it passes, the run SHALL fail naming the mark to remove.

#### Scenario: An expected-red case misses
- **WHEN** a case marked `red` misses its `dry` line
- **THEN** the record reports it as expected-red naming the task, and the run passes
