## ADDED Requirements
### Requirement: A replayed run reads its round
The `replay` code host SHALL read every request's round as read: no open thread, no failing job, one head that never moves.
#### Scenario: A replayed request is swept
- **WHEN** a replayed run ships and ABC-42's request is swept **THEN** its round is read, never unread, and nobody is asked
