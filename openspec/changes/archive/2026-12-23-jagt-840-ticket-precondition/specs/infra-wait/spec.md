## ADDED Requirements

### Requirement: A session names a precondition ticket, never builds it
A session whose ticket says another ticket's work comes first SHALL NOT build that work. If that ticket is not started, the session SHALL report
`outcome=question` naming it, and the Master SHALL answer by its tracker status. A deploy that needs another task's deploy,
not yet done, SHALL report IN_PROGRESS with `outcome=wait` naming that ticket and its probe. jagt SHALL add no intake hold.

#### Scenario: A table belongs to an unstarted ticket
- **WHEN** ABC-43's ticket says it needs ABC-42's table and ABC-42 is open and not started
- **THEN** ABC-43's session does not build the table and reports `outcome=question` naming ABC-42

#### Scenario: A deploy needs another deploy
- **WHEN** ABC-43's deploy needs ABC-42's deploy and ABC-42 is not deployed
- **THEN** ABC-43 reports `outcome=wait` naming ABC-42 and its probe, and deploys after it, with no revert and no loop
