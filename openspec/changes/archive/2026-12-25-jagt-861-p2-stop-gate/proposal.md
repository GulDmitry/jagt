## Why

`LoopBreaker`, `RateLimitEnding`, `OwedStops` and `TaskStops` each built a `TaskStop` themselves, so register row P2 (finish 0260) stayed open and a stop's shape had four more homes than its table.

## What Changes

- `StepPolicy.stop(trigger, at, evidence)` is the one place a `TaskStop` is built; `StepPolicy` is public for it.
- `LoopBreaker` returns a `StopDue` (trigger and evidence); `TaskStops` turns it into a stop through `StepPolicy`.
- Row `stop-has-writer-and-end` also counts a class but `StepPolicy` calling `new TaskStop`, at max 0. No behaviour changes.
