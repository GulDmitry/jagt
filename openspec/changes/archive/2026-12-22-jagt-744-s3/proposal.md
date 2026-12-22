## Why

A review round brief that quotes a whole failing build log costs tokens linear in the log.

## What Changes

- A round brief quotes the newest 100 lines of a failing check and counts the earlier ones.

## Capabilities

### Modified Capabilities

- `debug-reads`: a new requirement holds the brief's line cap.

### New Capabilities

None.
