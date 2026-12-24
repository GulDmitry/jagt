## Why

A red check recorded as "red on head" gives every failing job one class, so a lint failure and a test failure count together.
The moves record names the failed jobs, and the class keeps them apart.

## What Changes

- A failed read of the head's checks journals the names of the failed jobs, read from the host only when the write happens.
- The red-checks source leads its subject with those names.

## Capabilities

### Modified Capabilities
- `refine`: a red check names its failing jobs.

## Impact

`flow/HostMove.ChecksRead` gains a field no status reads; `RoundRecord`, `RedCauses`, `job/refine/source`.
