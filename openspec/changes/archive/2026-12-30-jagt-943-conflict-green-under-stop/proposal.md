## Why

A task stood `DEPLOY_CONFLICT` on a red deploy pipeline and was stopped `UNOWNED` by the conflict's stall. A later green pipeline on its deploy branch was never read during the stop, and the lift stopped the task again.

## What Changes

- The later-green read of a red-pipeline conflict runs under every stop but a pause.
- A green read that ends the conflict ends the stall's `UNOWNED` stop, and the card says why.
