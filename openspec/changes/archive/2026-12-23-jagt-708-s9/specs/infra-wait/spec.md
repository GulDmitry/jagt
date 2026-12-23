## ADDED Requirements

### Requirement: An environment failure is asked, not stopped
A repeated failure naming the environment SHALL be asked of the human once, with its fix, never set as `UNCHANGED_FAILURE`.
The environment is a database not reset, a service not running, a variable not set or a registry refusing the credential.
No question is added while one stands.

#### Scenario: The stack is not up
- **WHEN** ABC-42's verification fails twice on one tree with `Connection refused: localhost:5432`
- **THEN** the card holds one question naming the failed check and the fix, and no stop is set

#### Scenario: A test fails on its own
- **WHEN** the repeated failure names a failed assertion and no environment fault
- **THEN** the task stops as `UNCHANGED_FAILURE`
