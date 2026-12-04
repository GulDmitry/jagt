## ADDED Requirements

### Requirement: A plan's question is asked once over the same inputs
The Master SHALL read a plan again only once the plan, its quoted texts or the git distrust moved since its read asked a question.
#### Scenario: A plan read over a changed git config
- **WHEN** the Master's read of ABC-42's plan asked you because its git config changed since trusted
- **AND** the session hands the same plan back
- **THEN** the Master neither reads it again nor asks you again
- **WHEN** you then press `trust`, or type to the session
- **THEN** the plan is read again
