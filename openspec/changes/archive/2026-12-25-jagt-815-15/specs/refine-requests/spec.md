## MODIFIED Requirements

### Requirement: A request's description is the ledger's
The description SHALL hold the class, its kind, the home, the cause, the items and the replay, all from the ledger and the proof.
A decision record draft says `Replay: none`; a check or a rule names the commits it was proven on.
A class rejected before SHALL name the human's reason.
A branch already holding an open request SHALL be updated and no second request opened.

#### Scenario: The description names the evidence
- **WHEN** a request opens **THEN** its description names the class, the kind, the home and one line per item

#### Scenario: The description names the rejection
- **WHEN** a request opens for a class whose newest event is `rejected` with a reason **THEN** its description holds `Rejected before:` and the reason

#### Scenario: A request is already open
- **WHEN** the branch holds an open request **THEN** the draft is pushed on its tip and no second request opens

#### Scenario: A request cannot be opened
- **WHEN** the project is not configured, has remote none, or the push or the host fails **THEN** one WARN names the class and the cause
- **AND** no event is recorded
- **AND** the next tick tries again

#### Scenario: A draft changes nothing
- **WHEN** the draft equals the base branch and no request is open **THEN** the request is not opened and the cause is named

### Requirement: A request's fate is the host's word
Each tick the role SHALL read the request of every class whose newest event is `proposed` or `removal`.
Merged records `accepted` or `removed`; closed unmerged records `rejected` or `kept`, with the newest note a person wrote as its reason, one line cut at 300 characters.
Each event names the request.
An open request, or one the host could not be read for, SHALL record nothing and be read again next tick.

#### Scenario: A request is merged
- **WHEN** the host says a proposed request is merged **THEN** the class's newest event is `accepted`, naming the request

#### Scenario: A request is closed unmerged
- **WHEN** the host says a proposed request is closed **THEN** the class's newest event is `rejected`, naming the request
- **AND** it keeps the person's newest note as the reason, blank where no person wrote one

#### Scenario: A removal is merged
- **WHEN** the host says a removal request is merged **THEN** the class's newest event is `removed`, naming the request

#### Scenario: A removal is closed unmerged
- **WHEN** the host says a removal request is closed **THEN** the class's newest event is `kept`, naming the request

#### Scenario: A request is still open
- **WHEN** the host says a proposed or removal request is open **THEN** no event is recorded

#### Scenario: The host cannot be read
- **WHEN** the read of a request fails **THEN** one WARN names the class and the cause, and no event is recorded

#### Scenario: The notes cannot be read
- **WHEN** a request is closed and the read of its notes fails **THEN** one WARN names the class and the cause, and no event is recorded

#### Scenario: A settled class is not read again
- **WHEN** a class's newest event is `accepted`, `rejected`, `removed` or `kept` **THEN** the host is not asked about it

#### Scenario: No project is named
- **WHEN** `project` is empty **THEN** the host is not asked about any request
