## MODIFIED Requirements
### Requirement: A repeated failure lifts on the next tier
`lift` is a stopped card's only lift verb. On an UNCHANGED_FAILURE stop it SHALL start the session fresh on the next rung of `agent.tiers`,
which may name another CLI. The work carries over through `task_notes.md`. Any other stop, and the last rung, lift as before.
The Master's `lift` is the same verb; nothing lifts on a rung unasked.
A repeated failure naming only files the task did not change SHALL stop on BASE_RED instead. That stop lifts on its own rung.
#### Scenario: A repeated failure is lifted on the next tier
- **WHEN** ABC-42 stops on UNCHANGED_FAILURE on rung one, `sonnet` at `medium`, and `agent.tiers` holds `sonnet` at `high` next, and you press `lift`
- **THEN** the stop is lifted, its count starts anew, and the session starts fresh on `sonnet` at `high` with the same `task_notes.md`
- **AND** the title hover reads `session runs a rung up, on sonnet at high`
#### Scenario: A red base is named on the stop
- **WHEN** ABC-42's verification fails again in `src/Base.ts`, which its diff does not hold
- **THEN** the stop is BASE_RED, its evidence lists `src/Base.ts`, and its advice is to wait until the base compiles
#### Scenario: Any other stop lifts on its own tier
- **WHEN** ABC-42 stops on ROUNDS, or on UNCHANGED_FAILURE while its session runs on the last rung, and you press `lift`
- **THEN** the stop is lifted and the session is not restarted **AND** the card offers no second lift verb
#### Scenario: A lift verifies the same tree again
- **WHEN** ABC-42 stops on UNCHANGED_FAILURE, you fix what failed outside its tree (a stale cache), and press `lift`
- **THEN** its next hand-back of the same tree is verified again, never stopped on the earlier failure
#### Scenario: The tier is never sticky
- **WHEN** ABC-42 runs on rung two after a lift, and its session later starts again, or you press `lift` on its next stop
- **THEN** the next start is on its starting rung, and the record names no higher rung as running

### Requirement: A red base ends when the verify command passes
A `BASE_RED` stop SHALL end on `VERIFY_READ`: `BaseRedRecheckJob` runs the project's verify command again every 15 minutes while the stop stands,
for 3 days from the stop. It ends the stop on the first run that passes, clearing the failed tree's record.
The next hand-back is then verified afresh. A run that fails, or a stop older than 3 days, leaves the stop to a human's `lift`.
`UNCHANGED_FAILURE` is never re-run: it is a judgement.
#### Scenario: The base turns green
- **WHEN** ABC-42 stopped on BASE_RED because a module was not installed yet, and a later run of the verify command passes
- **THEN** the stop ends, the log says `stop voided by read` with `read=verify command`, and the next hand-back is verified again
#### Scenario: The base stays red
- **WHEN** the verify command still fails at the next run **THEN** the stop stands
#### Scenario: An old stop is left alone
- **WHEN** ABC-42's BASE_RED stop is older than 3 days **THEN** the command is not run again and the stop stands until a lift

## ADDED Requirements
### Requirement: A verify the job starts never precedes the setup command
jagt's own `setupCommand` SHALL run before the session starts ([task-start](../task-start/spec.md)), so a verify the job starts never precedes it.
#### Scenario: A project holds a setup command
- **WHEN** a project holds a `setupCommand` and a session of it starts
- **THEN** the setup command runs before the session and so before any verify the job starts
