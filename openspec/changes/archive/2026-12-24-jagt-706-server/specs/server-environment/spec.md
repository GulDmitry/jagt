## ADDED Requirements

### Requirement: A session that stopped working ends at its turn's end on a server
`jagt.server.yml.dist` SHALL set `agent.endIdleAtTurnEnd` to true.
With it true, a session that [`runtime`](../runtime/spec.md) ends once cold SHALL end when its turn has ended, the cache lifetime not awaited.
#### Scenario: A turn ends on a server
- **WHEN** `agent.endIdleAtTurnEnd` is true and a REVIEW_PENDING session's turn has ended
- **THEN** its window is closed and its worktree's processes are reaped
#### Scenario: A turn still runs on a server
- **WHEN** `agent.endIdleAtTurnEnd` is true and a REVIEW_PENDING session's turn still runs
- **THEN** the session is left running
