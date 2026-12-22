## Why

A silent step stalled the cycle with no record: the watchdog logged a silence of its own, a refused reply and an exhausted wait wrote stops outside
the reconcile job. Decision 0260 gives every stop of a step's policy one writer and one telling.

## What Changes

- A step whose policy ran out logs one ERROR line, sets one told mark and shows one head chip, until the read that ends its stop.
- The watchdog's silence alert and its mark are deleted.
- A refused reply's MISS stop and an exhausted wait's WAIT stop are owed; the reconcile job writes them.

## Capabilities

### New Capabilities

### Modified Capabilities

- `attention`: a step's spent policy is told once, on the head.
