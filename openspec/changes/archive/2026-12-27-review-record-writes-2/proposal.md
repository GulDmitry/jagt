## Why

Fourteen writers still called `AtomicFiles` directly, each throwing, logging or losing a failed write its own way. The usage job told its banners and ran green though the levels it fired could not be kept.

## What Changes

- Every remaining kept-record writer goes through `KeptRecords`; each caller acts on `Unwritten` as its site already handled a failed write (a WARN with its cause, or a fault).
- The usage job faults where the alert levels cannot be kept; its banners are still sent.
- The row `record-writes-typed` falls to what is not a kept record.

## Capabilities

### Modified Capabilities

- `usage-limits`: the usage job's outcome names a failed alert write.
