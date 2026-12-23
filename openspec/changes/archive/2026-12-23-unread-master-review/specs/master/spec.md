## ADDED Requirements
### Requirement: An unread plan or round is no question
#### Scenario: A plan or round no role could read
- **WHEN** every role fails to read a plan or round, or none reads it **THEN** the verdict is unread, not a question: nobody asked
- **AND** the session is told nothing and keeps its status; a plan stays `PLAN_PENDING`, its `approve-plan` yours, the Master's log names the cause
