## ADDED Requirements

### Requirement: Every collected item is kept under a class
The role SHALL keep each collected item in an append-only ledger, one file per class.
A class is the item's source and the first three words of its subject.
An item is kept before its cursor moves; a ledger that cannot be written keeps the cursors.

#### Scenario: An item is classed
- **WHEN** a note's subject is `Wrong file, again and again` **THEN** its class is `review-notes-wrong-file-again`
- **AND** a subject naming `security` or `data` gives the item that kind, any other the kind `other`

#### Scenario: The ledger cannot be kept
- **WHEN** an item cannot be appended to its class's file **THEN** one WARN names the cause and the run ends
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
