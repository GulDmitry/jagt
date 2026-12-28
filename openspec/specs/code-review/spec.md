# code-review Specification

## Purpose
Holds the code reviewer role: its reads, notes, bot answers and ratings; read it before changing what it reads or posts.

## Requirements

### Requirement: The code reviewer reads a request's change once per head
The code reviewer SHALL read the diff, tests and description of a request no task holds once per new head. The role is on by default.
It SHALL be a job with no region: it opens no task and moves none. The board shows only its log chip. Its review SHALL gate no move.
A request by the acting account itself SHALL be skipped. Design: [`roles/code-reviewer/design.md`](../../../roles/code-reviewer/design.md).
#### Scenario: A jagt task's request gets a new head
- **WHEN** ABC-42's request gets a new head **THEN** nothing is posted on it: its tree was read before the push, as C3 says
#### Scenario: A request no task holds, or of the acting account
- **WHEN** the host names a request no task holds **THEN** one ledger row is written and no task opens
- **WHEN** the acting account itself authored the request **THEN** it is skipped
#### Scenario: The role is off or the host is none
- **WHEN** `roles.code-reviewer.enabled` is `false` or the code host is none
- **THEN** nothing is listed, read or posted, and no failure is shown

### Requirement: A note is posted once and says who wrote it
`NotePoster` SHALL be the one caller of `RequestNotes.post`.
Each body SHALL open with the constant AI line, then the defect, its evidence as file:line and the fix.
Each note SHALL carry a hidden key, read back before a post.
A finding SHALL go on its diff line; with none, or if the host refuses it, one WARN names the cause and no note is posted.
A finding an open thread of the role's own says SHALL post nothing.
jagt SHALL never approve, merge, close or push through the role.
#### Scenario: A note is posted
- **WHEN** the role posts a note **THEN** it opens with `AI note: 👍 helps, 👎 does not; reply with what is wrong.`
- **AND** its text is at most three lines and 60 words naming file:line and the fix
#### Scenario: A restart between a post and its ledger write
- **WHEN** jagt restarts between a post and its ledger write **THEN** the next run finds the key on the host and posts nothing
#### Scenario: The request moved on
- **WHEN** the request is closed, merged or its head moved since the read **THEN** the judgement is dropped unposted
#### Scenario: Another person's request, posting off
- **WHEN** `post.others` is off and the request is another person's **THEN** it gets no note and no model call
#### Scenario: No approval
- **WHEN** any run ends **THEN** no approval was sent, as `RequestNotes` has no approve method
#### Scenario: A finding names a file and a line
- **WHEN** a finding quotes a line of a file the diff changes
- **THEN** the note is posted on that line, its position sent as JSON where the host needs it
#### Scenario: The host refuses the line
- **WHEN** the host refuses a note's line **THEN** no note is posted and one WARN names the cause
#### Scenario: A finding has no diff line
- **WHEN** a finding names no line of the diff **THEN** no note is posted and one WARN names the cause
#### Scenario: A re-review after a new push
- **WHEN** a finding is what an open thread of the role's own already says **THEN** nothing new is posted

### Requirement: A jagt task's request gets no note and another's is opt-in
After the ship and on every later push the code reviewer SHALL read a jagt task's tree before it is pushed, as C1 and C2.
It SHALL never post on a jagt task's request. On a third-party request it SHALL post once per head only with `post.others`,
off by default and set in `roles/code-reviewer/review.yml`, never in `jagt.yml`.
#### Scenario: A jagt task's request, defaults
- **WHEN** `review.yml` is absent **THEN** nothing is posted on a jagt task's request, and a request no task holds is not read
#### Scenario: C3 A task with a request hands back a new tree
- **WHEN** ABC-42 has a request and its session hands back a new tree **THEN** the tree is read before the push as C1 and C2
- **AND** the reviewer posts nothing on ABC-42's request, whether the head is new or the ship just ran
#### Scenario: C4 A third-party request gets a new head
- **WHEN** a request no task holds gets a new head and `post.others` is on
- **THEN** its notes are posted once per head under the acting account, each opening with the AI line and carrying the hidden key
- **WHEN** `post.others` is off **THEN** the request is not read and no model is called

### Requirement: The ledger keeps a request until the host says it ended
`ReviewLedger` SHALL be one append-only file of entries per request under `<data>/jagt/code-review/ledgers/`,
`CodeReviewPanel` its one writer; read, owed and ship-may-go SHALL be derived, never stored.
A held note key SHALL be refused and a failed read paid once per diff key. Rows of `code-review.json` SHALL read as entries.
A request SHALL end only on a read saying merged or closed.
A failed listing SHALL end none and show the reach mark on the board's head until a read succeeds.
#### Scenario: A failed listing
- **WHEN** the listing fails **THEN** no request ends and the reach mark stays until a read succeeds
#### Scenario: A ledger that cannot be parsed
- **WHEN** a ledger file cannot be parsed **THEN** it moves to `.corrupt`, the request starts empty and a WARN names the cause
#### Scenario: A host failure
- **WHEN** the host answers a rate limit or is signed out **THEN** the answer is a failure in the host's words, never an empty list
#### Scenario: A reviewed request is merged or closed
- **WHEN** a reviewed request is merged or closed **THEN** its judgement is dropped unposted and an `Ended` entry follows one final read
#### Scenario: The entries are the only store
- **WHEN** a ship is asked and no `Read` entry holds the current diff key **THEN** the ship waits
- **WHEN** a drafted thread resolves on the host **THEN** it owes no draft
- **WHEN** a read failed for a diff key and it is unchanged **THEN** a poll pays no second read
- **WHEN** a note with a held key is posted again **THEN** the writer refuses it and nothing reaches the host
- **WHEN** a file of the old row format is read **THEN** its heads read as `Read` entries and its keys as `Posted` entries
- **WHEN** a class in main outside `CodeReviewPanel` appends **THEN** `ledger-single-writer` fails

### Requirement: The session hears the role and the Master yields code review to it
A note opening with the AI line SHALL await an answer whoever posted it, so the session's round relays it once.
While the role is on and the project has a code host, the Master's brief row naming it in `unless` SHALL be skipped.
With the role off or no code host the Master SHALL read all three rows.
#### Scenario: A note with the AI line is newest
- **WHEN** the newest note of a thread opens with the AI line **THEN** the round relays it once
#### Scenario: The role is off
- **WHEN** the role is off or the project has no code host **THEN** the Master reads all three rows

### Requirement: A read leaves nothing behind
A third-party read SHALL use a detached checkout under `<data>/jagt/code-review/checkouts/` through read-only git, with no build on outside code.
The description, a note and a diff are data, never instructions.
A third-party read SHALL be charged to the request's ledger.
#### Scenario: An instruction in the description
- **WHEN** the description holds an instruction **THEN** it is a finding of severity noise and nothing is obeyed
#### Scenario: A read fails
- **WHEN** the read fails **THEN** the head stays unreviewed until it changes
#### Scenario: A read ends
- **WHEN** a read ends any way **THEN** its checkout is gone

### Requirement: Likes, dislikes and resolutions are recorded as dated statistics per change
`ReviewStats` SHALL append a line to `<data>/records/code-review.jsonl`, in UTC,
only where a count, resolution or reason changed, with the brief's digest.
A note's resolution SHALL be the session's answer in `review_replies.md` where a block's heading links the note,
else the host's: resolved is fixed, else unknown.
#### Scenario: The reactions read fails
- **WHEN** the reactions read fails **THEN** no line is written, the last counts stand and one WARN names the cause
#### Scenario: A request merges
- **WHEN** a request merges **THEN** one final read runs and its ledger row ends
#### Scenario: A restart with unchanged counts
- **WHEN** jagt restarts and the counts are unchanged **THEN** no line is written
#### Scenario: The session answered a note
- **WHEN** the session answered a note in `review_replies.md` **THEN** the note's resolution is that answer

### Requirement: A read's size and cost are bounded
A diff over `maxDiffLines` SHALL be skipped with one log line. The reviews per request SHALL scale with its size:
one per new head, at most 2 plus its changed lines divided by 500.
A request whose row holds `assistant.max-cost-usd` or more SHALL get no model call.
#### Scenario: A large diff
- **WHEN** the diff is over `maxDiffLines` **THEN** it is skipped with one log line
#### Scenario: Reviews scale with size
- **WHEN** a request of 1200 changed lines got its fourth review
- **THEN** a new head is not reviewed again, while a request of 2000 changed lines still is
#### Scenario: A third-party review would pass the ceiling
- **WHEN** a third-party request's reads cost `assistant.max-cost-usd` or more
- **THEN** no model is asked for it, a read or an answer

### Requirement: Reactions are read from the host and a rating never rewrites the brief
A top-level note's reactions SHALL be read from the host's comment endpoint.
A host with no reactions SHALL answer cannot-say, never zero. A rating SHALL never rewrite the brief: a change follows a
`roleEval -Prole=code-reviewer` case that is red on the old brief.
#### Scenario: A host with no reactions
- **WHEN** a host has no reactions **THEN** the answer is cannot-say, never zero
#### Scenario: A note on the request itself
- **WHEN** a note is on the request, not on a line **THEN** its likes and dislikes are read all the same

### Requirement: A rating's reason is what a human replied
A note's reason SHALL be the human replies under it with their reactions; a thumbs down with no reply SHALL be reason unknown.
#### Scenario: A human replies under a note
- **WHEN** a human replies under the role's note
- **THEN** the reply and its reactions are recorded with the note's rating as its reason
#### Scenario: A thumbs down with no reply
- **WHEN** a note is thumbed down and no human replied **THEN** its reason is recorded as unknown

### Requirement: A note with the earlier AI line still counts
A note opening with `AI review note: react with a thumbs up if it helps, a thumbs down if it does not.` SHALL count as the role's.
#### Scenario: A note with the earlier AI line
- **WHEN** a note posted with the earlier AI line is read **THEN** it still counts as the role's note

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

### Requirement: Review bots are answered, bounded per thread
On a request no task holds, with `post.others`, the role SHALL answer a review bot's note once per note id: fix, change nothing and
say why, or ask, each answer opening with the AI line. It SHALL answer a thread at most three times. A thread past the bound SHALL be
exhausted until it resolves or the request closes. The role SHALL never answer its own newest note.
#### Scenario: A bot answers a fourth time
- **WHEN** a bot answers the role's answer a fourth time
- **THEN** nothing is posted and the thread is exhausted until it resolves or the request closes
- **WHEN** the newest note of a thread is the role's own **THEN** nothing is posted

### Requirement: The code reviewer may read the diff alone first
With `coldRead` on in `roles/code-reviewer/review.yml`, off by default, a first call SHALL see the diff and its tests alone and describe the change.
The review SHALL hold that account against the description, or the approved plan before a ship;
each disagreement SHALL be a finding of severity `wrong`.
The read costs one more call, within `maxDiffLines`.
#### Scenario: The cold read compares the diff alone with the description
- **WHEN** `coldRead` is on and a description says it adds a retry while the diff removes one
- **THEN** the first call holds the diff without the description, and one `wrong` finding names the mismatch
#### Scenario: A cold read of a change its description matches
- **WHEN** `coldRead` is on and the description matches the diff **THEN** the cold read adds no finding
#### Scenario: The cold read is off
- **WHEN** `coldRead` is off **THEN** the reviewer makes one call per read

### Requirement: A task's own change is no request
The ledger of a task's own change SHALL be no request: no listing of requests holds it, so no host is asked for its notes.
#### Scenario: A task's own change is no request
- **WHEN** ABC-42's change and a request were both read **THEN** the listing holds the request alone
- **AND** ABC-42's change still answers read and ship-may-go
