## Why

A silence or stall read after a wake and before the next alive stamp counted the slept time once: the gap was appended only at that stamp.

## What Changes

- `DowntimeRecord` counts the open gap since the last alive stamp as downtime when it is past the gap limit.

## Capabilities

### Modified Capabilities

- `shutdown`: a clock read before the next stamp leaves the sleep out too.
