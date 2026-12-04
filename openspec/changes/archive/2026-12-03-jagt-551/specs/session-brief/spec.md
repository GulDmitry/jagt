## ADDED Requirements

### Requirement: A change a user sees repeats the project's look
The `context` rules SHALL tell a session to build a change a user sees from the repository's style book or design system.
Without one it SHALL repeat the nearest element of its kind; a pattern neither holds SHALL be a question, checked by the designer.
#### Scenario: A style book exists
- **WHEN** ABC-42 adds a table's filter row and the repository holds a style book **THEN** the session builds the row from it
#### Scenario: No style book
- **WHEN** ABC-42 adds a table, no style book exists and every table keeps its filters on one line **THEN** the new one does too
