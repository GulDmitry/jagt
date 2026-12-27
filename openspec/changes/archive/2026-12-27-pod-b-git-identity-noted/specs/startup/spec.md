## ADDED Requirements

### Requirement: A host with no commit identity is said at start
A start SHALL note, and go on, each of `user.name` and `user.email` the host's global git config leaves unset, with the command that sets it.
A task's commit fails without them and a session may not set them.
#### Scenario: A host with no commit identity
- **WHEN** the host's global git config sets no `user.email` and you start jagt
- **THEN** it starts and logs one WARN naming `user.email` and `git config --global user.email <value>`; a set `user.name` is not named
