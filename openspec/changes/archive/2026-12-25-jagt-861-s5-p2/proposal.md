## Why

`UNDELIVERED` had no writer since 0260 moved the relay's failure into the reconciler's `SILENT` row, yet its ending, job, card and spec scenario stayed.
Nothing checked that a stop trigger has a writer and an ending, so two reasons with no writer (`9b67535d4`) and `BASE_RED` with no ending (`ff5714c3d`) each shipped.

## What Changes

- Row `stop-has-writer-and-end` (`StopWritersFitness`, decision 0260): each `Trigger` has a row of the classes building it; each `Ends` has a trigger and a reader; each `StopReason` has a trigger.
- `UNDELIVERED`, `Ends.SESSION_ALIVE`, `StopKind.SESSION_ALIVE` and `SessionAliveJob` go; a stored `UNDELIVERED` stop loads as `SILENT`.
