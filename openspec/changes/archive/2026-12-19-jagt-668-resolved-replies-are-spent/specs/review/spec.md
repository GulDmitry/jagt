## MODIFIED Requirements

### Requirement: The replies report reads the file
`replies [task]` (`command/ReviewRepliesReport`) SHALL print every block off the file, never the badge, unrecognised shape
included. Its only button SHALL be the Drafted review tab, never the card (`CommandPlacement.aboutOneTask`).
A line typed at it SHALL be said (`SessionTyping.say` → `nudgeTaskWindow`), never relayed: a relay overwrites `task_context.md`.
A block SHALL be pending unless the host reports its note's thread resolved, or it has no reply.
A host that cannot say leaves it pending.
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
