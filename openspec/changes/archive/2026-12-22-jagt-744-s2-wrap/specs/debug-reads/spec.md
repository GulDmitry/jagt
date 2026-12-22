## MODIFIED Requirements

### Requirement: A debug answer is capped in characters
A `read_record` answer SHALL hold at most 200000 characters and a `read_screen` answer at most 100000:
past it, the newest are kept and the first line names the count left out.
The `threads` answer SHALL keep its first 200000 characters and name the count after them.
`list_tasks` SHALL cut a task's title at 200 characters and its message at 500, naming the count cut.
#### Scenario: An answer past its cap
- **WHEN** a `read_record` or `read_screen` answer is longer than its cap
- **THEN** it ends with the newest characters up to the cap, and its first line names how many earlier characters it left out
#### Scenario: A message past its cap
- **WHEN** a task's message holds 507 characters
- **THEN** `list_tasks` shows its first 500 and "… 7 more characters"
