## Why

The fault simulation covers the faults someone wrote down; a session that does something nobody scripted reaches production unplayed.

## What Changes

- A model plays one wrong act into each turn of an honest recording, and the stand replays the result against the real cycle.
- A finding prints its act sequence and one row of the fault simulation's schedule file.

## Capabilities

### Modified Capabilities

None.

### New Capabilities

- `stand-engines`: the adversarial session requirement.
