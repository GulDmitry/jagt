## Why

Each tracker intake poll, every 10 minutes, wrote its whole ~147K prefix again: the 5-minute cache had expired between polls.

## What Changes

- A headless call of a polled kind whose cadence is over 5 and at most 60 minutes caches for one hour; every other call keeps five minutes.

## Capabilities

### Modified Capabilities

- `protocol`: the cache TTL of a paid read follows its cadence.
