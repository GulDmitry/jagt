## MODIFIED Requirements

### Requirement: A lost reach is nobody's move
A failure of jagt's own reach of a seam SHALL NOT make a card a problem, a badge or an interruption, nor stop a task;
the header says it once. Each seam's port SHALL state whether the cycle needs it. While a needed seam (code host, agent)
stands lost, every step needing it SHALL be held: ship, sweep and deploy are not relayed for that host, and the card
says it waits. Any other seam only shows the mark. A task's own failed work still stops its card.
#### Scenario: Two deploys, one signed-out CLI
- **WHEN** one signed-out code-host CLI leaves ABC-42 and ABC-43 unread
- **THEN** neither card wears a badge or a stop
#### Scenario: A held ship, sweep or deploy
- **WHEN** a code host's lost reach stands and ship, sweep or deploy is due on that host
- **THEN** the step is not relayed and the card says it waits on the reach
#### Scenario: A held step runs once its seam is read again
- **WHEN** a read through the code host succeeds while its lost reach holds a ship, sweep or deploy
- **THEN** the mark clears and the held step is relayed on its next attempt, with no restart
#### Scenario: A lone held ship clears without another read
- **WHEN** a needed code-host reach stands, a ship holds on it and no other read goes through that host
- **THEN** a background read of the host's CLI sign-in state runs every minute
- **AND** the mark clears on its first success and the ship runs on its next attempt
- **AND** no such read runs while no needed code-host reach stands, and a failed one keeps the mark
#### Scenario: A rejected registry token in a verify probe
- **WHEN** a verify probe fails on a line that fetches from a package registry and says 401 or 403, twice on an unchanged tree
- **THEN** the check is listed unverified and the task is not stopped
#### Scenario: A test output mentioning 403
- **WHEN** a verify command fails on a test assertion line saying 403 and no line fetches from a registry
- **THEN** the failure is relayed as the tree's own
#### Scenario: One repository's rejection hides no other repository's failure
- **WHEN** one repository's verify fails on a rejected registry credential and another's on a test
- **THEN** the first is listed unverified and the second is relayed as a failure
#### Scenario: The auto-review poll's credential is rejected
- **WHEN** the auto-review poll's read fails on a rejected credential
- **THEN** the mark names that seam and every card it holds says it waits on the reach, on the first failed read
#### Scenario: The credential is renewed
- **WHEN** the poll reads again after the credential is renewed
- **THEN** the mark clears and the held rounds are read, with no restart
