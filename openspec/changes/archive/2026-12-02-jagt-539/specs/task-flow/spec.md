## MODIFIED Requirements

### Requirement: A silence that ended green lands where its facts say
`FlowReports.tick`, run by `ReconcileJob` alone, SHALL land `IN_PROGRESS`, `CI_POLLING`, `CI_FAILED`, `REVIEWED` or `APPROVED` on `APPROVED`
if approved, else `REVIEWED` ([0268](../../../docs/decisions/0268-a-status-lands-from-the-level-of-the-facts-never-from-the-reads-event.md)).
It needs no stop, plan open, turn closed, session idle, no question, request open, head checks green, threads resolved, no unshipped work.
A relayed turn SHALL close then once its session halted, went quiet or passed `staleAfter`.
#### Scenario: A session goes silent after a retry
- **WHEN** ABC-42 stands `CI_POLLING` unapproved, its session idle after a "retry", checks green on its head, nothing unresolved
- **THEN** the next tick lands `REVIEWED`; a thread unresolved or never read, or a turn relayed to an idle session, holds it
#### Scenario: A session ends its turn with new work unshipped
- **WHEN** ABC-42 was deployed, its session reported `IN_PROGRESS` with an uncommitted edit, ended its turn, checks green on the pushed head
- **THEN** the next tick keeps `IN_PROGRESS`: uncommitted changes, an unpushed head or a worktree git cannot read all hold it
