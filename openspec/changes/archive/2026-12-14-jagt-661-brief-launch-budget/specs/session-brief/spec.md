## ADDED Requirements

### Requirement: Judging a review comment is told with the review round
The `round-not-ready` and `round-threads` steps SHALL tell a session to judge each comment: never implement one it believes wrong, stay in the ticket's scope, name a right comment outside it as a task of its own.
The `context` section SHALL NOT hold these lines, and SHALL keep the round's `outcome` values and that a task contradicting what the code guarantees is a question.
#### Scenario: A comment beyond the ticket
- **WHEN** ABC-42's review round holds a right comment outside the ticket **THEN** the round's step tells the session to change nothing and name it as its own task
