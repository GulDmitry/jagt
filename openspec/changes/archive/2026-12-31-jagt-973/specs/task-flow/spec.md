## MODIFIED Requirements

### Requirement: The Master in act presses every verb but those mine names
The Master SHALL press every `TaskAction` where `roles.master.mode` is `act` and a Master case allows it ([master](../master/spec.md)); only
`roles.master.mine` keeps a verb from it (`CaseDoor.presses`), no table of verbs does.
#### Scenario: Closing a task
- **WHEN** the Master presses `done` and `mine` does not name it **THEN** the door admits it as a human's press, held to a Master case

### Requirement: A silence that ended green lands where its facts say
`Reconciliations`, run by `ReconcileJob` alone, SHALL land `IN_PROGRESS`, `CI_POLLING`, `CI_FAILED`, `REVIEWED` or `APPROVED` on `APPROVED`
if approved, else `REVIEWED` ([0268](../../../docs/decisions/0268-a-status-lands-from-the-level-of-the-facts-never-from-the-reads-event.md)).
It needs no stop or question, plan open, turn closed, session idle, request open, head green, threads done, nothing unshipped.
A relayed turn SHALL close once its session halted, went quiet or passed `staleAfter`.
#### Scenario: A session goes silent after a retry, or ends its turn unshipped
- **WHEN** ABC-42 stands `CI_POLLING` unapproved, its session idle after a "retry", checks green on its head, nothing unresolved
- **THEN** the next tick lands `REVIEWED`; a thread unresolved or never read, or a turn relayed to an idle session, holds it
- **WHEN** ABC-42 at `CI_POLLING` ended its turn, a thread unresolved **THEN** no tick journals a `TurnClosed`: no status lands, the turn stays open
- **WHEN** ABC-42 was deployed, its session reported `IN_PROGRESS` with an uncommitted edit, ended its turn, checks green on the pushed head
- **THEN** the next tick keeps `IN_PROGRESS`: uncommitted changes, an unpushed head or a worktree git cannot read all hold it
