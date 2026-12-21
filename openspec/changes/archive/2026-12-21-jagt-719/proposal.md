## Why

A 429 with `Retry-After: 0` set no cooldown, so the next read hit the limit again, each logged as ERROR.

## What Changes

- A `Retry-After` below 5 minutes cools down for 5 minutes.
- A rate-limited read logs one WARN per cooldown, never ERROR.

## Capabilities

### Modified Capabilities

- `usage-limits`: the rate-limit scenario's floor and log level.
