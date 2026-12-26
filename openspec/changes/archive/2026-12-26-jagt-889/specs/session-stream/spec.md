## ADDED Requirements

### Requirement: A window read answers a Reading
A window's screen, exit tail, command in flight and view SHALL each answer a `Reading`: `Gone` where no window holds the task,
`Unreadable` where one does and cannot be read. No caller SHALL show an unreadable screen as an empty one.
#### Scenario: A window cannot be read
- **WHEN** the window is there and its screen, exit tail, command in flight or view cannot be read
- **THEN** the read answers `Unreadable`, never `Gone`, and the board's screen read is refused rather than shown empty
