## Why

The replay proof of a proposal needs the commit a red check was read on. The moves record already holds it as `tip`; the ledger dropped it.

## What Changes

- A collected item and its ledger entry carry `ref`, the commit its record named; the red-checks source sets it to the move's `tip`, every other source leaves it blank.
- An entry kept before `ref` existed reads back with a blank one.
- The task's base commit is not recorded: the replay derives it as the merge base of `ref` and the base branch. The moves record gains nothing.

## Capabilities

### Modified Capabilities
- `refine`: the records the role reads.

## Impact

`job/refine/source`, `job/refine/proposal`. No new record, file or format.
