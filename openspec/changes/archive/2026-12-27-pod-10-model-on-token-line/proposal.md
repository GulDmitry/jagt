## Why

The `assistant call tokens` line carries tokens but no model, so a trial cannot show from the log that no Opus ran.

## What Changes

- The line carries `model`: the key of the envelope's `modelUsage` with the highest `costUSD`, or `unknown` when it is empty.
- Requirement `A Master read is charged under the kind of call it was` of `unpriced-cost` states it.
