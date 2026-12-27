## ADDED Requirements

### Requirement: A task's own change is no request
The ledger of a task's own change SHALL be no request: no listing of requests holds it, so no host is asked for its notes.
#### Scenario: A task's own change is no request
- **WHEN** ABC-42's change and a request were both read **THEN** the listing holds the request alone
- **AND** ABC-42's change still answers read and ship-may-go
