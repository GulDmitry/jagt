## ADDED Requirements

### Requirement: A red base ends when the verify command passes
A `BASE_RED` stop SHALL end on `VERIFY_READ`: `BaseRedRecheckJob` runs the project's verify command again every 15 minutes while the stop stands,
for 3 days from the stop, and ends it on the first run that passes. The ending clears the failed tree's record, so the next hand-back is verified afresh.
A run that fails, or a stop older than 3 days, leaves the stop to a human's `lift`. `UNCHANGED_FAILURE` is never re-run: it is a judgement.
jagt's own `setupCommand` runs before the session starts ([task-start](../task-start/spec.md)), so a verify the job starts never precedes it.
#### Scenario: The base turns green
- **WHEN** ABC-42 stopped on BASE_RED because a module was not installed yet, and a later run of the verify command passes
- **THEN** the stop ends, the log says `stop voided by read` with `read=verify command`, and the next hand-back is verified again
#### Scenario: The base stays red
- **WHEN** the verify command still fails at the next run **THEN** the stop stands
#### Scenario: An old stop is left alone
- **WHEN** ABC-42's BASE_RED stop is older than 3 days **THEN** the command is not run again and the stop stands until a lift
