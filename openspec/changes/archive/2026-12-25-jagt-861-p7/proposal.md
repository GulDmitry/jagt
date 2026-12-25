## Why

A spec that lists part of a closed set leaves the next member unwritten: the call kinds, the stop triggers and the stop reasons each had members no spec named.

## What Changes

- `spec-names-every-member` fails when an enum is named in three or more of its constants by some spec and no spec names them all.
- `unpriced-cost` names every call kind, `task-stops` the triggers and the reason it lacked.

## Capabilities

### New Capabilities

### Modified Capabilities

- `unpriced-cost`: every call kind is named.
- `task-stops`: the triggers and the reason no spec named are named.
