## Why

The Master's strike file, intake's turned-away keys and a checker's verdicts are read whole on every use, so the cost grows with the file.

## What Changes

- Each of the three files is read by its last 64 KiB; older lines are forgotten.
- Intake appends a turned-away key instead of rewriting the file.
- A checker writes a task's verdict last, so the newest verdicts stay inside the window.

## Capabilities

### Modified Capabilities

- `debug-reads`: a new requirement holds the tail read of the three marker files.

### New Capabilities

None.
