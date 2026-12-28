## MODIFIED Requirements

### Requirement: Every stop has a writer and an ending
Every `Trigger` SHALL name the classes that build it; only `StepPolicy` builds a `TaskStop`, a rule handing it the trigger.
Every ending SHALL have a trigger and a reader, and every `StopReason` a trigger.
A trigger no class builds SHALL go; a stop stored under its old name loads as its successor.
#### Scenario: A stop with no writer
- **WHEN** no class builds a trigger, a class builds one outside its row, or a class but `StepPolicy` builds a `TaskStop`
- **THEN** `stop-has-writer-and-end` fails naming both
#### Scenario: An ending nobody reads
- **WHEN** no trigger ends on an `Ends` value, or no class but `TaskStop` names it
- **THEN** `stop-has-writer-and-end` fails naming it
#### Scenario: A stop written as undelivered
- **WHEN** a state file holds a stop of the trigger `UNDELIVERED`
- **THEN** it loads as `SILENT`, which ends on the session's report
