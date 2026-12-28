## MODIFIED Requirements

### Requirement: A request is found by its branch
Where none is recorded, jagt SHALL record the host's open request from a session-shipped project's pushed branch on a hand-back and every 5 minutes.
A pushed hand-back the host holds none for, or cannot be read for, SHALL be refused, naming `reviewRequestUrl` or the failed read.
#### Scenario: A request opened with an MCP tool
- **WHEN** ABC-42's session pushes, opens !3823 with an MCP tool and hands back naming none **THEN** jagt records !3823
- **WHEN** the host holds none from the pushed branch, or cannot be read **THEN** the hand-back is refused; an unread host is named, then repeat
