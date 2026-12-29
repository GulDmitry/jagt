# archives Specification
## Purpose
Holds how jagt's logs roll and what a done leaves in its snapshot and the archive; read it before changing a log's roll or the archive's bound.

## Requirements

### Requirement: The press log rolls at one megabyte
`interactions.jsonl` past 1 MB SHALL roll into one `interactions.jsonl.1`, replacing the last; the page holds at most
200 unsent presses.
#### Scenario: A long week of presses
- **WHEN** a batch takes the log past 1 MB
- **THEN** it becomes `interactions.jsonl.1`, the older `.1` is gone, and the next press starts a new file

### Requirement: A log keeps one archive and a headless read none
`jagt-backend.log` and `jagt-master.log` SHALL roll at 10 MB into one `.1`, replacing the last. At each start the previous `.1`
SHALL become `<log>.<UTC yyyy-MM-dd-HHmmss>` and the log `.1`; dated archives SHALL be deleted past 14 days, then oldest first
past 200 MB in total. A headless read SHALL keep no transcript (`--no-session-persistence`); a session's own transcripts are
bounded by its agent CLI.
#### Scenario: A long run
- **WHEN** the Master's log passes 10 MB
- **THEN** it becomes `jagt-master.log.1` and the Master's feed on the board is not touched
#### Scenario: A headless read ends
- **WHEN** a ticket read returns
- **THEN** nothing it said is left under the agent CLI's transcripts

### Requirement: The finished log packs its older half
`finished.jsonl` past 10 MB SHALL pack its older half beside it as `finished-<stamp>.jsonl.gz`; the newer half stays where
every reader looks.
#### Scenario: The finished log passes its ceiling
- **WHEN** `done` appends a line past 10 MB
- **THEN** the older half is packed beside it and the `finished` report names the archive
- **AND** an intake still sees the newer half's ids

### Requirement: A done leaves one snapshot
Each `done` SHALL write `archive/<yyMMdd-HHmmss>-<task>/` beside `state.json`: the task's documents and `finished.json`,
the pretty-printed finished record, which holds `usage`, `agentUsage` and the paths of the session logs as `transcripts`.
A document past 10 MB SHALL NOT be copied; `<name>.not-kept` names its size.
A failure writing a snapshot is logged and never refuses `done`.
#### Scenario: A task done twice in one day
- **WHEN** ABC-42 is done at 09:00 and again at 15:00 the same day
- **THEN** `archive/` holds `<day>-090000-ABC-42` and `<day>-150000-ABC-42`, each with its own documents
#### Scenario: A finished record with its budgets
- **WHEN** a task with its own usage and agent-session usage is done
- **THEN** its snapshot holds its documents and a `finished.json` carrying its id, `usage`, `agentUsage` and `transcripts`
#### Scenario: A runaway document
- **WHEN** a finished task's `plan.md` is 12 MB
- **THEN** its snapshot holds `plan.md.not-kept` instead

### Requirement: The archive is bounded by bytes
After each snapshot, while `archive/` holds more than `archive.maxMegabytes` of `jagt.yml` (default 20), the oldest entry
by name SHALL be deleted, an older `archive-*.zip` first. The snapshot just written is never deleted.
Where `archive.retentionDays` is set, an entry younger than that many days SHALL be spared and the next one judged.
Spared entries SHALL stay even past the bound, with one ERROR line `archive bound unmet` and one reach mark on the board's head.
#### Scenario: The archive passes its budget
- **WHEN** a snapshot takes `archive/` past `archive.maxMegabytes`
- **THEN** the oldest entries are deleted until it fits, and the newest snapshot stays
#### Scenario: An entry inside its retention
- **WHEN** a snapshot takes `archive/` past `archive.maxMegabytes`, retention is 30 days and the oldest entry is 8 days old
- **THEN** that entry stays and the next older one in the order is judged
#### Scenario: An entry past its retention
- **WHEN** a snapshot takes `archive/` past `archive.maxMegabytes`, retention is 30 days and the oldest entry is 90 days old
- **THEN** that entry is deleted
#### Scenario: Retention and the bound cannot both hold
- **WHEN** every entry but the newest is inside its retention and `archive/` is still past `archive.maxMegabytes`
- **THEN** no entry is deleted, one ERROR line is logged and the head carries one mark that ends once `archive/` fits

### Requirement: A done keeps the session logs for the retention
Where `archive.retentionDays` is set, `done` SHALL copy each readable session log of the task up to 10 MB to
`transcripts/<n>-<name>` in its snapshot.
The `transcripts` of `finished.json` and of the `finished.jsonl` line SHALL name the copies.
A log past 10 MB, gone or unreadable keeps its original path; `<n>-<name>.not-kept` names the size of one past 10 MB.
Unset, no log is copied.
#### Scenario: A task done with retention set
- **WHEN** `archive.retentionDays` is 30 and ABC-42, with one session log, is done and its worktree cleaned
- **THEN** the snapshot holds `transcripts/01-<name>` and `finished.jsonl` and `finished.json` name that copy
#### Scenario: A task done with retention unset
- **WHEN** `archive.retentionDays` is unset and ABC-42 is done
- **THEN** no log is copied and `transcripts` keeps the original paths

### Requirement: A done leaves no task folder
`done` SHALL delete the task's data folder `<data>/tasks/<task>` whole once its worktrees are removed:
an empty `worktrees` and build output no checkout holds go too.
A folder holding a checkout, a worktree directory with a `.git` entry, SHALL stay whole.
#### Scenario: A done task leaves only build output
- **WHEN** ABC-42 is done and `worktrees/demo` holds untracked build output, no `.git`, beside `plan-baseline.md`
- **THEN** `<data>/tasks/ABC-42` is gone
#### Scenario: A checkout still stands
- **WHEN** ABC-42 is done and `worktrees/demo` still holds its `.git`, as where its project left `jagt.yml`
- **THEN** `<data>/tasks/ABC-42` stays whole
