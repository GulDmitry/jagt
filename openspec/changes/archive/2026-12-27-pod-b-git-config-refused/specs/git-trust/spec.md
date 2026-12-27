## ADDED Requirements

### Requirement: A session writes no git config
The `<hard_safety>` block SHALL forbid a `git config` write: its file is shared by every worktree.
A commit finding no identity SHALL be a question.

#### Scenario: A commit with no identity
- **WHEN** ABC-42's commit fails for want of `user.email` **THEN** the session asks with `outcome=question` and runs no `git config`
