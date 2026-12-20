## ADDED Requirements

### Requirement: A turn end after a progress report is sent back once
A turn that ends at `IN_PROGRESS` with a plain report made since the turn began and no tool running SHALL be sent back once
(`TurnEndVerdicts`) to go on or to report a hand-back status. A turn the refusal sent on ends: the same turn end is never refused twice in a row.
A report that asks, waits or reports no changes is a report the turn may end on.

#### Scenario: A progress report and a turn end
- **WHEN** a session reports `IN_PROGRESS` with outcome `progress` and ends its turn with no tool running
- **THEN** the turn end is refused once, telling it to go on or to report a hand-back status

#### Scenario: The refusal sent the turn on
- **WHEN** the turn the refusal sent on ends at `IN_PROGRESS` with the same report
- **THEN** it ends, nothing is refused

#### Scenario: A report that asks
- **WHEN** a session reports `IN_PROGRESS` with outcome `question` and ends its turn
- **THEN** the turn end is not refused

### Requirement: A session silent after its own report is the human's
A session at an agent-owned status whose turn ended after its own report, and which stays silent past `watchdog.staleAfter`, SHALL be
silent, not wakeable: its card reads NEEDS YOU and one notification is sent per silence (`SessionPhase`, `SilenceAlert`, `PointCatalogue`).
A session whose turn ended with no report stays wakeable first.

#### Scenario: Silence after a progress report
- **WHEN** a session at `IN_PROGRESS` reported, ended its turn and nothing moved past `watchdog.staleAfter`
- **THEN** the card shows NEEDS YOU and exactly one notification is sent

#### Scenario: Silence after a turn with no report
- **WHEN** a session at `IN_PROGRESS` ended its turn with no report and its process runs
- **THEN** it is woken first and the human is told only where the wake fails
