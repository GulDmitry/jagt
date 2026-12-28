## MODIFIED Requirements

### Requirement: A debug answer is capped in characters
A `read_record` answer SHALL hold at most 200000 characters and a `read_screen` answer at most 100000.
Past its cap, the newest are kept and the first line names the count left out.
The `threads` answer SHALL keep its first 200000 characters and name the count after them.
`list_tasks` SHALL cut a task's title at 200 characters and its message at 500, naming the count cut.
#### Scenario: An answer past its cap
- **WHEN** a `read_record` or `read_screen` answer is longer than its cap
- **THEN** it ends with the newest characters up to the cap, and its first line names how many earlier characters it left out
#### Scenario: A message past its cap
- **WHEN** a task's message holds 507 characters
- **THEN** `list_tasks` shows its first 500 and "… 7 more characters"

### Requirement: A round brief quotes the newest lines of a failing check
A review round's brief SHALL quote at most the newest 100 lines of a failing check, and count the earlier lines left out.
#### Scenario: A failing check's log is longer than its cap
- **WHEN** a check's failure text holds 101 lines
- **THEN** the brief's checks section starts with "… 1 earlier lines" and holds the newest 100

### Requirement: A record file is parsed again only after it changed
`finished.jsonl` and `usage-by-day.jsonl` SHALL be parsed once.
They SHALL be parsed again only when their size or modification time changed since jagt last read or wrote them.
#### Scenario: The finished log is read twice unchanged
- **WHEN** the finished-task list is read twice and the file did not change between the reads
- **THEN** the second read does not parse the file
#### Scenario: The usage ledger meets an edit
- **WHEN** another writer changes `usage-by-day.jsonl` between two metered calls
- **THEN** the second call folds the edited file
