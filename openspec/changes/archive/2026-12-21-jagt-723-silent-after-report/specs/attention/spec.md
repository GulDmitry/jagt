## MODIFIED Requirements

### Requirement: A session silent after its own report is the human's
A session at an agent-owned status whose turn ended, after its own report or not, and whose process runs SHALL be woken first by the chain of
[`cold-prompts`](../cold-prompts/spec.md). It is silent, its card reading NEEDS YOU with one notification per silence, only where that chain ends
or a wake fails (`SessionPhase`, `SilenceAlert`, `PointCatalogue`).

#### Scenario: Silence after a turn
- **WHEN** a session at `IN_PROGRESS` reported, ended its turn and its process runs
- **THEN** it is woken first and the card shows nothing new
- **WHEN** the chain ends in the `SILENT` stop or a wake fails
- **THEN** the card shows NEEDS YOU and exactly one notification is sent
