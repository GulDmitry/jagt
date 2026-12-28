## ADDED Requirements

### Requirement: An edit waits for a whole read of its rule's doc
`scripts/guards/read-first.sh` SHALL refuse an edit of a file a rule pointer covers until the session has read its doc whole.
A read by one of the session's agents counts. A Read with `offset` or `limit` does not.
#### Scenario: A session read the first lines
- **WHEN** the session's only Read of the doc has `limit: 5` **THEN** the edit is refused, naming the doc
#### Scenario: A session read the whole doc
- **WHEN** the session has one Read of the doc with no `offset` and no `limit` **THEN** the edit passes
