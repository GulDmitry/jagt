## Why

An acceptance call that reaches `orchestrator.assistant.maxCostUsd` stopped the task as `ACCEPTANCE_FAILED`, so the card said the check failed and a lift reran the same spend.

## What Changes

- A check whose call reached its spend ceiling stops the task as `BUDGET`, its evidence naming the call's words, `orchestrator.assistant.maxCostUsd` and `jagt.yml`.
- The `BUDGET` hover says to raise the limit the evidence names and restart jagt, or close the task.

## Capabilities

### Modified Capabilities

- `acceptance`: a check over its spend ceiling is a budget stop, never a failed check.
