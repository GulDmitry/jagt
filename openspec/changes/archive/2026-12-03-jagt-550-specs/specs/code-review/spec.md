## ADDED Requirements

### Requirement: The code reviewer reads a task's diff before its ship
The code reviewer SHALL read the diff of a task at REVIEW_PENDING holding no request once per tree state, relaying each finding as a
round headed `reviewer:`. `FlowRules` SHALL refuse SHIP, the Master's too, while a finding awaits its block in `review_replies.md` or the
tree is unread. A relayed finding is no draft: it holds no one, no ship posts it, nor is it posted again on the request.
A failed read, a reviewer switched off or an empty diff SHALL never hold a SHIP.
#### Scenario: C1 The session hands back and findings exist
- **WHEN** ABC-42's session reports REVIEW_PENDING and the Master presses SHIP before its diff was read
- **THEN** SHIP is declined, and once read each finding reaches the session as a round headed `reviewer:` that holds SHIP until its block is written
- **AND** nothing is posted, then or once ABC-42 has a request, and those blocks hold nobody
#### Scenario: C2 The read fails, the reviewer is off or the diff is empty
- **WHEN** the pre-ship read fails, `roles.code-reviewer.enabled` is `false` or the diff is empty
- **THEN** SHIP is not held, and the ship goes on
- **AND** the findings of a tree whose read failed, read later, are relayed to the session, never posted on the request

### Requirement: Review bots are answered, bounded per thread
On a request no task holds, with `post.others`, the role SHALL answer a review bot's note once per note id: fix, change nothing and
say why, or ask, each answer opening with the AI line. It SHALL answer a thread at most three times. A thread past the bound SHALL be
exhausted until it resolves or the request closes. The role SHALL never answer its own newest note.
#### Scenario: A bot answers a fourth time
- **WHEN** a bot answers the role's answer a fourth time
- **THEN** nothing is posted and the thread is exhausted until it resolves or the request closes
- **WHEN** the newest note of a thread is the role's own **THEN** nothing is posted

## MODIFIED Requirements

### Requirement: The code reviewer reads a request's change once per head
The code reviewer SHALL read the diff, tests and description of an open request no task holds once per new head, the role on by default.
It SHALL be a job with no region: it opens no task, moves none and shows nothing on the board. Its review SHALL gate no move.
A request by the acting account itself SHALL be skipped. Design: [`roles/code-reviewer/design.md`](../../../roles/code-reviewer/design.md).
#### Scenario: A jagt task's request gets a new head
- **WHEN** ABC-42's request gets a new head
- **THEN** nothing is posted on it: its tree was read before the push, as C3 says
#### Scenario: A request no task holds
- **WHEN** the host names a request no task holds
- **THEN** one ledger row is written and no task opens
#### Scenario: A request of the acting account
- **WHEN** the acting account itself authored the request **THEN** it is skipped
#### Scenario: The role is off or the host is none
- **WHEN** `roles.code-reviewer.enabled` is `false` or the code host is none
- **THEN** nothing is listed, read or posted, and no failure is shown

### Requirement: A jagt task's request gets no note and another's is opt-in
After the ship and on every later push the code reviewer SHALL read a jagt task's tree before it is pushed, as C1 and C2.
It SHALL never post on a jagt task's request. On a third-party request it SHALL post once per head only with `post.others`,
off by default and set in `roles/code-reviewer/review.yml`, never in `jagt.yml`.
#### Scenario: A jagt task's request, defaults
- **WHEN** `review.yml` is absent
- **THEN** nothing is posted on a jagt task's request, and a request no task holds is not read
#### Scenario: C3 A task with a request hands back a new tree
- **WHEN** ABC-42 has a request and its session hands back a new tree
- **THEN** the tree is read before the push as C1 and C2
- **AND** the reviewer posts nothing on ABC-42's request, whether the head is new or the ship just ran
#### Scenario: C4 A third-party request gets a new head
- **WHEN** a request no task holds gets a new head and `post.others` is on
- **THEN** its notes are posted once per head under the acting account, each opening with the AI line and carrying the hidden key
- **WHEN** `post.others` is off **THEN** the request is not read and no model is called
