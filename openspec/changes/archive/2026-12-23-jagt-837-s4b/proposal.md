## Why

The `command` code-host driver read a commit's pipeline with a blank address, so `retryCommand`'s `{pipeline}` was empty and a project's own command never learned which pipeline to re-run.

## What Changes

- The `command` driver names each pipeline it reads by the commit's sha, blank where the command printed `none`.

## Capabilities

### Modified Capabilities

- `deploy-check`: `{pipeline}` of `retryCommand` is the commit's sha.
