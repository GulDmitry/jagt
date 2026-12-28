## Why

A machine that sleeps while jagt runs counts as a session's silence and a conflict's stall: only the wait report left the recorded downtimes out.

## What Changes

- A session's silence and a deploy conflict's stall leave each recorded downtime out, through one reader of `downtimes`.

## Capabilities

### Modified Capabilities

- `shutdown`: a stop and a sleep leave the time jagt was down out of every clock.
