## MODIFIED Requirements

### Requirement: A turn end refuses what it leaves unreported
`turn-end` SHALL refuse once a turn that leaves the agent's move unreported (`Move.endsUnreported`); reported means `update_agent_status` since the
turn began, recorded on the task, so a read call is none and a restart changes nothing. It SHALL also refuse once a turn that changed the tree and
reported nothing (`TurnTree`), at every status but REVERTED, DEPLOY_CONFLICT and DONE.
#### Scenario: A turn ends
- **WHEN** a turn at DEPLOYED ends with the tree changed and nothing reported
- **THEN** the end is refused once, and the second end on the same tree passes
- **WHEN** a turn at DEPLOYED ends with the tree as the last end left it **THEN** the turn ends
- **WHEN** a turn edits and reports, and the next turn at PLAN_PENDING only reads
- **THEN** the next turn ends: every end, reported or sent on, records the tree the next is measured from
- **WHEN** a turn at IN_PROGRESS began, called `list_tasks` and ends, before or after a restart
- **THEN** the end is refused once, asking for `IN_PROGRESS` and then the next step in that same turn
