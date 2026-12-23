## MODIFIED Requirements
### Requirement: Tracker stages open and close tasks
Off by default, a tracker stage SHALL open or close a task with no human action (`tracker`).
`tracker.screen`, empty by default, SHALL hold refuse patterns over a ticket's text and an allow-list of attachment types.
A match SHALL refuse the take before any session reads it, with a typed reason, the ticket untouched.

#### Scenario: Start and landed stages
- **WHEN** an item reaches the start stage, then the landed stage
- **THEN** its task opens itself, then closes itself, its work having left the worktree
- **WHEN** its text matches `refusePatterns` or an attachment type is not allowed **THEN** no task opens; you are told once, the ticket untouched
