## MODIFIED Requirements

### Requirement: A verification command reruns clean, and a revert saves first
The session's standing rules SHALL require a verification command to set up and reset its own state.
It SHALL pass twice in a row before the session reports `REVIEW_PENDING`; a manual step goes into the command.
A session SHALL save uncommitted work as a patch, named in `task_notes.md`, before reverting it.
The `context` rules SHALL tell a session that jagt runs the project's verify command at hand-back: its plan names none.
They SHALL tell it to hand back before any push.
#### Scenario: A check passing only after a manual reset, or a revert
- **WHEN** a session's check passed only after a manual database reset **THEN** it puts the reset into the command and runs it twice first
- **WHEN** a session is told to revert its uncommitted remap **THEN** it saves the remap as a patch first
#### Scenario: A plan names no verify command
- **WHEN** ABC-42's session writes its plan **THEN** the plan names no verify command, and `unverified` lists no check jagt ran
