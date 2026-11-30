## ADDED Requirements

### Requirement: A renamed or retired key is carried in the local configuration
A change that renames or retires a `jagt.yml` key SHALL leave the local `jagt.yml` on the new key in the same commit.
The harness check SHALL read the local `jagt.yml` when it exists and fail naming each old key it holds with its new key;
the commit gate SHALL refuse a commit while that check is red.
#### Scenario: An old key left in the local file
- **WHEN** the local `jagt.yml` holds `viewer.tmuxSession` after the rename to `viewer.session`
- **THEN** the harness check fails naming `orchestrator.viewer.tmuxSession` and `orchestrator.viewer.session`
#### Scenario: The local file carried
- **WHEN** the local `jagt.yml` holds only current keys
- **THEN** the harness check passes
#### Scenario: No local file
- **WHEN** no local `jagt.yml` exists
- **THEN** the harness check passes and names nothing
