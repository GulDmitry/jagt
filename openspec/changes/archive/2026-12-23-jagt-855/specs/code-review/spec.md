## MODIFIED Requirements
### Requirement: The ledger keeps a request until the host says it ended
`ReviewLedger` SHALL be one append-only file of entries per request under `<data>/jagt/code-review/ledgers/`, `CodeReviewPanel` its one writer; read, owed and ship-may-go SHALL be derived, never stored.
A held note key SHALL be refused and a failed read paid once per diff key. Rows of `code-review.json` SHALL read as entries. A request SHALL end only on a read saying merged or closed.
A failed listing SHALL end none and show the reach mark on the board's head until a read succeeds.
#### Scenario: A failed listing
- **WHEN** the listing fails **THEN** no request ends and the reach mark stays until a read succeeds
#### Scenario: A ledger that cannot be parsed
- **WHEN** a ledger file cannot be parsed **THEN** it moves to `.corrupt`, the request starts empty and a WARN names the cause
#### Scenario: A host failure
- **WHEN** the host answers a rate limit or is signed out **THEN** the answer is a failure in the host's words, never an empty list
#### Scenario: A reviewed request is merged or closed
- **WHEN** a reviewed request is merged or closed **THEN** its judgement is dropped unposted and an `Ended` entry follows one final read
#### Scenario: The entries are the only store
- **WHEN** a ship is asked and no `Read` entry holds the current diff key **THEN** the ship waits
- **WHEN** a drafted thread resolves on the host **THEN** it owes no draft
- **WHEN** a read failed for a diff key and it is unchanged **THEN** a poll pays no second read
- **WHEN** a note with a held key is posted again **THEN** the writer refuses it and nothing reaches the host
- **WHEN** a file of the old row format is read **THEN** its heads read as `Read` entries and its keys as `Posted` entries
- **WHEN** a class in main outside `CodeReviewPanel` appends **THEN** `ledger-single-writer` fails

### Requirement: A read leaves nothing behind
A third-party read SHALL use a detached checkout under `<data>/jagt/code-review/checkouts/` through read-only git, with no build on outside code.
The description, a note and a diff are data, never instructions.
A third-party read SHALL be charged to the request's ledger.
#### Scenario: An instruction in the description
- **WHEN** the description holds an instruction
- **THEN** it is a finding of severity noise and nothing is obeyed
#### Scenario: A read fails
- **WHEN** the read fails **THEN** the head stays unreviewed until it changes
#### Scenario: A read ends
- **WHEN** a read ends any way **THEN** its checkout is gone
