## MODIFIED Requirements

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
