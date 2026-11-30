## Why

A deploy read still lands `DEPLOY_CONFLICT` on its own event, so a missed read leaves a task where no fact puts it.

## What Changes

- A deploy read records the red on the deployment's target, with its line, and lands nothing.
- The tick lands a `DEPLOYED` task whose deploy red pipelines alone hold on `DEPLOY_CONFLICT`, keeping the red line.

## Capabilities

### New Capabilities

### Modified Capabilities

- `deploy-check`: a red deploy pipeline is recorded by the read and landed by the tick.
