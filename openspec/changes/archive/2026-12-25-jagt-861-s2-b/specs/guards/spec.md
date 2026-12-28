## ADDED Requirements

### Requirement: A protected change stops the task once
A hand-back showing the protected change a task last stopped on, the same path in the same tree, SHALL owe no second stop.
A change of path or tree, and a path no one could read, SHALL stop it again.
#### Scenario: A protected change stops the task once
- **WHEN** a hand-back changes `ci/lint.yml`, the task is stopped and lifted, and the next hand-back shows the same change **THEN** no stop is owed
- **WHEN** the next hand-back changes the tree again or another protected path **THEN** it stops as `PROTECTED_PATH`
- **WHEN** the changed paths are unread **THEN** it stops each time
