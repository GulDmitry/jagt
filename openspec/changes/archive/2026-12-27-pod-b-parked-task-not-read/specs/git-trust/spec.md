## ADDED Requirements

### Requirement: A parked task is not read before its ship
The code reviewer's pre-ship read SHALL NOT start for a parked task, record no entry for its tree and leave its job clean;
the tree is read once the human trusts the task.

#### Scenario: A task parked on its git state is not read
- **WHEN** ABC-42's git config changed since it was trusted and its handed-back tree is unread
- **THEN** no review starts, nothing is recorded and the code reviewer's job shows no fault
