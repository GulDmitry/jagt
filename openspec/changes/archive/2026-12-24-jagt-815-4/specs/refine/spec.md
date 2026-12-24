## MODIFIED Requirements

### Requirement: The role reads the records jagt already writes
The role SHALL also read the red checks, the rated-down review notes and the acceptance failures, each after its own cursor.
It SHALL add no record file and no record format.
The moves record SHALL name the jobs a failed read of the head's checks found failing; no status reads that name.

#### Scenario: Red checks are recorded
- **WHEN** the moves record holds a failed read of the head's checks **THEN** the run collects it with its task
- **AND** a green read, a read not of the head and any other move are not collected

#### Scenario: A red check names its failing jobs
- **WHEN** the head's checks are read failed **THEN** the move names the failed jobs, sorted, or none where the host listed none
- **AND** the collected item's subject leads with those names, so two failing jobs are two classes

#### Scenario: Review notes are recorded
- **WHEN** a human rated a reviewer note down **THEN** the run collects it with its request and reason, or `unknown`
- **AND** a line with no dislike is not collected

#### Scenario: Acceptance failures are recorded
- **WHEN** a checker's result after the cursor is not met or failed **THEN** the run collects it with task, role and ending
- **AND** a check that passed is not collected
