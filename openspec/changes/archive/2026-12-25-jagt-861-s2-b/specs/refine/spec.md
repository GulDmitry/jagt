## MODIFIED Requirements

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
- **WHEN** a source's file holds one line that is not valid JSON among valid ones **THEN** the valid lines are collected and one WARN names the file and the count

### Requirement: A class with an open request is not proposed again
The ledger SHALL keep, per class, the events `proposed`, `accepted`, `rejected`, `removal`, `removed` and `kept`.
The newest is the class's standing, none is `watching`.
A class whose newest event is `proposed` or `removal` SHALL NOT be proposed again.

#### Scenario: A request is open
- **WHEN** a class past the threshold has a `proposed` event as its newest **THEN** no proposal is made for it

#### Scenario: A removal is requested
- **WHEN** a class past the threshold has a `removal` event as its newest **THEN** no proposal is made for it
