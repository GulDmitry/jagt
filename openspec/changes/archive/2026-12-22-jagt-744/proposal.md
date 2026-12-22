## Why

A transcript read that loads the whole session log costs heap linear in the task's age.

## What Changes

- `read_transcript` reads the newest session log from its end and no further than 4 MiB.

## Capabilities

### Modified Capabilities

- `debug-reads`: the bounds requirement adds the transcript's byte ceiling.

### New Capabilities

None.
