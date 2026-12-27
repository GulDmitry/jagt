## MODIFIED Requirements
### Requirement: A stopped service of the worktree's own setup is the session's to restart
The session's standing rules SHALL make a check failing on a down service or process the worktree's own setup provides the session's to fix.
It SHALL find which by the setup's status command, start it by the setup's start command, find why it stopped, and rerun the check.
It SHALL call the check unrun only after that, naming what it tried; it SHALL NOT stand in a process the setup does not manage.
After its checks it SHALL stop or delete what it started, a service by the setup's stop command.
#### Scenario: A suite dies on a stopped service
- **WHEN** ABC-42's suite died with "connection refused: cache" and the setup's status command lists every service of its file but cache
- **THEN** the session starts it by the setup's start command and reruns the suite, never calling it an environment error or starting a stand-in
- **WHEN** ABC-42's session started a stopped service for its checks, run **THEN** it stops it by the setup's stop command before reporting
- **WHEN** it started a server or wrote a scratch file outside the worktree **THEN** it stops the server and deletes the file before it hands back
