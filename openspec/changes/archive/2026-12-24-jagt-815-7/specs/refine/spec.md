## ADDED Requirements

### Requirement: A recurred class is proposed as a decision record draft
Each tick the role SHALL open one request per proposal whose home is `architecture`.
The branch is `jagt/refine-<class>`, in the project `refine.yml` names.
The branch SHALL hold one file under the home's path: a decision record draft with status proposed, the class's items and no root cause.
The role SHALL then record `proposed` naming the request, and SHALL merge nothing.

#### Scenario: A recurred class is due
- **WHEN** a class recurred after its accepted fix and `project` is configured **THEN** one request opens on its branch
- **AND** the branch holds one draft file
- **AND** the class's newest event is `proposed`, naming the request

#### Scenario: A home has no drafter
- **WHEN** a proposal's home is `check`, `rule`, `skill` or `brief` **THEN** no branch is pushed and no request opens
- **AND** the class stays `watching`

#### Scenario: No project is named for a request
- **WHEN** `project` is empty **THEN** no branch is pushed and no request opens

### Requirement: A request's description is the ledger's
The description SHALL hold the class, its kind, the home, the items and `Replay: none`, all from the class's ledger entries.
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
