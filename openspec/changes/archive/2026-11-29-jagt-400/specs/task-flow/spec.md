## MODIFIED Requirements

### Requirement: A silence that ended green lands where its facts say
`FlowReports.tick`, run by `ReconcileJob` alone, SHALL land `IN_PROGRESS`, `CI_POLLING`, `CI_FAILED`, `REVIEWED` or `APPROVED` on `APPROVED`
once approved, else `REVIEWED` ([0268](../../../docs/decisions/0268-a-status-lands-from-the-level-of-the-facts-never-from-the-reads-event.md)).
It needs no stop, a closed turn, no working session, no question, an open request, checks green on the head, no unresolved or unread thread.
A relayed turn SHALL close on that tick once its session halted or went quiet after it, or signed nothing for `staleAfter`.
#### Scenario: A session goes silent after a retry
- **WHEN** ABC-42 stands `CI_POLLING` unapproved, its session idle after a "retry", checks green on its head, nothing unresolved
- **THEN** the next tick lands `REVIEWED`; a thread unresolved or never read, or a turn relayed to an idle session, holds it
