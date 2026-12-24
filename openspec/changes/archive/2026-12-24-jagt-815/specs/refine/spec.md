## ADDED Requirements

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

#### Scenario: The interval has not passed
- **WHEN** the last run was less than `schedule.intervalHours` ago **THEN** no source is read and no cursor moves

#### Scenario: New stops are recorded
- **WHEN** `stops.jsonl` holds lines newer than the stops cursor **THEN** the run collects them oldest first and the cursor becomes the newest `at`
- **AND** a line at or before the cursor is not collected again

#### Scenario: A source cannot be read
- **WHEN** a source's file cannot be parsed **THEN** one WARN names the file and the cause, and that source's cursor stays
- **AND** the run's time is kept
