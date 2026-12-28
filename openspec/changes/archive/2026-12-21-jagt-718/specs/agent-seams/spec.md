## ADDED Requirements

### Requirement: A refused read is no failure
A Master read SHALL report `failure` only for a fact it could not read at all.
A read the fence refuses, or one another read replaced, SHALL NOT be a failure; `review_replies.md` is fenced.
A review run SHALL allow read-only shell reads in the task's worktree, never their writing forms.
#### Scenario: Another read gave the same fact
- **WHEN** the Master's read of ABC-42's `plan.md` is refused and another read gives the same fact
- **THEN** its decision stands and `failure` is blank
#### Scenario: The answer meets the fenced file
- **WHEN** the Master answers a question and `review_replies.md` is fenced
- **THEN** it decides from the code and the question
#### Scenario: A read-only command
- **WHEN** a Master review runs `grep` or `git ls-tree` in the task's worktree
- **THEN** it is allowed; `find -exec` and `rg --pre` are refused

### Requirement: The ticket read names the criteria field
Where `tracker.criteriaField` is set, the ticket read and the Master's prompts SHALL name that tracker field
as holding the acceptance criteria.
#### Scenario: Criteria sit in a custom field
- **WHEN** ABC-42's criteria sit in the field `tracker.criteriaField` names
- **THEN** the ticket read's prompt names the field, so the ticket text holds the criteria
