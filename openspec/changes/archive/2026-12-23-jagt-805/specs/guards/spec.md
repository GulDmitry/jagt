## MODIFIED Requirements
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

## ADDED Requirements
### Requirement: A done keeps the session logs for the retention
Where `archive.retentionDays` is set, `done` SHALL copy each readable session log of the task up to 10 MB to
`transcripts/<n>-<name>` in its snapshot, and `transcripts` of `finished.json` and of the `finished.jsonl` line SHALL name the copies.
A log past 10 MB, gone or unreadable keeps its original path; `<n>-<name>.not-kept` names the size of one past 10 MB.
Unset, no log is copied.

#### Scenario: A task done with retention set
- **WHEN** `archive.retentionDays` is 30 and ABC-42, with one session log, is done and its worktree cleaned
- **THEN** the snapshot holds `transcripts/01-<name>` and `finished.jsonl` and `finished.json` name that copy

#### Scenario: A task done with retention unset
- **WHEN** `archive.retentionDays` is unset and ABC-42 is done
- **THEN** no log is copied and `transcripts` keeps the original paths
