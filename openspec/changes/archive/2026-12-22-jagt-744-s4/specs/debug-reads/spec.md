## ADDED Requirements

### Requirement: A record file is parsed again only after it changed
`finished.jsonl` and `usage-by-day.jsonl` SHALL be parsed once and again only when their size or modification time differs from the last read or write by jagt.
#### Scenario: The finished log is read twice unchanged
- **WHEN** the finished-task list is read twice and the file did not change between the reads
- **THEN** the second read does not parse the file
#### Scenario: The usage ledger meets an edit
- **WHEN** another writer changes `usage-by-day.jsonl` between two metered calls
- **THEN** the second call folds the edited file
