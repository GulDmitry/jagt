## ADDED Requirements

### Requirement: A board a test starts ends with its starter
A board a test starts as a copy SHALL end when the process that started it ends, killed or not.

#### Scenario: A process a test starts ends with its starter
- **WHEN** the test JVM that started a board is killed or ends
- **THEN** the board's process ends (`CopyStartLifetimeTest`)
