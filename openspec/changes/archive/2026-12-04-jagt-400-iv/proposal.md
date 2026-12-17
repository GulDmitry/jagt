## Why

A later green pipeline still lands `DEPLOYED` on its own read event, so a missed read leaves a task where no fact puts it.

## What Changes

- The later-green read records the red-pipeline holds ended, with its line, and lands nothing.
- The tick lands a `DEPLOY_CONFLICT` task whose live deploy no conflict holds any longer on `DEPLOYED`, clearing a standing question.
- A conflict of any other cause stays.

## Capabilities

### New Capabilities

### Modified Capabilities

- `deploy-check`: a later green pipeline is recorded by the read and landed by the tick.
