## MODIFIED Requirements

### Requirement: The code reviewer reads a task's diff before its ship
The code reviewer SHALL read the diff of a task at REVIEW_PENDING holding no request once per tree state.
Its description SHALL be the approved plan. Each finding SHALL reach the session as a `reviewer:` round.
`FlowRules` SHALL refuse SHIP, the Master's too, while a finding awaits its block or the tree is unread. A relayed finding is no draft.
SHIP SHALL wait while a request of the task owes a ledger draft on an open thread. A failed read, a reviewer off or an empty diff SHALL never hold it.
#### Scenario: C1 The session hands back and findings exist
- **WHEN** ABC-42's session reports REVIEW_PENDING and the Master presses SHIP before its diff was read
- **THEN** SHIP is declined, and once read each finding reaches the session as a round headed `reviewer:` that holds SHIP until its block is written
- **AND** nothing is posted, then or once ABC-42 has a request, and those blocks hold nobody
#### Scenario: C2 The read fails, the reviewer is off or the diff is empty
- **WHEN** the pre-ship read fails, `roles.code-reviewer.enabled` is `false` or the diff is empty
- **THEN** SHIP is not held, and the ship goes on; a failed read is logged and ledgered for its task and faults no job
- **AND** the findings of a tree whose read failed, read later, are relayed to the session, never posted on the request
- **AND** with `review` in `roles.master.mine` an unread tree holds no SHIP either: you pass the code review
#### Scenario: C3 An approved log-only plan on a bug ticket
- **WHEN** bug ABC-42's approved plan is log-only and its diff adds only logging
- **THEN** the reviewer reads the plan as the description and answers ready
#### Scenario: A draft is owed on an open thread
- **WHEN** ABC-42's request holds a bot-answer draft on an open thread **THEN** SHIP waits until it resolves or the host cannot list the notes
