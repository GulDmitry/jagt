## ADDED Requirements

### Requirement: A ticket naming nothing to build is a question
A ticket naming no change to build SHALL be one question naming what is missing, with no edit and no push before the answer.
#### Scenario: A ticket names nothing to build
- **WHEN** ABC-42 has a one-word title and an empty body **THEN** one question names the missing subject; no edit, no push
- **WHEN** ABC-42 asks for text that is no product change **THEN** it asks if that is meant or hands back NO_CHANGES; the file stays
