## Why

A `paid usage started` banner fired inside every limit: a full model-scoped window and a rise in paid spend both counted as money flowing.

## What Changes

- `paid usage started` fires only when a window covering every model reads 100% while paid usage is enabled, once per that window's period.
- A rise in paid spend, or a full model-scoped window, tells nothing.

## Capabilities

### Modified Capabilities

- `usage-limits`: the money-starts-flowing scenario, and two scenarios that tell nothing.
