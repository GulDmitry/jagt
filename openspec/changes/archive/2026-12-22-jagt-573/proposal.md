## Why

A Read with `limit` of a rule's doc opens the file and reads five lines, yet `read-first.sh` took it as read.

## What Changes

- `read-first.sh` counts only a Read of the doc without `offset` or `limit`.

## Capabilities

### Modified Capabilities

- `guards`: a new requirement for the read-first guard.

### New Capabilities

None.
