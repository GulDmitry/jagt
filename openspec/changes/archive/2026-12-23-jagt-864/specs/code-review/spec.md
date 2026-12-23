## MODIFIED Requirements
### Requirement: The ledger keeps a request until the host says it ended
`ReviewLedger` SHALL be one append-only file of entries per request under `<data>/jagt/code-review/ledgers/`,
`CodeReviewPanel` its one writer; read, owed and ship-may-go SHALL be derived, never stored.
A held note key SHALL be refused and a failed read paid once per diff key. Rows of `code-review.json` SHALL read as entries.
A request SHALL end only on a read saying merged or closed.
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
### Requirement: The code reviewer reads a request's change once per head
The code reviewer SHALL read the diff, tests and description of a request no task holds once per new head. The role is on by default.
It SHALL be a job with no region: it opens no task, moves none and shows nothing on the board. Its review SHALL gate no move.
A request by the acting account itself SHALL be skipped. Design: [`roles/code-reviewer/design.md`](../../../roles/code-reviewer/design.md).
#### Scenario: A jagt task's request gets a new head
- **WHEN** ABC-42's request gets a new head
- **THEN** nothing is posted on it: its tree was read before the push, as C3 says
#### Scenario: A request no task holds, or of the acting account
- **WHEN** the host names a request no task holds
- **THEN** one ledger row is written and no task opens
- **WHEN** the acting account itself authored the request **THEN** it is skipped
#### Scenario: The role is off or the host is none
- **WHEN** `roles.code-reviewer.enabled` is `false` or the code host is none
- **THEN** nothing is listed, read or posted, and no failure is shown
