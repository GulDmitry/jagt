## MODIFIED Requirements

### Requirement: A failed check's stop shows its output
A stop set because a check failed (`UNCHANGED_FAILURE`, `BASE_RED`, `ACCEPTANCE_FAILED`) SHALL carry that check's output as its
evidence, which the card shows. A hand-back of a tree whose verification failed SHALL run the check once more.
Green hands back. Red stops the task with the re-run's output, as `BASE_RED` where it names only files outside the task's diff against its merge base.
No run follows that stop. Evidence past `TaskStops.MAX_EVIDENCE` characters ends with `[cut]`.

#### Scenario: A fix outside the tracked files
- **WHEN** ABC-42's verification failed on a missing dependency, the session ran `npm ci` and handed back the same tree
- **THEN** the verify command runs again and passes, and the hand-back goes on as green

#### Scenario: The same failure again
- **WHEN** the re-run of a hand-back of the same tree fails again
- **THEN** the task stops as `UNCHANGED_FAILURE` and the stop's evidence holds the re-run's output, not the first run's
- **AND** the verify command is not run a third time while that stop is pending

#### Scenario: Output too long to keep
- **WHEN** a stop's evidence is longer than the cap
- **THEN** it is kept up to the cap and ends with `[cut]`
