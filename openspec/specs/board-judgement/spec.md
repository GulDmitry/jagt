# board-judgement Specification

## Purpose
Holds what the board shows of a judged task's evidence, trust, log and orphans; read it before changing those views.

## Requirements

### Requirement: A failed check's stop shows its output
A stop set because a check failed (`UNCHANGED_FAILURE`, `BASE_RED`, `ACCEPTANCE_FAILED`) SHALL carry that check's output as its
evidence, which the card shows. A hand-back of a tree whose verification failed SHALL run the check once more.
Green hands back. Red stops the task with the re-run's output, as `BASE_RED` where it names only files outside the task's diff against its merge base.
No run follows that stop. Evidence past `TaskStops.MAX_EVIDENCE` characters ends with `[cut]`.

#### Scenario: A fix outside the tracked files
- **WHEN** ABC-42's verification failed on a missing dependency, the session ran `npm ci` and handed back the same tree
- **THEN** the verify command runs again and passes, and the hand-back goes on as green

#### Scenario: The same failure again
- **WHEN** the re-run of a hand-back of the same tree fails again
- **THEN** the task stops as `UNCHANGED_FAILURE` and the stop's evidence holds the re-run's output, not the first run's
- **AND** the verify command is not run a third time while that stop is pending

#### Scenario: Output too long to keep
- **WHEN** a stop's evidence is longer than the cap
- **THEN** it is kept up to the cap and ends with `[cut]`

### Requirement: Trust git shows what it adopts
Where a task's git config or hooks differ from what was trusted, the Diff tab SHALL show one more block after the
repositories. Its header is muted: `git config and hooks · trusted`. It holds an added or changed entry's current
content, a removed one's name. It reads on request and stores nothing. The parked card's hint says where to read it.

#### Scenario: A session sets a program
- **WHEN** a session runs `git config core.fsmonitor /tmp/x` and you open the task's Diff tab
- **THEN** the block names `core.fsmonitor in <repo>/.git/config added` and shows `/tmp/x` as an added line

#### Scenario: A secret
- **WHEN** a changed remote URL carries `user:pw@`, or a key names a password, token, secret or credential
- **THEN** the URL shows `***@` in place of the user part and the key's value shows `(hidden)`

#### Scenario: Too long to show
- **WHEN** a value or hook is longer than `GitStates.MAX_VALUE`, or the block longer than its cap
- **THEN** it is cut and flagged

#### Scenario: Nothing differs
- **WHEN** git obeys what was trusted, or nothing was recorded
- **THEN** the tab shows no such block

### Requirement: The log has a tail on the board
`tail` SHALL be a report: the last `LogTail.LINES` lines of jagt's own log, one readable line each (time, level,
message, fields), a line past `LogTail.MAX_LINE` characters cut and flagged. It reads on request and stores nothing.
The board lists them newest first as every log view does ([`board`](../board/spec.md)).

#### Scenario: Reading what failed
- **WHEN** you type `tail`
- **THEN** a dialog shows the newest lines of the log, newest first, each as `<time> <level> <message> <field>=<value>`

#### Scenario: No log
- **WHEN** the log file does not exist or is empty
- **THEN** the report says where the log would be and that it holds nothing yet

### Requirement: Orphaned worktrees are listed with their delete verb
`worktrees` SHALL be a report listing each directory the orphan scan finds. Each shows its project, its copied secret
files and the typed verb that deletes it. `worktrees delete <name>` SHALL delete the one listed directory called `<name>`
with all it holds, and refuse any name the scan does not list. No verb deletes more than
one, and none prunes. The Master holds the verb as a human does. The orphan ping points to `worktrees`.

#### Scenario: Listing
- **WHEN** you type `worktrees` and `ABC-40-demo` holds two copied secret files and no task owns it
- **THEN** the report shows `ABC-40-demo`, its project, `2 copied secret file(s)` and `worktrees delete ABC-40-demo`

#### Scenario: Deleting one
- **WHEN** you type `worktrees delete ABC-40-demo`
- **THEN** that directory is gone and no other

#### Scenario: The Master deletes one
- **WHEN** the Master in `act` runs `worktrees delete ABC-40-demo` for a listed orphan
- **THEN** it is deleted as for a human

#### Scenario: A name that is no orphan
- **WHEN** you type `worktrees delete` with the name of a task's live worktree or of any other directory
- **THEN** it is refused, saying `worktrees` lists them, and nothing is deleted

### Requirement: A registered orphan is removed through git
A directory git still lists as a worktree SHALL be removed with `git worktree remove --force` in its repository;
any other is deleted as a directory.

#### Scenario: A registered orphan
- **WHEN** `ABC-40-demo` is still in its repository's worktree list and you type `worktrees delete ABC-40-demo`
- **THEN** git removes that one worktree and its registration, and no other worktree is touched

### Requirement: An unreadable checkout pointer is not an orphan
A worktree folder whose `.git` pointer cannot be read SHALL NOT be listed as an orphan. Its state is unknown, so the scan logs it and leaves it.
#### Scenario: A pointer that cannot be read
- **WHEN** the `.git` pointer of the live task's `ABC-41-deploy` folder cannot be read
- **THEN** `worktrees` does not list it

### Requirement: Triage reads a stop onto its hover
With `roles.triage.enabled` set, a stop SHALL be read once by the `triage` role (`StopTriagePanel`) through the Master's reader, its
spend the Master review's. Its answer SHALL be a line of the stop's hover, `triage reads: <who> — <class> (<family>), lift looks <safe|unsafe>`:
`<who>` one of `session`, `master`, `case`, `jagt` or `none`, `<family>` a `Defect-family` letter A to M or `unknown`. The read
SHALL press, send, notify and write nothing, to git or the code host included.
#### Scenario: A stop is triaged
- **WHEN** `roles.triage.enabled` is set and ABC-42 stops
- **THEN** the stop is read once, its hover gains a `triage reads: …` line, and the log says `stop triaged`
#### Scenario: Triage is unset
- **WHEN** `roles.triage.enabled` is not set and ABC-42 stops **THEN** nothing is read and the hover is the stop's own
#### Scenario: A lift ends the read
- **WHEN** you lift ABC-42's stop and it stops again **THEN** the line is gone with the first stop, and the second is read afresh
#### Scenario: A stop someone else holds
- **WHEN** ABC-42's stop stands while the task is paused or the Master holds the stop
- **THEN** it is not read until the Master leaves it
#### Scenario: The read fails
- **WHEN** the read of ABC-42's stop fails **THEN** the hover says `triage could not read: <cause>` and that stop is not read again
#### Scenario: Whatever triage reads, nothing moves
- **WHEN** triage reads ABC-42's stop as `lift safe`
- **THEN** nothing is pressed, notified or written to git or the code host, and the card still asks `lift the stop`

### Requirement: A role's log filters by one text
The pane of every model role's log SHALL carry one text filter. It keeps the entries holding its text in any field, case apart,
a task id and its alias included. A log closed, or another role's opened, starts with a blank filter.
#### Scenario: The filter keeps the entries holding its text
- **WHEN** the human types `p3` in the Master's log filter **THEN** only the entries naming `p3` or its task id stand, newest first
- **WHEN** no entry holds the text **THEN** the log's empty line says so
- **WHEN** the human opens another role's log **THEN** its filter is blank

### Requirement: A model role's result sits on its card
A card SHALL show one chip, `<glyph> <role>`, beside its status for each enabled model role whose check ended on the deploy's tip.
The glyph is ✓ passed, ✗ not met, ? asks, ! failed. A check still waiting, one ended by a decline and a disabled role show no chip.
A later deploy removes the chip. Its hover names the role, verdict, sha, environment and age.
#### Scenario: A check ended on the tip
- **WHEN** acceptance ended ABC-42's check not met on the deploy's tip **THEN** the card shows `✗ acceptance` and its status reads `deployed`
#### Scenario: A later deploy or a disabled role
- **WHEN** ABC-42 is deployed again **THEN** the card shows no chip until the new tip is checked
- **WHEN** the role is disabled **THEN** the card shows no chip of it
