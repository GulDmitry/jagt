## ADDED Requirements

### Requirement: A refused read does not leave a question undecided
The Master answering a session's question SHALL read only the task's worktrees. A refused read SHALL NOT by itself leave the answer undecided:
what it read and the repository's rules settle a technical choice, and the answer names what it could not read. Only a question needing a human's
fact or decision stays the human's.
#### Scenario: A read outside the task's worktrees is refused
- **WHEN** the Master answers ABC-42's question, one of its reads is refused, and what it read plus the rules settle it
- **THEN** it answers and names what it could not read
#### Scenario: The question needs a human's decision
- **WHEN** the Master answers a question that only the human's fact or decision settles
- **THEN** it stays undecided, a refused read or not
