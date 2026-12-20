## ADDED Requirements

### Requirement: Silence recovery relays the notes' next step
Where silence recovery restarts a session that has no untaken review round, jagt SHALL relay the `Next:` line of `task_notes.md` on the
running or re-entered session, replacing the context file; it never relays the stale context with a fresh start. A relay identical to the
previous one is not sent twice (`SilentTurnRelay`, `StepRelay`). A notes file with no `Next:` line, or a task with an untaken round, keeps the
restart on a fresh session below the pending instruction.

#### Scenario: Context already applied
- **WHEN** silence recovery opens a turn after a progress report and `task_context.md` holds an answer the session already applied
- **THEN** the `Next:` step of the notes is relayed on the running or re-entered session, the context file now holding it

#### Scenario: The same relay again
- **WHEN** the next silent turn finds the same `Next:` step as the last relay
- **THEN** nothing is sent

#### Scenario: No next step
- **WHEN** the notes hold no `Next:` line
- **THEN** the restart is the fresh session it was
