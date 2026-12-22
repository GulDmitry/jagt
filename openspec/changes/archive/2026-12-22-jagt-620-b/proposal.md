## Why

A task could sit at `DEPLOY_CONFLICT` on a red pipeline that died on the host's side, and the human's `lift` re-ran nothing.
A green re-run of the deploy commit's own pipeline was not named as ending the conflict.

## What Changes

- A human's `lift` of a task held at `DEPLOY_CONFLICT` by a red pipeline runs the failed jobs of that pipeline again.
- A green re-run of the deploy commit's own pipeline ends the conflict, as a later green does.

## Capabilities

### Modified Capabilities

- `deploy-check`: a re-run green of the deploy commit's own pipeline ends the conflict.
- `infra-wait`: a lift re-runs a red deploy.
