## MODIFIED Requirements

### Requirement: Every stop has a writer and an ending
Every `Trigger` SHALL name the classes that build it; only `StepPolicy` builds a `TaskStop`, a rule handing it the trigger.
A stop no beat of a step ends SHALL be a `StepPolicy.StopRow`, named as its trigger.
Every ending SHALL have a trigger and a reader, and every `StopReason` a trigger.
A trigger no class builds SHALL go; a stop stored under its old name loads as its successor.
#### Scenario: A stop with no writer
- **WHEN** no class builds a trigger, or one builds it outside its row or the trigger of a `StopRow` not through it
- **THEN** `stop-has-writer-and-end` fails naming both, as it does for a class but `StepPolicy` building a `TaskStop`
#### Scenario: An ending nobody reads
- **WHEN** no trigger ends on an `Ends` value, or no class but `TaskStop` names it
- **THEN** `stop-has-writer-and-end` fails naming it
#### Scenario: A stop written as undelivered
- **WHEN** a state file holds a stop of the trigger `UNDELIVERED` **THEN** it loads as `SILENT`, ending on the session's report
