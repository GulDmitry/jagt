## ADDED Requirements

### Requirement: A request is found by its branch
Where none is recorded, jagt SHALL record the host's open request from the task's branch, read by name on a hand-back and every 5 minutes.
Where the session ships, a pushed hand-back the host holds none for SHALL be refused, naming `reviewRequestUrl`.
#### Scenario: A request opened with an MCP tool
- **WHEN** ABC-42's session pushes, opens !3823 with an MCP tool and hands back naming none **THEN** jagt records !3823
- **WHEN** the host holds none from the pushed branch **THEN** the hand-back is refused; an unread host lets it land
