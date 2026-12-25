## Why

`LoopBreaker`, `RateLimitEnding` and eight owed-stop callers each named a stop's trigger themselves, so a trigger had as many homes as callers and the row `stop-has-writer-and-end` could only list them, never hold them to one table.

## What Changes

- `StepPolicy.StopRow` names each stop no step's beat ends on, as its trigger; a rule gets its `StopDue` from `row.due(evidence)`.
- `LoopBreaker` moves to `flow/` beside `StepPolicy`; `OwedStops.owe` and `TaskStops.stop` take a `StopDue`.
- Row `stop-has-writer-and-end` also fails a class that builds the trigger of a `StopRow` without it. No behaviour changes.
