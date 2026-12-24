## MODIFIED Requirements

### Requirement: A request's description is the ledger's
The description SHALL hold the class, its kind, the home, the cause, the items and the replay, all from the ledger and the proof.
A decision record draft says `Replay: none`; a check or a rule names the commits it was proven on.
A branch already holding an open request SHALL be updated and no second request opened.

#### Scenario: The description names the evidence
- **WHEN** a request opens **THEN** its description names the class, the kind, the home and one line per item

#### Scenario: A request is already open
- **WHEN** the branch holds an open request **THEN** the draft is pushed on its tip and no second request opens

#### Scenario: A request cannot be opened
- **WHEN** the project is not configured, has remote none, or the push or the host fails **THEN** one WARN names the class and the cause
- **AND** no event is recorded
- **AND** the next tick tries again

#### Scenario: A draft changes nothing
- **WHEN** the draft equals the base branch and no request is open **THEN** the request is not opened and the cause is named
