## MODIFIED Requirements
### Requirement: A red base ends when the verify command passes
A `BASE_RED` stop SHALL end on `VERIFY_READ`: `BaseRedRecheckJob` runs the project's verify command again every 15 minutes while the stop stands,
for 3 days from the stop. It ends the stop on the first run that passes, clearing the failed tree's record.
The next hand-back is then verified afresh. A run that fails, or a stop older than 3 days, leaves the stop to a human's `lift`.
`UNCHANGED_FAILURE` is never re-run: it is a judgement.
#### Scenario: The base turns green
- **WHEN** ABC-42 stopped on BASE_RED because a module was not installed yet, and a later run of the verify command passes
- **THEN** the stop ends, the log says `stop voided by read` with `ref=verify command`, and the next hand-back is verified again
#### Scenario: The base stays red
- **WHEN** the verify command still fails at the next run **THEN** the stop stands
#### Scenario: An old stop is left alone
- **WHEN** ABC-42's BASE_RED stop is older than 3 days **THEN** the command is not run again and the stop stands until a lift

## REMOVED Requirements
### Requirement: Triage reads a stop onto its hover
**Reason**: Moved to `board-judgement`, which holds what the board shows of a judged task.
**Migration**: Read it in `board-judgement`; the text is unchanged.
