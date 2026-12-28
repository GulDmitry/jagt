## Why

A task stopped on the usage limit showed the advice of a silent session: jagt nudged it and handed it to a fresh one.
With `usageLimits.wakeOnReset` off, the default, neither happened. The reset ends the stop, and the card did not say so.

## What Changes

- A turn failed on `rate-limit-error` stops the task as `USAGE_LIMIT`, not `SILENT`.
- Its evidence names the latest reset of the windows at their limit, in UTC, where a read gave every one.
- Its advice says the reset ends the stop and `usageLimits.wakeOnReset` in `jagt.yml` wakes the session then.
- No mark is added; the hover text replaces the silent stop's advice.
- Out of scope: the default of `wakeOnReset`.

## Capabilities

### New Capabilities

### Modified Capabilities

- `usage-limits`: the stop on the limit reads its reset and the wake key; two scenarios merge to keep the page at its limit.
- `task-stops`: `USAGE_LIMIT` is the trigger of the stop that ends on the reset.
