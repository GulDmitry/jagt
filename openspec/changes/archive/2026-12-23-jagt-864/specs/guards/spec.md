## MODIFIED Requirements
### Requirement: An edit waits for a whole read of its rule's doc
`scripts/guards/read-first.sh` SHALL refuse an edit of a file a rule pointer covers until the session has read its doc whole.
A read by one of the session's agents counts. A Read with `offset` or `limit` does not.
The guard SHALL read only the session's own logs, and only the bytes added since its last check.
So an edit costs the same whatever a log weighs.
#### Scenario: A session read the first lines
- **WHEN** the session's only Read of the doc has `limit: 5` **THEN** the edit is refused, naming the doc
#### Scenario: A session read the whole doc
- **WHEN** the session has one Read of the doc with no `offset` and no `limit` **THEN** the edit passes
#### Scenario: A repeat edit under a huge log
- **WHEN** an agent edits again with a 500 MB session log present **THEN** the guard answers in under 100 ms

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
