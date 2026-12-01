## MODIFIED Requirements

### Requirement: Starting a task
`do` SHALL cut a branch from the project's base into its own worktree, an agent in it; at most `maxTasks` open, 50 unless `jagt.yml` sets it.
A message opening a task SHALL carry `mode` `auto` or `plan`, `branchStrategy` `fresh`, `recreate` or `resume`, an http(s) `ticketUrl`.
#### Scenario: A task starts
- **WHEN** you run `do ABC-42`, or `do ABC-42 <project>`
- **THEN** branch `ABC-42` is cut from the project's base
- **WHEN** you run `do <project> <what to do…>`
- **THEN** your words are the instructions; four words at most on what the work changes, a lightest-model reading, name the branch
- **WHEN** no reading is available
- **THEN** the task opens all the same, your opening words naming the branch
- **WHEN** you run `do ABC-42 from <branch>`
- **THEN** it is cut from that branch and the request targets it ([git](../git/spec.md))
#### Scenario: Plan before code
- **WHEN** you pick `plan first`
- **THEN** the card reads `plan waiting`; `approve-plan` starts the session on it
#### Scenario: A task past the cap
- **WHEN** `maxTasks` tasks are open (50, or 10 where `jagt.yml` says 10), or the task is on the board, and you start it
- **THEN** it is refused before anything is cut, naming the cap, or the board: open its tab or press done on it
#### Scenario: A message with a value no door takes
- **WHEN** a task is opened with `mode=fast`, `branchStrategy=copy` or `ticketUrl=ABC-42`
- **THEN** it is refused naming `mode`, `branchStrategy` or `ticketUrl`, and nothing is cut
