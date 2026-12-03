## REMOVED Requirements

### Requirement: A finding before the request goes to the session
**Reason**: What the code reviewer reads and relays is the code reviewer's, stated once.
**Migration**: Cells C1 and C2 are code-review "The code reviewer reads a task's diff before its ship".

### Requirement: A jagt task's request never gets the reviewer's note first
**Reason**: Where the code reviewer posts is the code reviewer's, stated once.
**Migration**: Cells C3 and C4 are code-review "A jagt task's request gets no note and another's is opt-in".

## MODIFIED Requirements

### Requirement: The keys have fixed short names
The cells SHALL name the keys as follows.
Keys: PRR `postReviewReplies`, RRA `reviewReplyAuthors`, RPU `codeReview.repliesToPeopleUnasked` (default `false`),
SPED `shipPostsEveryDraft`, `post.others`, `roles.master.mine`, the Master's mode (`act`, `judge`, `off`).
The acting account is the host CLI's login. Rounds: [review](../review/spec.md). The code reviewer's cells C1 to C4:
[code-review](../code-review/spec.md).
#### Scenario: A key is named
- **WHEN** a scenario says RPU
- **THEN** it means `codeReview.repliesToPeopleUnasked`

### Requirement: A bot is answered once, by one actor
On a jagt task's request a bot's note SHALL be answered by the session alone. On a third-party request the code reviewer SHALL
answer it ([code-review](../code-review/spec.md#requirement-review-bots-are-answered-bounded-per-thread)).
#### Scenario: B1 A bot's draft on a jagt task's request
- **WHEN** only a bot's note is drafted on ABC-42's request and a ship posts it (SPED, or RRA matches the bot)
- **THEN** the Master in `act` ships it whatever RPU, and the code reviewer does not answer the bot
- **AND** a person's block in the same file makes it P2 under SPED, and it stays announced where RRA names only the bot
#### Scenario: B2 A bot writes on a third-party request
- **WHEN** a bot writes on a request no task holds and `post.others` is on
- **THEN** the code reviewer answers once per note, three times per thread at most, each opening with the AI line
- **WHEN** `post.others` is off
- **THEN** nothing is answered
