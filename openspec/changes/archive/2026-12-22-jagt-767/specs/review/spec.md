## MODIFIED Requirements

### Requirement: The replies report reads the file
`replies [task]` (`command/ReviewRepliesReport`) SHALL print each block off the file as it stands, unrecognised-shape
block included, not the badge. Its only button SHALL be the Drafted review tab, not the card
(`CommandPlacement.aboutOneTask`). A line typed there SHALL be said (`SessionTyping.say` → `nudgeTaskWindow`), not
relayed, which overwrites `task_context.md`. A block SHALL be pending unless the host reports its note's thread resolved
or it has no reply; an unread host leaves it.
#### Scenario: What will be posted
- **WHEN** you ask what will be posted
- **THEN** `replies <task>` or the Drafted review tab shows every draft, and the card has no replies button
#### Scenario: A drafted reply is wrong
- **WHEN** you say so under the open `replies` report
- **THEN** the session answers into the same report
#### Scenario: A draft is pending only while it has something to post
- **WHEN** the host reports every thread of the file resolved
- **THEN** the file is spent, the task is not held for a human, and `replies` still prints it under its spent header
- **WHEN** a block says `NO CHANGE` and has no reply text
- **THEN** it is no pending draft
- **WHEN** a thread is unresolved, with a follow-up under the block's note or jagt's own newest note, and its block has a reply
- **THEN** that block stays a pending draft

### Requirement: An unchanged round is relayed once
`TaskStops.round` SHALL digest each relayed round: failing job and pushed tip while checks are red, and sorted newest
note ids. The host gives ids (`CodeHost.openThreads`), never the model. A round equal to the last answered SHALL NOT
relay again, whatever the brief's wording, unless the task reported `PLAN_PENDING` since. A `lift` SHALL forget them.
#### Scenario: A ship between two equal reads
- **WHEN** ABC-42 ships and the next poll reads the same threads as the round before
- **THEN** the sweep says the round is unchanged and no fresh session starts
#### Scenario: A reviewer's concession is not a loop
- **WHEN** a thread's newest note is the reviewer's and two polls read it unchanged, the copied text differing
- **THEN** only the first poll relays, and the second says the round is unchanged
#### Scenario: The same failure in other words, or other ids
- **WHEN** the same job fails on the same pushed tip
- **THEN** the round is not sent again, whatever the brief's wording
- **WHEN** two polls of one request have the model write different note ids and the host gives the same ones
- **THEN** the round is the same and is relayed once
#### Scenario: A round relayed after a hand-back
- **WHEN** a round is relayed after a hand-back to a session alive and idle within its cache lifetime
- **THEN** it is typed into that session, no fresh start; gone, past its context limit or cache lifetime, a fresh session starts

### Requirement: An unknown id digests the brief
Where the tip, a job or a note id is unknown, the brief SHALL be digested. A failed host read SHALL leave the ids
unknown, with a warning naming the cause. Neither SHALL open threads with the last notes while neither's checks are red.
#### Scenario: A tip or an id is unknown
- **WHEN** the pushed tip cannot be named from the repository, or the host read failed, while the checks are red
- **THEN** the brief is digested, and a failed host read logs a warning naming the cause

### Requirement: A round with nothing new says so on its verb
A `sweep` reading the round unchanged or still waiting SHALL answer work not done. The board SHALL draw that verb's
button with a dashed muted edge, its hover saying so. The mark ends when the task's status moves or the verb pressed again.
#### Scenario: Nothing new
- **WHEN** the human presses Check review on ABC-42 and the round reads unchanged
- **THEN** the button wears the dashed edge and the toast says so
- **WHEN** ABC-42's status changes, or the human presses Check review again
- **THEN** the dashed edge is gone
