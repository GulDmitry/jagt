## Why

A live task spent 34 h of human wait: a session stopped all work on one open question, though most slices did not depend on it.

## What Changes

- A report of `outcome=question` always hands the move over and ends the turn: no code change, no new status or outcome.
- Before it asks, the session finishes every slice the question does not block, then asks the round's questions once.

## Capabilities

### Modified Capabilities

- `session-brief`: requirement "A session asks once per round and checks once per change" gains the rule; page budget kept by merging scenarios.
