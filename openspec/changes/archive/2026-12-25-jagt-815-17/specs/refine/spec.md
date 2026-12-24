## MODIFIED Requirements

### Requirement: The role reads the records jagt already writes
The role SHALL also read the red checks, the review notes that did not stand, the acceptance failures
and the Master's undone verdicts.
Each source SHALL have its own cursor.
It SHALL add no record file and no record format.
The moves record SHALL name the jobs a failed read of the head's checks found failing; no status reads that name.
A collected red check SHALL keep the commit its read named, in its ledger entry.

#### Scenario: Red checks are recorded
- **WHEN** the moves record holds a failed read of the head's checks **THEN** the run collects it with its task
- **AND** a green read, a read not of the head and any other move are not collected

#### Scenario: A red check names its failing jobs
- **WHEN** the head's checks are read failed **THEN** the move names the failed jobs, sorted, or none where the host listed none
- **AND** the collected item's subject leads with those names, so two failing jobs are two classes

#### Scenario: A red check keeps its head commit
- **WHEN** a failed read of the head's checks is collected **THEN** the item and its ledger entry carry the commit the read named
- **AND** an entry kept before the commit was carried reads back with a blank one

#### Scenario: Review notes are recorded
- **WHEN** a human rated a reviewer note down **THEN** the run collects it with its request and reason, or `unknown`
- **AND** a line with no dislike and no unfixed resolution is not collected

#### Scenario: Unfixed findings are recorded
- **WHEN** a reviewer note was answered no change or left a question **THEN** the run collects it with its request and resolution
- **AND** a note fixed, a reply and a note with no resolution are not collected

#### Scenario: Acceptance failures are recorded
- **WHEN** a checker's result after the cursor is not met or failed **THEN** the run collects it with task, role and ending
- **AND** a check that passed is not collected

#### Scenario: Master disagreements are recorded
- **WHEN** a task finished after the cursor was reverted after a pass, or deployed after a fail **THEN** the run collects it with its task
- **AND** a task the Master passed and nobody undid, or one it asked about, is not collected
