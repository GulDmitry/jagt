## MODIFIED Requirements

### Requirement: Door two takes a reported status
`flow/FlowReports` SHALL take a status a session reports over MCP, refused unless `FlowRules.refusedReport` allows it. `REVIEWED` and `APPROVED`
MUST land only through `FlowReports.tick`. The refusal MUST own the reason the agent acts on: no task talks itself onto a shared branch, out of
one, closed, past its review. An outside system's plan gate is held the same way ([task-start](../task-start/spec.md)).
#### Scenario: A forbidden report
- **WHEN** `FlowRules.refusedReport` refuses an agent's report
- **THEN** the agent gets the reason
- **AND** a session reporting `APPROVED` is refused: only the tick lands it
- **AND** a `DEPLOYED` task's session reporting `SHIPPING` lands: it keeps working after the deploy, and a refusal errors every call

### Requirement: A silence that ended green lands where its facts say
`FlowReports.tick`, run by `ReconcileJob` alone, SHALL land `IN_PROGRESS`, `CI_POLLING`, `CI_FAILED`, `REVIEWED` or `APPROVED` on `APPROVED`
if approved, else `REVIEWED` ([0268](../../../docs/decisions/0268-a-status-lands-from-the-level-of-the-facts-never-from-the-reads-event.md)).
It needs no stop, plan open, turn closed, session idle, no question, request open, head checks green, threads resolved.
A relayed turn SHALL close then once its session halted, went quiet or passed `staleAfter`.
#### Scenario: A session goes silent after a retry
- **WHEN** ABC-42 stands `CI_POLLING` unapproved, its session idle after a "retry", checks green on its head, nothing unresolved
- **THEN** the next tick lands `REVIEWED`; a thread unresolved or never read, or a turn relayed to an idle session, holds it

## ADDED Requirements

### Requirement: A round read writes facts only
A round read SHALL record checks, approval, head and threads, and land no status. The tick lands what they say, whatever a session reported.
Red head checks SHALL land a task waiting on the host on `CI_FAILED`, threads resolved and no rerun armed.
A stop ending on a host read SHALL end on the tick once the stored checks are listed and not red.
#### Scenario: Facts outrank a report
- **WHEN** ABC-42's session reports `CI_POLLING` while its checks read red on its head
- **THEN** the next tick lands `CI_FAILED` again
- **WHEN** a poll reads ABC-42 green while it asks a `QUESTION`
- **THEN** the question keeps asking, the question on the card
- **WHEN** ABC-42 stopped on checks it could not read, and they then read green
- **THEN** the next tick ends the stop and lands `REVIEWED`

## REMOVED Requirements

### Requirement: A round read moves only a task waiting on the host or red
**Reason**: A round read lands nothing; the tick lands from the stored facts.
**Migration**: See "A round read writes facts only" and "A silence that ended green lands where its facts say".
