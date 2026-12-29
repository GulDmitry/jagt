# review Specification

## Purpose
Holds how a review round is relayed, answered and drafted, and a request taken over; read it before changing a round.

## Requirements
### Requirement: The brief routes each thread
`RoundBrief.of` SHALL route each thread: fix, change nothing and say why — beyond the ticket is a task of its own —
or ask via `outcome=question`. It SHALL send a question to REVIEW_PENDING, never CI_POLLING.
#### Scenario: The comment is right
- **WHEN** a comment is right **THEN** the agent fixes it, uncommitted, never pushing on its own
#### Scenario: The comment is wrong
- **WHEN** a comment is wrong **THEN** the agent changes nothing and replies with the one technical reason
#### Scenario: Unclear, a design decision, or against the code
- **WHEN** a comment is unclear, forces a design decision or contradicts what the code enforces
- **THEN** the agent asks, before the code picks a side: NEEDS INPUT on the board
#### Scenario: Already handled
- **WHEN** a comment was already handled **THEN** the agent says so; nothing highlighted, no ship advised
### Requirement: The outcome is a field
`update_agent_status` SHALL take `outcome` (`question` | `no_changes` | `progress`) and `reviewRequestUrl`, the brief ending
all three at REVIEW_PENDING. What a report means SHALL be the task's `task/turn/AgentReport`, never a marker read out of its
line; an outcome typed into the message is words. A `state.json` from before SHALL read it once from the line's marker.
Over uncommitted work `no_changes` SHALL become a round with a diff (`WorktreeChanges`, one `git status` per report).
#### Scenario: A marker typed into the message, a round clean or approved
- **WHEN** a session reports `outcome=question: which branch?` as its message and no `outcome` **THEN** the line reads as written, and nobody is asked
- **WHEN** jagt starts on a `state.json` whose line reads `awaiting: which database` **THEN** the card reads `NEEDS INPUT: which database`
- **WHEN** a round comes back clean, unapproved **THEN** REVIEWED, nothing asked of you
- **WHEN** an approval arrives **THEN** you are tapped, the one time: it is yours to deploy
- **WHEN** the agent says it changed nothing but files changed, or a commit its target lacks
- **THEN** not believed: the round has a diff, ship stays legal
### Requirement: The command driver reads note ids from its notesCommand
The `command` code-host driver SHALL read a request's unresolved note ids from `notesCommand`, `{request}` replaced, one a line; unset, none.
#### Scenario: The command host lists the notes
- **WHEN** `codeHost: command` has a `notesCommand` printing two ids and the next poll prints the same
- **THEN** the round is the same and is relayed once
### Requirement: Pipeline status is one of jagt's five words
`Checks.pipelineStatus` SHALL hold a driver's word for the pipeline
([deploy-check](../deploy-check/spec.md#requirement-a-driver-tells-its-hosts-words-in-jagts-five)); `flow/deploy/Pipeline` parses it.
A round reading no listing SHALL write nothing, the last word standing flagged. The third such round running since the `lift`
SHALL stop the task, its evidence the reads' words for why; a listing counts anew.
#### Scenario: No checks dot while the host shows a failed run
- **WHEN** no checks dot shows while the host shows a failed run **THEN** nobody read one yet; `none` means the host listed none
- **WHEN** a third poll running cannot list ABC-42's pipelines, `list_pipelines: 403 Forbidden`
- **THEN** jagt stops it, and the hover says `3 reads running could not list the checks: list_pipelines: 403 Forbidden`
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
- **WHEN** ABC-42 is red only in a bridge's child pipeline, at any depth **THEN** the round names its failing jobs and relays every open thread
#### Scenario: A red read taken before a push
- **WHEN** a round read ABC-42's checks red, then the session pushed, and the read lands after the push
- **THEN** it is dropped: nothing is relayed, the status stays, the task does not stop, and the next read of the new head decides
### Requirement: The reply shape is prescribed once
The round brief (`RoundBrief.of`), relayed every round, SHALL prescribe one block per thread: its link, one author-kind line
(`person`, `bot` or `reviewer`, given by jagt from the note's author), the quoted newest note, `FIXED | NO CHANGE | QUESTION`,
reply. Which threads a round carries and who answers them is [review-actors](../review-actors/spec.md).
Before a ship, and before the Master finds one due, an `unknown` line SHALL be re-read from the host; one it cannot name stays.
#### Scenario: A draft written before its author was known
- **WHEN** `review_replies.md` holds `Author: unknown coderabbitai`, the host names that note's author a bot, and the ship runs
- **THEN** the line reads `Author: bot coderabbitai`
#### Scenario: Replies too long
- **WHEN** replies run long
- **THEN** the agent broke its brief; a re-`sweep` re-briefs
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
### Requirement: One sweep per task
`ReviewSweepService` SHALL guard one review sweep per task at a time, ticks queueing in `Jobs`.
A sweep SHALL read every open request a task holds, a merged one never again.
A repository without one SHALL hold the sweep pending only while it holds a change:
a commit its target lacks or a changed tracked file, an untracked file alone being the session's own.
A repository git cannot answer for SHALL make the sweep unreadable, naming it and the cause, until git answers.
#### Scenario: Tick during a sweep
- **WHEN** a tick meets a running sweep
- **THEN** it queues
#### Scenario: The primary repository holds no change
- **WHEN** ABC-42's primary `api` has no request and holds only an untracked note, and `web`'s request has an open thread
- **THEN** the sweep reads `web`'s request and relays its thread
#### Scenario: A change with no request, or git cannot answer
- **WHEN** `api` has no request and a commit its target lacks
- **THEN** the sweep says `no request in api — ship again` and reads no request
- **WHEN** git cannot say whether `api` holds a change
- **THEN** the sweep is unreadable, names `api` and the cause, and the next sweep asks git again
### Requirement: Resume takes over a request
`resume <url>` SHALL make the request's source branch the task and its target the base, leaving conflicts for the session.
#### Scenario: A request taken over, or refused
- **WHEN** its branch follows another convention (`feature/x`) or its target was deleted **THEN** taken over as-is; only `ship` needs a target
- **WHEN** its branch belongs to a task **THEN** refused: two tasks cannot share a branch
- **WHEN** no MCP server for that host works **THEN** refused as unread, never missing, naming what stopped the read on one line
- **WHEN** the host answers there is no such request **THEN** refused in those words: the one case "does not exist" is said
### Requirement: A GitHub approval counts where no review is required
A GitHub request with no review required SHALL count as approved once someone approves.
#### Scenario: Approved, not required
- **WHEN** someone approves where no review is required
- **THEN** approved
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
- **WHEN** a command host names note ids, no head, no job **THEN** the round is read from those ids alone
#### Scenario: A round relayed after a hand-back
- **WHEN** a round is relayed after a hand-back to a session alive and idle within its cache lifetime
- **THEN** it is typed into that session, no fresh start; gone, past its context limit or cache lifetime, a fresh session starts
### Requirement: Threads and checks are judged on their own
Threads and checks SHALL be two tracks, each judged on its own. While the last report asks the
human, a sweep SHALL hold the checks and every thread it carried; a thread with a new newest note is relayed alone.
#### Scenario: A new note over a question about the checks
- **WHEN** ABC-42's session asked about a failing job and a reviewer then adds a note to a thread
- **THEN** that thread is relayed without the checks, and the question stands
### Requirement: An unchanged request is not read again by a poll
`ReviewRound` SHALL keep each request's last read, a failed one included, with the host's fingerprint (`CodeHost.requestFingerprint`) and note ids.
A read the host refused for its credential SHALL NOT be kept: the next poll reads again, so a renewed credential ends the lost reach.
An auto-review poll finding both unchanged SHALL keep that verdict unpaid; anything else SHALL read as before.
#### Scenario: A poll of an unchanged request
- **WHEN** an auto-review poll finds ABC-42's fingerprint and note ids as the last read, paid or failed, left them **THEN** no model is asked
- **WHEN** the fingerprint or a note changed, the host gives none, or you `sweep` ABC-42 **THEN** the request is read again
- **WHEN** the last read was refused for its credential and the request is unchanged **THEN** the poll reads it again
### Requirement: A round with nothing new says so on its verb
A `sweep` reading the round unchanged or still waiting SHALL answer work not done. The board SHALL draw that verb's
button with a dashed muted edge, its hover saying so. The mark ends when the task's status moves or the verb pressed again.
#### Scenario: Nothing new
- **WHEN** the human presses Check review on ABC-42 and the round reads unchanged
- **THEN** the button wears the dashed edge and the toast says so
- **WHEN** ABC-42's status changes, or the human presses Check review again
- **THEN** the dashed edge is gone
### Requirement: A plan's question is asked once over the same inputs
The Master SHALL read a plan again only once the plan, its quoted texts or the git distrust moved since its read asked a question.
#### Scenario: A plan read over a changed git config
- **WHEN** the Master's read of ABC-42's plan asked you because its git config changed since trusted
- **AND** the session hands the same plan back
- **THEN** the Master neither reads it again nor asks you again
- **WHEN** you then press `trust`, or type to the session
- **THEN** the plan is read again
### Requirement: A hand-back with nothing to ship is NO_CHANGES
A REVIEW_PENDING hand-back with no outcome, no repository holding work and no request open SHALL be NO_CHANGES, whatever the session said.
Ship is not legal. Each repository's agent-file lines SHALL count against the base it was cut from.
A hand-back SHALL owe replies only while a thread the newest round relayed has no block in `review_replies.md` (`DraftBlocks`).
#### Scenario: Nothing to ship
- **WHEN** ABC-42 is handed back with no outcome, no work held and no request open **THEN** NO_CHANGES: ship is illegal, the act is `close the task`
#### Scenario: A repository cut from another base
- **WHEN** ABC-42's base is `hotfix/ABC-42`, which `web`, cut from `main`, lacks **THEN** `web` counts against `main`
### Requirement: An unread round id is read again
A round with any id unread SHALL refuse the sweep as unreadable, naming the cause; the next sweep SHALL read it again.
No digest or failing line stands in for an id. A red round whose failing job the host does not name SHALL be unread.
A command host with no `notesCommand` SHALL read every round as unread. A round naming nothing SHALL relay on every sweep.
The head commit SHALL key every round. The third unread read in a row SHALL ask the human once, naming cause and fix.
#### Scenario: An id the host could not give
- **WHEN** a round id is unread, or red checks name no failing job **THEN** the sweep is unreadable and reads again
- **WHEN** a command host sets no `notesCommand` **THEN** its round is unread, never a whole round naming nothing
#### Scenario: A new commit
- **WHEN** ABC-42's checks stay red on job 9 and a new commit is pushed **THEN** the round is a new one and relays; the same commit relays once
- **WHEN** a push leaves green checks, or the host names only the head **THEN** a new head relays the round; the same head does not
#### Scenario: A replayed request is swept
- **WHEN** a replayed run ships and ABC-42's request is swept **THEN** its round is read: no open thread, one head, nobody asked
#### Scenario: Unread three times running
- **WHEN** ABC-42's round is unread on a third sweep in a row **THEN** one question names the cause and its fix; a readable round ends the run
### Requirement: A round quotes the changed files its plan leaves unsaid
The Master's round read SHALL quote each changed file the plan's `## Files` section does not list and no `side-change:` line of `task_notes.md` names.
The quote stands beside the diff and before it. An `agent-file:` line makes the agent file count as named (`service/master/PlanScope`).
It quotes at most 30 and counts the rest. A plan with no `## Files` section is quoted as `plan lists no files`. Where every changed file is listed or
named, or git cannot name the changed files, nothing is quoted.
#### Scenario: A changed file the plan does not list
- **WHEN** ABC-42's plan lists `src/Status.java` and its diff changes `src/Status.java` and `src/Other.java`
- **THEN** each role's round quotes `src/Other.java` in `<plan_scope>`, never `src/Status.java`
#### Scenario: A file the notes own up to
- **WHEN** `task_notes.md` holds `side-change: src/Price.java — first() no longer throws` and the diff changes `src/Price.java`
- **THEN** `src/Price.java` is not quoted
- **WHEN** it holds an `agent-file:` line and the diff changes the repository's agent file **THEN** that file is not quoted
#### Scenario: A plan that lists no files
- **WHEN** ABC-42's plan holds no `## Files` section and its diff changes a file **THEN** the round quotes `plan lists no files`
