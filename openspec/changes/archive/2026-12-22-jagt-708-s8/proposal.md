## Why

A `SILENT` stop on a turn that failed on the usage limit waited for a human lift, up to 17 h, though the limit resets on its own.
An outside cause must end on the read that disproves it.

## What Changes

- `ReconcileJob` ends a `SILENT` stop whose session failed on the CLI's rate-limit error once the reset its usage source reported has passed.

## Capabilities

### Modified Capabilities

- `task-stops`: a stop on a rate-limit failure ends on the reset.
