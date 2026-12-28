## Why

The role names an accepted fix no item matched for `unmatchedDays` but proposes nothing: the removal has no request.

## What Changes

- Once per interval, one request per such fix proposes its removal as a decision record draft, and the ledger records `removal`.

## Capabilities

### Modified Capabilities
- `refine`: the removal requirement gains its request and its event.

## Impact

`job.refine`, `openspec/specs/refine`.
