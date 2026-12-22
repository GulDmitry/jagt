## MODIFIED Requirements

### Requirement: A round is its host ids
A round SHALL be `RoundIds`, an observation `CodeHost.roundIds` reads from the host driver, never from the model or the
brief's wording: the id of each open thread with its newest note, the head commit, the failing job ids and its coverage.
A round with a thread, a page or a job unread SHALL be unread with its cause, never keyed. A round equal to the last
answered SHALL NOT relay again unless the task reported `PLAN_PENDING` since. A `lift` SHALL forget them.
#### Scenario: A ship between two equal reads
- **WHEN** ABC-42 ships and the next poll reads the same ids as the round before **THEN** the round is unchanged, no fresh session starts
#### Scenario: Other words, same ids
- **WHEN** a concession is copied differently, or the model writes other note ids, and the host gives the same **THEN** only the first poll relays
#### Scenario: A page the read did not hold
- **WHEN** the host holds more discussions than the pages read, or the read fails **THEN** the round is unread, naming the cause
#### Scenario: A host naming no head commit
- **WHEN** a command host names note ids and no head commit or job **THEN** the round is read from those ids, its head and jobs absent
#### Scenario: A round relayed after a hand-back
- **WHEN** a round is relayed after a hand-back to a session alive and idle within its cache lifetime
- **THEN** it is typed into that session, no fresh start; gone, past its context limit or cache lifetime, a fresh session starts

### Requirement: An unread round id is read again
A round with any id unread SHALL refuse the sweep as unreadable, naming the cause, and the next sweep SHALL read it again.
No digest of the brief or a failing line stands in for an id. A red round whose failing job the host does not name SHALL be unread.
A command host with no `notesCommand` SHALL read every round as unread. A round the host names whole, with no id to tell it by,
SHALL relay on every sweep. The head commit SHALL be part of a red round's key and no part of a green one's.
#### Scenario: An id the host could not give
- **WHEN** the host's round ids are unread, or the checks are red and no failing job is named **THEN** the sweep is unreadable, the next reads again
#### Scenario: A command host with no notes command
- **WHEN** a command host sets no `notesCommand` **THEN** its round is unread, never a whole round naming nothing
#### Scenario: A new commit, the same failing job
- **WHEN** ABC-42's checks stay red on job 9 and a new commit is pushed **THEN** the round is a new one and relays; the same commit relays once
#### Scenario: A new commit, green checks
- **WHEN** a push leaves green checks, the threads and their newest notes as they were **THEN** the round is the same and does not relay

### Requirement: A red round goes back to the session
The sweep SHALL relay a red round's failing job lines to its session as `<checks>`, a clue. Read twice they MUST read the same, or every
poll re-briefs. The tick lands `CI_FAILED` ([task-flow](../task-flow/spec.md)). A red the host calls infrastructure is not relayed:
[infra-wait](../infra-wait/spec.md#requirement-infrastructure-failures-are-waited-out).
A round read taken before the head moved MUST relay, mark and move nothing.
#### Scenario: Pipeline goes red
- **WHEN** the pipeline goes red **THEN** `checks failed` on the card, one notification; the session finds and fixes the cause
- **WHEN** checks are red, no comments **THEN** the agent fixes the build and hands back
- **WHEN** the red is not in the code, or nothing here reads it, and the host does not call it infrastructure
- **THEN** the session changes nothing and asks you, naming the job
#### Scenario: A red read taken before a push
- **WHEN** a round read ABC-42's checks red, then the session pushed, and the read lands after the push
- **THEN** it is dropped: nothing is relayed, the status stays, the task does not stop, and the next read of the new head decides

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
