## Why

A command pipeline's failed jobs read empty, so a pipeline script dying on infrastructure was never retried.

## What Changes

- `pipelineCommand` exiting 70 reads as `failed` on infrastructure, so the one retry applies.

## Capabilities

### Modified Capabilities

- `deploy-check`: a command project's script signals an infrastructure death by exit 70.
