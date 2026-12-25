# refine Specification

## Purpose

Holds the refine role: the scheduled job collecting what the records say; read it before changing its sources, cursors or settings.

## Requirements

### Requirement: The refine role is a job that is off unless turned on
The refine role SHALL be a job with no region, off unless `roles.refine.enabled` is `true`. It SHALL open no task and show nothing on the board.
Design: [`roles/refine/design.md`](../../../roles/refine/design.md).

#### Scenario: The role is off
- **WHEN** `roles.refine.enabled` is not `true` **THEN** nothing is read, no cursor moves and no failure is shown

### Requirement: The role's settings are a file over its dist
The settings SHALL be `roles/refine/refine.yml` over `refine.yml.dist`; a value that is not a positive number leaves its default.

#### Scenario: A value that is not a positive number
- **WHEN** `threshold.requests` is `0` **THEN** it stays 3

#### Scenario: A file of settings cannot be parsed
- **WHEN** `refine.yml` is not valid YAML **THEN** one WARN names the file and its values stay at the default

### Requirement: The role collects what the records say once per interval
Once per `schedule.intervalHours` (default 24) the role SHALL read every item its sources recorded after each source's cursor.
It SHALL then move each cursor to the newest item read.
A line that is not valid JSON SHALL be skipped and counted in one WARN, never ending the source.

#### Scenario: The interval has not passed
- **WHEN** the last run was less than `schedule.intervalHours` ago **THEN** no source is read and no cursor moves

#### Scenario: New stops are recorded
- **WHEN** `stops.jsonl` holds lines newer than the stops cursor **THEN** the run collects them oldest first and the cursor becomes the newest `at`
- **AND** a line at or before the cursor is not collected again

#### Scenario: A source cannot be read
- **WHEN** a source's file cannot be read **THEN** one WARN names the file and the cause, and that source's cursor stays
- **AND** the run's time is kept

#### Scenario: A malformed line is skipped
- **WHEN** a source's file holds one invalid JSON line among valid ones
- **THEN** the valid lines are collected and one WARN names the file and the count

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

### Requirement: Every collected item is kept under a class
The role SHALL keep each collected item in an append-only ledger, one file per class.
A class is the item's source and the first three words of its subject.
An item is kept before its cursor moves; a ledger that cannot be written keeps the cursors.

#### Scenario: An item is classed
- **WHEN** a note's subject is `Wrong file, again and again` **THEN** its class is `review-notes-wrong-file-again`
- **AND** a subject naming `security` or `data` gives the item that kind, any other the kind `other`

#### Scenario: The ledger cannot be kept
- **WHEN** an item cannot be appended to its class's file **THEN** the run ends with the job's failure naming the cause
- **AND** no cursor moves, so the items are read again next tick

### Requirement: A class past the threshold is a cluster with a home
A class SHALL be a cluster when `threshold.requests` different tasks recorded it inside `threshold.days`.
A class of the kind `security` or `data` SHALL be a cluster at once and come first.
A cluster's home SHALL be the first of check, rule, skill and brief that `homes` holds a row for.
The role SHALL name at most `maxProposalsPerRun` proposals per tick.

#### Scenario: A class recurs
- **WHEN** three different tasks recorded one class in 30 days **THEN** it is a cluster
- **AND** two tasks, one task three times or items older than the window do not make one

#### Scenario: A security class is urgent
- **WHEN** one item names `security` **THEN** its class is a cluster before any other

#### Scenario: A home is chosen
- **WHEN** `homes` has rows for brief and rule only **THEN** the cluster's home is rule

#### Scenario: No home has a row
- **WHEN** `homes` holds no row with a path **THEN** the cluster gets no proposal

### Requirement: A class with an open request is not proposed again
The ledger SHALL keep, per class, the events `proposed`, `accepted`, `rejected`, `removal`, `removed` and `kept`.
The newest is the class's standing, none is `watching`.
A class whose newest event is `proposed` or `removal` SHALL NOT be proposed again.

#### Scenario: A request is open
- **WHEN** a class past the threshold has a `proposed` event as its newest **THEN** no proposal is made for it

#### Scenario: A removal is requested
- **WHEN** a class past the threshold has a `removal` event as its newest **THEN** no proposal is made for it

### Requirement: A fix that does not hold goes to architecture
A class whose newest event is `accepted` SHALL NOT be proposed until an item arrives after it.
Then it SHALL be a cluster by the usual threshold, counting only items after the fix.
Its home SHALL be `architecture`, a decision record draft, where `homes` has a row for it.

#### Scenario: A fix is accepted
- **WHEN** a class's newest event is `accepted` and no item came after it **THEN** no proposal is made for it

#### Scenario: A fix does not hold
- **WHEN** three tasks recorded the class after its accepted fix **THEN** it is a cluster marked recurred
- **AND** its home is `architecture`, and items before the fix do not count

### Requirement: A rejected proposal needs twice the evidence
A class whose newest event is `rejected` SHALL be a cluster again only past twice `threshold.requests` over the items after the rejection.

#### Scenario: A proposal is rejected
- **WHEN** a class's newest event is `rejected` and three tasks recorded it since **THEN** no proposal is made
- **AND** six tasks since the rejection make it a cluster again

### Requirement: An accepted fix no item matches is named for removal
The role SHALL name each accepted fix older than `unmatchedDays` that no item matched inside those days, with the request that made it.
A fix whose removal is requested SHALL NOT be named again.
After a removed fix, items SHALL cluster as for a new class; after a kept fix, as after an accepted one.

#### Scenario: An accepted fix matches nothing
- **WHEN** a fix was accepted 200 days ago and no item of its class came in 180 days **THEN** its request is named for removal
- **AND** a fix accepted 20 days ago, or one with an item 10 days ago, is not

#### Scenario: A removal is settled
- **WHEN** a class's newest event is `removed` and three tasks recorded it since **THEN** it is a cluster not marked recurred
- **AND** with `kept` it is a cluster marked recurred, and with either no removal is named again

### Requirement: A finished task names the versions it ran under
`done` SHALL stamp the finished row with the digest of each role's brief in force, by role id.
It SHALL stamp the model of the Master too, absent where it inherits the CLI's.
A row written before stamps SHALL read as unstamped. The stamp spends no tokens.
`stats` SHALL count the Master's verdicts per brief digest and model: judged, passed, passed then reverted, failed then deployed.
#### Scenario: A finished task names its briefs
- **WHEN** `done` retires ABC-42 while `roles/master/brief.md` is in force and the Master's model is `opus`
- **THEN** its row holds the digest of each role's brief and `masterModel` `opus`
- **AND** a row written before stamps reads as unstamped
#### Scenario: Stats groups Master verdicts by version
- **WHEN** finished tasks ran under two master briefs, and one has no stamp
- **THEN** `stats` lists each brief digest and model with its counts, and `unstamped` for the row with none
- **AND** it lists nothing where no finished task was judged

### Requirement: A disagreement names the brief it ran under
A collected Master disagreement SHALL end its subject with the master brief digest of its row, so a class stays one class across versions.
A row with no stamp adds nothing.
#### Scenario: A disagreement names the brief it ran under
- **WHEN** a task passed under master brief `3f2a9c1b0d4e` and was reverted
- **THEN** the item's subject reads `passed then reverted (master brief 3f2a9c1b0d4e)`
