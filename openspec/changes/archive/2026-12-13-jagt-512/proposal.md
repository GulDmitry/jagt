## Why

jagt records each task's cost and reads the weekly window's use, but never joins them: a task's cost says nothing of the limit.

## What Changes

- The `stats` cost line gives the median and p90 cost of deployed tasks, each also as a share of the weekly limit.
- The share is the window's used % over the spend jagt recorded in the same window, times the cost; unknown where either is unread.

## Capabilities

### New Capabilities

### Modified Capabilities

- `usage-limits`: stats shows what a deployed task costs of a week.
