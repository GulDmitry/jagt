## MODIFIED Requirements

### Requirement: The replies report reads the file
`replies [task]` (`command/ReviewRepliesReport`) SHALL print each block off the file as it stands, unrecognised-shape
block included, not the badge. Its only button SHALL be the Drafted review tab, not the card
(`CommandPlacement.aboutOneTask`). A line typed there SHALL be said (`SessionTyping.say` → `nudgeTaskWindow`), not
relayed, which overwrites `task_context.md`. A block SHALL be pending unless the host reports its note's thread resolved
or it has no reply; an unread host leaves it.
#### Scenario: What will be posted
- **WHEN** you ask what will be posted **THEN** `replies <task>` or the Drafted review tab shows every draft, and the card has no replies button
#### Scenario: A drafted reply is wrong
- **WHEN** you say so under the open `replies` report **THEN** the session answers into the same report
#### Scenario: A draft is pending only while it has something to post
- **WHEN** the host reports every thread of the file resolved
- **THEN** the file is spent, the task is not held for a human, and `replies` still prints it under its spent header
- **WHEN** a block says `NO CHANGE` and has no reply text **THEN** it is no pending draft
- **WHEN** a thread is unresolved, with a follow-up under the block's note or jagt's own newest note, and its block has a reply
- **THEN** that block stays a pending draft
#### Scenario: A round relayed again over answered threads
- **WHEN** auto-review relays ABC-42's notes 21 and 22 again, each answered in the file **THEN** the hand-back is not refused for replies
- **WHEN** the file holds no block for note 22, or none stands **THEN** it is refused, naming `review_replies.md`

### Requirement: Resume takes over a request
`resume <url>` SHALL make the request's source branch the task and its target the base, leaving conflicts for the session.
#### Scenario: A request taken over, or refused
- **WHEN** its branch follows another convention (`feature/x`) or its target was deleted **THEN** taken over as-is; only `ship` needs a target
- **WHEN** its branch belongs to a task **THEN** refused: two tasks cannot share a branch
- **WHEN** no MCP server for that host works **THEN** refused as unread, never missing, naming what stopped the read on one line
- **WHEN** the host answers there is no such request **THEN** refused in those words: the one case "does not exist" is said

### Requirement: An unchanged request is not read again by a poll
`ReviewRound` SHALL keep each request's last read, a failed one included, with the host's fingerprint (`CodeHost.requestFingerprint`) and note ids.
A read the host refused for its credential SHALL NOT be kept: the next poll reads again, so a renewed credential ends the lost reach.
An auto-review poll finding both unchanged SHALL keep that verdict unpaid; anything else SHALL read as before.
#### Scenario: A poll of an unchanged request
- **WHEN** an auto-review poll finds ABC-42's fingerprint and note ids as the last read, paid or failed, left them **THEN** no model is asked
- **WHEN** the fingerprint or a note changed, the host gives none, or you `sweep` ABC-42 **THEN** the request is read again
- **WHEN** the last read was refused for its credential and the request is unchanged **THEN** the poll reads it again

### Requirement: A hand-back with nothing to ship is NO_CHANGES
A REVIEW_PENDING hand-back with no outcome, no repository holding work and no request open SHALL be NO_CHANGES, whatever the session said.
Ship is not legal. Each repository's agent-file lines SHALL count against the base it was cut from.
A hand-back SHALL owe replies only while a thread the newest round relayed has no block in `review_replies.md` (`DraftBlocks`).
#### Scenario: Nothing to ship
- **WHEN** ABC-42 is handed back with no outcome, no work held and no request open **THEN** NO_CHANGES: ship is illegal, the act is `close the task`
#### Scenario: A repository cut from another base
- **WHEN** ABC-42's base is `hotfix/ABC-42`, which `web`, cut from `main`, lacks **THEN** `web` counts against `main`
