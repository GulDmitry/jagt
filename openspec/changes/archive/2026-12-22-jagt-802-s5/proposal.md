## Why

A round repeats by its host ids, never by the model's failure line or the note text (decision 0291). The loop counts must read that key.

## What Changes

- A round repeats when its `RoundKey` is the same; the stalled and ship counts derive from the round log, none stored.
- The requirement is rewritten in the lines it held: scenarios fold, every fact stays.

## Capabilities

### Modified Capabilities

- `task-stops`: the loop guards compare round keys.
