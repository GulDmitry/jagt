## MODIFIED Requirements

### Requirement: A change is proven by a replay on a past commit
The role SHALL run `replay.command` with `{test}` set to the named test, on the merge base of the newest item's commit, then on that commit.
The change is proven when the first run is green and the second is red and names the test.
Each word of the command is one argument; a run ends past `replay.timeoutMinutes`.

#### Scenario: The replay command is read
- **WHEN** `refine.yml` holds `replay.command` and `replay.timeoutMinutes` **THEN** the role runs that command and ends it past that many minutes

#### Scenario: A change is proven
- **WHEN** the test is green on the base and red on the commit, naming it **THEN** the change is kept with its cause and both commits

#### Scenario: A change is red on the base
- **WHEN** the named test is red on the merge base **THEN** the change is unproven, naming the exit

#### Scenario: A change is green on the head
- **WHEN** the named test is green on the commit **THEN** the change is unproven

#### Scenario: The red run does not name the test
- **WHEN** the run on the commit is red but its output lacks the test's name **THEN** the change is unproven
