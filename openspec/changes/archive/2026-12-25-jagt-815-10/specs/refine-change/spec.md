## ADDED Requirements

### Requirement: A check or a rule is a model's change written as text
A model SHALL write the change for the homes `check` and `rule` as text, with no tool and no write.
The role SHALL write its files only under the paths of the home's `homes` row.
The test the model names SHALL be a class name.
Design: [`roles/refine/design.md`](../../../roles/refine/design.md).

#### Scenario: A file is outside the paths
- **WHEN** the model writes a file outside the home's paths, or one leaving the repository **THEN** the change is unproven and no replay runs
- **AND** a test name that is not a class name is refused the same way

#### Scenario: No replay command is set
- **WHEN** `replay.command` is empty **THEN** the model is not asked and the class stays watching

#### Scenario: No item names a commit
- **WHEN** no item of the class holds a commit **THEN** the model is not asked and the class stays watching

#### Scenario: The model gives no change
- **WHEN** the call fails or says why it could not write one **THEN** the class stays watching with that cause

### Requirement: A change is proven by a replay on a past commit
The role SHALL run `replay.command` with `{test}` set to the named test, on the merge base of the newest item's commit, then on that commit.
The change is proven when the first run is green and the second is red and names the test.
Each word of the command is one argument; a run ends past `replay.timeoutMinutes`.

#### Scenario: The replay command is read
- **WHEN** `refine.yml` holds `replay.command` and `replay.timeoutMinutes` **THEN** the role runs that command and ends it past that many minutes

#### Scenario: A change is proven
- **WHEN** the test is green on the merge base and red on the commit, naming the test **THEN** the change is kept with its cause and both commits

#### Scenario: A change is red on the base
- **WHEN** the named test is red on the merge base **THEN** the change is unproven, naming the exit

#### Scenario: A change is green on the head
- **WHEN** the named test is green on the commit **THEN** the change is unproven

#### Scenario: The red run does not name the test
- **WHEN** the run on the commit is red but its output lacks the test's name **THEN** the change is unproven

### Requirement: An unproven change opens no request
A class whose change is unproven SHALL stay `watching`, with one WARN naming the cause.
The next proposing run tries again.

#### Scenario: An unproven change opens no request
- **WHEN** a check or a rule for a due class is unproven **THEN** no request opens and no event is recorded
