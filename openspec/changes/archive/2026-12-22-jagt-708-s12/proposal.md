## Why

A restart of jagt hides in a task's wall clock: the wait report counted the time jagt was down as human wait or as unaccounted time.

## What Changes

- Each start appends the stretch jagt was down to a `downtimes` file beside the state file.
- `waitReport` leaves that time out of each human wait, prints it with the task's restarts, and prints its fresh starts.

## Capabilities

### New Capabilities

- None.

### Modified Capabilities

- `engineering`: a task's wait is reported without the time jagt was down.
- `shutdown`: a stop leaves the time jagt was down.
