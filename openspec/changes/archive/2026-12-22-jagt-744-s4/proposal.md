## Why

The finished-task log and the usage ledger are parsed whole on every call, so a `done` or a metered call costs time and heap linear in the file.

## What Changes

- The finished-task list is parsed once and again only after its file changed.
- The usage ledger is parsed once and again only after its file changed by another writer.

## Capabilities

### Modified Capabilities

- `debug-reads`: a new requirement holds the parse-once rule of the two records.

### New Capabilities

None.
