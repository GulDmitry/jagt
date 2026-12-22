## Why

A fresh start for the context limit had no bound: a task started 22 sessions in 95 s and 130+ in a row (measured 2026-12-20).

## What Changes

- `orchestrator.agent.freshStartCap` (default `10`) bounds the fresh starts for the context limit per task.
- Past the cap no fresh session starts; the task stops as `FRESH_STARTS`, its evidence naming the count.
- A relay sent to a session started fresh less than a minute ago starts no second one.
- The count and the last start live on the task's session record and survive a restart of jagt.
- Out of scope: composing a long task into parts, compaction.

## Capabilities

### New Capabilities

### Modified Capabilities

- `cold-prompts`: a new requirement bounds fresh starts for the context limit.
