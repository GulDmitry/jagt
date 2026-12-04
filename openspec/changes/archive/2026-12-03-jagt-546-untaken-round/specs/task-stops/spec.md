## MODIFIED Requirements

### Requirement: An instruction carries an untaken round
Any instruction written to the session's context SHALL carry the untaken round's brief beside its own text.
#### Scenario: A ship instruction after an untaken round
- **WHEN** ABC-42 holds an untaken round and a ship instruction is written to its context
- **THEN** the context carries the instruction and the round's brief, headed as the instruction to take, also after a fresh or carried start
