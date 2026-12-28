## ADDED Requirements

### Requirement: A held start that faults leaves the next its turn
A held start whose late run throws, or whose record cannot be written, SHALL NOT keep a later held start from running.
The run SHALL go on with the next start; it runs at most one start, and the job reports the first fault where none ran.
#### Scenario: The oldest held start faults
- **WHEN** two starts wait for memory, room fits one, and the oldest throws or its record cannot be written
- **THEN** the next start runs in the same run
- **WHEN** every waiting start faults **THEN** the job reports the first fault
