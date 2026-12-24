## ADDED Requirements

### Requirement: A check or a rule is proposed only where a replay proves it
A model SHALL write the change for the homes `check` and `rule` as text from its prompt alone, with no tool and no write.
The role SHALL write the files only under the paths of the home's `homes` row, and name no test but a class name.
It SHALL run `replay.command`, `{test}` set to the named test, on the merge base of the newest item's commit and the base branch, and on that commit.
The change is proven when the run on the base is green and the run on the commit is red and names the test.

#### Scenario: The replay command is read
- **WHEN** `refine.yml` holds `replay.command` and `replay.timeoutMinutes` **THEN** the role runs that command, each word one argument, and ends it past that many minutes

#### Scenario: A change is proven
- **WHEN** the named test is green on the merge base and red on the commit, its output naming the test **THEN** the change is kept with its root cause and the commits it was proven on

#### Scenario: A change is red on the base
- **WHEN** the named test is red on the merge base **THEN** the change is unproven, naming the exit

#### Scenario: A change is green on the head
- **WHEN** the named test is green on the commit **THEN** the change is unproven

#### Scenario: The red run does not name the test
- **WHEN** the run on the commit is red but its output does not hold the test's name **THEN** the change is unproven

#### Scenario: A file is outside the paths
- **WHEN** the model writes a file outside the home's paths, one leaving the repository, or names a test that is not a class name
- **THEN** the change is unproven and no replay runs

#### Scenario: No replay command is set
- **WHEN** `replay.command` is empty **THEN** the model is not asked and the class stays watching

#### Scenario: No item names a commit
- **WHEN** no item of the class holds a commit **THEN** the model is not asked and the class stays watching

#### Scenario: The model gives no change
- **WHEN** the call fails or names why it could not write one **THEN** the class stays watching with that cause

### Requirement: An unproven change opens no request
A class whose change is unproven SHALL stay `watching`, with one WARN naming the cause; the next proposing run tries again.
The role SHALL propose once per `schedule.intervalHours`, after it collects.

#### Scenario: An unproven change opens no request
- **WHEN** a check or a rule for a due class is unproven **THEN** no request opens and no event is recorded

#### Scenario: Proposals are made once per interval
- **WHEN** the interval has not passed **THEN** no proposal is made and no model is asked

## MODIFIED Requirements

### Requirement: A recurred class is proposed as a decision record draft
Once per interval the role SHALL open one request per proposal whose home is `architecture`.
The branch is `jagt/refine-<class>`, in the project `refine.yml` names.
The branch SHALL hold one file under the home's path: a decision record draft with status proposed, the class's items and no root cause.
The role SHALL then record `proposed` naming the request, and SHALL merge nothing.

#### Scenario: A recurred class is due
- **WHEN** a class recurred after its accepted fix and `project` is configured **THEN** one request opens on its branch
- **AND** the branch holds one draft file
- **AND** the class's newest event is `proposed`, naming the request

#### Scenario: A home has no drafter
- **WHEN** a proposal's home is `skill` or `brief` **THEN** no branch is pushed and no request opens
- **AND** the class stays `watching`

#### Scenario: No project is named for a request
- **WHEN** `project` is empty **THEN** no branch is pushed and no request opens

### Requirement: A request's description is the ledger's
The description SHALL hold the class, its kind, the home, the root cause, the items and the replay, all from the class's ledger entries and its proof.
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
