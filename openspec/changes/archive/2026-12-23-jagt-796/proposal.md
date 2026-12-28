## Why

`stats` showed where open work's clock went and what finished work cost, but not how fast finished work reached market, how often review passed first time, or why tasks stopped. A stop a human lifted left no trace.

## What Changes

- `stats` ends with a delivery section over finished tasks: median and p85 per stage, the share approved at first review, the rounds that ended in a deploy, and stops by reason.
- A task counts each stop set on it (`Standing.stopTally`); a finished row keeps the count as `stops`.
