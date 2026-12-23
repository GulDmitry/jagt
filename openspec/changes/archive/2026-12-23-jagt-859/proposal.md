## Why

Five of the eight postmortem trailers of a fix steer no check; each costs a turn (decision 0317, amending 0308).

## What Changes

- A Defect-family commit carries `Class`, `Uncaught` and `Prevents`, and is refused for lacking one, never for lacking `Written`, `Unseen`, `Kind`, `Holds` or `Spec`.
- The investigation requirement no longer asks a fix commit for `Kind`, `Holds` and `Spec`.

## Capabilities

### Modified Capabilities

- `spec-changes`: the postmortem requirement names the three trailers; the investigation requirement drops its commit trailers.
