## Why

A flow tagged `ABC-312` ran when `ABC-31` was asked: the driver's selection was a prefix match, the report judged by an equal tag.

## What Changes

- The flow selection ends each id at a word boundary, so it selects what the report judges.

## Capabilities

### Modified Capabilities

- `acceptance-probes`: a requirement for exact flow selection.

### New Capabilities

None.
