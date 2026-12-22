## MODIFIED Requirements

### Requirement: A judge round claim is undone and claimed once
A headless role's claim SHALL stamp the reconcile job's judge round beat.
Past its ceiling unanswered, the reconcile job SHALL undo the claim and write it once more; past the next, the Master SHALL leave it to the human.
A miss or an acceptance stop SHALL be recorded as a fact the reconcile job stops the task on; every fact owed SHALL stay until written, oldest first.
#### Scenario: A claim unanswered past its ceiling
- **WHEN** ABC-42's claim a headless role wrote is unanswered past its ceiling
- **THEN** the reconcile job undoes it and claims once more
- **WHEN** the claim is still unanswered past the next ceiling
- **THEN** the Master leaves the judge round to the human and the turn is theirs
#### Scenario: A miss or a failed check stops on the reconcile job's tick
- **WHEN** no case sends a step at ABC-42's status, and then acceptance fails or lacks an input, before the next tick
- **THEN** both facts are recorded; the reconcile job stops the task on the first and the second stays owed
