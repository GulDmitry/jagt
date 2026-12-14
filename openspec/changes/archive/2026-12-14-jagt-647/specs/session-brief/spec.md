## ADDED Requirements

### Requirement: A stopped service of the worktree's own setup is the session's to restart
The session's standing rules SHALL make a check failing because a service or process the worktree's own setup provides is down the session's to fix.
It SHALL find which by the setup's status command, start it by the setup's start command, find why it stopped, and run the check again.
It SHALL call the check unrun only after that, naming what it tried, and SHALL NOT stand in a process the setup does not manage.
After its checks it SHALL stop what it started for them, by the setup's stop command.

#### Scenario: A suite dies on a stopped service
- **WHEN** ABC-42's suite died with "connection refused: cache" and the setup's status command lists every service of its file but cache
- **THEN** the session starts it by the setup's start command and reruns the suite, never calling it an environment error or starting a stand-in

#### Scenario: Checks are over
- **WHEN** ABC-42's session started a stopped service for its checks and they have run
- **THEN** it stops that service by the setup's stop command before reporting
