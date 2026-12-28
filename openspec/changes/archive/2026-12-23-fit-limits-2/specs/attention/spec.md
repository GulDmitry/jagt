## MODIFIED Requirements

### Requirement: Three clocks answer three questions
`statusSince` SHALL be time in this status, restarting on each real transition. `lastActiveTimestamp` is watchdog liveness from any MCP call,
keep-alives included, unseen; window activity MUST never stand in: a question-waiting window repaints every 10-30s. `Round.requestOpenedAt` SHALL
be the `MR <age>` chip: floored at `StandingMoves.relinked`, replaced per review read by the request's creation time, both readers; a read that cannot say
MUST pass 0, `withRequestOpenedAt` keeping the rest.
#### Scenario: A transition, a read that passes 0
- **WHEN** status changes **THEN** `statusSince` restarts
- **WHEN** it lands **THEN** the age stays
