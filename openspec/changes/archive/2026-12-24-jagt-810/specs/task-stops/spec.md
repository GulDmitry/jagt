## MODIFIED Requirements

### Requirement: A round counts only while it answers the report before it
A round SHALL count only while it answers the session report the one before answered.
Every stop SHALL append `{at, task, alias, trigger, reason, status, evidence, steps}` to `stops.jsonl` beside `state.json`
(rolled at 1 MB), which `lift` leaves; `reason` is absent where the trigger has none; `steps` is the newest 20 status changes and rounds, newest last.
The reconcile job SHALL append `{at, task, alias, status, since, ceiling, reason, steps}` to `stuck.jsonl` once per `status` and `since`.
#### Scenario: A result outlives its round
- **WHEN** ABC-42's probes finish failed after you shipped it
- **THEN** nothing is relayed, reported, recorded or stopped, and the log says `verification outdated`; one on its own round is relayed as before
#### Scenario: A stop or a stuck task is logged
- **WHEN** ABC-42 stops on `BUDGET` after 22 status changes **THEN** `stops.jsonl` gains a line with `reason: budget`, `steps` its newest 20
- **WHEN** ABC-42 is `IN_PROGRESS` past its turn budget, no session or beat **THEN** one `NO_SESSION` line; none if `DONE`, stopped, held, `DEPLOYED`
