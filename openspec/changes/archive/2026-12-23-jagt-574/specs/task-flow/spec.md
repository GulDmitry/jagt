## MODIFIED Requirements

### Requirement: One table owns the life of a task
`flow/TaskChart` SHALL hold, as one compiler-checked statechart, which statuses allow which action and what each outcome leads to; `flow/FlowRules`
answers from it. Its guard MUST read `flow/capability/Facts`: an open request, a request found merged, a live deploy, and a liveness probe
the projection passes as "no" (a spawn per row).
`TaskReducer` SHALL report every move it applies to `MoveJournal`, which appends it to `records/moves.jsonl`.
#### Scenario: An action is asked
- **WHEN** an action is asked **THEN** `FlowRules` allows or refuses it: `ship` is refused once git found every request of ABC-42 merged, !571 too
#### Scenario: A move is applied
- **WHEN** a move lands on ABC-42, an edge's or a triage, a telling, a thread read or a repo left, with no time
- **THEN** `moves.jsonl` gains one line stamped from the clock, and it reads back as the same move; a task with no alias adds none
- **AND** the journal is a record, read by no status ([0303](../../../docs/decisions/0303-every-applied-move-is-journalled-to-records-moves-jsonl.md))
#### Scenario: A recorded trail replays
- **WHEN** a trail's move gives an outcome its expectation lacks **THEN** the build fails naming the trail and the move (`TaskReducerTrailReplayTest`)
