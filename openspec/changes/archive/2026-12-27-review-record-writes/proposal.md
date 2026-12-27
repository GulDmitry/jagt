## Why

A record jagt keeps was written by `AtomicFiles` and its failure was thrown, logged or lost at each site: `resume <key> discard` answered "discarded" for a record it could not change, and a held start whose interrupted record could not be kept still counted its job as run.

## What Changes

- A kept-record write goes through `KeptRecords` and answers a `Writing`; the caller acts on `Unwritten`.
- `resume <key> discard` answers `start <key> not discarded: <cause>` where the record cannot be written, and the start stays.
- A held start whose interrupted record cannot be kept faults its job naming both causes.
- The row `record-writes-typed` counts every other `AtomicFiles` write; its floor only falls.

## Capabilities

### Modified Capabilities

- `shutdown`: a discard answers whether its record changed.
