## MODIFIED Requirements

### Requirement: An edit waits for a whole read of its rule's doc
`scripts/guards/read-first.sh` SHALL refuse an edit of a file a rule pointer covers until the session has read its doc whole.
A read by an agent of the session counts; a Read with `offset` or `limit` does not, nor does an Edit or Write.
A read counts in the edited file's tree alone; the refusal names the doc by its absolute path there.
The guard SHALL read only the session's own logs, and only the bytes added since its last check.
#### Scenario: A session read the first lines
- **WHEN** the session's only Read of the doc has `limit: 5` **THEN** the edit is refused, naming the doc
#### Scenario: A session read the whole doc
- **WHEN** the session has one Read of the doc with no `offset` and no `limit` **THEN** the edit passes
#### Scenario: A read in another tree
- **WHEN** the session read the doc in the checkout and edits a file of its worktree **THEN** the edit is refused, naming the worktree's doc
#### Scenario: A read in the tree of the edited file
- **WHEN** the session read the doc in the worktree it edits, by any path spelling of that tree **THEN** the edit passes
#### Scenario: An edit of the doc is no read
- **WHEN** the session only edited or wrote the doc **THEN** the edit is refused
#### Scenario: A repeat edit under a huge log
- **WHEN** an agent edits again with a 500 MB session log present **THEN** the guard answers in under 2 s, JVM start included
