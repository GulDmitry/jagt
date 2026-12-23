## ADDED Requirements

### Requirement: A class fixed in many families fails the build
The row `families-per-class` SHALL fail when one main class took fix commits of more distinct defect families than its ceiling in 30 days, and when the count fell below it.
#### Scenario: A class gains a family past the ceiling
- **WHEN** the fix commits of 30 days touch one main class under more distinct `Defect-family:` values than `L` excepted exceed the ceiling **THEN** `families-per-class` fails naming the class and its families
- **AND** a count below the ceiling fails asking to lower it
