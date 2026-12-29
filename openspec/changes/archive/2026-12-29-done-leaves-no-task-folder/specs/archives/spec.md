## ADDED Requirements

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
